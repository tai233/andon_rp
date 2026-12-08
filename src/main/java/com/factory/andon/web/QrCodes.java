package com.factory.andon.web;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** Tạo ảnh PNG mã QR (không cần màn hình, chạy được trên server). */
public final class QrCodes {
    private static final int QUIET = 2; // viền trắng quanh mã (đơn vị: module)

    private QrCodes() {}

    /** Link mà thợ quét: Andon, hoặc Andon + mã tài sản. */
    public static String link(String baseUrl, String qrName, String assetCode) {
        String url = baseUrl + "/form?qr=" + URLEncoder.encode(qrName, StandardCharsets.UTF_8);
        if (assetCode != null && !assetCode.isBlank()) {
            url += "&asset=" + URLEncoder.encode(assetCode, StandardCharsets.UTF_8);
        }
        return url;
    }

    /** PNG vuông, mỗi module là số nguyên điểm ảnh nên nét luôn sắc khi in. */
    public static byte[] png(String text, int targetPx) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 0);
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints);
            int n = m.getWidth();
            int total = n + QUIET * 2;
            int scale = Math.max(2, targetPx / total);
            int size = total * scale;
            BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
            int white = 0xFFFFFF, black = 0x000000;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int mx = x / scale - QUIET, my = y / scale - QUIET;
                    boolean dark = mx >= 0 && my >= 0 && mx < n && my < n && m.get(mx, my);
                    img.setRGB(x, y, dark ? black : white);
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            return out.toByteArray();
        } catch (WriterException e) {
            throw new IllegalArgumentException(e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
