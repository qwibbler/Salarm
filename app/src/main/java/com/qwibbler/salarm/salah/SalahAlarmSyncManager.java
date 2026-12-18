package com.qwibbler.salarm.salah;

import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

import com.batoulapps.adhan.CalculationMethod;
import com.qwibbler.salarm.alarms.AlarmStateManager;
import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.data.DataModel;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.data.Weekdays;
import com.qwibbler.salarm.provider.Alarm;
import com.qwibbler.salarm.provider.AlarmInstance;
import com.qwibbler.salarm.utils.AlarmUtils;
import com.qwibbler.salarm.utils.LogUtils;
import com.qwibbler.salarm.utils.WidgetUtils;
import com.qwibbler.salarm.widgets.SalahTimelineWidgetProvider;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Principal Manager for synchronizing Relational Rules (Room) with the native AOSP Alarm database.
 */
public class SalahAlarmSyncManager {

    /**
     * Saves or updates a RelationalRule and synchronizes it with a native AOSP Alarm.
     *
     * @param defaultRingtone The default ringtone URI to use if creating a new native alarm.
     *                        Passed as a parameter (Solution A) to avoid background thread crashes.
     */

    public static void saveRule(Context context, RelationalRule rule, Uri defaultRingtone, OnRuleSyncListener listener) {
        final Context appContext = context.getApplicationContext();
        SalahDatabase db = SalahDatabase.getDatabase(appContext);

        // Persist to Room
        AppExecutors.getDiskIO().execute(() -> {
            try {
                RelationalRule previousRule = null;
                if (rule.id == 0) {
                    rule.id = db.relationalRuleDao().insert(rule);
                    LogUtils.i("Inserted new rule with ID: " + rule.id);
                } else {
                    previousRule = db.relationalRuleDao().getById(rule.id);
                    db.relationalRuleDao().update(rule);
                    LogUtils.i("Updated rule with ID: " + rule.id);
                }

                // Sync to AOSP SQLite
                Alarm syncedAlarm = syncRuleToNativeAlarmInternal(appContext, rule, defaultRingtone, null, previousRule);

                if (listener != null) {
                    AppExecutors.getMainThread().post(() -> listener.onRuleSynced(syncedAlarm));
                }
            } catch (Throwable t) {
                SalahErrorHandler.handleSyncError(appContext, t);
                SalahErrorHandler.reportSaveFailure(appContext);
            }
        });
    }

    public static void syncSelectedRulesToAlarms(Context context) {
        final Context appContext = context.getApplicationContext();
        AppExecutors.getDiskIO().execute(() -> {
            try {
                SalahDatabase db = SalahDatabase.getDatabase(appContext);
                List<RelationalRule> allRules = db.relationalRuleDao().getAll();
                List<Masjid> allMasjids = db.masjidDao().getAll();
                List<CustomMasjid> customMasjids = db.customMasjidDao().getAll();

                for (RelationalRule rule : allRules) {
                    boolean shouldBeActive = rule.isSelected;

                    DisplayableMasjid displayableMasjid = null;
                    if (rule.definition != null && rule.definition.anchor != null && rule.definition.anchor.masjidEventId != null) {
                        MasjidEvent event = db.masjidEventDao().getById(rule.definition.anchor.masjidEventId);
                        if (event != null) {
                            if (event.customMasjidId > 0) {
                                CustomMasjid customMasjid = null;
                                for (CustomMasjid cm : customMasjids) {
                                    if (cm.id == event.customMasjidId) {
                                        customMasjid = cm;
                                        break;
                                    }
                                }
                                if (customMasjid == null || !customMasjid.showMasjidEvents) {
                                    shouldBeActive = false;
                                } else {
                                    displayableMasjid = new DisplayableMasjid(customMasjid);
                                }
                            } else if (event.masjidId > 0) {
                                Masjid masjid = null;
                                for (Masjid m : allMasjids) {
                                    if (m.id == event.masjidId) {
                                        masjid = m;
                                        break;
                                    }
                                }
                                if (masjid == null || !masjid.showMasjidEvents) {
                                    shouldBeActive = false;
                                } else {
                                    displayableMasjid = new DisplayableMasjid(masjid);
                                }
                            }
                        }
                    }

                    if (shouldBeActive) {
                        syncRuleToNativeAlarmInternal(appContext, rule, null, displayableMasjid);
                    } else {
                        disableNativeAlarmForRule(appContext, rule.id);
                    }
                }
                scheduleAllMasjidDnd(appContext);
            } catch (Throwable t) {
                LogUtils.e("Error syncing selected rules", t);
            }
        });
    }

