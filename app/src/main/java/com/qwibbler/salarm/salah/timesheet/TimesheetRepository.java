package com.qwibbler.salarm.salah.timesheet;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.format.DateFormat;

import androidx.annotation.WorkerThread;

import com.batoulapps.adhan.CalculationMethod;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.SalarmApplication;
import com.qwibbler.salarm.salah.CustomMasjid;
import com.qwibbler.salarm.salah.CustomMasjidTimetableEntry;
import com.qwibbler.salarm.salah.Masjid;
import com.qwibbler.salarm.salah.MasjidEvent;
import com.qwibbler.salarm.salah.RelationalRule;
import com.qwibbler.salarm.salah.SalahCalculator;
import com.qwibbler.salarm.salah.SalahDatabase;
import com.qwibbler.salarm.salah.SalahUtils;
import com.qwibbler.salarm.settings.PreferencesDefaultValues;
import com.qwibbler.salarm.settings.PreferencesKeys;
import com.qwibbler.salarm.utils.LogUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;

public class TimesheetRepository {

    public static final String DEFAULT_DATE_FORMAT = "MMM dd";
    private static final String PREF_TIMESHEET_CONFIG = "salah_timesheet_config_json";
    private static final int LEAP_YEAR = 2024; // Ensures 366 days including Feb 29

    // --- Memoization Cache Data Structures & Methods ---
    private static final Object CACHE_LOCK = new Object();
    // Cache of astronomical SalahTimes per dateKey (midnight millis in target timezone)
    private static final Map<Long, SalahCalculator.SalahTimes> sSalahTimesCache = new HashMap<>();
    // Cache of raw event timestamps (timeMillis) per eventId per dateKey: Map<eventId, Map<dateKey, Long>>
    private static final Map<String, Map<Long, Long>> sEventValueCache = new HashMap<>();
    private static CalculationContext sCachedContext = null;
    // Diagnostic / testing counters
    private static long sCalculationCount = 0;

    public static void clearCache() {
        synchronized (CACHE_LOCK) {
            sCachedContext = null;
            sSalahTimesCache.clear();
            sEventValueCache.clear();
            sCalculationCount = 0;
        }
    }

    public static long getCalculationCount() {
        synchronized (CACHE_LOCK) {
            return sCalculationCount;
        }
    }

    private static int computeMasjidDbHash(List<Masjid> masjids, List<CustomMasjid> customMasjids, List<CustomMasjidTimetableEntry> timetableEntries, List<MasjidEvent> events) {
        int result = 1;
        if (masjids != null) {
            for (Masjid m : masjids) {
                if (m == null) continue;
                result = 31 * result + Objects.hash(m.id, m.latitude, m.longitude, m.timezoneId, m.calcMethod, m.madhab, m.highLatitudeRule, m.intervalsCount, m.boundary1, m.boundary2);
            }
        }
        if (customMasjids != null) {
            for (CustomMasjid cm : customMasjids) {
                if (cm == null) continue;
                result = 31 * result + Objects.hash(cm.id, cm.latitude, cm.longitude, cm.timezoneId, cm.showMasjidEvents, cm.name);
            }
        }
        if (timetableEntries != null) {
            for (CustomMasjidTimetableEntry entry : timetableEntries) {
                if (entry == null) continue;
                result = 31 * result + entry.hashCode();
            }
        }
        if (events != null) {
            for (MasjidEvent e : events) {
                if (e == null) continue;
                result = 31 * result + e.hashCode();
            }
        }
        return result;
    }

