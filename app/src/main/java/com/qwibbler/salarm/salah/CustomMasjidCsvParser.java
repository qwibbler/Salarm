package com.qwibbler.salarm.salah;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CustomMasjidCsvParser {

    private static final String[] MONTH_NAMES = {
        "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
        "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    };

    public static class ValidationException extends Exception {
        public ValidationException(String message) {
            super(message);
        }

        public ValidationException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static class ParsedResult {
        public final String masjidName;
        public final List<CustomMasjidTimetableEntry> entries;

        public ParsedResult(String masjidName, List<CustomMasjidTimetableEntry> entries) {
            this.masjidName = masjidName;
            this.entries = entries;
        }
    }

    public static List<String[]> parseRawRows(InputStream inputStream) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        List<String[]> rows = new ArrayList<>();
        String line;
        String delimiter = null;

        while ((line = reader.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            if (delimiter == null) {
                if (trimmed.contains(";")) delimiter = ";";
                else if (trimmed.contains("\t")) delimiter = "\t";
                else delimiter = ",";
            }

            rows.add(line.split(delimiter, -1));
        }

        return rows;
    }

    public static ParsedResult parseAndValidate(InputStream inputStream) throws ValidationException {
        try {
            List<String[]> rows = parseRawRows(inputStream);
            return parseAndValidateRows(rows);
        } catch (ValidationException ve) {
            throw ve;
        } catch (Exception e) {
            throw new ValidationException("Failed to read CSV content: " + e.getMessage(), e);
        }
    }

    public static ParsedResult parseAndValidate(String csvContent) throws ValidationException {
        if (csvContent == null || csvContent.trim().isEmpty()) {
            throw new ValidationException("CSV file is empty.");
        }

        String[] rawLines = csvContent.split("\\r?\\n");
        List<String[]> rows = new ArrayList<>();
        String delimiter = ",";

        for (String l : rawLines) {
            String trimmed = l.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.contains(";")) delimiter = ";";
            else if (trimmed.contains("\t")) delimiter = "\t";
            rows.add(l.split(delimiter, -1));
        }

        return parseAndValidateRows(rows);
    }

    public static ParsedResult parseAndValidateRows(List<String[]> rows) throws ValidationException {
        if (rows == null || rows.isEmpty()) {
            throw new ValidationException("CSV file contains no timetable data rows.");
        }

        String extractedName = null;
        int headerIndex = -1;

        int dateCol = -1;
        int fajrCol = -1;
        int dhuhrCol = -1;
        int asrCol = -1;
        int maghribCol = -1;
        int ishaCol = -1;
        int jumaCol = -1;

        for (int r = 0; r < rows.size(); r++) {
            String[] tokens = rows.get(r);
            if (tokens.length == 0) continue;

            String firstToken = tokens[0].trim();
            if (firstToken.startsWith("#") || firstToken.toLowerCase(Locale.US).startsWith("name:")) {
                if (extractedName == null) {
                    extractedName = firstToken.replace("#", "").replace("name:", "").replace("Name:", "").trim();
                }
                continue;
            }

            // Check if this row is a header row
            for (int i = 0; i < tokens.length; i++) {
                String col = tokens[i].trim().toLowerCase(Locale.US);
                if (col.contains("date") || col.contains("day")) dateCol = i;
                else if (col.contains("fajr")) fajrCol = i;
                else if (col.contains("dhuhr") || col.contains("zuhr") || col.contains("noon")) dhuhrCol = i;
                else if (col.contains("asr")) asrCol = i;
                else if (col.contains("maghrib") || col.contains("magrib")) maghribCol = i;
                else if (col.contains("isha")) ishaCol = i;
                else if (col.contains("juma") || col.contains("jummah") || col.contains("friday")) jumaCol = i;
            }

            if (dateCol != -1 || fajrCol != -1) {
                headerIndex = r;
                break;
            }
        }

        if (headerIndex == -1) {
            // Default column positions if no header found
            headerIndex = -1;
            dateCol = 0;
            fajrCol = 1;
            dhuhrCol = 2;
            asrCol = 3;
            maghribCol = 4;
            ishaCol = 5;
            jumaCol = 6;
        }

        String finalName = (extractedName != null && !extractedName.isEmpty()) ? extractedName : "Custom Timetable Masjid";

        return parseWithColumnMapping(rows, headerIndex, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol, finalName);
    }

    public static ParsedResult parseWithColumnMapping(
            List<String[]> rows,
            int headerRowIndex,
            int dateCol,
            int fajrCol,
            int dhuhrCol,
            int asrCol,
            int maghribCol,
            int ishaCol,
            int jumaCol,
            String masjidName) throws ValidationException {

        if (rows == null || rows.isEmpty()) {
            throw new ValidationException("CSV rows are empty.");
        }

        if (dateCol == -1) {
            throw new ValidationException("Date column must be mapped.");
        }

        Map<String, CustomMasjidTimetableEntry> entryMap = new LinkedHashMap<>();
        int startRow = Math.max(0, headerRowIndex + 1);

        for (int i = startRow; i < rows.size(); i++) {
            String[] tokens = rows.get(i);
            if (tokens.length <= dateCol) continue;

            String rawDate = tokens[dateCol].trim();
            if (rawDate.isEmpty() || rawDate.startsWith("#")) continue;

            String normalizedDate = normalizeDate(rawDate);
            if (normalizedDate == null) continue;

            String fajr = fajrCol != -1 ? getValueSafe(tokens, fajrCol) : null;
            String dhuhr = dhuhrCol != -1 ? getValueSafe(tokens, dhuhrCol) : null;
            String asr = asrCol != -1 ? getValueSafe(tokens, asrCol) : null;
            String maghrib = maghribCol != -1 ? getValueSafe(tokens, maghribCol) : null;
            String isha = ishaCol != -1 ? getValueSafe(tokens, ishaCol) : null;
            String juma = jumaCol != -1 ? getValueSafe(tokens, jumaCol) : null;

            String normFajr = normalizeTime(fajr);
            String normDhuhr = normalizeTime(dhuhr);
            String normAsr = normalizeTime(asr);
            String normMaghrib = normalizeTime(maghrib);
            String normIsha = normalizeTime(isha);
            String normJuma = normalizeTime(juma);

            CustomMasjidTimetableEntry entry = new CustomMasjidTimetableEntry();
            entry.date = normalizedDate;
            entry.fajr = normFajr;
            entry.dhuhr = normDhuhr;
            entry.asr = normAsr;
            entry.maghrib = normMaghrib;
            entry.isha = normIsha;
            entry.juma = normJuma;

            entryMap.put(normalizedDate, entry);
        }

        if (entryMap.isEmpty()) {
            throw new ValidationException("CSV contains no valid timetable entries. Check column mapping and date formats.");
        }

        String nameToUse = (masjidName != null && !masjidName.trim().isEmpty()) ? masjidName.trim() : "Custom Timetable Masjid";

        return new ParsedResult(nameToUse, new ArrayList<>(entryMap.values()));
    }

    private static String getValueSafe(String[] tokens, int index) {
        if (index >= 0 && index < tokens.length) {
            return tokens[index].trim();
        }
        return null;
    }

    public static String normalizeDate(String dateStr) {
        if (dateStr == null) return null;
        String raw = dateStr.trim().toUpperCase(Locale.US);
        if (raw.isEmpty()) return null;

        // 1. Check for month name / abbreviation (e.g. JAN-01, JAN1, JAN 1, 1-JAN, 15 MAY, MAY 15)
        for (int m = 0; m < MONTH_NAMES.length; m++) {
            String monthName = MONTH_NAMES[m];
            if (raw.contains(monthName)) {
                String dayPart = raw.replace(monthName, "").replace("-", "").replace("/", "").replace(".", "").replace(" ", "").trim();
                try {
                    int day = Integer.parseInt(dayPart);
                    if (day >= 1 && day <= 31) {
                        return String.format(Locale.US, "%s-%02d", monthName, day);
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        // 2. Check for numeric date formats (YYYY-MM-DD, MM-DD, DD/MM/YYYY, etc.)
        String clean = raw.replace("/", "-").replace(".", "-").replace(" ", "");
        String[] parts = clean.split("-");

        if (parts.length == 3) {
            try {
                int p0 = Integer.parseInt(parts[0].trim());
                int p1 = Integer.parseInt(parts[1].trim());
                int p2 = Integer.parseInt(parts[2].trim());

                if (p0 > 1000) {
                    // YYYY-MM-DD -> map MM to MMM-dd
                    if (p1 >= 1 && p1 <= 12 && p2 >= 1 && p2 <= 31) {
                        return String.format(Locale.US, "%s-%02d", MONTH_NAMES[p1 - 1], p2);
                    }
                } else if (p2 > 1000) {
                    // MM-DD-YYYY or DD-MM-YYYY
                    if (p0 <= 12 && p1 <= 31) {
                        return String.format(Locale.US, "%s-%02d", MONTH_NAMES[p0 - 1], p1);
                    } else if (p1 <= 12 && p0 <= 31) {
                        return String.format(Locale.US, "%s-%02d", MONTH_NAMES[p1 - 1], p0);
                    }
                }
            } catch (NumberFormatException ignored) {}
        } else if (parts.length == 2) {
            try {
                int p0 = Integer.parseInt(parts[0].trim());
                int p1 = Integer.parseInt(parts[1].trim());
                if (p0 >= 1 && p0 <= 12 && p1 >= 1 && p1 <= 31) {
                    return String.format(Locale.US, "%s-%02d", MONTH_NAMES[p0 - 1], p1);
                } else if (p1 >= 1 && p1 <= 12 && p0 >= 1 && p0 <= 31) {
                    return String.format(Locale.US, "%s-%02d", MONTH_NAMES[p1 - 1], p0);
                }
            } catch (NumberFormatException ignored) {}
        }

        return null;
    }

    public static String normalizeTime(String timeStr) {
        if (timeStr == null || timeStr.trim().isEmpty()) return null;
        String t = timeStr.trim().toUpperCase(Locale.US);

        boolean isPm = t.contains("PM");
        boolean isAm = t.contains("AM");
        t = t.replace("AM", "").replace("PM", "").trim();

        String[] parts = t.split(":");
        if (parts.length < 2) return null;

        try {
            int hour = Integer.parseInt(parts[0].trim());
            int min = Integer.parseInt(parts[1].trim());

            if (isPm && hour < 12) hour += 12;
            if (isAm && hour == 12) hour = 0;

            if (hour < 0 || hour > 23 || min < 0 || min > 59) return null;

            return String.format(Locale.US, "%02d:%02d", hour, min);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String getMonthAbbreviation(int monthOneBased) {
        if (monthOneBased >= 1 && monthOneBased <= 12) {
            return MONTH_NAMES[monthOneBased - 1];
        }
        return "JAN";
    }
}