    private static void disableNativeAlarmForRule(Context context, long ruleId) {
        ContentResolver cr = context.getContentResolver();
        List<Alarm> alarms = Alarm.getAlarms(cr, Alarm.RELATIONAL_RULE_ID + "=?", String.valueOf(ruleId));
        for (Alarm alarm : alarms) {
            if (alarm.enabled) {
                alarm.enabled = false;
                alarm.updateAlarm(cr);
                AlarmStateManager.deleteAllInstances(context, alarm.id);
            }
        }
    }

    public static void syncAutoTagsForAlarm(Context context, Alarm nativeAlarm, RelationalRule rule, DisplayableMasjid providedDisplayableMasjid) {
        if (nativeAlarm == null || rule == null) return;

        SharedPreferences prefs = getDefaultSharedPreferences(context);
        SalahDatabase db = SalahDatabase.getDatabase(context);

        if (nativeAlarm.tags == null) {
            nativeAlarm.tags = new ArrayList<>();
        }

        boolean autoTagEnabled = SettingsDAO.isAutoTagAlarmsEnabled(prefs);

        if (!autoTagEnabled) {
            // IF autotag is off, DO NOT autotag anything!
            // Ensure masjid is NOT autotagged with either generic masjid tag OR individual masjid name tag.
            String genericMasjidTag = SettingsDAO.getAutoTagMasjidName(prefs);
            if (genericMasjidTag != null && !genericMasjidTag.trim().isEmpty()) {
                nativeAlarm.tags.remove(genericMasjidTag.trim());
            }
            nativeAlarm.tags.remove("Masjid");

            List<Masjid> allMasjids = db.masjidDao().getAll();
            for (Masjid m : allMasjids) {
                if (m.name != null) {
                    nativeAlarm.tags.remove(m.name.trim());
                }
            }
            List<CustomMasjid> allCustomMasjids = db.customMasjidDao().getAll();
            for (CustomMasjid cm : allCustomMasjids) {
                if (cm.name != null) {
                    nativeAlarm.tags.remove(cm.name.trim());
                }
            }
            return;
        }

        // 1. Tag with Salah auto-tag if auto-tagging is enabled and tag name is non-empty
        String salahTag = SettingsDAO.getAutoTagSalahName(prefs);
        if (salahTag != null && !salahTag.trim().isEmpty()) {
            salahTag = salahTag.trim();
            if (!nativeAlarm.tags.contains(salahTag)) {
                nativeAlarm.tags.add(salahTag);
            }
        }

        AlarmUtils.syncInternationalAutoTag(prefs, nativeAlarm);

        // 2. Determine if the anchor event was a masjid event
        DisplayableMasjid displayableMasjid = providedDisplayableMasjid;
        if (rule.definition != null && rule.definition.anchor != null && rule.definition.anchor.masjidEventId != null) {
            MasjidEvent event = db.masjidEventDao().getById(rule.definition.anchor.masjidEventId);
            if (displayableMasjid == null && event != null) {
                if (event.customMasjidId > 0) {
                    CustomMasjid cm = db.customMasjidDao().getById(event.customMasjidId);
                    if (cm != null) displayableMasjid = new DisplayableMasjid(cm);
                } else if (event.masjidId > 0) {
                    Masjid m = db.masjidDao().getById(event.masjidId);
                    if (m != null) displayableMasjid = new DisplayableMasjid(m);
                }
            }
        }
        if (displayableMasjid == null && rule.masjidId > 0) {
            Masjid m = db.masjidDao().getById(rule.masjidId);
            if (m != null) displayableMasjid = new DisplayableMasjid(m);
        }

        String genericMasjidTag = SettingsDAO.getAutoTagMasjidName(prefs);
        if (displayableMasjid != null) {
            // Anchor event was a masjid event: ALSO tag with generic masjid tag AND "[masjid name]"
            if (genericMasjidTag != null && !genericMasjidTag.trim().isEmpty()) {
                genericMasjidTag = genericMasjidTag.trim();
                if (!nativeAlarm.tags.contains(genericMasjidTag)) {
                    nativeAlarm.tags.add(genericMasjidTag);
                }
            }

            String masjidName = displayableMasjid.getName() != null ? displayableMasjid.getName().trim() : "";
            if (!masjidName.isEmpty() && !nativeAlarm.tags.contains(masjidName)) {
                nativeAlarm.tags.add(masjidName);
            }

            // Remove tags of any other masjids in case the masjid anchor was changed
            List<Masjid> allMasjids = db.masjidDao().getAll();
            for (Masjid m : allMasjids) {
                if (m.name != null && !m.name.trim().equalsIgnoreCase(masjidName)) {
                    nativeAlarm.tags.remove(m.name.trim());
                }
            }
            List<CustomMasjid> allCustomMasjids = db.customMasjidDao().getAll();
            for (CustomMasjid cm : allCustomMasjids) {
                if (cm.name != null && !cm.name.trim().equalsIgnoreCase(masjidName)) {
                    nativeAlarm.tags.remove(cm.name.trim());
                }
            }
        } else {
            // Not a masjid event: remove generic masjid tag and any masjid name tags
            if (genericMasjidTag != null && !genericMasjidTag.trim().isEmpty()) {
                nativeAlarm.tags.remove(genericMasjidTag.trim());
            }
            nativeAlarm.tags.remove("Masjid");

            List<Masjid> allMasjids = db.masjidDao().getAll();
            for (Masjid m : allMasjids) {
                if (m.name != null) {
                    nativeAlarm.tags.remove(m.name.trim());
                }
            }
            List<CustomMasjid> allCustomMasjids = db.customMasjidDao().getAll();
            for (CustomMasjid cm : allCustomMasjids) {
                if (cm.name != null) {
                    nativeAlarm.tags.remove(cm.name.trim());
                }
            }
        }
    }

