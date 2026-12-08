package com.factory.andon.web;

import com.factory.andon.model.AndonAsset;
import com.factory.andon.repo.AssetRepository;
import com.factory.andon.repo.DeviceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Tải ảnh PNG mã QR của một Andon, hoặc của một máy (qr + asset). */
@RestController
@RequestMapping("/admin/qr")
public class QrController {
    private static final int PNG_PX = 800;
    private final DeviceRepository devices;
    private final AssetRepository assets;
    @Value("${app.base-url}") private String baseUrl;

    public QrController(DeviceRepository devices, AssetRepository assets) {
        this.devices = devices;
        this.assets = assets;
    }

    @GetMapping("/png")
    public ResponseEntity<byte[]> png(@RequestParam String qr, @RequestParam(required = false) String asset) {
        String code = (asset == null || asset.isBlank()) ? null : asset.trim();
        boolean found = code == null
            ? devices.existsById(qr)
            : assets.findById(code).map(AndonAsset::getDevice).filter(d -> d.getQrName().equals(qr)).isPresent();
        if (!found) return ResponseEntity.notFound().build();
        String file = "qr-" + qr + (code == null ? "" : "-" + code) + ".png";
        return ResponseEntity.ok()
            .contentType(MediaType.IMAGE_PNG)
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file).build().toString())
            .body(QrCodes.png(QrCodes.link(baseUrl, qr, code), PNG_PX));
    }
}
