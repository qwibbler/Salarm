package com.qwibbler.salarm.salah;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

public class CustomMasjidCsvParser {

    private static final String[] MONTH_NAMES = {
        "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
        "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    };

    public static final String STRATEGY_FILL_FORWARD = "Fill Forward";
    public static final String STRATEGY_FILL_BACKWARD = "Fill Backward";
    public static final String STRATEGY_INTERPOLATE = "Interpolate";

    private static final int LEAP_YEAR = 2024;

    public static List<String[]> parseRawRows(InputStream inputStream) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        List<String[]> rows = new ArrayList<>();
        List<String> rawLines = new ArrayList<>();
        String line;

        while ((line = reader.readLine()) != null) {
            if (rawLines.isEmpty() && line.startsWith("\uFEFF")) {
                line = line.substring(1);
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            rawLines.add(line);
        }

        if (rawLines.isEmpty()) return rows;

        char delimiter = getDelimiter(rawLines);

        for (String raw : rawLines) {
            rows.add(parseCsvLine(raw, delimiter));
        }

        return rows;
    }

    private static char getDelimiter(List<String> rawLines) {
        char delimiter = ',';
        int commaCount = 0, semiCount = 0, tabCount = 0;
        for (String raw : rawLines) {
            String trimmed = raw.trim();
            if (trimmed.startsWith("#")) continue;
            for (int i = 0; i < raw.length(); i++) {
                char c = raw.charAt(i);
                if (c == ',') commaCount++;
                else if (c == ';') semiCount++;
                else if (c == '\t') tabCount++;
            }
        }
        if (semiCount > commaCount && semiCount > tabCount) delimiter = ';';
        else if (tabCount > commaCount && tabCount > semiCount) delimiter = '\t';
        return delimiter;
    }

    public static String[] parseCsvLine(String line, char delimiter) {
        if (line == null) return new String[0];
        List<String> tokens = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        int len = line.length();

        for (int i = 0; i < len; i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < len && line.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == delimiter && !inQuotes) {
                tokens.add(sb.toString().trim());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        tokens.add(sb.toString().trim());
        return tokens.toArray(new String[0]);
    }

    public static int findHeaderRowIndex(List<String[]> rows) {
        if (rows == null || rows.isEmpty()) return 0;
        for (int i = 0; i < rows.size(); i++) {
            String[] tokens = rows.get(i);
            if (tokens == null || tokens.length == 0) continue;
            String firstToken = tokens[0] != null ? tokens[0].trim() : "";
            if (!firstToken.startsWith("#") && !firstToken.isEmpty()) {
                return i;
            }
        }
        return 0;
    }

    public static String extractMasjidNameFromComments(List<String[]> rows) {
        if (rows == null) return null;
        for (String[] tokens : rows) {
            if (tokens != null && tokens.length > 0 && tokens[0] != null) {
                String line = tokens[0].trim();
                if (line.startsWith("#")) {
                    String lower = line.toLowerCase(Locale.US);
                    if (lower.contains("name:")) {
                        int idx = lower.indexOf("name:");
                        String name = line.substring(idx + 5).trim();
                        if (!name.isEmpty()) return name;
                    }
                }
            }
        }
        return null;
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
        return parseWithColumnMapping(rows, headerRowIndex, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol, masjidName, STRATEGY_FILL_FORWARD);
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
        String masjidName,
        String missingStrategy) throws ValidationException {

        if (rows == null || rows.isEmpty()) {
            throw new ValidationException("CSV rows are empty.");
        }

        if (dateCol == -1) {
            throw new ValidationException("Date column must be mapped.");
        }

        List<EntryHolder> holders = parseRawHolders(rows, headerRowIndex, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol);
        if (holders.isEmpty()) {
            throw new ValidationException("CSV contains no valid timetable entries. Check column mapping and date formats.");
        }

        String strategy = (missingStrategy != null && !missingStrategy.trim().isEmpty()) ? missingStrategy : STRATEGY_FILL_FORWARD;
        List<EntryHolder> expandedHolders = expandAndFillEntries(holders, strategy);

        Map<String, CustomMasjidTimetableEntry> entryMap = new LinkedHashMap<>();
        int dayCounter = 1;
        for (EntryHolder holder : expandedHolders) {
            if (holder.date == null || holder.date.isEmpty()) {
                holder.date = dayOfYearToDate(dayCounter);
            }
            CustomMasjidTimetableEntry entry = holder.toEntry(0);
            entryMap.put(holder.date, entry);
            dayCounter++;
        }

        if (entryMap.isEmpty()) {
            throw new ValidationException("CSV contains no valid timetable entries after processing missing values.");
        }

        String nameToUse = (masjidName != null && !masjidName.trim().isEmpty()) ? masjidName.trim() : "Masjid";

        return new ParsedResult(nameToUse, new ArrayList<>(entryMap.values()));
    }

    public static List<EntryHolder> parseRawHolders(List<String[]> rows, int headerRowIndex,
                                                   int dateCol, int fajrCol, int dhuhrCol, int asrCol,
                                                   int maghribCol, int ishaCol, int jumaCol) {
        List<EntryHolder> holders = new ArrayList<>();
        if (rows == null) return holders;
        int startRow = Math.max(0, headerRowIndex + 1);

        for (int i = startRow; i < rows.size(); i++) {
            String[] tokens = rows.get(i);
            if (tokens == null || tokens.length == 0) continue;

            String rawDate = getValueSafe(tokens, dateCol);
            if (rawDate != null && rawDate.startsWith("#")) continue;

            String normalizedDate = (rawDate != null && !rawDate.isEmpty()) ? normalizeDate(rawDate) : null;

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

            int maxMappedCol = Math.max(dateCol, Math.max(fajrCol, Math.max(dhuhrCol, Math.max(asrCol, Math.max(maghribCol, Math.max(ishaCol, jumaCol))))));
            int colCount = Math.max(tokens.length, maxMappedCol + 1);
            boolean[] missingCells = new boolean[colCount];
            if (dateCol >= 0 && dateCol < colCount) {
                if (normalizedDate == null) missingCells[dateCol] = true;
            }
            if (fajrCol >= 0 && fajrCol < colCount) {
                if (fajr == null || fajr.isEmpty() || normFajr == null) missingCells[fajrCol] = true;
            }
            if (dhuhrCol >= 0 && dhuhrCol < colCount) {
                if (dhuhr == null || dhuhr.isEmpty() || normDhuhr == null) missingCells[dhuhrCol] = true;
            }
            if (asrCol >= 0 && asrCol < colCount) {
                if (asr == null || asr.isEmpty() || normAsr == null) missingCells[asrCol] = true;
            }
            if (maghribCol >= 0 && maghribCol < colCount) {
                if (maghrib == null || maghrib.isEmpty() || normMaghrib == null) missingCells[maghribCol] = true;
            }
            if (ishaCol >= 0 && ishaCol < colCount) {
                if (isha == null || isha.isEmpty() || normIsha == null) missingCells[ishaCol] = true;
            }
            if (jumaCol >= 0 && jumaCol < colCount) {
                if (juma == null || juma.isEmpty() || normJuma == null) missingCells[jumaCol] = true;
            }

            EntryHolder holder = new EntryHolder(normalizedDate, normFajr, normDhuhr, normAsr, normMaghrib, normIsha, normJuma);
            holder.missingCells = missingCells;
            holders.add(holder);
        }
        return holders;
    }

    public static List<EntryHolder> expandAndFillEntries(List<EntryHolder> holders, String strategy) {
        if (holders == null || holders.isEmpty()) return holders;

        // 1. Insert missing intermediate date rows between valid dates
        List<EntryHolder> expanded = new ArrayList<>();
        for (int i = 0; i < holders.size(); i++) {
            EntryHolder curr = holders.get(i);
            expanded.add(curr);

            if (i < holders.size() - 1) {
                EntryHolder next = holders.get(i + 1);
                int doy1 = dateToDayOfYear(curr.date);
                int doy2 = dateToDayOfYear(next.date);

                if (doy1 != -1 && doy2 != -1 && doy2 > doy1 + 1) {
                    for (int doy = doy1 + 1; doy < doy2; doy++) {
                        EntryHolder missingRow = new EntryHolder(dayOfYearToDate(doy), null, null, null, null, null, null);
                        missingRow.missingCells = new boolean[10];
                        Arrays.fill(missingRow.missingCells, true);
                        expanded.add(missingRow);
                    }
                }
            }
        }

        // 2. Apply extrapolation strategy to fill missing values and rows
        applyMissingStrategy(expanded, strategy);
        return expanded;
    }

    public static boolean hasMissingValues(List<String[]> rows, int headerRowIndex, int dateCol,
                                        int fajrCol, int dhuhrCol, int asrCol, int maghribCol, int ishaCol, int jumaCol) {
        if (rows == null || rows.isEmpty()) return false;
        int startRow = Math.max(0, headerRowIndex + 1);
        int prevDoy = -1;

        for (int i = startRow; i < rows.size(); i++) {
            String[] tokens = rows.get(i);
            if (tokens == null || tokens.length == 0) continue;
            String rawDate = getValueSafe(tokens, dateCol);
            if (rawDate != null && rawDate.startsWith("#")) continue;

            if (isRowMissing(tokens, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol)) {
                return true;
            }

            if (dateCol != -1 && rawDate != null && !rawDate.isEmpty()) {
                String normalizedDate = normalizeDate(rawDate);
                int doy = dateToDayOfYear(normalizedDate);
                if (doy != -1) {
                    if (prevDoy != -1 && doy > prevDoy + 1) {
                        return true;
                    }
                    prevDoy = doy;
                }
            }
        }
        return false;
    }

    public static boolean isRowMissing(String[] tokens, int dateCol, int fajrCol, int dhuhrCol, int asrCol, int maghribCol, int ishaCol, int jumaCol) {
        if (tokens == null) return true;
        if (dateCol != -1) {
            String dateVal = getValueSafe(tokens, dateCol);
            if (dateVal == null || dateVal.isEmpty() || normalizeDate(dateVal) == null) {
                return true;
            }
        }
        int[] cols = {fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol};
        for (int c : cols) {
            if (c != -1) {
                String val = getValueSafe(tokens, c);
                if (val == null || val.isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean[] getMissingCells(String[] tokens, int dateCol, int fajrCol, int dhuhrCol, int asrCol, int maghribCol, int ishaCol, int jumaCol) {
        int tokenLen = tokens != null ? tokens.length : 0;
        int maxMappedCol = Math.max(dateCol, Math.max(fajrCol, Math.max(dhuhrCol, Math.max(asrCol, Math.max(maghribCol, Math.max(ishaCol, jumaCol))))));
        int colCount = Math.max(tokenLen, maxMappedCol + 1);
        boolean[] missing = new boolean[colCount];
        if (dateCol >= 0 && dateCol < colCount) {
            String dateVal = getValueSafe(tokens, dateCol);
            if (dateVal == null || dateVal.isEmpty() || normalizeDate(dateVal) == null) {
                missing[dateCol] = true;
            }
        }
        int[] cols = {fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol};
        for (int c : cols) {
            if (c >= 0 && c < colCount) {
                String val = getValueSafe(tokens, c);
                if (val == null || val.isEmpty()) {
                    missing[c] = true;
                }
            }
        }
        return missing;
    }

    public static List<PreviewRow> generatePreviewRows(List<String[]> rows, int headerRowIndex,
                                                      int dateCol, int fajrCol, int dhuhrCol, int asrCol,
                                                      int maghribCol, int ishaCol, int jumaCol,
                                                      String selectedStrategy) {
        List<PreviewRow> result = new ArrayList<>();
        if (rows == null || rows.isEmpty()) return result;

        int headerIdx = Math.max(0, headerRowIndex);
        if (headerIdx >= rows.size()) headerIdx = 0;
        String[] headerTokens = rows.get(headerIdx);
        if (headerTokens == null) headerTokens = new String[0];
        int maxMappedCol = Math.max(dateCol, Math.max(fajrCol, Math.max(dhuhrCol, Math.max(asrCol, Math.max(maghribCol, Math.max(ishaCol, jumaCol))))));
        int colCount = Math.max(headerTokens.length, maxMappedCol + 1);
        PreviewRow headerRow = new PreviewRow(headerTokens, true, false, false, 0, false, new boolean[colCount]);
        result.add(headerRow);

        List<PreviewRow> dataRows = new ArrayList<>();

        // If an extrapolation strategy is selected, parse and fill missing rows and values, then preview results with selective highlighting
        if (selectedStrategy != null && !selectedStrategy.trim().isEmpty() &&
            (selectedStrategy.equals(STRATEGY_FILL_FORWARD) || selectedStrategy.equals(STRATEGY_FILL_BACKWARD) || selectedStrategy.equals(STRATEGY_INTERPOLATE))) {

            try {
                List<EntryHolder> initialHolders = parseRawHolders(rows, headerRowIndex, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol);
                List<EntryHolder> expanded = expandAndFillEntries(initialHolders, selectedStrategy);

                for (EntryHolder entry : expanded) {
                    String[] tokens = new String[colCount];
                    boolean[] missingCells = entry.missingCells != null ? entry.missingCells : new boolean[colCount];
                    if (missingCells.length < colCount) {
                        boolean[] padded = new boolean[colCount];
                        System.arraycopy(missingCells, 0, padded, 0, missingCells.length);
                        missingCells = padded;
                    }
                    boolean rowHasMissingOrFilled = false;

                    if (dateCol >= 0 && dateCol < colCount) {
                        tokens[dateCol] = entry.date;
                    }
                    if (fajrCol >= 0 && fajrCol < colCount) {
                        tokens[fajrCol] = entry.fajr;
                    }
                    if (dhuhrCol >= 0 && dhuhrCol < colCount) {
                        tokens[dhuhrCol] = entry.dhuhr;
                    }
                    if (asrCol >= 0 && asrCol < colCount) {
                        tokens[asrCol] = entry.asr;
                    }
                    if (maghribCol >= 0 && maghribCol < colCount) {
                        tokens[maghribCol] = entry.maghrib;
                    }
                    if (ishaCol >= 0 && ishaCol < colCount) {
                        tokens[ishaCol] = entry.isha;
                    }
                    if (jumaCol >= 0 && jumaCol < colCount) {
                        tokens[jumaCol] = entry.juma;
                    }

                    for (int c = 0; c < colCount; c++) {
                        if (tokens[c] == null) tokens[c] = "";
                        if (c < missingCells.length && missingCells[c]) {
                            rowHasMissingOrFilled = true;
                        }
                    }
                    dataRows.add(new PreviewRow(tokens, false, false, false, 0, rowHasMissingOrFilled, missingCells));
                }
            } catch (Exception ignored) {
            }
        }

        if (dataRows.isEmpty()) {
            for (int i = headerIdx + 1; i < rows.size(); i++) {
                String[] tokens = rows.get(i);
                if (tokens == null || tokens.length == 0) continue;

                String rawDate = getValueSafe(tokens, dateCol);
                if (rawDate != null && rawDate.startsWith("#")) continue;

                boolean isMiss = isRowMissing(tokens, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol);
                boolean[] cells = getMissingCells(tokens, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol);
                dataRows.add(new PreviewRow(tokens, false, false, false, 0, isMiss, cells));
            }
        }

        result.addAll(filterAndTruncateDataRows(dataRows, dateCol, colCount));
        return result;
    }

    private static int getRowDayOfYear(String[] tokens, int dateCol) {
        if (dateCol >= 0 && tokens != null && dateCol < tokens.length) {
            String val = tokens[dateCol];
            if (val != null && !val.isEmpty()) {
                String norm = normalizeDate(val);
                return dateToDayOfYear(norm);
            }
        }
        return -1;
    }

    private static boolean hasDateGap(String[] tokens1, String[] tokens2, int dateCol) {
        int doy1 = getRowDayOfYear(tokens1, dateCol);
        int doy2 = getRowDayOfYear(tokens2, dateCol);
        return doy1 != -1 && doy2 != -1 && doy2 > doy1 + 1;
    }

    private static List<PreviewRow> filterAndTruncateDataRows(List<PreviewRow> dataRows, int dateCol, int colCount) {
        List<PreviewRow> result = new ArrayList<>();
        if (dataRows == null || dataRows.isEmpty()) return result;

        int m = dataRows.size();
        final int FIRST_ROWS_COUNT = 4;

        boolean hasMissingOrGaps = false;
        for (int i = 0; i < m; i++) {
            PreviewRow row = dataRows.get(i);
            if (row.isMissing() || row.isIndicator()) {
                hasMissingOrGaps = true;
                break;
            }
            if (i < m - 1 && hasDateGap(row.tokens(), dataRows.get(i + 1).tokens(), dateCol)) {
                hasMissingOrGaps = true;
                break;
            }
        }

        if (!hasMissingOrGaps) {
            int count = Math.min(m, FIRST_ROWS_COUNT);
            for (int i = 0; i < count; i++) {
                result.add(dataRows.get(i));
            }
            if (m > FIRST_ROWS_COUNT) {
                result.add(new PreviewRow(new String[0], false, true, false, 0, false, new boolean[colCount]));
            }
            return result;
        }

        TreeSet<Integer> includedIndices = new TreeSet<>();
        for (int i = 0; i < Math.min(m, FIRST_ROWS_COUNT); i++) {
            includedIndices.add(i);
        }

        for (int i = 0; i < m; i++) {
            PreviewRow row = dataRows.get(i);
            boolean isMissingOrInd = row.isMissing() || row.isIndicator();
            boolean hasGap = (i < m - 1) && hasDateGap(row.tokens(), dataRows.get(i + 1).tokens(), dateCol);

            if (isMissingOrInd) {
                includedIndices.add(Math.max(0, i - 1));
                int endIdx = i;
                while (endIdx < m && (dataRows.get(endIdx).isMissing() || dataRows.get(endIdx).isIndicator())) {
                    includedIndices.add(endIdx);
                    endIdx++;
                }
                includedIndices.add(Math.min(m - 1, endIdx));
                i = endIdx - 1;
            } else if (hasGap) {
                includedIndices.add(i);
                includedIndices.add(i + 1);
            }
        }

        List<Integer> sortedIndices = new ArrayList<>(includedIndices);
        int lastAddedIdx = -1;

        for (int idx : sortedIndices) {
            boolean needsEllipsis = false;
            if (lastAddedIdx == -1) {
                if (idx > 0) {
                    needsEllipsis = true;
                }
            } else {
                if (idx > lastAddedIdx + 1) {
                    needsEllipsis = true;
                } else if (hasDateGap(dataRows.get(lastAddedIdx).tokens(), dataRows.get(idx).tokens(), dateCol)) {
                    needsEllipsis = true;
                }
            }

            if (needsEllipsis) {
                result.add(new PreviewRow(new String[0], false, true, false, 0, false, new boolean[colCount]));
            }
            result.add(dataRows.get(idx));
            lastAddedIdx = idx;
        }

        if (lastAddedIdx < m - 1) {
            result.add(new PreviewRow(new String[0], false, true, false, 0, false, new boolean[colCount]));
        }

        return result;
    }

    public static void applyMissingStrategy(List<EntryHolder> entries, String strategy) {
        if (entries == null || entries.isEmpty()) return;
        fillDates(entries, strategy);
        for (int f = 0; f < 6; f++) {
            fillPrayerField(entries, f, strategy);
        }
    }

    private static String getPrayerField(EntryHolder entry, int fieldIndex) {
        return switch (fieldIndex) {
            case 0 -> entry.fajr;
            case 1 -> entry.dhuhr;
            case 2 -> entry.asr;
            case 3 -> entry.maghrib;
            case 4 -> entry.isha;
            case 5 -> entry.juma;
            default -> null;
        };
    }

    private static void setPrayerField(EntryHolder entry, int fieldIndex, String val) {
        switch (fieldIndex) {
            case 0: entry.fajr = val; break;
            case 1: entry.dhuhr = val; break;
            case 2: entry.asr = val; break;
            case 3: entry.maghrib = val; break;
            case 4: entry.isha = val; break;
            case 5: entry.juma = val; break;
        }
    }

    private static void fillPrayerField(List<EntryHolder> entries, int fieldIndex, String strategy) {
        int n = entries.size();
        if (STRATEGY_FILL_FORWARD.equals(strategy)) {
            String lastVal = null;
            for (int i = 0; i < n; i++) {
                String val = getPrayerField(entries.get(i), fieldIndex);
                if (val != null && !val.isEmpty()) {
                    lastVal = val;
                } else if (lastVal != null) {
                    setPrayerField(entries.get(i), fieldIndex, lastVal);
                }
            }
            for (int i = n - 1; i >= 0; i--) {
                String val = getPrayerField(entries.get(i), fieldIndex);
                if (val != null && !val.isEmpty()) {
                    lastVal = val;
                } else if (lastVal != null) {
                    setPrayerField(entries.get(i), fieldIndex, lastVal);
                }
            }
        } else if (STRATEGY_FILL_BACKWARD.equals(strategy)) {
            String nextVal = null;
            for (int i = n - 1; i >= 0; i--) {
                String val = getPrayerField(entries.get(i), fieldIndex);
                if (val != null && !val.isEmpty()) {
                    nextVal = val;
                } else if (nextVal != null) {
                    setPrayerField(entries.get(i), fieldIndex, nextVal);
                }
            }
            for (int i = 0; i < n; i++) {
                String val = getPrayerField(entries.get(i), fieldIndex);
                if (val != null && !val.isEmpty()) {
                    nextVal = val;
                } else if (nextVal != null) {
                    setPrayerField(entries.get(i), fieldIndex, nextVal);
                }
            }
        } else if (STRATEGY_INTERPOLATE.equals(strategy)) {
            int i = 0;
            while (i < n) {
                String startVal = getPrayerField(entries.get(i), fieldIndex);
                if (startVal != null && !startVal.isEmpty()) {
                    i++;
                    continue;
                }
                int startIdx = i;
                while (i < n) {
                    String v = getPrayerField(entries.get(i), fieldIndex);
                    if (v != null && !v.isEmpty()) break;
                    i++;
                }
                int endIdx = i;

                String prevVal = (startIdx > 0) ? getPrayerField(entries.get(startIdx - 1), fieldIndex) : null;
                String nextVal = (endIdx < n) ? getPrayerField(entries.get(endIdx), fieldIndex) : null;

                if (prevVal == null || prevVal.isEmpty()) prevVal = nextVal;
                if (nextVal == null || nextVal.isEmpty()) nextVal = prevVal;

                if (prevVal != null && !prevVal.isEmpty()) {
                    int mPrev = timeToMinutes(prevVal);
                    int mNext = timeToMinutes(nextVal);
                    if (mPrev != -1 && mNext != -1) {
                        int totalMissing = endIdx - startIdx;
                        if (totalMissing > 0) {
                            for (int j = startIdx; j < endIdx; j++) {
                                float factor = (float) (j - startIdx + 1) / (totalMissing + 1);
                                int mInterp = Math.round(mPrev + (mNext - mPrev) * factor);
                                setPrayerField(entries.get(j), fieldIndex, minutesToTime(mInterp));
                            }
                        }
                    }
                }
            }
        }
    }

    private static void fillDates(List<EntryHolder> entries, String strategy) {
        int n = entries.size();
        if (STRATEGY_FILL_FORWARD.equals(strategy)) {
            int lastDoy = -1;
            for (int i = 0; i < n; i++) {
                String d = entries.get(i).date;
                int doy = dateToDayOfYear(d);
                if (doy != -1) {
                    lastDoy = doy;
                } else if (lastDoy != -1) {
                    lastDoy++;
                    entries.get(i).date = dayOfYearToDate(lastDoy);
                }
            }
        } else if (STRATEGY_FILL_BACKWARD.equals(strategy)) {
            int nextDoy = -1;
            for (int i = n - 1; i >= 0; i--) {
                String d = entries.get(i).date;
                int doy = dateToDayOfYear(d);
                if (doy != -1) {
                    nextDoy = doy;
                } else if (nextDoy != -1) {
                    nextDoy--;
                    entries.get(i).date = dayOfYearToDate(nextDoy);
                }
            }
        } else if (STRATEGY_INTERPOLATE.equals(strategy)) {
            int i = 0;
            while (i < n) {
                String d = entries.get(i).date;
                if (dateToDayOfYear(d) != -1) {
                    i++;
                    continue;
                }
                int startIdx = i;
                while (i < n && dateToDayOfYear(entries.get(i).date) == -1) {
                    i++;
                }
                int endIdx = i;
                int prevDoy = (startIdx > 0) ? dateToDayOfYear(entries.get(startIdx - 1).date) : -1;
                int nextDoy = (endIdx < n) ? dateToDayOfYear(entries.get(endIdx).date) : -1;

                if (prevDoy == -1) prevDoy = nextDoy;
                if (nextDoy == -1) nextDoy = prevDoy;

                if (prevDoy != -1) {
                    int totalMissing = endIdx - startIdx;
                    if (totalMissing > 0) {
                        for (int j = startIdx; j < endIdx; j++) {
                            float factor = (float) (j - startIdx + 1) / (totalMissing + 1);
                            int interpDoy = Math.round(prevDoy + (nextDoy - prevDoy) * factor);
                            entries.get(j).date = dayOfYearToDate(interpDoy);
                        }
                    }
                }
            }
        }
    }

    public static int timeToMinutes(String timeStr) {
        String norm = normalizeTime(timeStr);
        if (norm == null) return -1;
        String[] parts = norm.split(":");
        if (parts.length != 2) return -1;
        try {
            return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static String minutesToTime(int minutes) {
        if (minutes < 0) minutes = 0;
        minutes = minutes % (24 * 60);
        int h = minutes / 60;
        int m = minutes % 60;
        return String.format(Locale.US, "%02d:%02d", h, m);
    }

    public static int dateToDayOfYear(String dateStr) {
        if (dateStr == null) return -1;
        String[] parts = dateStr.split("-");
        if (parts.length != 2) return -1;
        String monthStr = parts[0];
        int day;
        try {
            day = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return -1;
        }
        int monthIdx = -1;
        for (int i = 0; i < MONTH_NAMES.length; i++) {
            if (MONTH_NAMES[i].equalsIgnoreCase(monthStr)) {
                monthIdx = i;
                break;
            }
        }
        if (monthIdx == -1) return -1;
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(Calendar.YEAR, LEAP_YEAR);
        cal.set(Calendar.MONTH, monthIdx);
        cal.set(Calendar.DAY_OF_MONTH, day);
        return cal.get(Calendar.DAY_OF_YEAR);
    }

    public static String dayOfYearToDate(int dayOfYear) {
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(Calendar.YEAR, LEAP_YEAR);
        cal.set(Calendar.DAY_OF_YEAR, dayOfYear);
        int m = cal.get(Calendar.MONTH);
        int d = cal.get(Calendar.DAY_OF_MONTH);
        return String.format(Locale.US, "%s-%02d", MONTH_NAMES[m], d);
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

        String foundMonth = null;
        for (String monthName : MONTH_NAMES) {
            if (raw.contains(monthName)) {
                foundMonth = monthName;
                break;
            }
        }

        if (foundMonth != null) {
            String remaining = raw.replace(foundMonth, " ").replaceAll("[^0-9 ]", " ").trim();
            String[] numParts = remaining.split("\\s+");
            for (String part : numParts) {
                if (!part.isEmpty()) {
                    try {
                        int num = Integer.parseInt(part);
                        if (num >= 1 && num <= 31) {
                            return String.format(Locale.US, "%s-%02d", foundMonth, num);
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }

        String clean = raw.replaceAll("[^0-9]", "-").replaceAll("-+", "-");
        if (clean.startsWith("-")) clean = clean.substring(1);
        if (clean.endsWith("-")) clean = clean.substring(0, clean.length() - 1);
        String[] parts = clean.split("-");

        if (parts.length == 3) {
            try {
                int p0 = Integer.parseInt(parts[0]);
                int p1 = Integer.parseInt(parts[1]);
                int p2 = Integer.parseInt(parts[2]);

                if (p0 > 1000) {
                    if (p1 >= 1 && p1 <= 12 && p2 >= 1 && p2 <= 31) {
                        return String.format(Locale.US, "%s-%02d", MONTH_NAMES[p1 - 1], p2);
                    }
                } else if (p2 > 1000 || p2 < 100) {
                    if (p0 >= 1 && p0 <= 12 && p1 >= 1 && p1 <= 31) {
                        return String.format(Locale.US, "%s-%02d", MONTH_NAMES[p0 - 1], p1);
                    } else if (p1 >= 1 && p1 <= 12 && p0 >= 1 && p0 <= 31) {
                        return String.format(Locale.US, "%s-%02d", MONTH_NAMES[p1 - 1], p0);
                    }
                }
            } catch (NumberFormatException ignored) {
            }
        } else if (parts.length == 2) {
            try {
                int p0 = Integer.parseInt(parts[0]);
                int p1 = Integer.parseInt(parts[1]);
                if (p0 >= 1 && p0 <= 12 && p1 >= 1 && p1 <= 31) {
                    return String.format(Locale.US, "%s-%02d", MONTH_NAMES[p0 - 1], p1);
                } else if (p1 >= 1 && p1 <= 12 && p0 >= 1 && p0 <= 31) {
                    return String.format(Locale.US, "%s-%02d", MONTH_NAMES[p1 - 1], p0);
                }
            } catch (NumberFormatException ignored) {
            }
        }

        return null;
    }

    public static String normalizeTime(String timeStr) {
        if (timeStr == null || timeStr.trim().isEmpty()) return null;
        String t = timeStr.trim().toUpperCase(Locale.US);

        boolean isPm = t.contains("PM");
        boolean isAm = t.contains("AM");
        t = t.replace("AM", "").replace("PM", "").trim();

        String delimiter = t.contains(":") ? ":" : (t.contains(".") ? "\\." : null);
        if (delimiter == null) return null;

        String[] parts = t.split(delimiter);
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

    public static class ValidationException extends Exception {
        public ValidationException(String message) {
            super(message);
        }
    }

    public record ParsedResult(String masjidName, List<CustomMasjidTimetableEntry> entries) {
    }

    public record PreviewRow(String[] tokens, boolean isHeader, boolean isEllipsis, boolean isIndicator, int missingCount,
                             boolean isMissing, boolean[] missingCells) {
    }

    public static class EntryHolder {
        public String date;
        public String fajr;
        public String dhuhr;
        public String asr;
        public String maghrib;
        public String isha;
        public String juma;
        public boolean[] missingCells;

        public EntryHolder(String date, String fajr, String dhuhr, String asr, String maghrib, String isha, String juma) {
            this.date = date;
            this.fajr = fajr;
            this.dhuhr = dhuhr;
            this.asr = asr;
            this.maghrib = maghrib;
            this.isha = isha;
            this.juma = juma;
        }

        public CustomMasjidTimetableEntry toEntry(long customMasjidId) {
            CustomMasjidTimetableEntry entry = new CustomMasjidTimetableEntry();
            entry.customMasjidId = customMasjidId;
            entry.date = date;
            entry.fajr = fajr;
            entry.dhuhr = dhuhr;
            entry.asr = asr;
            entry.maghrib = maghrib;
            entry.isha = isha;
            entry.juma = juma;
            return entry;
        }
    }
}
