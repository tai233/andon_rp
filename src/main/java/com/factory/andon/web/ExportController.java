package com.factory.andon.web;

import com.factory.andon.model.AndonAsset;
import com.factory.andon.model.AndonCause;
import com.factory.andon.model.AndonDevice;
import com.factory.andon.model.RepairRecord;
import com.factory.andon.model.Technician;
import com.factory.andon.repo.AssetRepository;
import com.factory.andon.repo.DeviceRepository;
import com.factory.andon.repo.RepairRecordRepository;
import com.factory.andon.repo.TechnicianRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/export")
public class ExportController {
    private static final int MAX_ROWS = 100_000;
    private static final int MAX_QR = 1000;

    private final RepairRecordRepository records;
    private final DeviceRepository devices;
    private final AssetRepository assets;
    private final TechnicianRepository technicians;
    private final MessageSource ms;
    @Value("${app.base-url}") private String baseUrl;

    public ExportController(RepairRecordRepository records, DeviceRepository devices, AssetRepository assets,
                            TechnicianRepository technicians, MessageSource ms) {
        this.records = records;
        this.devices = devices;
        this.assets = assets;
        this.technicians = technicians;
        this.ms = ms;
    }

    @GetMapping("/records")
    public ResponseEntity<byte[]> records(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String qr,
            @RequestParam(required = false) String asset,
            @RequestParam(required = false) Integer cause,
            @RequestParam(required = false) String worker,
            @RequestParam(required = false) String emp,
            Locale locale) {
        var dFrom = from == null ? null : from.atStartOfDay();
        var dTo = to == null ? null : to.plusDays(1).atStartOfDay();
        Pageable limit = PageRequest.of(0, MAX_ROWS);
        List<RepairRecord> rows = records.search(dFrom, dTo, blank(qr), blank(asset), cause, blank(worker), blank(emp), limit)
            .getContent();

        Map<String, Technician> byCode = new HashMap<>();
        for (Technician t : technicians.findAll()) byCode.put(t.getEmpCode().toLowerCase(Locale.ROOT), t);

        XlsxExport.Sheet sheet = new XlsxExport.Sheet(msg("exp.sheet.data", locale),
            List.of(msg("admin.col.id", locale), msg("admin.col.andon", locale), msg("admin.col.asset", locale),
                    msg("admin.col.cause", locale), msg("admin.col.scan", locale), msg("admin.col.finish", locale),
                    msg("exp.col.minutes", locale), msg("admin.col.worker", locale), msg("admin.col.emp", locale),
                    msg("admin.col.dept", locale), msg("admin.col.job", locale), msg("admin.col.note", locale)),
            8, 14, 16, 18, 18, 18, 16, 26, 14, 20, 20, 40);
        for (RepairRecord r : rows) {
            Technician t = byCode.get(r.getEmpCode().toLowerCase(Locale.ROOT));
            AndonCause c = r.getCause();
            sheet.add(r.getId(), r.getDevice().getQrName(), r.getAsset() == null ? null : r.getAsset().getAssetCode(),
                ms.getMessage("cause." + c.getCauseId(), null, c.getCauseName(), locale),
                r.getStartTime(), r.getFinishTime(), r.getMinutes(), r.getWorkerName(), r.getEmpCode(),
                t == null ? null : t.getDepartment(), t == null ? null : t.getJobTitle(), r.getNote());
        }
        return XlsxExport.response("repair-data", sheet);
    }

