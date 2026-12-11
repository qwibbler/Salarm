/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.provider;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.qwibbler.salarm.utils.LogUtils;

import java.util.Calendar;

/**
 * Helper class for opening the database from multiple providers.  Also provides
 * some common functionality.
 */
class ClockDatabaseHelper extends SQLiteOpenHelper {

    static final String DATABASE_NAME = "alarms.db";
    static final String ALARMS_TABLE_NAME = "alarm_templates";
    static final String INSTANCES_TABLE_NAME = "alarm_instances";
    static final String ALARM_LOG_TABLE_NAME = "alarm_log";
    static final String TAG_LOG_TABLE_NAME = "tag_log";

    private static final int DATABASE_VERSION = 41;
    private static final int MINIMUM_SUPPORTED_VERSION = 15;

    public ClockDatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    private static void createAlarmsTable(SQLiteDatabase db, String alarmsTableName) {
        db.execSQL("CREATE TABLE " + alarmsTableName + " (" +
            ClockContract.AlarmsColumns._ID + " INTEGER PRIMARY KEY," +
            ClockContract.AlarmsColumns.YEAR + " INTEGER NOT NULL, " +
            ClockContract.AlarmsColumns.MONTH + " INTEGER NOT NULL, " +
            ClockContract.AlarmsColumns.DAY + " INTEGER NOT NULL, " +
            ClockContract.AlarmsColumns.HOUR + " INTEGER NOT NULL, " +
            ClockContract.AlarmsColumns.MINUTES + " INTEGER NOT NULL, " +
            ClockContract.AlarmsColumns.DAYS_OF_WEEK + " INTEGER NOT NULL, " +
            ClockContract.AlarmsColumns.ENABLED + " INTEGER NOT NULL, " +
            ClockContract.AlarmsColumns.VIBRATE + " INTEGER NOT NULL, " +
            ClockContract.AlarmsColumns.VIBRATION_PATTERN + " TEXT NOT NULL DEFAULT 'default', " +
            ClockContract.AlarmsColumns.FLASH + " INTEGER NOT NULL, " +
            ClockContract.AlarmsColumns.LABEL + " TEXT NOT NULL, " +
            ClockContract.AlarmsColumns.SYNC_BY_LABEL + " INTEGER NOT NULL, " +
            ClockContract.AlarmsColumns.RINGTONE + " TEXT, " +
            ClockContract.AlarmsColumns.DELETE_AFTER_USE + " INTEGER NOT NULL DEFAULT 0, " +
            ClockContract.AlarmsColumns.AUTO_SILENCE_DURATION + " INTEGER NOT NULL DEFAULT 600, " +
            ClockContract.AlarmsColumns.SNOOZE_DURATION + " INTEGER NOT NULL DEFAULT 10, " +
            ClockContract.AlarmsColumns.MISSED_ALARM_REPEAT_LIMIT + " INTEGER NOT NULL DEFAULT -1, " +
            ClockContract.AlarmsColumns.CRESCENDO_DURATION + " INTEGER NOT NULL DEFAULT 0, " +
            ClockContract.AlarmsColumns.ALARM_VOLUME + " INTEGER NOT NULL DEFAULT 5, " +
            ClockContract.AlarmsColumns.MANUAL_SORT_ORDER + " INTEGER NOT NULL DEFAULT 0, " +
            ClockContract.AlarmsColumns.PAUSE_START_DATE + " INTEGER NOT NULL DEFAULT 0, " +
            ClockContract.AlarmsColumns.PAUSE_END_DATE + " INTEGER NOT NULL DEFAULT 0, " +
            ClockContract.AlarmsColumns.RELATIONAL_RULE_ID + " INTEGER NOT NULL DEFAULT -1, " +
            ClockContract.AlarmsColumns.BACKGROUND_IMAGE + " TEXT NOT NULL DEFAULT '', " +
            ClockContract.AlarmsColumns.BLUR_INTENSITY + " INTEGER NOT NULL DEFAULT 0, " +
            ClockContract.AlarmsColumns.TAGS + " TEXT NOT NULL DEFAULT '', " +
            ClockContract.AlarmsColumns.DISMISS_AFTER + " INTEGER NOT NULL DEFAULT 0, " +
            ClockContract.AlarmsColumns.TIMEZONE_ID + " TEXT);");

        LogUtils.i("Alarms Table created");
    }