    public static void syncAutoTagsForAnchorChange(Context context, Alarm nativeAlarm, RelationalRule rule, DisplayableMasjid displayableMasjid) {
        if (nativeAlarm == null || rule == null) return;

        SharedPreferences prefs = getDefaultSharedPreferences(context);
        SalahDatabase db = SalahDatabase.getDatabase(context);

        if (nativeAlarm.tags == null) {
            nativeAlarm.tags = new ArrayList<>();
        }

        if (displayableMasjid != null) {
            // Switched to or updated a Masjid event anchor
            if (SettingsDAO.isAutoTagAlarmsEnabled(prefs)) {
                String genericMasjidTag = SettingsDAO.getAutoTagMasjidName(prefs);
                if (genericMasjidTag != null && !genericMasjidTag.trim().isEmpty()) {
                    genericMasjidTag = genericMasjidTag.trim();
                    if (!nativeAlarm.tags.contains(genericMasjidTag)) {
                        nativeAlarm.tags.add(genericMasjidTag);
                    }
                }

                String masjidName = displayableMasjid.getName() != null ? displayableMasjid.getName().trim() : "";
                if (!masjidName.isEmpty() && !nativeAlarm.tags.contains(masjidName)) {
                    nativeAlarm.tags.add(masjidName);
                }
            }

            // Remove tags of any other masjids in case the masjid anchor was changed
            String currentMasjidName = displayableMasjid.getName() != null ? displayableMasjid.getName().trim() : "";
            List<Masjid> allMasjids = db.masjidDao().getAll();
            for (Masjid m : allMasjids) {
                if (m.name != null && !m.name.trim().equalsIgnoreCase(currentMasjidName)) {
                    nativeAlarm.tags.remove(m.name.trim());
                }
            }
            List<CustomMasjid> allCustomMasjids = db.customMasjidDao().getAll();
            for (CustomMasjid cm : allCustomMasjids) {
                if (cm.name != null && !cm.name.trim().equalsIgnoreCase(currentMasjidName)) {
                    nativeAlarm.tags.remove(cm.name.trim());
                }
            }
        } else {
            // Switched to a Base event anchor: remove generic masjid tag and any masjid name tags
            String genericMasjidTag = SettingsDAO.getAutoTagMasjidName(prefs);
            if (genericMasjidTag != null && !genericMasjidTag.trim().isEmpty()) {
                nativeAlarm.tags.remove(genericMasjidTag.trim());
            }
            nativeAlarm.tags.remove("Masjid");

            List<Masjid> allMasjids = db.masjidDao().getAll();
            for (Masjid m : allMasjids) {
                if (m.name != null) {
                    nativeAlarm.tags.remove(m.name.trim());
                }
            }
            List<CustomMasjid> allCustomMasjids = db.customMasjidDao().getAll();
            for (CustomMasjid cm : allCustomMasjids) {
                if (cm.name != null) {
                    nativeAlarm.tags.remove(cm.name.trim());
                }
            }
        }
    }

    public static String getDefaultLabelForRule(Context context, RelationalRule rule, DisplayableMasjid providedDisplayableMasjid) {
        String raw = getRawDefaultLabelForRule(context, rule, providedDisplayableMasjid);
        return "🔔 " + raw;
    }

