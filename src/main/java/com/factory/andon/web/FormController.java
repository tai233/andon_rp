package com.factory.andon.web;

import com.factory.andon.dto.RepairForm;
import com.factory.andon.model.AndonAsset;
import com.factory.andon.model.AndonCause;
import com.factory.andon.model.AndonDevice;
import com.factory.andon.model.RepairRecord;
import com.factory.andon.repo.AssetRepository;
import com.factory.andon.repo.CauseRepository;
import com.factory.andon.repo.DeviceRepository;
import com.factory.andon.repo.RepairRecordRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.context.MessageSource;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class FormController {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Pattern QR = Pattern.compile("^[A-Za-z0-9_-]{1,50}$");
    private static final Pattern ASSET = Pattern.compile("^[A-Za-z0-9._-]{1,50}$");
    private static final DateTimeFormatter SHOW = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public record ScanCtx(String qr, String asset, LocalDateTime start) implements Serializable {}

    private record AssetChoice(String code, List<AndonAsset> options) {}

    static class LruMap extends LinkedHashMap<String, ScanCtx> {
        private static final long serialVersionUID = 1L;
        @Override protected boolean removeEldestEntry(Map.Entry<String, ScanCtx> e) { return size() > 20; }
    }

    private final DeviceRepository devices;
    private final AssetRepository assets;
    private final CauseRepository causes;
    private final RepairRecordRepository records;
    private final MessageSource ms;

    public FormController(DeviceRepository devices, AssetRepository assets, CauseRepository causes,
                          RepairRecordRepository records, MessageSource ms) {
        this.ms = ms;
        this.devices = devices;
        this.assets = assets;
        this.causes = causes;
        this.records = records;
    }

    @GetMapping("/form")
    public String show(@RequestParam(required = false) String qr,
                       @RequestParam(required = false) String asset,
                       @RequestParam(required = false) String saved,
                       @RequestParam(required = false) String ft,
                       HttpSession session, Model model, Locale locale) {
        if (saved != null) {
            return msg(model, locale, "msg.saved.title", "msg.saved.text", "ok");
        }
        if (ft != null) {
            ScanCtx ctx = forms(session).get(ft);
            AndonDevice dev = ctx == null ? null : devices.findByQrNameAndActiveTrue(ctx.qr()).orElse(null);
            if (dev == null) {
                return msg(model, locale, "msg.expired.title", "msg.expired.text", "err");
            }
            if (ctx.asset() != null && activeAsset(ctx.asset(), dev) == null) {
                return msg(model, locale, "msg.asset.invalid.title", "msg.asset.off.text", "err");
            }
            RepairForm form = new RepairForm();
            form.setFt(ft);
            fill(model, ctx);
            model.addAttribute("form", form);
            model.addAttribute("currentUrl", "/form?ft=" + ft);
            return "form";
        }
        if (qr == null || !QR.matcher(qr).matches()) {
            return msg(model, locale, "msg.qr.invalid.title", "msg.qr.invalid.text", "err");
        }
        AndonDevice dev = devices.findByQrNameAndActiveTrue(qr).orElse(null);
        if (dev == null) {
            return msg(model, locale, "msg.qr.notfound.title", "msg.qr.notfound.text", "err");
        }
        String assetCode = null;
        if (asset != null && !asset.isBlank()) {
            if (!ASSET.matcher(asset).matches()) {
                return msg(model, locale, "msg.asset.invalid.title", "msg.asset.invalid.text", "err");
            }
            AndonAsset a = activeAsset(asset, dev);
            if (a == null) {
                return msg(model, locale, "msg.asset.invalid.title", "msg.asset.notfound.text", "err");
            }
            assetCode = a.getAssetCode();
        }
        LocalDateTime start = LocalDateTime.now(ZONE).withSecond(0).withNano(0);
        String newFt = UUID.randomUUID().toString().replace("-", "");
        ScanCtx ctx = new ScanCtx(dev.getQrName(), assetCode, start);
        forms(session).put(newFt, ctx);

        RepairForm form = new RepairForm();
        form.setFt(newFt);
        fill(model, ctx);
        model.addAttribute("form", form);
        model.addAttribute("currentUrl", "/form?ft=" + newFt);
        return "form";
    }

    @PostMapping("/form")
    public String save(@Valid @ModelAttribute("form") RepairForm form, BindingResult br,
                       HttpSession session, Model model, Authentication auth, Locale locale) {
        ScanCtx ctx = form.getFt() == null ? null : forms(session).get(form.getFt());
        if (ctx == null) {
            return msg(model, locale, "msg.expired.title", "msg.expired.text", "err");
        }
        AndonDevice dev = devices.findByQrNameAndActiveTrue(ctx.qr()).orElse(null);
        if (dev == null) {
            return msg(model, locale, "msg.qr.notfound.title", "msg.qr.off.text", "err");
        }
        AndonAsset asset = null;
        if (ctx.asset() != null) {
            asset = activeAsset(ctx.asset(), dev);
            if (asset == null) {
                return msg(model, locale, "msg.asset.invalid.title", "msg.asset.off.text", "err");
            }
        } else {
            AssetChoice choice = resolveAsset(ctx);
            if (choice.code() != null) {
                asset = assets.findById(choice.code()).orElse(null);
            } else if (!choice.options().isEmpty()) {
                String picked = form.getAssetCode();
                if (picked == null || picked.isBlank()) {
                    br.rejectValue("assetCode", "err.asset.required", "Please select the asset code.");
                } else {
                    asset = choice.options().stream().filter(x -> x.getAssetCode().equals(picked)).findFirst().orElse(null);
                    if (asset == null) br.rejectValue("assetCode", "err.asset.invalid", "Invalid asset code.");
                }
            }
        }
        LocalDateTime finish = form.getFinish();
        if (finish != null) {
            if (finish.isBefore(ctx.start())) {
                br.rejectValue("finish", "err.finish.beforeScan", "Finish time is before scan time.");
            } else if (finish.isAfter(LocalDateTime.now(ZONE).plusMinutes(5))) {
                br.rejectValue("finish", "err.finish.future", "Finish time is in the future.");
            }
        }
        AndonCause cause = form.getCauseId() == null ? null : causes.findById(form.getCauseId()).orElse(null);
        if (form.getCauseId() != null && cause == null) {
            br.rejectValue("causeId", "err.cause.invalid", "Invalid department.");
        }
        if (br.hasErrors()) {
            fill(model, ctx);
            model.addAttribute("currentUrl", "/form?ft=" + form.getFt());
            return "form";
        }

        RepairRecord r = new RepairRecord();
        r.setDevice(dev);
        r.setAsset(asset);
        r.setCause(cause);
        r.setStartTime(ctx.start());
        r.setFinishTime(finish.withSecond(0).withNano(0));
        r.setWorkerName(form.getWorkerName());
        r.setEmpCode(form.getEmpCode());
        r.setNote(form.getNote());
        records.save(r);

        forms(session).remove(form.getFt());
        return "redirect:/form?saved=1";
    }

    
    private AndonAsset activeAsset(String code, AndonDevice dev) {
        return assets.findById(code)
            .filter(a -> a.isActive() && a.getDevice().getQrName().equals(dev.getQrName()))
            .orElse(null);
    }

    
    private AssetChoice resolveAsset(ScanCtx ctx) {
        if (ctx.asset() != null) return new AssetChoice(ctx.asset(), List.of());
        List<AndonAsset> opts = assets.findByDeviceQrNameAndActiveTrueOrderByAssetCodeAsc(ctx.qr());
        if (opts.isEmpty()) return new AssetChoice(null, List.of());
        if (opts.size() == 1) return new AssetChoice(opts.get(0).getAssetCode(), List.of());
        return new AssetChoice(null, opts);
    }

    private void fill(Model model, ScanCtx ctx) {
        AssetChoice choice = resolveAsset(ctx);
        model.addAttribute("qrName", ctx.qr());
        model.addAttribute("assetCode", choice.code());
        model.addAttribute("assetOptions", choice.options());
        model.addAttribute("startText", ctx.start().format(SHOW));
        model.addAttribute("causes", causes.findAllByOrderBySortOrderAsc());
    }

    private String msg(Model model, Locale locale, String titleKey, String textKey, String type) {
        model.addAttribute("title", ms.getMessage(titleKey, null, locale));
        model.addAttribute("text", ms.getMessage(textKey, null, locale));
        model.addAttribute("type", type);
        return "message";
    }

    private Map<String, ScanCtx> forms(HttpSession session) {
        Object o = session.getAttribute("forms");
        if (o instanceof LruMap m) return m;
        LruMap m = new LruMap();
        session.setAttribute("forms", m);
        return m;
    }
}
