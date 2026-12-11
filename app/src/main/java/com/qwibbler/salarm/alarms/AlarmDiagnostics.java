/*
 * Copyright (C) 2026 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.alarms;

import android.app.NotificationManager;
import android.content.ContentValues;
import android.content.Context;
import android.media.AudioManager;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.qwibbler.salarm.provider.AlarmInstance;
import com.qwibbler.salarm.provider.ClockContract.AlarmLogColumns;
import com.qwibbler.salarm.utils.LogUtils;

/**
 * Diagnostic utility for capturing audio state and tracking alarm playback status.
 */
public final class AlarmDiagnostics {

    public static final String STATUS_PLAYED = "PLAYED";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_NOT_STARTED = "NOT_STARTED";
    public static final String STATUS_UNKNOWN = "UNKNOWN";

    private AlarmDiagnostics() {    }

    public static class AudioState {
        @Nullable public final Integer volume;
        @Nullable public final Integer volumeMax;
        @Nullable public final Integer volumePercent;
        @Nullable public final Integer ringerMode;
        @Nullable public final Boolean dndEnabled;
        @Nullable public final Boolean dndAllowsAlarms;

        public AudioState(@Nullable Integer volume, @Nullable Integer volumeMax, @Nullable Integer volumePercent,
                          @Nullable Integer ringerMode, @Nullable Boolean dndEnabled, @Nullable Boolean dndAllowsAlarms) {
            this.volume = volume;
            this.volumeMax = volumeMax;
            this.volumePercent = volumePercent;
            this.ringerMode = ringerMode;
            this.dndEnabled = dndEnabled;
            this.dndAllowsAlarms = dndAllowsAlarms;
        }
    }

    /**
     * Captures the current device audio state (volume, ringer mode, DND status).
     */
    @NonNull
    public static AudioState captureAudioState(@Nullable Context context) {
        if (context == null) {
            return new AudioState(null, null, null, null, null, null);
        }

        Integer vol = null;
        Integer volMax = null;
        Integer volPercent = null;
        Integer ringerMode = null;
        Boolean dndEnabled = null;
        Boolean dndAllowsAlarms = null;

        try {
            AudioManager audioManager = context.getSystemService(AudioManager.class);
            if (audioManager != null) {
                int currentVol = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                vol = currentVol;
                volMax = maxVol;
                if (maxVol > 0) {
                    volPercent = Math.round((currentVol * 100.0f) / maxVol);
                } else {
                    volPercent = 0;
                }
                ringerMode = audioManager.getRingerMode();
            }
        } catch (Exception e) {
            LogUtils.e("AlarmDiagnostics: Failed to read AudioManager state", e);
        }

        try {
            NotificationManager nm = context.getSystemService(NotificationManager.class);
            if (nm != null) {
                int filter = nm.getCurrentInterruptionFilter();
                if (filter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                    dndEnabled = false;
                    dndAllowsAlarms = true;
                } else if (filter == NotificationManager.INTERRUPTION_FILTER_NONE) {
                    dndEnabled = true;
                    dndAllowsAlarms = false;
                } else if (filter == NotificationManager.INTERRUPTION_FILTER_ALARMS) {
                    dndEnabled = true;
                    if (nm.isNotificationPolicyAccessGranted()) {
                        dndAllowsAlarms = true;
                    } else {
                        dndAllowsAlarms = null;
                    }
                } else if (filter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                    dndEnabled = true;
                    try {
                        if (nm.isNotificationPolicyAccessGranted()) {
                            NotificationManager.Policy policy = nm.getNotificationPolicy();
                            if (policy != null) {
                                dndAllowsAlarms = (policy.priorityCategories & NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS) != 0;
                            } else {
                                dndAllowsAlarms = null;
                            }
                        } else {
                            dndAllowsAlarms = null;
                        }
                    } catch (Throwable t) {
                        dndAllowsAlarms = null;
                    }
                }
            }
        } catch (Exception e) {
            LogUtils.e("AlarmDiagnostics: Failed to read DND policy", e);
        }

        return new AudioState(vol, volMax, volPercent, ringerMode, dndEnabled, dndAllowsAlarms);
    }