    private static long getMidnightMillis(Date date, TimeZone tz) {
        Calendar cal = Calendar.getInstance(tz);
        cal.setTime(date);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public static boolean containsYearPattern(String pattern) {
        if (pattern == null) return false;
        return pattern.contains("y") || pattern.contains("Y");
    }

    @WorkerThread
    public static String loadDateFormat(Context context) {
        Context appContext = context.getApplicationContext();
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(appContext);
        String jsonStr = prefs.getString(PREF_TIMESHEET_CONFIG, null);

        if (jsonStr != null && !jsonStr.trim().isEmpty()) {
            try {
                JSONObject root = new JSONObject(jsonStr);
                String format = root.optString("dateFormat", null);
                if (!format.trim().isEmpty()) {
                    return format.trim();
                }
            } catch (Exception e) {
                LogUtils.e("Failed to load date format", e);
            }
        }
        return DEFAULT_DATE_FORMAT;
    }

    @WorkerThread
    public static void saveDateFormat(Context context, String dateFormatPattern) {
        Context appContext = context.getApplicationContext();
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(appContext);
        String jsonStr = prefs.getString(PREF_TIMESHEET_CONFIG, null);

        try {
            JSONObject root = (jsonStr != null && !jsonStr.trim().isEmpty())
                ? new JSONObject(jsonStr)
                : new JSONObject();

            String validPattern = (dateFormatPattern != null && !dateFormatPattern.trim().isEmpty())
                ? dateFormatPattern.trim()
                : DEFAULT_DATE_FORMAT;

            root.put("dateFormat", validPattern);
            prefs.edit().putString(PREF_TIMESHEET_CONFIG, root.toString()).apply();
        } catch (Exception e) {
            LogUtils.e("Failed to save date format", e);
        }
    }

    @WorkerThread
    public static List<TimesheetColumnItem> loadColumnConfiguration(Context context) {
        Context appContext = context.getApplicationContext();
        List<TimesheetColumnItem> available = getAvailableEvents(appContext);

        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(appContext);
        String jsonStr = prefs.getString(PREF_TIMESHEET_CONFIG, null);

        if (jsonStr == null || jsonStr.trim().isEmpty()) {
            return available;
        }

        try {
            JSONObject root = new JSONObject(jsonStr);
            JSONArray orderedArray = root.optJSONArray("orderedIds");
            JSONArray deselectedArray = root.optJSONArray("deselectedIds");
            JSONObject customNamesObj = root.optJSONObject("customNames");

            List<String> savedOrder = new ArrayList<>();
            if (orderedArray != null) {
                for (int i = 0; i < orderedArray.length(); i++) {
                    savedOrder.add(orderedArray.getString(i));
                }
            }

            Set<String> deselectedSet = new HashSet<>();
            if (deselectedArray != null) {
                for (int i = 0; i < deselectedArray.length(); i++) {
                    deselectedSet.add(deselectedArray.getString(i));
                }
            }

            Map<String, String> customNamesMap = new HashMap<>();
            if (customNamesObj != null) {
                JSONArray keys = customNamesObj.names();
                if (keys != null) {
                    for (int i = 0; i < keys.length(); i++) {
                        String key = keys.getString(i);
                        customNamesMap.put(key, customNamesObj.optString(key));
                    }
                }
            }

            Map<String, TimesheetColumnItem> availableMap = new HashMap<>();
            for (TimesheetColumnItem item : available) {
                availableMap.put(item.id, item);
            }

            List<TimesheetColumnItem> result = new ArrayList<>();

            // 1. Re-add existing saved items in saved order
            for (String id : savedOrder) {
                TimesheetColumnItem item = availableMap.remove(id);
                if (item != null) {
                    item.setSelected(!deselectedSet.contains(id));
                    if (customNamesMap.containsKey(id)) {
                        item.setCustomName(customNamesMap.get(id));
                    }
                    result.add(item);
                }
            }

            // 2. Append newly discovered events as SELECTED by default
            for (TimesheetColumnItem newItem : available) {
                if (availableMap.containsKey(newItem.id)) {
                    newItem.setSelected(true);
                    if (customNamesMap.containsKey(newItem.id)) {
                        newItem.setCustomName(customNamesMap.get(newItem.id));
                    }
                    result.add(newItem);
                }
            }

            return result;

        } catch (Exception e) {
            LogUtils.e("Failed to load column configuration", e);
            return available;
        }
    }

    @WorkerThread
    public static void saveColumnConfiguration(Context context, List<TimesheetColumnItem> columns) {
        Context appContext = context.getApplicationContext();
        try {
            SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(appContext);
            String jsonStr = prefs.getString(PREF_TIMESHEET_CONFIG, null);
            JSONObject root = (jsonStr != null && !jsonStr.trim().isEmpty())
                ? new JSONObject(jsonStr)
                : new JSONObject();

            JSONArray orderedArray = new JSONArray();
            JSONArray deselectedArray = new JSONArray();
            JSONObject customNamesObj = new JSONObject();

            for (TimesheetColumnItem item : columns) {
                orderedArray.put(item.id);
                if (!item.isSelected()) {
                    deselectedArray.put(item.id);
                }
                if (item.getCustomName() != null && !item.getCustomName().trim().isEmpty()) {
                    customNamesObj.put(item.id, item.getCustomName().trim());
                }
            }

            root.put("orderedIds", orderedArray);
            root.put("deselectedIds", deselectedArray);
            root.put("customNames", customNamesObj);

            prefs.edit().putString(PREF_TIMESHEET_CONFIG, root.toString()).apply();

        } catch (Exception e) {
            LogUtils.e("Failed to save column configuration", e);
        }
    }

    @WorkerThread
    public static List<TimesheetColumnItem> getAvailableEvents(Context context) {
        Context appContext = context.getApplicationContext();
        List<TimesheetColumnItem> list = new ArrayList<>();

        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(appContext);
        boolean showBothAsr = prefs.getBoolean(PreferencesKeys.KEY_SALAH_SHOW_BOTH_ASR, PreferencesDefaultValues.DEFAULT_SALAH_SHOW_BOTH_ASR)
            && prefs.getBoolean(PreferencesKeys.KEY_SALAH_SHOW_BOTH_ASR_IN_SALAH_TIMES, PreferencesDefaultValues.DEFAULT_SALAH_SHOW_BOTH_ASR_IN_SALAH_TIMES);
        boolean showTahajjud = prefs.getBoolean(PreferencesKeys.KEY_SALAH_SEE_TAHAJJUD_EVENT, PreferencesDefaultValues.DEFAULT_SALAH_SEE_TAHAJJUD_EVENT);

        // Basic Events
        if (showTahajjud) {
            list.add(new TimesheetColumnItem("BASIC:TAHAJJUD", appContext.getString(R.string.tahajjud_label), null, true, false, 0, null, RelationalRule.AnchorEvent.TAHAJJUD));
        }
        list.add(new TimesheetColumnItem("BASIC:FAJR", appContext.getString(R.string.fajr_label), null, true, false, 0, null, RelationalRule.AnchorEvent.FAJR));
        list.add(new TimesheetColumnItem("BASIC:SUNRISE", appContext.getString(R.string.sunrise_label), null, true, false, 0, null, RelationalRule.AnchorEvent.SUNRISE));
        list.add(new TimesheetColumnItem("BASIC:DHUHR", appContext.getString(R.string.dhuhr_label), null, true, false, 0, null, RelationalRule.AnchorEvent.DHUHR));

        if (showBothAsr) {
            list.add(new TimesheetColumnItem("BASIC:ASR_SHAFI", appContext.getString(R.string.asr_shafii_label), null, true, false, 0, null, RelationalRule.AnchorEvent.ASR_SHAFI));
            list.add(new TimesheetColumnItem("BASIC:ASR_HANAFI", appContext.getString(R.string.asr_hanafi_label), null, true, false, 0, null, RelationalRule.AnchorEvent.ASR_HANAFI));
        } else {
            String madhab = prefs.getString(PreferencesKeys.KEY_SALAH_MADHAB, "HANAFI");
            RelationalRule.AnchorEvent asrEvent = "SHAFI".equals(madhab) ? RelationalRule.AnchorEvent.ASR_SHAFI : RelationalRule.AnchorEvent.ASR_HANAFI;
            list.add(new TimesheetColumnItem("BASIC:ASR", appContext.getString(R.string.asr_label), null, true, false, 0, null, asrEvent));
        }

        list.add(new TimesheetColumnItem("BASIC:MAGHRIB", appContext.getString(R.string.maghrib_label), null, true, false, 0, null, RelationalRule.AnchorEvent.MAGHRIB));
        list.add(new TimesheetColumnItem("BASIC:ISHA", appContext.getString(R.string.isha_label), null, true, false, 0, null, RelationalRule.AnchorEvent.ISHA));

        // Masjid Events
        try {
            SalahDatabase db = SalahDatabase.getDatabase(appContext);
            List<Masjid> masjids = db != null ? db.masjidDao().getAll() : null;

            if (masjids != null) {
                for (Masjid masjid : masjids) {
                    if (masjid == null) continue;
                    List<MasjidEvent> events = db.masjidEventDao().getByMasjidId(masjid.id);
                    if (events != null) {
                        for (MasjidEvent e : events) {
                            if (e == null || e.salahType == null) continue;
                            String id = "MASJID:" + masjid.id + ":" + e.salahType;
                            String localizedSalahName = SalahUtils.getLocalizedSalahName(appContext, e.salahType);
                            String origName = localizedSalahName + " (" + masjid.name + ")";
                            list.add(new TimesheetColumnItem(id, origName, null, true, true, masjid.id, e.salahType, null));
                        }
                    }
                }
            }

            // Custom Masjid Events
            List<CustomMasjid> customMasjids = db != null ? db.customMasjidDao().getAll() : null;
            if (customMasjids != null) {
                for (CustomMasjid customMasjid : customMasjids) {
                    if (customMasjid == null) continue;
                    List<MasjidEvent> events = db.masjidEventDao().getByCustomMasjidId(customMasjid.id);
                    if (events != null) {
                        for (MasjidEvent e : events) {
                            if (e == null || e.salahType == null) continue;
                            String id = "CUSTOM_MASJID:" + customMasjid.id + ":" + e.salahType;
                            String localizedSalahName = SalahUtils.getLocalizedSalahName(appContext, e.salahType);
                            String origName = localizedSalahName + " (" + customMasjid.name + ")";
                            list.add(new TimesheetColumnItem(id, origName, null, true, true, customMasjid.id, e.salahType, null));
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        return list;
    }

    @WorkerThread
    public static List<TimesheetRow> generateTimesheetRows(Context context, List<TimesheetColumnItem> selectedColumns, String dateFormatPattern) {
        return generateTimesheetRows(context, selectedColumns, dateFormatPattern, null, null);
    }

    @WorkerThread
    public static List<TimesheetRow> generateTimesheetRows(Context context,
                                                           List<TimesheetColumnItem> selectedColumns,
                                                           String dateFormatPattern,
                                                           Date startDate,
                                                           Date endDate) {
        Context appContext = context.getApplicationContext();
        List<TimesheetRow> rows = new ArrayList<>();

        if (selectedColumns == null || selectedColumns.isEmpty()) {
            return rows;
        }

        if (dateFormatPattern == null || dateFormatPattern.trim().isEmpty()) {
            dateFormatPattern = loadDateFormat(appContext);
        }

        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(appContext);
        String latStr = prefs.getString(PreferencesKeys.KEY_SALAH_VIEW_LATITUDE,
            prefs.getString(PreferencesKeys.KEY_SALAH_LATITUDE, "0.0"));
        String lonStr = prefs.getString(PreferencesKeys.KEY_SALAH_VIEW_LONGITUDE,
            prefs.getString(PreferencesKeys.KEY_SALAH_LONGITUDE, "0.0"));

        double lat, lon;
        try {
            lat = Double.parseDouble(latStr);
            lon = Double.parseDouble(lonStr);
        } catch (Exception e) {
            lat = 0.0;
            lon = 0.0;
        }

        String methodStr = prefs.getString(PreferencesKeys.KEY_SALAH_CALC_METHOD, CalculationMethod.MUSLIM_WORLD_LEAGUE.name());
        if (methodStr.trim().isEmpty()) {
            methodStr = CalculationMethod.MUSLIM_WORLD_LEAGUE.name();
        }
        CalculationMethod method;
        try {
            method = CalculationMethod.valueOf(methodStr);
        } catch (Exception e) {
            method = CalculationMethod.MUSLIM_WORLD_LEAGUE;
        }

        String madhabStr = prefs.getString(PreferencesKeys.KEY_SALAH_MADHAB, "HANAFI");
        if (madhabStr.trim().isEmpty()) {
            madhabStr = "HANAFI";
        }
        boolean showBothAsr = prefs.getBoolean(PreferencesKeys.KEY_SALAH_SHOW_BOTH_ASR, PreferencesDefaultValues.DEFAULT_SALAH_SHOW_BOTH_ASR)
            && prefs.getBoolean(PreferencesKeys.KEY_SALAH_SHOW_BOTH_ASR_IN_SALAH_TIMES, PreferencesDefaultValues.DEFAULT_SALAH_SHOW_BOTH_ASR_IN_SALAH_TIMES);

        String tzId = prefs.getString(PreferencesKeys.KEY_SALAH_DISPLAY_TIMEZONE, TimeZone.getDefault().getID());
        if (tzId == null || tzId.trim().isEmpty()) {
            tzId = TimeZone.getDefault().getID();
        }
        TimeZone tz = TimeZone.getTimeZone(tzId);

        // Pre-fetch Masjid/MasjidEvents for fast cell evaluation safely
        List<Masjid> masjids = null;
        List<CustomMasjid> customMasjids = null;
        List<CustomMasjidTimetableEntry> customMasjidTimetableEntries = null;
        List<MasjidEvent> allMasjidEvents = null;
        try {
            SalahDatabase db = SalahDatabase.getDatabase(appContext);
            if (db != null) {
                masjids = db.masjidDao().getAll();
                customMasjids = db.customMasjidDao().getAll();
                customMasjidTimetableEntries = db.customMasjidTimetableEntryDao().getAll();
                allMasjidEvents = db.masjidEventDao().getAll();
            }
        } catch (Exception e) {
            // Degrade gracefully if DB is uninitialized (e.g. unit tests without SQLite open helper)
        }

        Map<String, MasjidEvent> masjidEventMap = new HashMap<>();
        if (allMasjidEvents != null) {
            for (MasjidEvent me : allMasjidEvents) {
                if (me != null && me.salahType != null) {
                    if (me.customMasjidId > 0) {
                        masjidEventMap.put("CUSTOM_MASJID:" + me.customMasjidId + ":" + me.salahType, me);
                    } else if (me.masjidId > 0) {
                        masjidEventMap.put("MASJID:" + me.masjidId + ":" + me.salahType, me);
                    }
                }
            }
        }

        int masjidDbHash = computeMasjidDbHash(masjids, customMasjids, customMasjidTimetableEntries, allMasjidEvents);

        CalculationContext currentContext = new CalculationContext(lat, lon, methodStr, madhabStr, showBothAsr, tzId, masjidDbHash);

        synchronized (CACHE_LOCK) {
            if (sCachedContext == null || !sCachedContext.equals(currentContext)) {
                sCachedContext = currentContext;
                sSalahTimesCache.clear();
                sEventValueCache.clear();
            }
        }

        SimpleDateFormat dateFormat;
        try {
            dateFormat = new SimpleDateFormat(dateFormatPattern, Locale.US);
        } catch (Exception e) {
            dateFormat = new SimpleDateFormat(DEFAULT_DATE_FORMAT, Locale.US);
        }
        dateFormat.setTimeZone(tz);

        java.text.DateFormat timeFormat = DateFormat.getTimeFormat(appContext);
        if (timeFormat == null) {
            timeFormat = new SimpleDateFormat("hh:mm a", Locale.US);
        }
        timeFormat.setTimeZone(tz);

        // Build list of dates to evaluate
        List<Date> datesToEvaluate = new ArrayList<>();
        if (startDate != null && endDate != null) {
            Calendar cal = Calendar.getInstance(tz);
            cal.setTime(startDate);
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);

            Calendar endCal = Calendar.getInstance(tz);
            endCal.setTime(endDate);
            endCal.set(Calendar.HOUR_OF_DAY, 0);
            endCal.set(Calendar.MINUTE, 0);
            endCal.set(Calendar.SECOND, 0);
            endCal.set(Calendar.MILLISECOND, 0);

            while (!cal.after(endCal)) {
                datesToEvaluate.add(cal.getTime());
                cal.add(Calendar.DAY_OF_YEAR, 1);
            }
        } else {
            boolean hasYear = containsYearPattern(dateFormatPattern);
            int targetYear = hasYear ? Calendar.getInstance(tz).get(Calendar.YEAR) : LEAP_YEAR;

            Calendar cal = Calendar.getInstance(tz);
            cal.set(Calendar.YEAR, targetYear);
            cal.set(Calendar.MONTH, Calendar.JANUARY);
            cal.set(Calendar.DAY_OF_MONTH, 1);
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);

            int startYear = cal.get(Calendar.YEAR);
            while (cal.get(Calendar.YEAR) == startYear) {
                datesToEvaluate.add(cal.getTime());
                cal.add(Calendar.DAY_OF_YEAR, 1);
            }
        }

        // Perform memoized calculations
        synchronized (CACHE_LOCK) {
            for (Date date : datesToEvaluate) {
                long dateKey = getMidnightMillis(date, tz);

                // Check if any requested column needs calculation for this date
                boolean needsCalculation = false;
                for (TimesheetColumnItem col : selectedColumns) {
                    Map<Long, Long> colMap = sEventValueCache.get(col.id);
                    if (colMap == null || !colMap.containsKey(dateKey)) {
                        needsCalculation = true;
                        break;
                    }
                }

                SalahCalculator.SalahTimes salahTimes = null;
                if (needsCalculation) {
                    salahTimes = sSalahTimesCache.get(dateKey);
                    if (salahTimes == null) {
                        salahTimes = SalahCalculator.calculateAllSalahTimes(appContext, date, lat, lon, method);
                        sSalahTimesCache.put(dateKey, salahTimes);
                    }
                }

                for (TimesheetColumnItem col : selectedColumns) {
                    Map<Long, Long> colMap = sEventValueCache.get(col.id);
                    if (colMap == null) {
                        colMap = new HashMap<>();
                        sEventValueCache.put(col.id, colMap);
                    }

                    if (!colMap.containsKey(dateKey)) {
                        sCalculationCount++;
                        long val;
                        if (!col.isMasjidEvent) {
                            if (col.basicEvent != null) {
                                Date eventTime = SalahCalculator.getEventTime(col.basicEvent, salahTimes);
                                val = (eventTime != null) ? eventTime.getTime() : -1L;
                            } else {
                                val = -1L;
                            }
                        } else {
                            MasjidEvent me = masjidEventMap.get(col.id);
                            if (me != null) {
                                long timeMillis = SalahCalculator.evaluateMasjidEvent(appContext, me, salahTimes, date, true);
                                val = (timeMillis > 0) ? timeMillis : -1L;
                            } else {
                                val = -1L;
                            }
                        }
                        colMap.put(dateKey, val);
                    }
                }
            }

            // Build presentation rows from cached event data
            for (Date date : datesToEvaluate) {
                long dateKey = getMidnightMillis(date, tz);
                String formattedDate = dateFormat.format(date);
                List<String> cellValues = new ArrayList<>(selectedColumns.size());

                for (TimesheetColumnItem col : selectedColumns) {
                    Map<Long, Long> colMap = sEventValueCache.get(col.id);
                    Long val = (colMap != null) ? colMap.get(dateKey) : null;
                    if (val != null && val > 0) {
                        cellValues.add(timeFormat.format(new Date(val)));
                    } else {
                        cellValues.add("");
                    }
                }

                rows.add(new TimesheetRow(date, formattedDate, cellValues));
            }
        }

        return rows;
    }

    public record CalculationContext(
        double latitude,
        double longitude,
        String calculationMethod,
        String madhab,
        boolean showBothAsr,
        String timeZoneId,
        int masjidDbHash
    ) {
    }
}
