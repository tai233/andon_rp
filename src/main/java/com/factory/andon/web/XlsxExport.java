package com.factory.andon.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

public final class XlsxExport {
    private static final MediaType XLSX =
        MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    public static final class Sheet {
        private final String name;
        private final List<String> headers;
        private final int[] widths;
        private final List<Object[]> rows = new ArrayList<>();

        public Sheet(String name, List<String> headers, int... widths) {
            this.name = name.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
            this.headers = headers;
            this.widths = widths;
        }

        public Sheet add(Object... cells) {
            rows.add(cells);
            return this;
        }
    }

    private XlsxExport() {}

    public static ResponseEntity<byte[]> response(String baseName, Sheet... sheets) {
        try (SXSSFWorkbook wb = new SXSSFWorkbook(200); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Font bold = wb.createFont();
            bold.setBold(true);
            CellStyle head = wb.createCellStyle();
            head.setFont(bold);
            head.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            head.setBorderBottom(BorderStyle.THIN);
            head.setVerticalAlignment(VerticalAlignment.CENTER);
            CellStyle date = wb.createCellStyle();
            date.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("dd/mm/yyyy hh:mm"));

            for (Sheet s : sheets) write(wb, s, head, date);
            wb.write(out);
            wb.dispose();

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

    private static void write(SXSSFWorkbook wb, Sheet s, CellStyle head, CellStyle date) {
        SXSSFSheet sh = wb.createSheet(s.name.length() > 31 ? s.name.substring(0, 31) : s.name);
        Row h = sh.createRow(0);
        for (int i = 0; i < s.headers.size(); i++) {
            Cell c = h.createCell(i);
            c.setCellValue(s.headers.get(i));
            c.setCellStyle(head);
            int w = i < s.widths.length ? s.widths[i] : 16;
            sh.setColumnWidth(i, Math.min(w, 100) * 256);
        }
        int r = 1;
        for (Object[] row : s.rows) {
            Row x = sh.createRow(r++);
            for (int i = 0; i < row.length; i++) {
                Object v = row[i];
                if (v == null) continue;
                Cell c = x.createCell(i);
                if (v instanceof Number n) {
                    c.setCellValue(n.doubleValue());
                } else if (v instanceof LocalDateTime d) {
                    c.setCellValue(d);
                    c.setCellStyle(date);
                } else {
                    c.setCellValue(String.valueOf(v));
                }
            }
        }
        sh.createFreezePane(0, 1);
        sh.setAutoFilter(new CellRangeAddress(0, Math.max(r - 1, 1), 0, s.headers.size() - 1));
    }
}
