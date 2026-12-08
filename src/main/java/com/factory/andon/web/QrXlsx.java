package com.factory.andon.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.PageMargin;
import org.apache.poi.ss.usermodel.PrintSetup;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.util.Units;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRichTextString;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * File Excel chứa ảnh mã QR để in và dán:
 * sheet 1 = tờ nhãn (3 nhãn / hàng, 4 hàng / trang A4, có viền để cắt),
 * sheet 2 = danh sách kèm ảnh QR nhỏ để đối chiếu.
 */
public final class QrXlsx {
    private static final MediaType XLSX =
        MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    private static final int COLS = 3;
    private static final int ROWS_PER_PAGE = 4;
    private static final int LABEL_COL_CHARS = 30;
    private static final float IMG_ROW_PT = 150f;
    private static final float TXT_ROW_PT = 44f;

    /** line1: dòng đậm (tên Andon / mã tài sản); line2: dòng phụ. */
    public record Item(String andon, String asset, String note, String url, String line1, String line2) {}

    private QrXlsx() {}

    public static ResponseEntity<byte[]> response(String baseName, List<Item> items, String labelSheet, String listSheet,
                                                  List<String> listHeaders) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            labels(wb, labelSheet, items);
            list(wb, listSheet, listHeaders, items);
            wb.write(out);
            String file = baseName + "-" + LocalDate.now() + ".xlsx";
            return ResponseEntity.ok()
                .contentType(XLSX)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file).build().toString())
                .body(out.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void labels(XSSFWorkbook wb, String name, List<Item> items) {
        Sheet sh = wb.createSheet(safe(name));
        XSSFDrawing dr = (XSSFDrawing) sh.createDrawingPatriarch();
        CreationHelper ch = wb.getCreationHelper();
        XSSFFont big = wb.createFont();
        big.setBold(true);
        big.setFontHeightInPoints((short) 16);
        XSSFFont small = wb.createFont();
        small.setFontHeightInPoints((short) 10);
        small.setColor(IndexedColors.GREY_50_PERCENT.getIndex());

        XSSFCellStyle top = boxStyle(wb, true);
        XSSFCellStyle bottom = boxStyle(wb, false);
        for (int c = 0; c < COLS; c++) sh.setColumnWidth(c, LABEL_COL_CHARS * 256);

        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            int gridRow = i / COLS;
            int c = i % COLS;
            int imgRow = gridRow * 2;
            int txtRow = imgRow + 1;

            Row ri = row(sh, imgRow, IMG_ROW_PT);
            Row rt = row(sh, txtRow, TXT_ROW_PT);
            ri.createCell(c).setCellStyle(top);

            Cell tc = rt.createCell(c);
            tc.setCellStyle(bottom);
            String l1 = it.line1() == null ? "" : it.line1();
            String l2 = it.line2() == null ? "" : it.line2();
            XSSFRichTextString rich = new XSSFRichTextString(l2.isEmpty() ? l1 : l1 + "\n" + l2);
            rich.applyFont(0, l1.length(), big);
            if (!l2.isEmpty()) rich.applyFont(l1.length() + 1, l1.length() + 1 + l2.length(), small);
            tc.setCellValue(rich);

            byte[] png = QrCodes.png(it.url(), 480);
            picture(wb, sh, dr, ch, png, c, imgRow, IMG_ROW_PT, 12);

            boolean endOfPage = (gridRow + 1) % ROWS_PER_PAGE == 0;
            boolean lastInRow = c == COLS - 1 || i == items.size() - 1;
            if (endOfPage && lastInRow && i < items.size() - 1) sh.setRowBreak(txtRow);
        }

        sh.setFitToPage(true);
        PrintSetup ps = sh.getPrintSetup();
        ps.setPaperSize(PrintSetup.A4_PAPERSIZE);
        ps.setFitWidth((short) 1);
        ps.setFitHeight((short) 0);
        sh.setHorizontallyCenter(true);
        sh.setMargin(PageMargin.LEFT, 0.4);
        sh.setMargin(PageMargin.RIGHT, 0.4);
        sh.setMargin(PageMargin.TOP, 0.5);
        sh.setMargin(PageMargin.BOTTOM, 0.5);
    }

    private static void list(XSSFWorkbook wb, String name, List<String> headers, List<Item> items) {
        Sheet sh = wb.createSheet(safe(name));
        XSSFDrawing dr = (XSSFDrawing) sh.createDrawingPatriarch();
        CreationHelper ch = wb.getCreationHelper();
        XSSFFont bold = wb.createFont();
        bold.setBold(true);
        XSSFCellStyle head = wb.createCellStyle();
        head.setFont(bold);
        head.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        head.setBorderBottom(BorderStyle.THIN);
        head.setVerticalAlignment(VerticalAlignment.CENTER);
        XSSFCellStyle body = wb.createCellStyle();
        body.setVerticalAlignment(VerticalAlignment.CENTER);
        body.setWrapText(true);

        int[] widths = {6, 16, 18, 30, 62, 24}; // STT, Andon, Mã TS, Ghi chú, Link, QR
        Row h = sh.createRow(0);
        h.setHeightInPoints(24);
        for (int i = 0; i < headers.size(); i++) {
            Cell c = h.createCell(i);
            c.setCellValue(headers.get(i));
            c.setCellStyle(head);
            sh.setColumnWidth(i, widths[Math.min(i, widths.length - 1)] * 256);
        }
        int qrCol = 5;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            Row r = row(sh, i + 1, 90f);
            put(r, 0, i + 1, body);
            put(r, 1, it.andon(), body);
            put(r, 2, it.asset(), body);
            put(r, 3, it.note(), body);
            put(r, 4, it.url(), body);
            picture(wb, sh, dr, ch, QrCodes.png(it.url(), 360), qrCol, i + 1, 90f, 6);
        }
        sh.createFreezePane(0, 1);
        sh.setFitToPage(true);
        sh.getPrintSetup().setPaperSize(PrintSetup.A4_PAPERSIZE);
        sh.getPrintSetup().setFitWidth((short) 1);
        sh.getPrintSetup().setFitHeight((short) 0);
    }

    /** Đặt ảnh vuông, căn giữa ô (col,row), cách mép marginPx. */
    private static void picture(XSSFWorkbook wb, Sheet sh, XSSFDrawing dr, CreationHelper ch, byte[] png,
                                int col, int row, float rowPt, int marginPx) {
        int idx = wb.addPicture(png, Workbook.PICTURE_TYPE_PNG);
        float colPx = sh.getColumnWidthInPixels(col);
        float rowPx = rowPt * 96f / 72f;
        float side = Math.min(colPx, rowPx) - 2 * marginPx;
        float dx = (colPx - side) / 2f;
        float dy = (rowPx - side) / 2f;
        ClientAnchor a = ch.createClientAnchor();
        a.setAnchorType(ClientAnchor.AnchorType.MOVE_AND_RESIZE);
        a.setCol1(col);
        a.setCol2(col);
        a.setRow1(row);
        a.setRow2(row);
        a.setDx1(Math.round(dx * Units.EMU_PER_PIXEL));
        a.setDx2(Math.round((dx + side) * Units.EMU_PER_PIXEL));
        a.setDy1(Math.round(dy * Units.EMU_PER_PIXEL));
        a.setDy2(Math.round((dy + side) * Units.EMU_PER_PIXEL));
        dr.createPicture(a, idx);
    }

    private static XSSFCellStyle boxStyle(XSSFWorkbook wb, boolean topHalf) {
        XSSFCellStyle s = wb.createCellStyle();
        s.setAlignment(HorizontalAlignment.CENTER);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        s.setWrapText(true);
        s.setBorderLeft(BorderStyle.THIN);
        s.setBorderRight(BorderStyle.THIN);
        if (topHalf) s.setBorderTop(BorderStyle.THIN); else s.setBorderBottom(BorderStyle.THIN);
        short grey = IndexedColors.GREY_50_PERCENT.getIndex();
        s.setLeftBorderColor(grey);
        s.setRightBorderColor(grey);
        s.setTopBorderColor(grey);
        s.setBottomBorderColor(grey);
        return s;
    }

    private static Row row(Sheet sh, int idx, float pt) {
        Row r = sh.getRow(idx);
        if (r == null) r = sh.createRow(idx);
        r.setHeightInPoints(pt);
        return r;
    }

    private static void put(Row r, int col, Object v, XSSFCellStyle st) {
        Cell c = r.createCell(col);
        c.setCellStyle(st);
        if (v == null) return;
        if (v instanceof Number n) c.setCellValue(n.doubleValue()); else c.setCellValue(String.valueOf(v));
    }

    private static String safe(String n) {
        String s = n.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
        return s.length() > 31 ? s.substring(0, 31) : s;
    }
}