    public static long parseLogId(@Nullable Uri uri) {
        if (uri == null) return -1;
        try {
            String lastPathSegment = uri.getLastPathSegment();
            return lastPathSegment != null ? Long.parseLong(lastPathSegment) : -1;
        } catch (Exception e) {
            return -1;
        }
    }

    /**
     * Persists an alarm history log entry including diagnostic information.
     * Returns the row ID of the inserted record, or -1 on failure.
     */
    public static long logAlarmEvent(@NonNull Context context, @NonNull AlarmInstance instance,
                                     int eventType, long extraInfo) {
        return logAlarmEvent(context, instance, eventType, extraInfo, null);
    }

    /**
     * Persists an alarm history log entry with an explicitly supplied AudioState.
     */
    public static long logAlarmEvent(@NonNull Context context, @NonNull AlarmInstance instance,
                                     int eventType, long extraInfo, @Nullable AudioState customAudioState) {
        ContentValues values = new ContentValues();
        values.put(AlarmLogColumns.ALARM_ID, instance.mAlarmId != null ? instance.mAlarmId : -1);
        values.put(AlarmLogColumns.INSTANCE_ID, instance.mId);
        values.put(AlarmLogColumns.LABEL, instance.mLabel);
        values.put(AlarmLogColumns.FIRED_TIME, instance.mInitialAlarmTimeMillis > 0
                ? instance.mInitialAlarmTimeMillis : instance.getAlarmTime().getTimeInMillis());
        values.put(AlarmLogColumns.EVENT_TIME, System.currentTimeMillis());
        values.put(AlarmLogColumns.STATE, instance.mAlarmState);
        values.put(AlarmLogColumns.EVENT_TYPE, eventType);
        values.put(AlarmLogColumns.SNOOZE_COUNT, instance.mMissedAlarmCurrentCount);
        values.put(AlarmLogColumns.EXTRA_INFO, extraInfo);

        AudioState audioState = customAudioState != null ? customAudioState : captureAudioState(context);
        if (audioState.volume != null) values.put(AlarmLogColumns.ALARM_VOLUME, audioState.volume);
        if (audioState.volumeMax != null) values.put(AlarmLogColumns.ALARM_VOLUME_MAX, audioState.volumeMax);
        if (audioState.volumePercent != null) values.put(AlarmLogColumns.ALARM_VOLUME_PERCENT, audioState.volumePercent);
        if (audioState.ringerMode != null) values.put(AlarmLogColumns.RINGER_MODE, audioState.ringerMode);
        if (audioState.dndEnabled != null) values.put(AlarmLogColumns.DND_ENABLED, audioState.dndEnabled ? 1 : 0);
        if (audioState.dndAllowsAlarms != null) values.put(AlarmLogColumns.DND_ALLOWS_ALARMS, audioState.dndAllowsAlarms ? 1 : 0);

        if (eventType == AlarmLogColumns.EVENT_FIRED) {
            values.put(AlarmLogColumns.TRIGGER_RECEIVED, 1);
            values.put(AlarmLogColumns.PLAYBACK_STARTED, 0);
            values.put(AlarmLogColumns.PLAYBACK_STATUS, STATUS_NOT_STARTED);
        } else {
            values.put(AlarmLogColumns.TRIGGER_RECEIVED, 1);
        }

        long logId = -1;
        try {
            Uri insertedUri = context.getContentResolver().insert(AlarmLogColumns.CONTENT_URI, values);
            logId = parseLogId(insertedUri);

            // Retention policy: clean up logs older than 14 days (2 weeks)
            long cutoff = System.currentTimeMillis() - 14 * 24 * 60 * 60 * 1000L;
            context.getContentResolver().delete(AlarmLogColumns.CONTENT_URI,
                    AlarmLogColumns.EVENT_TIME + " < ?", new String[]{String.valueOf(cutoff)});
        } catch (Exception e) {
            LogUtils.e("AlarmDiagnostics: Failed to log alarm event", e);
        }

        return logId;
    }

