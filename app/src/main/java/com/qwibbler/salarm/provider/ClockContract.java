/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.provider;

import android.net.Uri;
import android.provider.BaseColumns;

import com.qwibbler.salarm.BuildConfig;
import com.qwibbler.salarm.data.Weekdays;

/**
 * <p>
 * The contract between the clock provider and desk clock. Contains
 * definitions for the supported URIs and data columns.
 * </p>
 * <h3>Overview</h3>
 * <p>
 * ClockContract defines the data model of clock related information.
 * This data is stored in a number of tables:
 * </p>
 * <ul>
 * <li>The {@link AlarmsColumns} table holds the user created alarms</li>
 * <li>The {@link InstancesColumns} table holds the current state of each
 * alarm in the AlarmsColumn table.
 * </li>
 * </ul>
 */
public final class ClockContract {

    /**
     * This authority is used for writing to or querying from the clock
     * provider.
     */
    public static final String AUTHORITY = BuildConfig.APPLICATION_ID;

    /**
     * This utility class cannot be instantiated
     */
    private ClockContract() {
    }

    /**
     * Constants for tables with AlarmSettings.
     */
    private interface AlarmSettingColumns extends BaseColumns {

        /**
         * True if alarm should vibrate
         * <p>Type: BOOLEAN</p>
         */
        String VIBRATE = "vibrate";

        /**
         * Alarm vibration pattern.
         *
         * <p>Type: STRING</p>
         */
        String VIBRATION_PATTERN = "vibrationPattern";

        /**
         * True if flash should turn on
         * <p>Type: BOOLEAN</p>
         */
        String FLASH = "flash";

        /**
         * Alarm label.
         *
         * <p>Type: STRING</p>
         */
        String LABEL = "label";

        /**
         * True if alarms sharing the same label should be enabled or disabled together.
         *
         * <p>Type: BOOLEAN</p>
         */
        String SYNC_BY_LABEL = "syncByLabel";

        /**
         * Audio alert to play when alarm triggers. Null entry
         * means use system default and entry that equal
         * Uri.EMPTY.toString() means no ringtone.
         *
         * <p>Type: STRING</p>
         */
        String RINGTONE = "ringtone";

        /**
         * Alarm auto silence duration.
         * <p>Type: INTEGER</p>
         */
        String AUTO_SILENCE_DURATION = "autoSilenceDuration";

        /**
         * Alarm snooze duration.
         * <p>Type: INTEGER</p>
         */
        String SNOOZE_DURATION = "snoozeDuration";

        /**
         * Missed alarm repeat limit
         * <p>Type: INTEGER</p>
         */
        String MISSED_ALARM_REPEAT_LIMIT = "missed_alarm_repeat_limit";

        /**
         * Alarm crescendo duration.
         * <p>Type: INTEGER</p>
         */
        String CRESCENDO_DURATION = "crescendoDuration";

        /**
         * Alarm crescendo duration.
         * <p>Type: INTEGER</p>
         */
        String ALARM_VOLUME = "alarmVolume";

        /**
         * Manuel sort order.
         * <p>Type: INTEGER</p>
         */
        String MANUAL_SORT_ORDER = "manualSortOrder";

        /**
         * Start of the pause.
         * <p>Type: LONG</p>
         */
        String PAUSE_START_DATE = "pauseStartDate";

        /**
         * End of the pause.
         * <p>Type: LONG</p>
         */
        String PAUSE_END_DATE = "pauseEndDate";

        /**
         * The alarm background image
         * Type: STRING
         */
        String BACKGROUND_IMAGE = "backgroundImage";

        /**
         * The blur intensity of the alarm background image
         * Type: INTEGER
         */
        String BLUR_INTENSITY = "blurIntensity";

        /**
         * Alarm dismiss after duration or snooze count.
         * <p>Type: INTEGER</p>
         */
        String DISMISS_AFTER = "dismissAfter";

        /**
         * The initial trigger time of the alarm instance.
         * <p>Type: LONG</p>
         */
        String INITIAL_ALARM_TIME = "initialAlarmTime";

        /**
         * Alarm tags stored as a comma-separated string.
         * <p>Type: STRING</p>
         */
        String TAGS = "tags";
    }

    /**
     * Constants for the Alarms table, which contains the user created alarms.
     */
    public interface AlarmsColumns extends AlarmSettingColumns, BaseColumns {

        /**
         * The content:// style URL for this table.
         */
        Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/alarms");