    @GetMapping("/devices")
    public ResponseEntity<byte[]> devices(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) String status,
                                          Locale locale) {
        String kw = blank(q) == null ? null : q.trim().toLowerCase(Locale.ROOT);
        List<AndonDevice> all = devices.findAllByOrderByQrNameAsc();
        Map<String, List<AndonAsset>> byQr = assets.findAllWithDevice().stream()
            .collect(Collectors.groupingBy(a -> a.getDevice().getQrName()));
        List<AndonDevice> shown = DeviceController.select(all, byQr, kw, status);

        XlsxExport.Sheet andon = new XlsxExport.Sheet(msg("exp.sheet.andon", locale),
            List.of(msg("dev.col.name", locale), msg("dev.col.status", locale), msg("exp.col.assetcount", locale),
                    msg("dev.col.link", locale), msg("dev.col.note", locale)),
            18, 14, 16, 60, 40);
        XlsxExport.Sheet assetSheet = new XlsxExport.Sheet(msg("exp.sheet.assets", locale),
            List.of(msg("admin.col.asset", locale), msg("admin.col.andon", locale), msg("dev.col.status", locale),
                    msg("dev.col.note", locale)),
            18, 18, 14, 40);
        for (AndonDevice d : shown) {
            List<AndonAsset> list = byQr.getOrDefault(d.getQrName(), List.of());
            andon.add(d.getQrName(), msg(d.isActive() ? "dev.active" : "dev.inactive", locale), list.size(),
                QrCodes.link(baseUrl, d.getQrName(), null), d.getNote());
            list.stream().sorted(Comparator.comparing(AndonAsset::getAssetCode))
                .forEach(a -> assetSheet.add(a.getAssetCode(), d.getQrName(),
                    msg(a.isActive() ? "dev.active" : "dev.inactive", locale), a.getNote()));
        }
        return XlsxExport.response("andon-qr", andon, assetSheet);
    }

    @GetMapping("/qr")
    public ResponseEntity<byte[]> qr(@RequestParam(required = false) String q,
                                     @RequestParam(required = false) String status,
                                     @RequestParam(defaultValue = "andon") String mode,
                                     @RequestParam(required = false) String only,
                                     Locale locale) {
        String kw = blank(q) == null ? null : q.trim().toLowerCase(Locale.ROOT);
        Map<String, List<AndonAsset>> byQr = assets.findAllWithDevice().stream()
            .collect(Collectors.groupingBy(a -> a.getDevice().getQrName()));
        List<AndonDevice> shown = DeviceController.select(devices.findAllByOrderByQrNameAsc(), byQr, kw, status);
        boolean wantAndon = !"assets".equals(mode);
        boolean wantAssets = "assets".equals(mode) || "all".equals(mode);
        String one = blank(only);

        List<QrXlsx.Item> items = new ArrayList<>();
        for (AndonDevice d : shown) {
            if (!d.isActive() || (one != null && !one.equals(d.getQrName()))) continue;
            if (wantAndon) {
                items.add(new QrXlsx.Item(d.getQrName(), null, d.getNote(), QrCodes.link(baseUrl, d.getQrName(), null),
                    d.getQrName(), d.getNote()));
            }
            if (wantAssets) {
                byQr.getOrDefault(d.getQrName(), List.of()).stream()
                    .filter(AndonAsset::isActive)
                    .sorted(Comparator.comparing(AndonAsset::getAssetCode))
                    .forEach(a -> items.add(new QrXlsx.Item(d.getQrName(), a.getAssetCode(), a.getNote(),
                        QrCodes.link(baseUrl, d.getQrName(), a.getAssetCode()),
                        a.getAssetCode(), ms.getMessage("qrx.label.andon", new Object[]{d.getQrName()}, locale))));
            }
            if (items.size() >= MAX_QR) break;
        }
        List<QrXlsx.Item> capped = items.size() > MAX_QR ? items.subList(0, MAX_QR) : items;
        return QrXlsx.response("andon-qr-labels", capped, msg("qrx.sheet.labels", locale), msg("qrx.sheet.list", locale),
            List.of(msg("qrx.col.no", locale), msg("dev.col.name", locale), msg("admin.col.asset", locale),
                    msg("dev.col.note", locale), msg("dev.col.link", locale), msg("qrx.col.qr", locale)));
    }

    @GetMapping("/technicians")
    public ResponseEntity<byte[]> technicians(@RequestParam(required = false) String q, Locale locale) {
        String kw = blank(q);
        List<Technician> rows = kw == null ? technicians.findAllByOrderByFullNameAsc()
            : technicians.findByEmpCodeContainingIgnoreCaseOrFullNameContainingIgnoreCaseOrderByFullNameAsc(
                kw, kw, Pageable.unpaged());

        XlsxExport.Sheet sheet = new XlsxExport.Sheet(msg("exp.sheet.tech", locale),
            List.of(msg("admin.col.id", locale), msg("tech.code", locale), msg("tech.name", locale),
                    msg("tech.dept", locale), msg("tech.job", locale)),
            8, 16, 30, 22, 22);
        for (Technician t : rows) sheet.add(t.getId(), t.getEmpCode(), t.getFullName(), t.getDepartment(), t.getJobTitle());
        return XlsxExport.response("technicians", sheet);
    }

    private String msg(String key, Locale locale) {
        return ms.getMessage(key, null, locale);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
