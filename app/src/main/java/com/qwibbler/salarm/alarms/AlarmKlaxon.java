/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.alarms;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.qwibbler.salarm.SalarmApplication;
import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.provider.AlarmInstance;
import com.qwibbler.salarm.ringtone.AsyncRingtonePlayer;
import com.qwibbler.salarm.ringtone.RingtonePlayer;
import com.qwibbler.salarm.utils.DeviceUtils;
import com.qwibbler.salarm.utils.LogUtils;
import com.qwibbler.salarm.utils.RingtoneUtils;
import com.qwibbler.salarm.utils.SdkUtils;
import com.qwibbler.salarm.utils.Utils;

/**
 * Manages playing alarm ringtones and vibrating the device.
 */
public final class AlarmKlaxon {

    private static AlarmKlaxon sInstance;

    private boolean mStarted = false;
    private AsyncRingtonePlayer mAsyncRingtonePlayer;
    private RingtonePlayer mRingtonePlayer;
    private Runnable mVibrationRunnable;
    private int mPreviousAlarmVolume = -1;

    private long mCurrentLogId = -1;
    private long mCurrentInstanceId = -1;
    private long mPlaybackStartMs = -1;
    private long mCrescendoDurationMs = 0;
    private int mTargetVolume = -1;
    private int mMaxVolume = -1;

    private AlarmKlaxon() {
    }

    private static synchronized AlarmKlaxon getInstance() {
        if (sInstance == null) {
            sInstance = new AlarmKlaxon();
        }

        return sInstance;
    }

    @NonNull
    public static AlarmDiagnostics.AudioState getLiveAudioState(@Nullable Context context) {
        AlarmKlaxon instance = getInstance();
        Context appContext = (context != null) ? context : SalarmApplication.getAppContext();
        AudioManager am = appContext.getSystemService(AudioManager.class);

        int maxVol = instance.mMaxVolume > 0 ? instance.mMaxVolume : (am != null ? am.getStreamMaxVolume(AudioManager.STREAM_ALARM) : 15);
        int streamVol = am != null ? am.getStreamVolume(AudioManager.STREAM_ALARM) : (instance.mTargetVolume > 0 ? instance.mTargetVolume : 5);
        int targetVol = instance.mTargetVolume > 0 ? instance.mTargetVolume : streamVol;
        int ringerMode = am != null ? am.getRingerMode() : AudioManager.RINGER_MODE_NORMAL;

        int liveVol;
        int livePercent;

        if (instance.mStarted && instance.mCrescendoDurationMs > 0 && instance.mPlaybackStartMs > 0) {
            long elapsed = System.currentTimeMillis() - instance.mPlaybackStartMs;
            float progress = Math.min(1.0f, (float) elapsed / instance.mCrescendoDurationMs);
            liveVol = Math.round(targetVol * progress);
            livePercent = maxVol > 0 ? Math.round((liveVol * 100.0f) / maxVol) : 0;
        } else {
            liveVol = streamVol;
            livePercent = maxVol > 0 ? Math.round((streamVol * 100.0f) / maxVol) : 0;
        }

        AlarmDiagnostics.AudioState capturedDnd = AlarmDiagnostics.captureAudioState(appContext);

        return new AlarmDiagnostics.AudioState(liveVol, maxVol, livePercent, ringerMode, capturedDnd.dndEnabled, capturedDnd.dndAllowsAlarms);
    }