        /**
         * The content:// style URL for the alarms with instance tables, which is used to get the
         * next firing instance and the current state of an alarm.
         */
        Uri ALARMS_WITH_INSTANCES_URI = Uri.parse("content://" + AUTHORITY + "/alarms_with_instances");

        /**
         * Alarm year.
         *
         * <p>Type: INTEGER</p>
         */
        String YEAR = "year";

        /**
         * Alarm month in year.
         *
         * <p>Type: INTEGER</p>
         */
        String MONTH = "month";

        /**
         * Alarm day in month.
         *
         * <p>Type: INTEGER</p>
         */
        String DAY = "day";

        /**
         * Hour in 24-hour localtime 0 - 23.
         * <p>Type: INTEGER</p>
         */
        String HOUR = "hour";

        /**
         * Minutes in localtime 0 - 59.
         * <p>Type: INTEGER</p>
         */
        String MINUTES = "minutes";

        /**
         * Days of the week encoded as a bit set.
         * <p>Type: INTEGER</p>
         * <p>
         * {@link Weekdays}
         */
        String DAYS_OF_WEEK = "daysofweek";

        /**
         * True if alarm is active.
         * <p>Type: BOOLEAN</p>
         */
        String ENABLED = "enabled";

        /**
         * Determine if alarm is deleted after it has been used.
         * <p>Type: INTEGER</p>
         */
        String DELETE_AFTER_USE = "delete_after_use";

        /**
         * Foreign key to relational rule table (Room).
         * <p>Type: INTEGER (long)</p>
         */
        String RELATIONAL_RULE_ID = "relational_rule_id";

        /**
         * Optional locked timezone ID (e.g. "Asia/Tokyo") for international alarms.
         * <p>Type: TEXT</p>
         */
        String TIMEZONE_ID = "timezone_id";
    }

    /**
     * Constants for the Instance table, which contains the state of each alarm.
     */
    public interface InstancesColumns extends AlarmSettingColumns, BaseColumns {

        /**
         * The content:// style URL for this table.
         */
        Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/instances");

        /**
         * Alarm state when to show no notification.
         * <p>
         * Can transitions to:
         * NOTIFICATION_STATE
         */
        int SILENT_STATE = 0;

        /**
         * Alarm state to show alarm notification.
         * <p>
         * Can transitions to:
         * DISMISSED_STATE
         * FIRED_STATE
         */
        int NOTIFICATION_STATE = 1;

        /**
         * Alarm state when alarm is in snooze.
         * <p>
         * Can transitions to:
         * DISMISSED_STATE
         * FIRED_STATE
         */
        int SNOOZE_STATE = 2;

        /**
         * Alarm state when alarm is being fired.
         * <p>
         * Can transitions to:
         * DISMISSED_STATE
         * SNOOZED_STATE
         * MISSED_STATE
         */
        int FIRED_STATE = 3;

        /**
         * Alarm state when alarm has been missed.
         * <p>
         * Can transitions to:
         * DISMISSED_STATE
         */
        int MISSED_STATE = 4;

        /**
         * Alarm state when alarm is done.
         */
        int DISMISSED_STATE = 5;

        /**
         * Alarm state when alarm has been dismissed before its intended firing time.
         */
        int PREDISMISSED_STATE = 6;

        /**
         * Alarm year.
         *
         * <p>Type: INTEGER</p>
         */
        String YEAR = "year";

        /**
         * Alarm month in year.
         *
         * <p>Type: INTEGER</p>
         */
        String MONTH = "month";

        /**
         * Alarm day in month.
         *
         * <p>Type: INTEGER</p>
         */
        String DAY = "day";

        /**
         * Alarm hour in 24-hour localtime 0 - 23.
         * <p>Type: INTEGER</p>
         */
        String HOUR = "hour";

        /**
         * Alarm minutes in localtime 0 - 59
         * <p>Type: INTEGER</p>
         */
        String MINUTES = "minutes";

        /**
         * Foreign key to Alarms table
         * <p>Type: INTEGER (long)</p>
         */
        String ALARM_ID = "alarm_id";

        /**
         * Alarm state
         * <p>Type: INTEGER</p>
         */
        String ALARM_STATE = "alarm_state";

        /**
         * Missed alarm repeat count
         * <p>Type: INTEGER</p>
         */
        String MISSED_ALARM_REPEAT_COUNT = "missed_alarm_repeat_count";

        /**
         * Foreign key to relational rule table (Room).
         * <p>Type: INTEGER (long)</p>
         */
        String RELATIONAL_RULE_ID = "relational_rule_id";