    /**
     * Updates the recorded audio state (volume, ringer mode, DND) after AlarmKlaxon applies ringing volume.
     */
    public static void updateAudioState(@NonNull Context context, long logId, long instanceId, @Nullable AudioState customState) {
        AudioState state = customState != null ? customState : captureAudioState(context);
        ContentValues values = new ContentValues();
        if (state.volume != null) values.put(AlarmLogColumns.ALARM_VOLUME, state.volume);
        if (state.volumeMax != null) values.put(AlarmLogColumns.ALARM_VOLUME_MAX, state.volumeMax);
        if (state.volumePercent != null) values.put(AlarmLogColumns.ALARM_VOLUME_PERCENT, state.volumePercent);
        if (state.ringerMode != null) values.put(AlarmLogColumns.RINGER_MODE, state.ringerMode);
        if (state.dndEnabled != null) values.put(AlarmLogColumns.DND_ENABLED, state.dndEnabled ? 1 : 0);
        if (state.dndAllowsAlarms != null) values.put(AlarmLogColumns.DND_ALLOWS_ALARMS, state.dndAllowsAlarms ? 1 : 0);

        try {
            if (logId > 0) {
                context.getContentResolver().update(AlarmLogColumns.CONTENT_URI, values,
                        AlarmLogColumns._ID + " = ?", new String[]{String.valueOf(logId)});
            } else if (instanceId > 0) {
                String selection = AlarmLogColumns.INSTANCE_ID + " = ? AND "
                        + AlarmLogColumns.EVENT_TYPE + " = " + AlarmLogColumns.EVENT_FIRED;
                context.getContentResolver().update(AlarmLogColumns.CONTENT_URI, values,
                        selection, new String[]{String.valueOf(instanceId)});
            }
        } catch (Exception e) {
            LogUtils.e("AlarmDiagnostics: Failed to update audio state", e);
        }
    }

    /**
     * Updates playback status and error for a specific log entry (or by instance ID fallback).
     */
    public static void updatePlaybackStatus(@NonNull Context context, long logId, long instanceId,
                                           boolean playbackStarted, @NonNull String status,
                                           @Nullable String error) {
        ContentValues values = new ContentValues();
        values.put(AlarmLogColumns.PLAYBACK_STARTED, playbackStarted ? 1 : 0);
        values.put(AlarmLogColumns.PLAYBACK_STATUS, status);
        if (error != null) {
            values.put(AlarmLogColumns.PLAYBACK_ERROR, error);
        }

        try {
            if (logId > 0) {
                context.getContentResolver().update(AlarmLogColumns.CONTENT_URI, values,
                        AlarmLogColumns._ID + " = ?", new String[]{String.valueOf(logId)});
            } else if (instanceId > 0) {
                String selection = AlarmLogColumns.INSTANCE_ID + " = ? AND "
                        + AlarmLogColumns.EVENT_TYPE + " = " + AlarmLogColumns.EVENT_FIRED;
                context.getContentResolver().update(AlarmLogColumns.CONTENT_URI, values,
                        selection, new String[]{String.valueOf(instanceId)});
            }
        } catch (Exception e) {
            LogUtils.e("AlarmDiagnostics: Failed to update playback status", e);
        }
    }

    /**
     * Updates playback stop timestamp for a log entry.
     */
    public static void updatePlaybackStopped(@NonNull Context context, long logId, long instanceId, long stopTimestamp) {
        ContentValues values = new ContentValues();
        values.put(AlarmLogColumns.PLAYBACK_STOPPED_AT, stopTimestamp);

        try {
            if (logId > 0) {
                context.getContentResolver().update(AlarmLogColumns.CONTENT_URI, values,
                        AlarmLogColumns._ID + " = ?", new String[]{String.valueOf(logId)});
            } else if (instanceId > 0) {
                String selection = AlarmLogColumns.INSTANCE_ID + " = ? AND "
                        + AlarmLogColumns.EVENT_TYPE + " = " + AlarmLogColumns.EVENT_FIRED;
                context.getContentResolver().update(AlarmLogColumns.CONTENT_URI, values,
                        selection, new String[]{String.valueOf(instanceId)});
            }
        } catch (Exception e) {
            LogUtils.e("AlarmDiagnostics: Failed to update playback stop timestamp", e);
        }
    }
}