    public static String getRawDefaultLabelForRule(Context context, RelationalRule rule, DisplayableMasjid providedDisplayableMasjid) {
        if (rule == null || context == null) {
            return "Salah";
        }

        DisplayableMasjid displayableMasjid = providedDisplayableMasjid;
        MasjidEvent event = null;
        if (rule.definition != null && rule.definition.anchor != null && rule.definition.anchor.masjidEventId != null) {
            event = SalahDatabase.getDatabase(context).masjidEventDao().getById(rule.definition.anchor.masjidEventId);
            if (displayableMasjid == null && event != null) {
                if (event.customMasjidId > 0) {
                    CustomMasjid cm = SalahDatabase.getDatabase(context).customMasjidDao().getById(event.customMasjidId);
                    if (cm != null) displayableMasjid = new DisplayableMasjid(cm);
                } else if (event.masjidId > 0) {
                    Masjid m = SalahDatabase.getDatabase(context).masjidDao().getById(event.masjidId);
                    if (m != null) displayableMasjid = new DisplayableMasjid(m);
                }
            }
        }
        if (displayableMasjid == null && rule.masjidId > 0) {
            Masjid m = SalahDatabase.getDatabase(context).masjidDao().getById(rule.masjidId);
            if (m != null) displayableMasjid = new DisplayableMasjid(m);
        }

        if (rule.definition != null && rule.definition.anchor != null && rule.definition.anchor.masjidEventId != null) {
            String masjidName = displayableMasjid != null ? displayableMasjid.getName() : "Masjid";
            String type = event != null ? event.salahType : "Salah";
            return SalahUtils.getLocalizedSalahName(context, type) + " - " + masjidName;
        } else if (rule.masjidSalahType != null) {
            return SalahUtils.getLocalizedSalahName(context, rule.masjidSalahType);
        } else if (rule.definition != null && rule.definition.anchor != null && rule.definition.anchor.basicEvent != null) {
            return RelationalRule.getEventName(context, rule.definition.anchor.basicEvent);
        } else {
            return "Salah";
        }
    }