        /**
         * Optional locked timezone ID (e.g. "Asia/Tokyo") for international alarms.
         * <p>Type: TEXT</p>
         */
        String TIMEZONE_ID = "timezone_id";
    }

    /**
     * Constants for the alarm log table.
     */
    public interface AlarmLogColumns extends BaseColumns {
        /**
         * The content:// style URL for this table.
         */
        Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/alarm_log");

        /**
         * Alarm label.
         * <p>Type: TEXT</p>
         */
        String LABEL = "label";

        /**
         * Time the alarm was fired (original time).
         * <p>Type: LONG</p>
         */
        String FIRED_TIME = "fired_time";

        /**
         * Time the alarm was dismissed or missed.
         * <p>Type: LONG</p>
         */
        String EVENT_TIME = "event_time";

        /**
         * Final state of the alarm (Dismissed or Missed).
         * <p>Type: INTEGER</p>
         */
        String STATE = "state";

        /**
         * Number of times the alarm was snoozed.
         * <p>Type: INTEGER</p>
         */
        String SNOOZE_COUNT = "snooze_count";

        /**
         * Alarm ID from the alarms table.
         * <p>Type: LONG</p>
         */
        String ALARM_ID = "alarm_id";

        /**
         * Alarm instance ID.
         * <p>Type: LONG</p>
         */
        String INSTANCE_ID = "instance_id";

        /**
         * Event type (Fired, Snoozed, etc.).
         * <p>Type: INTEGER</p>
         */
        String EVENT_TYPE = "event_type";

        // Event types
        int EVENT_FIRED = 1;
        int EVENT_SNOOZED = 2;
        int EVENT_DISMISSED = 3;
        int EVENT_MISSED = 4;
        int EVENT_TIMED_OUT = 5;
        /**
         * Extra info for the event (e.g., snoozed until time).
         * <p>Type: LONG</p>
         */
        String EXTRA_INFO = "extra_info";

        /**
         * Raw stream volume for STREAM_ALARM.
         * <p>Type: INTEGER</p>
         */
        String ALARM_VOLUME = "alarm_volume";

        /**
         * Max stream volume for STREAM_ALARM.
         * <p>Type: INTEGER</p>
         */
        String ALARM_VOLUME_MAX = "alarm_volume_max";

        /**
         * Alarm volume percentage (0-100).
         * <p>Type: INTEGER</p>
         */
        String ALARM_VOLUME_PERCENT = "alarm_volume_percent";

        /**
         * Ringer mode (NORMAL=2, VIBRATE=1, SILENT=0).
         * <p>Type: INTEGER</p>
         */
        String RINGER_MODE = "ringer_mode";

        /**
         * Whether DND is enabled (1=true, 0=false, null=unknown).
         * <p>Type: INTEGER</p>
         */
        String DND_ENABLED = "dnd_enabled";

        /**
         * Whether DND policy allows alarms (1=true, 0=false, null=unknown).
         * <p>Type: INTEGER</p>
         */
        String DND_ALLOWS_ALARMS = "dnd_allows_alarms";

        /**
         * Whether trigger was received (1=true, 0=false).
         * <p>Type: INTEGER</p>
         */
        String TRIGGER_RECEIVED = "trigger_received";

        /**
         * Whether playback started (1=true, 0=false).
         * <p>Type: INTEGER</p>
         */
        String PLAYBACK_STARTED = "playback_started";

        /**
         * Playback stop timestamp in milliseconds.
         * <p>Type: LONG</p>
         */
        String PLAYBACK_STOPPED_AT = "playback_stopped_at";

        /**
         * Playback error message, if any.
         * <p>Type: TEXT</p>
         */
        String PLAYBACK_ERROR = "playback_error";

        /**
         * Playback status (PLAYED, FAILED, NOT_STARTED, UNKNOWN).
         * <p>Type: TEXT</p>
         */
        String PLAYBACK_STATUS = "playback_status";
    }

    /**
     * Constants for the tag log table.
     */
    public interface TagLogColumns extends BaseColumns {
        /**
         * The content:// style URL for this table.
         */
        Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/tag_log");

        /**
         * Tag name.
         * <p>Type: TEXT</p>
         */
        String TAG_NAME = "tag_name";

        /**
         * Event type (0 for OFF, 1 for ON).
         * <p>Type: INTEGER</p>
         */
        String EVENT_TYPE = "event_type";

        /**
         * Time the state changed.
         * <p>Type: LONG</p>
         */
        String EVENT_TIME = "event_time";

        int EVENT_SWITCHED_OFF = 0;
        int EVENT_SWITCHED_ON = 1;
    }
}