    private static void createInstanceTable(SQLiteDatabase db, String instanceTableName) {
        db.execSQL("CREATE TABLE " + instanceTableName + " (" +
            ClockContract.InstancesColumns._ID + " INTEGER PRIMARY KEY," +
            ClockContract.InstancesColumns.YEAR + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.MONTH + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.DAY + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.HOUR + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.MINUTES + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.VIBRATE + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.VIBRATION_PATTERN + " TEXT NOT NULL DEFAULT 'default', " +
            ClockContract.InstancesColumns.FLASH + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.LABEL + " TEXT NOT NULL, " +
            ClockContract.InstancesColumns.SYNC_BY_LABEL + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.RINGTONE + " TEXT, " +
            ClockContract.InstancesColumns.ALARM_STATE + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.AUTO_SILENCE_DURATION + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.SNOOZE_DURATION + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.MISSED_ALARM_REPEAT_COUNT + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.MISSED_ALARM_REPEAT_LIMIT + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.CRESCENDO_DURATION + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.ALARM_VOLUME + " INTEGER NOT NULL, " +
            ClockContract.InstancesColumns.RELATIONAL_RULE_ID + " INTEGER NOT NULL DEFAULT -1, " +
            ClockContract.InstancesColumns.DISMISS_AFTER + " INTEGER NOT NULL DEFAULT 0, " +
            ClockContract.InstancesColumns.INITIAL_ALARM_TIME + " INTEGER NOT NULL DEFAULT 0, " +
            ClockContract.InstancesColumns.TIMEZONE_ID + " TEXT, " +
            ClockContract.InstancesColumns.ALARM_ID + " INTEGER REFERENCES " +
            ALARMS_TABLE_NAME + "(" + ClockContract.AlarmsColumns._ID + ") " +
            "ON UPDATE CASCADE ON DELETE CASCADE);");

        LogUtils.i("Instance table created");
    }