    public static boolean isDefaultSalahLabel(Context context, String currentLabel, RelationalRule previousRule, RelationalRule newRule, DisplayableMasjid displayableMasjid) {
        if (currentLabel == null || currentLabel.trim().isEmpty()) {
            return true;
        }

        String labelToTest = currentLabel.trim();

        // 1. Check previous rule's default label
        if (previousRule != null) {
            String prevWithBell = getDefaultLabelForRule(context, previousRule, displayableMasjid);
            String prevRaw = getRawDefaultLabelForRule(context, previousRule, displayableMasjid);
            if (labelToTest.equals(prevWithBell) || labelToTest.equals(prevRaw)) {
                return true;
            }
        }

        // 2. Check new rule's default label
        if (newRule != null) {
            String newWithBell = getDefaultLabelForRule(context, newRule, displayableMasjid);
            String newRaw = getRawDefaultLabelForRule(context, newRule, displayableMasjid);
            if (labelToTest.equals(newWithBell) || labelToTest.equals(newRaw)) {
                return true;
            }
        }

        // 3. Check all basic prayer event default labels
        for (RelationalRule.AnchorEvent anchorEvent : RelationalRule.AnchorEvent.values()) {
            String eventName = RelationalRule.getEventName(context, anchorEvent);
            if (labelToTest.equals("🔔 " + eventName) || labelToTest.equals(eventName)) {
                return true;
            }
        }

        // 4. Check all localized generic prayer names
        String[] defaultSalahTypes = {"FAJR", "SUNRISE", "DHUHR", "ASR", "MAGHRIB", "ISHA", "JUMA"};
        for (String type : defaultSalahTypes) {
            String localized = SalahUtils.getLocalizedSalahName(context, type);
            if (labelToTest.equals("🔔 " + localized) || labelToTest.equals(localized)) {
                return true;
            }
        }

        // 5. Check if it matches any Masjid event pattern: "🔔 [salahName] - [masjidName]" or "[salahName] - [masjidName]"
        if (labelToTest.contains(" - ")) {
            String clean = labelToTest.startsWith("🔔 ") ? labelToTest.substring(2).trim() : labelToTest;
            String[] parts = clean.split(" - ", 2);
            if (parts.length == 2) {
                for (String type : defaultSalahTypes) {
                    if (parts[0].trim().equalsIgnoreCase(SalahUtils.getLocalizedSalahName(context, type))) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static void syncRuleToNativeAlarmInternal(Context context, RelationalRule rule, Uri defaultRingtone, DisplayableMasjid providedDisplayableMasjid) {
        syncRuleToNativeAlarmInternal(context, rule, defaultRingtone, providedDisplayableMasjid, null);
    }

    private static Alarm syncRuleToNativeAlarmInternal(Context context, RelationalRule rule, Uri defaultRingtone, DisplayableMasjid providedDisplayableMasjid, RelationalRule previousRule) {
        ContentResolver cr = context.getContentResolver();

        // Find existing alarm mapped to this rule
        List<Alarm> alarms = Alarm.getAlarms(cr, Alarm.RELATIONAL_RULE_ID + "=?", String.valueOf(rule.id));
        Alarm nativeAlarm;

        DisplayableMasjid displayableMasjid = providedDisplayableMasjid;
        MasjidEvent event = null;
        if (rule.definition != null && rule.definition.anchor != null && rule.definition.anchor.masjidEventId != null) {
            event = SalahDatabase.getDatabase(context).masjidEventDao().getById(rule.definition.anchor.masjidEventId);
            if (displayableMasjid == null && event != null) {
                if (event.customMasjidId > 0) {
                    CustomMasjid cm = SalahDatabase.getDatabase(context).customMasjidDao().getById(event.customMasjidId);
                    if (cm != null) displayableMasjid = new DisplayableMasjid(cm);
                } else if (event.masjidId > 0) {
                    Masjid m = SalahDatabase.getDatabase(context).masjidDao().getById(event.masjidId);
                    if (m != null) displayableMasjid = new DisplayableMasjid(m);
                }
            }
        }
        if (displayableMasjid == null && rule.masjidId > 0) {
            Masjid m = SalahDatabase.getDatabase(context).masjidDao().getById(rule.masjidId);
            if (m != null) displayableMasjid = new DisplayableMasjid(m);
        }

        boolean isJuma = (event != null && "JUMA".equalsIgnoreCase(event.salahType))
            || "JUMA".equalsIgnoreCase(rule.masjidSalahType);

        String label = getRawDefaultLabelForRule(context, rule, displayableMasjid);

        if (alarms.isEmpty()) {
            LogUtils.i("Creating new native alarm for rule: " + rule.id);

            Uri ringtoneToUse = defaultRingtone;
            if (ringtoneToUse == null) {
                ringtoneToUse = AppExecutors.getOnMainThread(() ->
                    DataModel.getDataModel().getAlarmRingtoneUriFromSettings(true));
            }

            nativeAlarm = Alarm.createDefaultAlarm(context, 0, 0, ringtoneToUse, true);
            nativeAlarm.relationalRuleId = rule.id;
            nativeAlarm.enabled = rule.enabled;
            nativeAlarm.daysOfWeek = isJuma ? Weekdays.fromCalendarDays(Calendar.FRIDAY) : Weekdays.fromBits(0x7F);
            nativeAlarm.label = "🔔 " + label;

            syncAutoTagsForAlarm(context, nativeAlarm, rule, displayableMasjid);

            nativeAlarm.addAlarm(cr);
            LogUtils.i("Created new native alarm with ID: " + nativeAlarm.id);
        } else {
            nativeAlarm = alarms.get(0);
            nativeAlarm.enabled = rule.enabled;
            if (isJuma) {
                nativeAlarm.daysOfWeek = Weekdays.fromCalendarDays(Calendar.FRIDAY);
            }

            String newDefaultLabel = "🔔 " + label;

            boolean isDefaultLabel = isDefaultSalahLabel(context, nativeAlarm.label, previousRule, rule, displayableMasjid);

            if (isDefaultLabel) {
                nativeAlarm.label = newDefaultLabel;
            }

            syncAutoTagsForAnchorChange(context, nativeAlarm, rule, displayableMasjid);

            nativeAlarm.updateAlarm(cr);
            LogUtils.i("Updating existing native alarm: " + nativeAlarm.id);
        }

        recalculateNextInstanceInternal(context, nativeAlarm, rule);

        return nativeAlarm;
    }

    /**
     * Recalculates the next iteration for a specific native alarm tied to a relational rule.
     */
    public static void recalculateNextInstance(Context context, Alarm alarm) {
        recalculateNextInstance(context, alarm, null);
    }

    /**
     * Recalculates the next iteration, optionally skipping a specific time (e.g. on dismissal).
     */
    public static void recalculateNextInstance(Context context, Alarm alarm, Calendar skipTime) {
        if (alarm.relationalRuleId <= 0) return;

        final Context appContext = context.getApplicationContext();
        AppExecutors.getDiskIO().execute(() -> recalculateNextInstanceSync(appContext, alarm, skipTime));
    }

    public static void recalculateNextInstanceSync(Context context, Alarm alarm) {
        recalculateNextInstanceSync(context, alarm, null);
    }

    public static void recalculateNextInstanceSync(Context context, Alarm alarm, Calendar skipTime) {
        if (alarm.relationalRuleId <= 0) return;

        try {
            SalahDatabase db = SalahDatabase.getDatabase(context);
            RelationalRule targetRule = db.relationalRuleDao().getById(alarm.relationalRuleId);

            if (targetRule != null) {
                recalculateNextInstanceInternal(context, alarm, targetRule, skipTime);
            }
        } catch (Throwable t) {
            SalahErrorHandler.handleSyncError(context, t);
        }
    }

    private static void recalculateNextInstanceInternal(Context context, Alarm alarm, RelationalRule rule) {
        recalculateNextInstanceInternal(context, alarm, rule, null);
    }

    private static void recalculateNextInstanceInternal(Context context, Alarm alarm, RelationalRule rule, Calendar skipTime) {
        if (!alarm.enabled) {
            alarm.updateAlarm(context.getContentResolver());
            if (rule.enabled) {
                rule.enabled = false;
                AppExecutors.getDiskIO().execute(() -> SalahDatabase.getDatabase(context).relationalRuleDao().update(rule));
            }
            AlarmStateManager.deleteAllInstances(context, alarm.id);
            WidgetUtils.scheduleWidgetUpdate(context, SalahTimelineWidgetProvider.class);
            return;
        }

        ContentResolver cr = context.getContentResolver();
        final SharedPreferences prefs = getDefaultSharedPreferences(context);
        final boolean wasStyledDaysEnabled = alarm.isRepeatDayStyleEnabled(prefs);

        double[] coords = null;
        CalculationMethod method = null;
        if (rule.definition != null && rule.definition.anchor != null && rule.definition.anchor.masjidEventId != null) {
            SalahDatabase db = SalahDatabase.getDatabase(context);
            MasjidEvent event = db.masjidEventDao().getById(rule.definition.anchor.masjidEventId);
            if (event != null) {
                Masjid masjid = db.masjidDao().getById(event.masjidId);
                if (masjid != null) {
                    method = masjid.getCalculationMethod(context);
                    if (masjid.latitude != 0.0 || masjid.longitude != 0.0) {
                        coords = new double[]{masjid.latitude, masjid.longitude};
                    }
                }
            }
        }
        if (coords == null) {
            coords = SalahUtils.getCoordinates(context);
        }
        if (method == null) {
            method = SalahUtils.getCalculationMethod(context);
        }

        Calendar now = Calendar.getInstance();
        // Use minute precision for all comparisons to match AOSP Alarm behavior
        long nowMin = (now.getTimeInMillis() / 60000) * 60000;

        Calendar candidateDate = (Calendar) now.clone();

        long skipMin = -1;
        if (skipTime != null) {
            skipMin = (skipTime.getTimeInMillis() / 60000) * 60000;
            // If we are skipping an occurrence, we move to at least the next day
            // because prayer events only occur once per day.
            candidateDate.setTimeInMillis(skipTime.getTimeInMillis());
            candidateDate.add(Calendar.DAY_OF_YEAR, 1);
            candidateDate.set(Calendar.HOUR_OF_DAY, 0);
            candidateDate.set(Calendar.MINUTE, 0);
            candidateDate.set(Calendar.SECOND, 0);
            candidateDate.set(Calendar.MILLISECOND, 0);

            // Ensure candidateDate isn't in the past relative to 'now'
            if (candidateDate.before(now)) {
                candidateDate.setTime(now.getTime());
            }
        }

        // If it's a one-time alarm for a specific day, start from that date unless already past it
        if (alarm.year > 0) {
            Calendar specificDate = Calendar.getInstance();
            specificDate.set(alarm.year, alarm.month, alarm.day, 0, 0, 0);
            specificDate.set(Calendar.MILLISECOND, 0);
            if (specificDate.after(candidateDate)) {
                candidateDate = specificDate;
            }
        }

        RelationalRule.EvaluationResult result = null;
        long minTime = Math.max(nowMin, skipMin);

        // Search for the next valid occurrence (up to 366 days)
        for (int i = 0; i < 366; i++) {
            if (alarm.isDatePaused(candidateDate)) {
                candidateDate.add(Calendar.DAY_OF_YEAR, 1);
                candidateDate.set(Calendar.HOUR_OF_DAY, 0);
                candidateDate.set(Calendar.MINUTE, 0);
                candidateDate.set(Calendar.SECOND, 0);
                candidateDate.set(Calendar.MILLISECOND, 0);
                continue;
            }

            SalahCalculator.SalahTimes times = SalahCalculator.calculateAllSalahTimes(context, candidateDate.getTime(), coords[0], coords[1], method);
            result = RelationalRule.evaluateTimeWithConflictCheck(context, rule, times, candidateDate.getTime());

            if (result.time() > 0) {
                long resultMin = (result.time() / 60000) * 60000;
                if (resultMin > minTime) {
                    if (alarm.daysOfWeek.isRepeating()) {
                        if (alarm.daysOfWeek.isBitOn(candidateDate.get(Calendar.DAY_OF_WEEK))) {
                            break;
                        }
                    } else {
                        // One-time alarm (either specific date or next available)
                        break;
                    }
                }
            }
            candidateDate.add(Calendar.DAY_OF_YEAR, 1);
            candidateDate.set(Calendar.HOUR_OF_DAY, 0);
            candidateDate.set(Calendar.MINUTE, 0);
            candidateDate.set(Calendar.SECOND, 0);
            candidateDate.set(Calendar.MILLISECOND, 0);
        }

        if (result == null || result.time() <= 0) {
            LogUtils.w("Could not calculate prayer time for rule " + rule.id);
            // Disable native alarm if we can't calculate a future time to prevent stuck instances
            AppExecutors.getDiskIO().execute(() -> {
                alarm.enabled = false;
                alarm.updateAlarm(context.getContentResolver());
                AlarmStateManager.deleteAllInstances(context, alarm.id);
            });
            return;
        }

        long finalResultMin = (result.time() / 60000) * 60000;
        if (finalResultMin <= minTime) {
            LogUtils.w("Could not find a future trigger time for rule " + rule.id);
            return;
        }

        Calendar nextTrigger = toCalendar(finalResultMin);

        // 1. Update parent alarm template time so it shows correctly in list
        alarm.hour = nextTrigger.get(Calendar.HOUR_OF_DAY);
        alarm.minutes = nextTrigger.get(Calendar.MINUTE);
        // Also sync the date if it's a one-time alarm
        if (!alarm.daysOfWeek.isRepeating()) {
            alarm.year = nextTrigger.get(Calendar.YEAR);
            alarm.month = nextTrigger.get(Calendar.MONTH);
            alarm.day = nextTrigger.get(Calendar.DAY_OF_MONTH);
        }

        if (rule.autostopEnabled && result.autoSilenceSeconds() > 0) {
            alarm.dismissAfter = Math.max(1, result.autoSilenceSeconds() / 60);
        } else {
            alarm.dismissAfter = SettingsDAO.getAlarmDismissAfter(prefs, true);
        }

        alarm.updateAlarm(cr);

        // 2. Update AOSP instances (preserving any existing missed notifications/instances)
        AlarmStateManager.deleteUnmissedInstances(context, alarm.id, false);
        AlarmInstance instance = alarm.createInstance(nextTrigger);
        instance.mInitialAlarmTimeMillis = nextTrigger.getTimeInMillis();

        instance.addInstance(cr);
        AlarmStateManager.registerInstance(context, instance, true);

        WidgetUtils.scheduleWidgetUpdate(context, SalahTimelineWidgetProvider.class);

        if (wasStyledDaysEnabled && skipTime != null) {
            alarm.enableRepeatDayStyleIfAllDaysSelected(prefs);
        }
    }

    public static void scheduleAllMasjidDnd(Context context) {
        final Context appContext = context.getApplicationContext();
        AppExecutors.getDiskIO().execute(() -> {
            try {
                SalahDatabase db = SalahDatabase.getDatabase(appContext);
                List<Masjid> masjids = db.masjidDao().getAll();
                List<CustomMasjid> customMasjids = db.customMasjidDao().getAll();
                List<MasjidEvent> events = db.masjidEventDao().getAll();

                List<DndInterval> intervals = new ArrayList<>();
                long now = System.currentTimeMillis();

                Calendar cal = Calendar.getInstance();
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);

                // Evaluate for today and next 7 days
                for (int day = 0; day < 7; day++) {
                    Date date = cal.getTime();
                    for (MasjidEvent event : events) {
                        if (!event.dndEnabled) continue;

                        if (event.customMasjidId > 0) {
                            CustomMasjid customMasjid = null;
                            for (CustomMasjid cm : customMasjids) {
                                if (cm.id == event.customMasjidId) {
                                    customMasjid = cm;
                                    break;
                                }
                            }
                            if (customMasjid == null || !customMasjid.showMasjidEvents) continue;

                            if ("JUMA".equalsIgnoreCase(event.salahType) && cal.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) {
                                continue;
                            }

                            long eventTime = SalahCalculator.evaluateMasjidEvent(appContext, event, null, date, true);
                            if (eventTime > 0) {
                                long start = eventTime - (event.dndBeforeMinutes * 60 * 1000L);
                                long end = eventTime + (event.dndAfterMinutes * 60 * 1000L);
                                if (end > now) {
                                    intervals.add(new DndInterval(start, end));
                                }
                            }
                            continue;
                        }

                        Masjid masjid = null;
                        for (Masjid m : masjids) {
                            if (m.id == event.masjidId) {
                                masjid = m;
                                break;
                            }
                        }
                        if (masjid == null || !masjid.showMasjidEvents) continue;

                        if ("JUMA".equalsIgnoreCase(event.salahType) && cal.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) {
                            continue;
                        }

                        double[] coords = (masjid.latitude != 0.0 || masjid.longitude != 0.0)
                            ? new double[]{masjid.latitude, masjid.longitude}
                            : SalahUtils.getCoordinates(appContext);
                        CalculationMethod method = masjid.getCalculationMethod(appContext);
                        SalahCalculator.SalahTimes times = SalahCalculator.calculateAllSalahTimes(appContext, date, coords[0], coords[1], method);

                        long eventTime = SalahCalculator.evaluateMasjidEvent(appContext, event, times, date, true);
                        if (eventTime > 0) {
                            long start = eventTime - (event.dndBeforeMinutes * 60 * 1000L);
                            long end = eventTime + (event.dndAfterMinutes * 60 * 1000L);
                            if (end > now) {
                                intervals.add(new DndInterval(start, end));
                            }
                        }
                    }
                    cal.add(Calendar.DAY_OF_YEAR, 1);
                }

                List<DndInterval> merged = mergeIntervals(intervals);

                AlarmManager am = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
                if (am != null) {
                    for (int i = 0; i < merged.size(); i++) {
                        DndInterval interval = merged.get(i);
                        if (interval.end > now) {
                            Intent startIntent = new Intent(appContext, MasjidDndReceiver.class).setAction(MasjidDndReceiver.ACTION_DND_ON);
                            PendingIntent startPi = PendingIntent.getBroadcast(appContext, 20000 + i * 2, startIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                            if (interval.start > now) {
                                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, interval.start, startPi);
                            }

                            Intent endIntent = new Intent(appContext, MasjidDndReceiver.class).setAction(MasjidDndReceiver.ACTION_DND_OFF);
                            PendingIntent endPi = PendingIntent.getBroadcast(appContext, 20000 + i * 2 + 1, endIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, interval.end, endPi);
                        }
                    }
                }
            } catch (Throwable t) {
                LogUtils.e("Error scheduling Masjid DND", t);
            }
        });
    }

    private static List<DndInterval> mergeIntervals(List<DndInterval> intervals) {
        if (intervals.isEmpty()) return intervals;
        Collections.sort(intervals, (a, b) -> Long.compare(a.start, b.start));
        List<DndInterval> merged = new ArrayList<>();
        DndInterval current = intervals.get(0);
        for (int i = 1; i < intervals.size(); i++) {
            DndInterval next = intervals.get(i);
            if (next.start <= current.end) {
                current = new DndInterval(current.start, Math.max(current.end, next.end));
            } else {
                merged.add(current);
                current = next;
            }
        }
        merged.add(current);
        return merged;
    }

    public static void recalculateAllActiveRules(Context context) {
        final Context appContext = context.getApplicationContext();
        AppExecutors.getDiskIO().execute(() -> {
            try {
                ContentResolver cr = appContext.getContentResolver();
                List<Alarm> relationalAlarms = Alarm.getAlarms(cr, Alarm.RELATIONAL_RULE_ID + ">0 AND " + Alarm.ENABLED + "=1");
                for (Alarm alarm : relationalAlarms) {
                    recalculateNextInstance(appContext, alarm);
                }
            } catch (Throwable t) {
                SalahErrorHandler.handleSyncError(appContext, t);
            }
        });
    }

    public static void deleteRule(Context context, long ruleId) {
        final Context appContext = context.getApplicationContext();
        AppExecutors.getDiskIO().execute(() -> {
            try {
                LogUtils.i("Deleting RelationalRule from Room database: " + ruleId);
                SalahDatabase.getDatabase(appContext).relationalRuleDao().deleteById(ruleId);
            } catch (Throwable t) {
                LogUtils.e("Error deleting rule " + ruleId, t);
            }
        });
    }

    private static Calendar toCalendar(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        return cal;
    }

    public interface OnRuleSyncListener {
        void onRuleSynced(Alarm alarm);
    }

    private record DndInterval(long start, long end) {
    }
}