    public static void stop() {
        AlarmKlaxon instance = getInstance();
        Context appContext = SalarmApplication.getAppContext();

        if (instance.mVibrationRunnable != null) {
            AppExecutors.getMainThread().removeCallbacks(instance.mVibrationRunnable);
            instance.mVibrationRunnable = null;
        }

        if (instance.mStarted) {
            instance.mStarted = false;
            AlarmDiagnostics.updatePlaybackStopped(appContext, instance.mCurrentLogId, instance.mCurrentInstanceId, System.currentTimeMillis());
            instance.mCurrentLogId = -1;
            instance.mCurrentInstanceId = -1;
            instance.mPlaybackStartMs = -1;
            instance.mCrescendoDurationMs = 0;
            instance.mTargetVolume = -1;
            instance.mMaxVolume = -1;

            if (instance.mRingtonePlayer != null) {
                LogUtils.v("AlarmKlaxon.stop() ExoPlayer");
                instance.mRingtonePlayer.stop();
            }

            if (instance.mAsyncRingtonePlayer != null) {
                LogUtils.v("AlarmKlaxon.stop() MediaPlayer");
                instance.mAsyncRingtonePlayer.stop();
            }

            if (instance.mPreviousAlarmVolume != -1) {
                AudioManager audioManager = appContext.getSystemService(AudioManager.class);
                int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                // Restore the original alarm volume only if it was changed
                if (currentVolume != instance.mPreviousAlarmVolume) {
                    audioManager.setStreamVolume(AudioManager.STREAM_ALARM, instance.mPreviousAlarmVolume, 0);
                }

                instance.mPreviousAlarmVolume = -1;
            }

            final Vibrator vibrator = appContext.getSystemService(Vibrator.class);
            vibrator.cancel();
        }
    }

    public static void start(AlarmInstance alarmInstance) {
        start(alarmInstance, -1);
    }

    public static void start(AlarmInstance alarmInstance, long logId) {
        // Make sure we are stopped before starting
        stop();

        Context appContext = SalarmApplication.getAppContext();
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(appContext);
        AlarmKlaxon instance = getInstance();
        instance.mCurrentLogId = logId;
        instance.mCurrentInstanceId = (alarmInstance != null) ? alarmInstance.mId : -1;
        boolean isSalah = alarmInstance != null && alarmInstance.mIsSalah;
        boolean isRingtoneSilent = RingtoneUtils.RINGTONE_SILENT.equals(alarmInstance.mRingtone);

        AudioManager audioManager = appContext.getSystemService(AudioManager.class);
        instance.mMaxVolume = audioManager != null ? audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM) : 15;
        instance.mTargetVolume = SettingsDAO.isPerAlarmVolumeEnabled(prefs, isSalah)
            ? alarmInstance.mAlarmVolume
            : SettingsDAO.getAlarmVolume(prefs, isSalah);
        instance.mPlaybackStartMs = System.currentTimeMillis();
        instance.mCrescendoDurationMs = alarmInstance.mCrescendoDuration * 1000L;

