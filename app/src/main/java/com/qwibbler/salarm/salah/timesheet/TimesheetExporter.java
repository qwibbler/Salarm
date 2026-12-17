package com.qwibbler.salarm.salah.timesheet;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.WorkerThread;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class TimesheetExporter {

    @WorkerThread
    public static boolean exportToCsv(Context context, Uri uri, List<TimesheetColumnItem> columns, List<TimesheetRow> rows) {
        try (OutputStream os = context.getContentResolver().openOutputStream(uri);
             OutputStreamWriter osw = new OutputStreamWriter(os, StandardCharsets.UTF_8);
             BufferedWriter writer = new BufferedWriter(osw)) {

            // Header row
            StringBuilder sb = new StringBuilder();
            sb.append(escapeCsv("Date"));
            for (TimesheetColumnItem col : columns) {
                sb.append(",").append(escapeCsv(col.getDisplayName()));
            }
            writer.write(sb.toString());
            writer.newLine();

            // Data rows
            for (TimesheetRow row : rows) {
                sb.setLength(0);
                sb.append(escapeCsv(row.formattedDate));
                for (int i = 0; i < columns.size(); i++) {
                    String val = (i < row.cellValues.size()) ? row.cellValues.get(i) : "";
                    sb.append(",").append(escapeCsv(val));
                }
                writer.write(sb.toString());
                writer.newLine();
            }

            writer.flush();
            return true;

        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static String escapeCsv(String value) {
        if (value == null) return "\"\"";
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    @WorkerThread
    public static boolean exportToXlsx(Context context, Uri uri, List<TimesheetColumnItem> columns, List<TimesheetRow> rows) {
        try (OutputStream os = context.getContentResolver().openOutputStream(uri);
             ZipOutputStream zos = new ZipOutputStream(os)) {

            List<String> sharedStrings = new ArrayList<>();
            Map<String, Integer> stringIndexMap = new HashMap<>();

            autoIndexString("Date", sharedStrings, stringIndexMap);
            for (TimesheetColumnItem col : columns) {
                autoIndexString(col.getDisplayName(), sharedStrings, stringIndexMap);
            }
            for (TimesheetRow row : rows) {
                autoIndexString(row.formattedDate, sharedStrings, stringIndexMap);
                for (String val : row.cellValues) {
                    autoIndexString(val, sharedStrings, stringIndexMap);
                }
            }

            // 1. [Content_Types].xml
            addZipEntry(zos, "[Content_Types].xml", getContentTypesXml());

            // 2. _rels/.rels
            addZipEntry(zos, "_rels/.rels", getRelsXml());

            // 3. xl/workbook.xml
            addZipEntry(zos, "xl/workbook.xml", getWorkbookXml());

            // 4. xl/_rels/workbook.xml.rels
            addZipEntry(zos, "xl/_rels/workbook.xml.rels", getWorkbookRelsXml());

            // 5. xl/styles.xml
            addZipEntry(zos, "xl/styles.xml", getStylesXml());

            // 6. xl/sharedStrings.xml
            addZipEntry(zos, "xl/sharedStrings.xml", getSharedStringsXml(sharedStrings));

            // 7. xl/worksheets/sheet1.xml
            addZipEntry(zos, "xl/worksheets/sheet1.xml", getSheet1Xml(columns, rows, stringIndexMap));

            zos.flush();
            return true;

        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static int autoIndexString(String s, List<String> list, Map<String, Integer> map) {
        if (s == null) s = "";
        if (map.containsKey(s)) {
            return map.get(s);
        }
        int index = list.size();
        list.add(s);
        map.put(s, index);
        return index;
    }

    private static void addZipEntry(ZipOutputStream zos, String entryName, String content) throws IOException {
        ZipEntry entry = new ZipEntry(entryName);
        zos.putNextEntry(entry);
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static String getContentTypesXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
                "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">\n" +
                "  <Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>\n" +
                "  <Default Extension=\"xml\" ContentType=\"application/xml\"/>\n" +
                "  <Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>\n" +
                "  <Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>\n" +
                "  <Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>\n" +
                "  <Override PartName=\"/xl/sharedStrings.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sharedString+xml\"/>\n" +
                "</Types>";
    }

    private static String getRelsXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">\n" +
                "  <Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>\n" +
                "</Relationships>";
    }

    private static String getWorkbookXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
                "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">\n" +
                "  <sheets>\n" +
                "    <sheet name=\"Salah Timesheet\" sheetId=\"1\" r:id=\"rId1\"/>\n" +
                "  </sheets>\n" +
                "</workbook>";
    }

    private static String getWorkbookRelsXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">\n" +
                "  <Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>\n" +
                "  <Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>\n" +
                "  <Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings\" Target=\"sharedStrings.xml\"/>\n" +
                "</Relationships>";
    }

    private static String getStylesXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
                "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">\n" +
                "  <fonts count=\"1\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>\n" +
                "  <fills count=\"1\"><fill><patternFill fillType=\"none\"/></fill></fills>\n" +
                "  <borders count=\"1\"><border><left/><right/><top/><bottom/></border></borders>\n" +
                "  <cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>\n" +
                "  <cellXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/></cellXfs>\n" +
                "</styleSheet>";
    }

    private static String getSharedStringsXml(List<String> strings) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n");
        sb.append("<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" count=\"").append(strings.size()).append("\" uniqueCount=\"").append(strings.size()).append("\">\n");
        for (String s : strings) {
            sb.append("  <si><t>").append(escapeXml(s)).append("</t></si>\n");
        }
        sb.append("</sst>");
        return sb.toString();
    }

    private static String getSheet1Xml(List<TimesheetColumnItem> columns, List<TimesheetRow> rows, Map<String, Integer> stringMap) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">\n");
        sb.append("  <sheetData>\n");

        int rowIndex = 1;
        // Header Row
        sb.append("    <row r=\"").append(rowIndex).append("\">\n");
        sb.append("      <c r=\"").append(getColumnRef(0, rowIndex)).append("\" t=\"s\"><v>").append(stringMap.get("Date")).append("</v></c>\n");
        for (int col = 0; col < columns.size(); col++) {
            int sIdx = stringMap.get(columns.get(col).getDisplayName());
            sb.append("      <c r=\"").append(getColumnRef(col + 1, rowIndex)).append("\" t=\"s\"><v>").append(sIdx).append("</v></c>\n");
        }
        sb.append("    </row>\n");

        // Data Rows
        for (TimesheetRow row : rows) {
            rowIndex++;
            sb.append("    <row r=\"").append(rowIndex).append("\">\n");
            int dateIdx = stringMap.get(row.formattedDate);
            sb.append("      <c r=\"").append(getColumnRef(0, rowIndex)).append("\" t=\"s\"><v>").append(dateIdx).append("</v></c>\n");

            for (int col = 0; col < columns.size(); col++) {
                String val = (col < row.cellValues.size()) ? row.cellValues.get(col) : "";
                int valIdx = stringMap.get(val);
                sb.append("      <c r=\"").append(getColumnRef(col + 1, rowIndex)).append("\" t=\"s\"><v>").append(valIdx).append("</v></c>\n");
            }
            sb.append("    </row>\n");
        }

        sb.append("  </sheetData>\n");
        sb.append("</worksheet>");
        return sb.toString();
    }

    private static String getColumnRef(int colIndex, int rowIndex) {
        StringBuilder sb = new StringBuilder();
        int temp = colIndex;
        while (temp >= 0) {
            sb.insert(0, (char) ('A' + (temp % 26)));
            temp = (temp / 26) - 1;
        }
        sb.append(rowIndex);
        return sb.toString();
    }

    private static String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
