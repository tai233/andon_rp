package com.factory.andon.web;

import com.factory.andon.model.AndonAsset;
import com.factory.andon.model.AndonDevice;
import com.factory.andon.repo.AssetRepository;
import com.factory.andon.repo.DeviceRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.context.MessageSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/devices")
public class DeviceController {
    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_-]{1,50}$");
    private static final Pattern ASSET = Pattern.compile("^[A-Za-z0-9._-]{1,50}$");
    private static final int MAX_BULK = 1000;
    private final DeviceRepository devices;
    private final AssetRepository assets;
    private final MessageSource ms;
    @Value("${app.base-url}") private String baseUrl;

    public DeviceController(DeviceRepository devices, AssetRepository assets, MessageSource ms) {
        this.devices = devices;
        this.assets = assets;
        this.ms = ms;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) String status,
                       Model model) {
        String kw = (q == null || q.isBlank()) ? null : q.trim().toLowerCase(Locale.ROOT);
        List<AndonDevice> all = devices.findAllByOrderByQrNameAsc();
        List<AndonAsset> allAssets = assets.findAllWithDevice();
        Map<String, List<AndonAsset>> byQr = allAssets.stream()
            .collect(Collectors.groupingBy(a -> a.getDevice().getQrName()));
        List<AndonDevice> shown = select(all, byQr, kw, status);
        Map<String, Integer> assetCount = byQr.entrySet().stream()
            .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().size()));
        model.addAttribute("devices", shown);
        model.addAttribute("assetCount", assetCount);
        model.addAttribute("total", all.size());
        model.addAttribute("q", kw == null ? null : q.trim());
        model.addAttribute("status", status);
        model.addAttribute("baseUrl", baseUrl);
        return "devices";
    }

    static List<AndonDevice> select(List<AndonDevice> all, Map<String, List<AndonAsset>> byQr, String kw, String status) {
        return all.stream()
            .filter(d -> kw == null
                || d.getQrName().toLowerCase(Locale.ROOT).contains(kw)
                || (d.getNote() != null && d.getNote().toLowerCase(Locale.ROOT).contains(kw))
                || byQr.getOrDefault(d.getQrName(), List.of()).stream()
                       .anyMatch(a -> a.getAssetCode().toLowerCase(Locale.ROOT).contains(kw)))
            .filter(d -> !"active".equals(status) || d.isActive())
            .filter(d -> !"inactive".equals(status) || !d.isActive())
            .toList();
    }

    @PostMapping
    public String add(@RequestParam(required = false) String qrName, @RequestParam(required = false) String note,
                      RedirectAttributes ra, Locale locale) {
        if (qrName == null || !NAME.matcher(qrName).matches()) {
            ra.addFlashAttribute("flashErr", ms.getMessage("dev.err.name", null, locale));
        } else if (devices.existsById(qrName)) {
            ra.addFlashAttribute("flashErr", ms.getMessage("dev.err.exists", null, locale));
        } else {
            AndonDevice d = new AndonDevice();
            d.setQrName(qrName);
            d.setNote(note != null && note.length() > 200 ? note.substring(0, 200) : note);
            devices.save(d);
            ra.addFlashAttribute("flash", ms.getMessage("dev.added", null, locale));
        }
        return "redirect:/admin/devices";
    }

    @PostMapping("/{qr}/toggle")
    public String toggle(@PathVariable String qr, RedirectAttributes ra, Locale locale) {
        devices.findById(qr).ifPresent(d -> { d.setActive(!d.isActive()); devices.save(d); });
        ra.addFlashAttribute("flash", ms.getMessage("dev.updated", null, locale));
        return "redirect:/admin/devices";
    }

    @PostMapping("/{qr}/delete")
    public String delete(@PathVariable String qr, RedirectAttributes ra, Locale locale) {
        try {
            devices.deleteById(qr);
            ra.addFlashAttribute("flash", ms.getMessage("dev.deleted", null, locale));
        } catch (DataIntegrityViolationException ex) {
            ra.addFlashAttribute("flashErr", ms.getMessage("dev.err.inuse", null, locale));
        }
        return "redirect:/admin/devices";
    }

    @GetMapping("/{qr}")
    public String detail(@PathVariable String qr,
                         @RequestParam(required = false) String q,
                         @RequestParam(required = false) String status,
                         Model model, RedirectAttributes ra, Locale locale) {
        AndonDevice dev = devices.findById(qr).orElse(null);
        if (dev == null) {
            ra.addFlashAttribute("flashErr", ms.getMessage("dev.err.notfound", null, locale));
            return "redirect:/admin/devices";
        }
        String kw = (q == null || q.isBlank()) ? null : q.trim().toLowerCase(Locale.ROOT);
        List<AndonAsset> all = assets.findByDeviceQrNameOrderByAssetCodeAsc(qr);
        List<AndonAsset> shown = all.stream()
            .filter(a -> kw == null
                || a.getAssetCode().toLowerCase(Locale.ROOT).contains(kw)
                || (a.getNote() != null && a.getNote().toLowerCase(Locale.ROOT).contains(kw)))
            .filter(a -> !"active".equals(status) || a.isActive())
            .filter(a -> !"inactive".equals(status) || !a.isActive())
            .toList();
        model.addAttribute("device", dev);
        model.addAttribute("assets", shown);
        model.addAttribute("total", all.size());
        model.addAttribute("activeCount", all.stream().filter(AndonAsset::isActive).count());
        model.addAttribute("q", kw == null ? null : q.trim());
        model.addAttribute("status", status);
        model.addAttribute("baseUrl", baseUrl);
        return "device-detail";
    }

    
    @PostMapping("/{qr}/assets")
    public String addAssets(@PathVariable String qr, @RequestParam(required = false) String codes,
                            RedirectAttributes ra, Locale locale) {
        AndonDevice dev = devices.findById(qr).orElse(null);
        if (dev == null) {
            ra.addFlashAttribute("flashErr", ms.getMessage("dev.err.notfound", null, locale));
            return "redirect:/admin/devices";
        }
        int added = 0;
        List<String> skipped = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String[] lines = codes == null ? new String[0] : codes.split("\\R");
        for (int i = 0; i < lines.length && i < MAX_BULK; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split("[,;\\t]", 2);
            String code = parts[0].trim();
            String note = parts.length > 1 ? parts[1].trim() : "";
            if (note.length() > 200) note = note.substring(0, 200);
            if (!ASSET.matcher(code).matches() || !seen.add(code.toLowerCase(Locale.ROOT)) || assets.existsById(code)) {
                skipped.add(code.length() > 50 ? code.substring(0, 50) : code);
                continue;
            }
            AndonAsset a = new AndonAsset();
            a.setAssetCode(code);
            a.setDevice(dev);
            a.setNote(note.isEmpty() ? null : note);
            assets.save(a);
            added++;
        }
        if (added > 0) {
            ra.addFlashAttribute("flash", ms.getMessage("dev.assets.added", new Object[]{added}, locale));
        }
        if (!skipped.isEmpty()) {
            String shownList = String.join(", ", skipped.subList(0, Math.min(skipped.size(), 8)))
                + (skipped.size() > 8 ? ", ..." : "");
            ra.addFlashAttribute("flashErr",
                ms.getMessage("dev.assets.skipped", new Object[]{skipped.size(), shownList}, locale));
        } else if (added == 0) {
            ra.addFlashAttribute("flashErr", ms.getMessage("dev.assets.none", null, locale));
        }
        return "redirect:/admin/devices/" + qr;
    }

    @PostMapping("/{qr}/assets/{code}/toggle")
    public String toggleAsset(@PathVariable String qr, @PathVariable String code, RedirectAttributes ra, Locale locale) {
        assets.findById(code).filter(a -> a.getDevice().getQrName().equals(qr))
            .ifPresent(a -> { a.setActive(!a.isActive()); assets.save(a); });
        ra.addFlashAttribute("flash", ms.getMessage("dev.updated", null, locale));
        return "redirect:/admin/devices/" + qr;
    }

    @PostMapping("/{qr}/assets/{code}/delete")
    public String deleteAsset(@PathVariable String qr, @PathVariable String code, RedirectAttributes ra, Locale locale) {
        AndonAsset a = assets.findById(code).filter(x -> x.getDevice().getQrName().equals(qr)).orElse(null);
        if (a != null) {
            try {
                assets.delete(a);
                ra.addFlashAttribute("flash", ms.getMessage("dev.deleted", null, locale));
            } catch (DataIntegrityViolationException ex) {
                ra.addFlashAttribute("flashErr", ms.getMessage("dev.assets.err.inuse", null, locale));
            }
        }
        return "redirect:/admin/devices/" + qr;
    }
}