        if (!isRingtoneSilent) {
            try {
                // Crescendo duration always in milliseconds
                final int crescendoDuration = alarmInstance.mCrescendoDuration * 1000;

                if (instance.mPreviousAlarmVolume == -1 && audioManager != null) {
                    instance.mPreviousAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                }

                if (audioManager != null) {
                    int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                    if (currentVolume != instance.mTargetVolume) {
                        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, instance.mTargetVolume, 0);
                    }
                }

                AlarmDiagnostics.AudioState initialRingingState = getLiveAudioState(appContext);
                AlarmDiagnostics.updateAudioState(appContext, instance.mCurrentLogId, instance.mCurrentInstanceId, initialRingingState);

                if (DeviceUtils.isUserUnlocked(appContext) && SettingsDAO.isAdvancedAudioPlaybackEnabled(prefs, isSalah)) {
                    LogUtils.v("AlarmKlaxon.start() with ExoPlayer");

                    instance.getRingtonePlayer().play(alarmInstance.mRingtone, crescendoDuration);
                } else {
                    LogUtils.v("AlarmKlaxon.start() with MediaPlayer");

                    instance.getAsyncRingtonePlayer().play(alarmInstance.mRingtone, crescendoDuration);
                }

                AlarmDiagnostics.updatePlaybackStatus(appContext, instance.mCurrentLogId, instance.mCurrentInstanceId,
                    true, AlarmDiagnostics.STATUS_PLAYED, null);
            } catch (Exception e) {
                LogUtils.e("AlarmKlaxon: Failed to start playback", e);
                AlarmDiagnostics.updatePlaybackStatus(appContext, instance.mCurrentLogId, instance.mCurrentInstanceId,
                    false, AlarmDiagnostics.STATUS_FAILED, e.getMessage());
            }
        } else {
            AlarmDiagnostics.updatePlaybackStatus(appContext, instance.mCurrentLogId, instance.mCurrentInstanceId,
                false, AlarmDiagnostics.STATUS_NOT_STARTED, null);
        }

        if (alarmInstance.mVibrate) {
            long delayInMillis;

            if (isRingtoneSilent) {
                delayInMillis = 0;
                LogUtils.v("AlarmKlaxon: Ringtone is silent, bypassing vibration delay");
            } else {
                delayInMillis = SettingsDAO.getVibrationStartDelay(prefs, isSalah) * 1000L;
                // Add a small safety margin in case the vibration pattern starts with 0 ms,
                // to prevent any vibration if the alarm stops right at the delay limit.
                final long SAFETY_MARGIN_MS = 300;
                delayInMillis += SAFETY_MARGIN_MS;
            }

            instance.mVibrationRunnable = () -> {
                final Vibrator vibrator = appContext.getSystemService(Vibrator.class);
                AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();

                String patternKey = SettingsDAO.isPerAlarmVibrationPatternEnabled(prefs, isSalah)
                    ? alarmInstance.mVibrationPattern
                    : SettingsDAO.getVibrationPattern(prefs, isSalah);
                long[] pattern = Utils.getVibrationPatternForKey(patternKey);

                if (SdkUtils.isAtLeastAndroid13()) {
                    VibrationAttributes vibrationAttributes = new VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ALARM)
                        .build();
                    VibrationEffect vibrationEffect = VibrationEffect.createWaveform(pattern, 0);
                    vibrator.vibrate(vibrationEffect, vibrationAttributes);
                } else if (SdkUtils.isAtLeastAndroid8()) {
                    VibrationEffect vibrationEffect = VibrationEffect.createWaveform(pattern, 0);
                    //noinspection deprecation
                    vibrator.vibrate(vibrationEffect, audioAttributes);
                } else {
                    //noinspection deprecation
                    vibrator.vibrate(pattern, 0, audioAttributes);
                }
            };

            if (delayInMillis > 0) {
                LogUtils.v("AlarmKlaxon: vibration scheduled in " + delayInMillis + "ms");
                AppExecutors.getMainThread().postDelayed(instance.mVibrationRunnable, delayInMillis);
            } else {
                LogUtils.v("AlarmKlaxon: vibration started immediately");
                instance.mVibrationRunnable.run();
            }
        }

        instance.mStarted = true;
    }

    public static void deactivateRingtonePlayback() {
        stopListeningToPreferences();
        releaseResources();
    }

    public static synchronized void releaseResources() {
        if (sInstance != null && sInstance.mAsyncRingtonePlayer != null) {
            sInstance.mAsyncRingtonePlayer.shutdown();
            sInstance.mAsyncRingtonePlayer = null;
        }
    }

    public static synchronized void stopListeningToPreferences() {
        if (sInstance != null && sInstance.mRingtonePlayer != null) {
            sInstance.mRingtonePlayer.stopListeningToPreferences();
            sInstance.mRingtonePlayer = null;
        }
    }

    // MediaPlayer
    private AsyncRingtonePlayer getAsyncRingtonePlayer() {
        if (mAsyncRingtonePlayer == null) {
            mAsyncRingtonePlayer = new AsyncRingtonePlayer(SalarmApplication.getAppContext());
        }

        return mAsyncRingtonePlayer;
    }

    // ExoPlayer
    private RingtonePlayer getRingtonePlayer() {
        if (mRingtonePlayer == null) {
            mRingtonePlayer = new RingtonePlayer(SalarmApplication.getAppContext());
        }

        return mRingtonePlayer;
    }
}
