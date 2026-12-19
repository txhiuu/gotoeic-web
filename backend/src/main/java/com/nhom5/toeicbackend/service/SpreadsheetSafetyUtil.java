package com.nhom5.toeicbackend.service;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/**
 * Tiện ích xử lý Excel/CSV an toàn: chống CSV/Spreadsheet Formula Injection,
 * làm sạch tên tệp xuất và tạo style tiêu đề POI dùng chung.
 */
public final class SpreadsheetSafetyUtil {

    private static final Set<Character> FORMULA_PREFIXES = Set.of('=', '+', '-', '@', '\t', '\r', '\n');

    private SpreadsheetSafetyUtil() {
    }

    /**
     * Làm sạch giá trị trước khi ghi CSV để vô hiệu hóa Spreadsheet Formula Injection (=, +, -, @, tab, newline).
     */
    public static String escapeCsvCell(Object rawValue) {
        if (rawValue == null) {
            return "";
        }
        String text = stripControlChars(String.valueOf(rawValue));
        String trimmedLeading = text.stripLeading();
        boolean dangerousStart = (!text.isEmpty() && FORMULA_PREFIXES.contains(text.charAt(0)))
                || (!trimmedLeading.isEmpty() && FORMULA_PREFIXES.contains(trimmedLeading.charAt(0)));
        if (dangerousStart) {
            text = "'" + text;
        }
        boolean needsQuotes = text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r");
        if (needsQuotes) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    public static String buildCsvLine(List<?> cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(escapeCsvCell(cells.get(i)));
        }
        sb.append("\r\n");
        return sb.toString();
    }

    public static byte[] utf8WithBom(String csvContent) {
        byte[] bom = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] body = csvContent.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, out, 0, bom.length);
        System.arraycopy(body, 0, out, bom.length, body.length);
        return out;
    }

    public static String stripControlChars(String input) {
        if (input == null) return "";
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (ch == '\n' || ch == '\r' || ch == '\t' || ch >= 0x20) {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    public static String sanitizeFilename(String baseName, String extension) {
        String cleanBase = (baseName == null ? "export" : baseName.replaceAll("[^A-Za-z0-9._-]", "_"));
        String cleanExt = (extension == null ? "txt" : extension.replaceAll("[^A-Za-z0-9]", ""));
        return cleanBase + "." + cleanExt;
    }

    public static CellStyle createHeaderStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        style.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font font = wb.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        return style;
    }

    public static void writeRow(Sheet sheet, int rowIndex, List<?> values, CellStyle styleOrNull) {
        Row row = sheet.createRow(rowIndex);
        for (int c = 0; c < values.size(); c++) {
            Cell cell = row.createCell(c);
            Object val = values.get(c);
            if (val == null) {
                cell.setBlank();
            } else if (val instanceof Number n) {
                cell.setCellValue(n.doubleValue());
            } else if (val instanceof Boolean b) {
                cell.setCellValue(b);
            } else {
                cell.setCellValue(stripControlChars(String.valueOf(val)));
            }
            if (styleOrNull != null) {
                cell.setCellStyle(styleOrNull);
            }
        }
    }

    public static void autoSizeColumnsSafe(Sheet sheet, int columnCount) {
        for (int i = 0; i < columnCount; i++) {
            sheet.autoSizeColumn(i);
            int width = sheet.getColumnWidth(i);
            if (width > 14000) {
                sheet.setColumnWidth(i, 14000);
            } else if (width < 2800) {
                sheet.setColumnWidth(i, 2800);
            }
        }
    }
}