    private static void createAlarmLogTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + ClockDatabaseHelper.ALARM_LOG_TABLE_NAME + " (" +
            ClockContract.AlarmLogColumns._ID + " INTEGER PRIMARY KEY," +
            ClockContract.AlarmLogColumns.ALARM_ID + " INTEGER NOT NULL, " +
            ClockContract.AlarmLogColumns.INSTANCE_ID + " INTEGER NOT NULL, " +
            ClockContract.AlarmLogColumns.LABEL + " TEXT NOT NULL, " +
            ClockContract.AlarmLogColumns.FIRED_TIME + " INTEGER NOT NULL, " +
            ClockContract.AlarmLogColumns.EVENT_TIME + " INTEGER NOT NULL, " +
            ClockContract.AlarmLogColumns.STATE + " INTEGER NOT NULL, " +
            ClockContract.AlarmLogColumns.EVENT_TYPE + " INTEGER NOT NULL, " +
            ClockContract.AlarmLogColumns.SNOOZE_COUNT + " INTEGER NOT NULL, " +
            ClockContract.AlarmLogColumns.EXTRA_INFO + " INTEGER NOT NULL DEFAULT 0, " +
            ClockContract.AlarmLogColumns.ALARM_VOLUME + " INTEGER, " +
            ClockContract.AlarmLogColumns.ALARM_VOLUME_MAX + " INTEGER, " +
            ClockContract.AlarmLogColumns.ALARM_VOLUME_PERCENT + " INTEGER, " +
            ClockContract.AlarmLogColumns.RINGER_MODE + " INTEGER, " +
            ClockContract.AlarmLogColumns.DND_ENABLED + " INTEGER, " +
            ClockContract.AlarmLogColumns.DND_ALLOWS_ALARMS + " INTEGER, " +
            ClockContract.AlarmLogColumns.TRIGGER_RECEIVED + " INTEGER, " +
            ClockContract.AlarmLogColumns.PLAYBACK_STARTED + " INTEGER, " +
            ClockContract.AlarmLogColumns.PLAYBACK_STOPPED_AT + " INTEGER, " +
            ClockContract.AlarmLogColumns.PLAYBACK_ERROR + " TEXT, " +
            ClockContract.AlarmLogColumns.PLAYBACK_STATUS + " TEXT);");

        LogUtils.i("Alarm log table created");
    }

    private static void createTagLogTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + ClockDatabaseHelper.TAG_LOG_TABLE_NAME + " (" +
            ClockContract.TagLogColumns._ID + " INTEGER PRIMARY KEY AUTOINCREMENT," +
            ClockContract.TagLogColumns.TAG_NAME + " TEXT NOT NULL, " +
            ClockContract.TagLogColumns.EVENT_TYPE + " INTEGER NOT NULL, " +
            ClockContract.TagLogColumns.EVENT_TIME + " INTEGER NOT NULL);");

        LogUtils.i("Tag log table created");
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createAlarmsTable(db, ALARMS_TABLE_NAME);
        createInstanceTable(db, INSTANCES_TABLE_NAME);
        createAlarmLogTable(db);
        createTagLogTable(db);
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        createTagLogTable(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int currentVersion) {
        if (oldVersion < MINIMUM_SUPPORTED_VERSION) {
            throw new IllegalStateException(
                "Database version too old (" + oldVersion + "). Minimum supported version is " + MINIMUM_SUPPORTED_VERSION + "."
            );
        }

        LogUtils.v("Upgrading alarms database from version %d to %d", oldVersion, currentVersion);

        // Add the ability to set an alarm on a specific date
        if (oldVersion < 16) {
            int year = Calendar.getInstance().get(Calendar.YEAR);
            int month = Calendar.getInstance().get(Calendar.MONTH);
            int day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH);

            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN year INTEGER NOT NULL DEFAULT 0;");
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN month INTEGER NOT NULL DEFAULT 0;");
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN day INTEGER NOT NULL DEFAULT 0;");

            db.execSQL("UPDATE " + ALARMS_TABLE_NAME + " SET year = " + year + ", month = " + month + ", day = " + day + ";");

            LogUtils.i("Added jear, month and day columns to alarm table for version 16 upgrade.");
        }

        // Add the ability to set the volume crescendo duration per alarm
        if (oldVersion < 17) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN crescendoDuration" + " INTEGER NOT NULL DEFAULT 0;");
            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN crescendoDuration" + " INTEGER NOT NULL DEFAULT 0;");

            LogUtils.i("Added crescendoDuration column for version 17 upgrade.");
        }

        // Add the ability to set the snooze duration per alarm
        if (oldVersion < 18) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN snoozeDuration" + " INTEGER NOT NULL DEFAULT 10;");
            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN snoozeDuration" + " INTEGER NOT NULL DEFAULT 10;");

            LogUtils.i("Added snoozeDuration column for version 18 upgrade.");
        }

        // Add the ability to set the auto silence duration per alarm
        if (oldVersion < 19) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN autoSilenceDuration" + " INTEGER NOT NULL DEFAULT 10;");
            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN autoSilenceDuration" + " INTEGER NOT NULL DEFAULT 10;");

            LogUtils.i("Added autoSilenceDuration column for version 19 upgrade.");
        }

        // Add the ability to set the alarm volume per alarm
        if (oldVersion < 20) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN alarmVolume" + " INTEGER NOT NULL DEFAULT 11;");
            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN alarmVolume" + " INTEGER NOT NULL DEFAULT 11;");

            LogUtils.i("Added alarmVolume column for version 20 upgrade.");
        }

        // Remove "Dismiss alarm when ringtone ends", "Alarm snooze action" and "Increasing volume"
        if (oldVersion < 21) {
            LogUtils.i("Copying alarms to temporary table");
            final String TEMP_ALARMS_TABLE_NAME = ALARMS_TABLE_NAME + "_temp";
            final String TEMP_INSTANCES_TABLE_NAME = INSTANCES_TABLE_NAME + "_temp";
            createAlarmsTable(db, TEMP_ALARMS_TABLE_NAME);
            createInstanceTable(db, TEMP_INSTANCES_TABLE_NAME);
            final String[] OLD_TABLE_COLUMNS = {
                ClockContract.AlarmsColumns._ID,
                ClockContract.AlarmsColumns.YEAR,
                ClockContract.AlarmsColumns.MONTH,
                ClockContract.AlarmsColumns.DAY,
                ClockContract.AlarmsColumns.HOUR,
                ClockContract.AlarmsColumns.MINUTES,
                ClockContract.AlarmsColumns.DAYS_OF_WEEK,
                ClockContract.AlarmsColumns.ENABLED,
                ClockContract.AlarmsColumns.VIBRATE,
                ClockContract.AlarmsColumns.FLASH,
                ClockContract.AlarmsColumns.LABEL,
                ClockContract.AlarmsColumns.RINGTONE,
                ClockContract.AlarmsColumns.DELETE_AFTER_USE,
                ClockContract.AlarmsColumns.AUTO_SILENCE_DURATION,
                ClockContract.AlarmsColumns.SNOOZE_DURATION,
                ClockContract.AlarmsColumns.CRESCENDO_DURATION,
                ClockContract.AlarmsColumns.ALARM_VOLUME
            };

            try (Cursor cursor = db.query(ALARMS_TABLE_NAME, OLD_TABLE_COLUMNS,
                null, null, null, null, null)) {
                final Calendar currentTime = Calendar.getInstance();
                while (cursor.moveToNext()) {
                    final Alarm alarm = new Alarm(cursor);
                    // Save new version of alarm and create alarm instance for it
                    db.insert(TEMP_ALARMS_TABLE_NAME, null, alarm.createContentValues());
                    if (alarm.enabled) {
                        AlarmInstance newInstance = alarm.createInstanceAfter(currentTime);
                        db.insert(TEMP_INSTANCES_TABLE_NAME, null,
                            newInstance.createContentValues());
                    }
                }
            }
            db.execSQL("DROP TABLE IF EXISTS " + ALARMS_TABLE_NAME + ";");
            db.execSQL("DROP TABLE IF EXISTS " + INSTANCES_TABLE_NAME + ";");
            db.execSQL("ALTER TABLE " + TEMP_ALARMS_TABLE_NAME + " RENAME TO " + ALARMS_TABLE_NAME + ";");
            db.execSQL("ALTER TABLE " + TEMP_INSTANCES_TABLE_NAME + " RENAME TO " + INSTANCES_TABLE_NAME + ";");

            LogUtils.i("dismissAlarmWhenRingtoneEnds, alarmSnoozeActions and increasingVolume " +
                "columns removed for version 21 upgrade.");
        }

        if (oldVersion < 22) {
            // Convert the auto silence duration into seconds
            db.execSQL("UPDATE " + ALARMS_TABLE_NAME +
                " SET " + ClockContract.AlarmsColumns.AUTO_SILENCE_DURATION +
                " = " + ClockContract.AlarmsColumns.AUTO_SILENCE_DURATION + " * 60 " +
                "WHERE " + ClockContract.AlarmsColumns.AUTO_SILENCE_DURATION + " > 0");

            db.execSQL("UPDATE " + INSTANCES_TABLE_NAME +
                " SET " + ClockContract.InstancesColumns.AUTO_SILENCE_DURATION +
                " = " + ClockContract.InstancesColumns.AUTO_SILENCE_DURATION + " * 60 " +
                "WHERE " + ClockContract.InstancesColumns.AUTO_SILENCE_DURATION + " > 0");

            // Add columns related to the “Repeat missed alarms” feature
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmsColumns.MISSED_ALARM_REPEAT_LIMIT
                + " INTEGER NOT NULL DEFAULT -1;");

            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME
                + " ADD COLUMN " + ClockContract.InstancesColumns.MISSED_ALARM_REPEAT_COUNT
                + " INTEGER NOT NULL DEFAULT 0;");

            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME
                + " ADD COLUMN " + ClockContract.InstancesColumns.MISSED_ALARM_REPEAT_LIMIT
                + " INTEGER NOT NULL DEFAULT -1;");

            LogUtils.i("Migrating autoSilenceDuration values from minutes to seconds and " +
                "added missed_alarm_repeat_count + missed_alarm_repeat_limit columns for version 22 upgrade.");
        }

        if (oldVersion < 23) {
            // Add columns related to the "Vibration pattern" feature
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmsColumns.VIBRATION_PATTERN
                + " TEXT NOT NULL DEFAULT 'default';");

            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME
                + " ADD COLUMN " + ClockContract.InstancesColumns.VIBRATION_PATTERN
                + " TEXT NOT NULL DEFAULT 'default';");

            LogUtils.i("vibrationPattern column added for version 23 upgrade.");
        }

        if (oldVersion < 24) {
            // Add columns related to the "synchronization of alarms by label" feature
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmsColumns.SYNC_BY_LABEL
                + " INTEGER NOT NULL DEFAULT 0;");

            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME
                + " ADD COLUMN " + ClockContract.InstancesColumns.SYNC_BY_LABEL
                + " INTEGER NOT NULL DEFAULT 0;");

            LogUtils.i("syncByLabel column added for version 24 upgrade.");
        }

        if (oldVersion < 25) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmsColumns.MANUAL_SORT_ORDER
                + " INTEGER NOT NULL DEFAULT 0;");

            LogUtils.i("manualSortOrder column added for version 25 upgrade.");
        }

        if (oldVersion < 26) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.PAUSE_START_DATE
                + " INTEGER NOT NULL DEFAULT 0;");

            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.PAUSE_END_DATE
                + " INTEGER NOT NULL DEFAULT 0;");

            LogUtils.i("pauseStartDate and pauseEndDate columns added for version 26 upgrade.");
        }

        if (oldVersion < 27) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.RELATIONAL_RULE_ID
                    + " INTEGER NOT NULL DEFAULT -1;");

            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.BACKGROUND_IMAGE
                + " TEXT NOT NULL DEFAULT '';");

            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.BLUR_INTENSITY
                + " INTEGER NOT NULL DEFAULT 0;");

            LogUtils.i("relational_rule_id, backgroundImage and blurIntensity columns added for version 27 upgrade.");
        }

        if (oldVersion < 28) {
            // Safety check for users already on version 27 of either branch
            if (columnMissing(db, ALARMS_TABLE_NAME, ClockContract.AlarmsColumns.RELATIONAL_RULE_ID)) {
                db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.RELATIONAL_RULE_ID
                        + " INTEGER NOT NULL DEFAULT -1;");
            }
            if (columnMissing(db, ALARMS_TABLE_NAME, ClockContract.AlarmsColumns.BACKGROUND_IMAGE)) {
                db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.BACKGROUND_IMAGE
                        + " TEXT NOT NULL DEFAULT '';");
            }
            if (columnMissing(db, ALARMS_TABLE_NAME, ClockContract.AlarmsColumns.BLUR_INTENSITY)) {
                db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.BLUR_INTENSITY
                        + " INTEGER NOT NULL DEFAULT 0;");
            }
            LogUtils.i("Ensured all version 27/28 columns (Salah + Upstream) exist.");
        }

        if (oldVersion < 30) {
            if (columnMissing(db, INSTANCES_TABLE_NAME, ClockContract.InstancesColumns.RELATIONAL_RULE_ID)) {
                db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN " + ClockContract.InstancesColumns.RELATIONAL_RULE_ID
                        + " INTEGER NOT NULL DEFAULT -1;");
            }

            LogUtils.i("relational_rule_id column added to instances table for version 30 upgrade.");
        }

        if (oldVersion < 31) {
            // Ensure relational_rule_id exists in instances table
            if (columnMissing(db, INSTANCES_TABLE_NAME, ClockContract.InstancesColumns.RELATIONAL_RULE_ID)) {
                db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN " + ClockContract.InstancesColumns.RELATIONAL_RULE_ID
                        + " INTEGER NOT NULL DEFAULT -1;");
            }
            LogUtils.i("Ensured relational_rule_id column exists for version 31 upgrade.");
        }

        if (oldVersion < 32) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.DISMISS_AFTER
                + " INTEGER NOT NULL DEFAULT 0;");
            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN " + ClockContract.InstancesColumns.DISMISS_AFTER
                + " INTEGER NOT NULL DEFAULT 0;");
            LogUtils.i("dismissAfter column added for version 32 upgrade.");
        }

        if (oldVersion < 33) {
            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN " + ClockContract.InstancesColumns.INITIAL_ALARM_TIME
                + " INTEGER NOT NULL DEFAULT 0;");
            LogUtils.i("initialAlarmTime column added for version 33 upgrade.");
        }

        if (oldVersion < 34) {
            createAlarmLogTable(db);
            LogUtils.i("Alarm log table added for version 34 upgrade.");
        }

        if (oldVersion < 35) {
            // Re-create the alarm log table with new columns if it was already created in v34
            db.execSQL("DROP TABLE IF EXISTS " + ALARM_LOG_TABLE_NAME + ";");
            createAlarmLogTable(db);
            LogUtils.i("Alarm log table re-created for version 35 upgrade.");
        }

        if (oldVersion < 36) {
            // Safety check for missing columns in alarm_templates and alarm_instances
            if (columnMissing(db, ALARMS_TABLE_NAME, ClockContract.AlarmsColumns.DISMISS_AFTER)) {
                db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.DISMISS_AFTER
                        + " INTEGER NOT NULL DEFAULT 0;");
            }
            if (columnMissing(db, INSTANCES_TABLE_NAME, ClockContract.InstancesColumns.DISMISS_AFTER)) {
                db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN " + ClockContract.InstancesColumns.DISMISS_AFTER
                        + " INTEGER NOT NULL DEFAULT 0;");
            }
            if (columnMissing(db, INSTANCES_TABLE_NAME, ClockContract.InstancesColumns.INITIAL_ALARM_TIME)) {
                db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN " + ClockContract.InstancesColumns.INITIAL_ALARM_TIME
                        + " INTEGER NOT NULL DEFAULT 0;");
            }
            LogUtils.i("Ensured dismissAfter and initialAlarmTime columns exist for version 36 upgrade.");
        }

        if (oldVersion < 37) {
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.EXTRA_INFO)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.EXTRA_INFO
                        + " INTEGER NOT NULL DEFAULT 0;");
            }
            LogUtils.i("Added extra_info column to alarm log for version 37 upgrade.");
        }

        if (oldVersion < 38) {
            // Drop tables if they exist from a failed v38 attempt
            db.execSQL("DROP TABLE IF EXISTS tags;");
            db.execSQL("DROP TABLE IF EXISTS alarm_tags;");
        }

        if (oldVersion < 39) {
            if (columnMissing(db, ALARMS_TABLE_NAME, ClockContract.AlarmsColumns.TAGS)) {
                db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.TAGS
                        + " TEXT NOT NULL DEFAULT '';");
            }
            LogUtils.i("Added tags column to alarms table for version 39 upgrade.");
        }

        if (oldVersion < 40) {
            if (columnMissing(db, ALARMS_TABLE_NAME, ClockContract.AlarmsColumns.TIMEZONE_ID)) {
                db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.TIMEZONE_ID
                        + " TEXT;");
            }
            if (columnMissing(db, INSTANCES_TABLE_NAME, ClockContract.InstancesColumns.TIMEZONE_ID)) {
                db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN " + ClockContract.InstancesColumns.TIMEZONE_ID
                        + " TEXT;");
            }
            LogUtils.i("Added timezone_id column to alarms and instances tables for version 40 upgrade.");
        }

        if (oldVersion < 41) {
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.ALARM_VOLUME)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.ALARM_VOLUME + " INTEGER;");
            }
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.ALARM_VOLUME_MAX)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.ALARM_VOLUME_MAX + " INTEGER;");
            }
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.ALARM_VOLUME_PERCENT)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.ALARM_VOLUME_PERCENT + " INTEGER;");
            }
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.RINGER_MODE)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.RINGER_MODE + " INTEGER;");
            }
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.DND_ENABLED)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.DND_ENABLED + " INTEGER;");
            }
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.DND_ALLOWS_ALARMS)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.DND_ALLOWS_ALARMS + " INTEGER;");
            }
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.TRIGGER_RECEIVED)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.TRIGGER_RECEIVED + " INTEGER;");
            }
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.PLAYBACK_STARTED)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.PLAYBACK_STARTED + " INTEGER;");
            }
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.PLAYBACK_STOPPED_AT)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.PLAYBACK_STOPPED_AT + " INTEGER;");
            }
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.PLAYBACK_ERROR)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.PLAYBACK_ERROR + " TEXT;");
            }
            if (columnMissing(db, ALARM_LOG_TABLE_NAME, ClockContract.AlarmLogColumns.PLAYBACK_STATUS)) {
                db.execSQL("ALTER TABLE " + ALARM_LOG_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmLogColumns.PLAYBACK_STATUS + " TEXT;");
            }
            LogUtils.i("Added diagnostic columns to alarm log for version 41 upgrade.");
        }
    }

    private static boolean columnMissing(SQLiteDatabase db, String table, String column) {
        try (Cursor cursor = db.rawQuery("PRAGMA table_info(" + table + ")", null)) {
            while (cursor.moveToNext()) {
                String name = cursor.getString(cursor.getColumnIndexOrThrow("name"));
                if (column.equalsIgnoreCase(name)) {
                    return false;
                }
            }
        }
        return true;
    }

    long fixAlarmInsert(ContentValues values) {
        // Why are we doing this? Is this not a programming bug if we try to
        // insert an already used id?
        final SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        long rowId;
        try {
            // Check if we are trying to re-use an existing id.
            final Object value = values.get(ClockContract.AlarmsColumns._ID);
            if (value != null) {
                long id = (Long) value;
                if (id > -1) {
                    final String[] columns = {ClockContract.AlarmsColumns._ID};
                    final String selection = ClockContract.AlarmsColumns._ID + " = ?";
                    final String[] selectionArgs = {String.valueOf(id)};
                    try (Cursor cursor = db.query(ALARMS_TABLE_NAME, columns, selection, selectionArgs, null, null, null)) {
                        if (cursor.moveToFirst()) {
                            // Record exists. Remove the id so sqlite can generate a new one.
                            values.putNull(ClockContract.AlarmsColumns._ID);
                        }
                    }
                }
            }

            rowId = db.insert(ALARMS_TABLE_NAME, ClockContract.AlarmsColumns.RINGTONE, values);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        if (rowId < 0) {
            throw new SQLException("Failed to insert row");
        }
        LogUtils.v("Added alarm rowId = " + rowId);

        return rowId;
    }
}
