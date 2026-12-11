/*
 * Copyright (C) 2026 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.alarms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;

import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.media.AudioManager;
import android.net.Uri;

import com.qwibbler.salarm.provider.AlarmInstance;
import com.qwibbler.salarm.provider.ClockContract.AlarmLogColumns;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.lang.reflect.Field;
import java.util.Calendar;

public class AlarmDiagnosticsTest {

    @Mock
    private Context mContext;
    @Mock
    private AudioManager mAudioManager;
    @Mock
    private NotificationManager mNotificationManager;
    @Mock
    private ContentResolver mContentResolver;
    @Mock
    private Uri mMockUri;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        Mockito.when(mMockUri.getLastPathSegment()).thenReturn("100");
        Mockito.when(mContext.getSystemService(AudioManager.class)).thenReturn(mAudioManager);
        Mockito.when(mContext.getSystemService(NotificationManager.class)).thenReturn(mNotificationManager);
        Mockito.when(mContext.getContentResolver()).thenReturn(mContentResolver);
        Mockito.when(mContentResolver.insert(eq(AlarmLogColumns.CONTENT_URI), any(ContentValues.class)))
                .thenReturn(mMockUri);
        Mockito.when(mNotificationManager.isNotificationPolicyAccessGranted()).thenReturn(true);
    }

    @Test
    public void testAudioStateVolumeLevelsAndPercentages() {
        // Test Volume 7 / 15 -> ~47%
        Mockito.when(mAudioManager.getStreamVolume(AudioManager.STREAM_ALARM)).thenReturn(7);
        Mockito.when(mAudioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)).thenReturn(15);
        Mockito.when(mAudioManager.getRingerMode()).thenReturn(AudioManager.RINGER_MODE_NORMAL);
        Mockito.when(mNotificationManager.getCurrentInterruptionFilter()).thenReturn(NotificationManager.INTERRUPTION_FILTER_ALL);

        AlarmDiagnostics.AudioState state = AlarmDiagnostics.captureAudioState(mContext);
        assertNotNull(state);
        assertEquals(Integer.valueOf(7), state.volume);
        assertEquals(Integer.valueOf(15), state.volumeMax);
        assertEquals(Integer.valueOf(47), state.volumePercent);
        assertEquals(Integer.valueOf(AudioManager.RINGER_MODE_NORMAL), state.ringerMode);
        assertEquals(Boolean.FALSE, state.dndEnabled);
        assertEquals(Boolean.TRUE, state.dndAllowsAlarms);

        // Test Volume 0 / 15 -> 0%
        Mockito.when(mAudioManager.getStreamVolume(AudioManager.STREAM_ALARM)).thenReturn(0);
        state = AlarmDiagnostics.captureAudioState(mContext);
        assertEquals(Integer.valueOf(0), state.volumePercent);

        // Test Volume 15 / 15 -> 100%
        Mockito.when(mAudioManager.getStreamVolume(AudioManager.STREAM_ALARM)).thenReturn(15);
        state = AlarmDiagnostics.captureAudioState(mContext);
        assertEquals(Integer.valueOf(100), state.volumePercent);
    }

    @Test
    public void testRingerModes() {
        // Normal
        Mockito.when(mAudioManager.getRingerMode()).thenReturn(AudioManager.RINGER_MODE_NORMAL);
        AlarmDiagnostics.AudioState state = AlarmDiagnostics.captureAudioState(mContext);
        assertEquals(Integer.valueOf(AudioManager.RINGER_MODE_NORMAL), state.ringerMode);

        // Vibrate
        Mockito.when(mAudioManager.getRingerMode()).thenReturn(AudioManager.RINGER_MODE_VIBRATE);
        state = AlarmDiagnostics.captureAudioState(mContext);
        assertEquals(Integer.valueOf(AudioManager.RINGER_MODE_VIBRATE), state.ringerMode);

        // Silent
        Mockito.when(mAudioManager.getRingerMode()).thenReturn(AudioManager.RINGER_MODE_SILENT);
        state = AlarmDiagnostics.captureAudioState(mContext);
        assertEquals(Integer.valueOf(AudioManager.RINGER_MODE_SILENT), state.ringerMode);
    }

    @Test
    public void testDndStatesAndPolicyAccess() {
        // DND Off
        Mockito.when(mNotificationManager.getCurrentInterruptionFilter()).thenReturn(NotificationManager.INTERRUPTION_FILTER_ALL);
        AlarmDiagnostics.AudioState state = AlarmDiagnostics.captureAudioState(mContext);
        assertEquals(Boolean.FALSE, state.dndEnabled);
        assertEquals(Boolean.TRUE, state.dndAllowsAlarms);

        // DND Alarms Only
        Mockito.when(mNotificationManager.getCurrentInterruptionFilter()).thenReturn(NotificationManager.INTERRUPTION_FILTER_ALARMS);
        state = AlarmDiagnostics.captureAudioState(mContext);
        assertEquals(Boolean.TRUE, state.dndEnabled);
        assertEquals(Boolean.TRUE, state.dndAllowsAlarms);

        // DND Total Silence
        Mockito.when(mNotificationManager.getCurrentInterruptionFilter()).thenReturn(NotificationManager.INTERRUPTION_FILTER_NONE);
        state = AlarmDiagnostics.captureAudioState(mContext);
        assertEquals(Boolean.TRUE, state.dndEnabled);
        assertEquals(Boolean.FALSE, state.dndAllowsAlarms);

        // DND Priority without policy access
        Mockito.when(mNotificationManager.getCurrentInterruptionFilter()).thenReturn(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
        Mockito.when(mNotificationManager.isNotificationPolicyAccessGranted()).thenReturn(false);
        state = AlarmDiagnostics.captureAudioState(mContext);
        assertEquals(Boolean.TRUE, state.dndEnabled);
        assertNull(state.dndAllowsAlarms);

        // DND Priority with policy access allowing alarms
        Mockito.when(mNotificationManager.isNotificationPolicyAccessGranted()).thenReturn(true);
        NotificationManager.Policy policy = new NotificationManager.Policy(
                NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS, 0, 0);
        try {
            Field field = NotificationManager.Policy.class.getDeclaredField("priorityCategories");
            field.setAccessible(true);
            field.setInt(policy, NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS);
        } catch (Exception ignored) {}
        Mockito.when(mNotificationManager.getNotificationPolicy()).thenReturn(policy);
        state = AlarmDiagnostics.captureAudioState(mContext);
        assertEquals(Boolean.TRUE, state.dndEnabled);
        assertEquals(Boolean.TRUE, state.dndAllowsAlarms);
    }

    @Test
    public void testMissingNotificationPolicyAccessGracefulDegradation() {
        // NotificationManager throws SecurityException
        Mockito.when(mNotificationManager.getCurrentInterruptionFilter()).thenThrow(new SecurityException("Access denied"));
        AlarmDiagnostics.AudioState state = AlarmDiagnostics.captureAudioState(mContext);
        assertNotNull(state);
        assertNull(state.dndEnabled);
        assertNull(state.dndAllowsAlarms);
    }

    @Test
    public void testNullContextGracefulDegradation() {
        AlarmDiagnostics.AudioState state = AlarmDiagnostics.captureAudioState(null);
        assertNotNull(state);
        assertNull(state.volume);
        assertNull(state.ringerMode);
        assertNull(state.dndEnabled);
    }

    @Test
    public void testLogAlarmEventAndPlaybackUpdates() {
        AlarmInstance instance = new AlarmInstance(Calendar.getInstance(), 1L);
        instance.mId = 50;
        instance.mLabel = "Test Alarm";

        // Log EVENT_FIRED
        long logId = AlarmDiagnostics.logAlarmEvent(mContext, instance, AlarmLogColumns.EVENT_FIRED, 0);
        assertEquals(100L, logId);

        ArgumentCaptor<ContentValues> captor = ArgumentCaptor.forClass(ContentValues.class);
        Mockito.verify(mContentResolver).insert(eq(AlarmLogColumns.CONTENT_URI), captor.capture());
        assertNotNull(captor.getValue());

        // Update Playback Status PLAYED
        AlarmDiagnostics.updatePlaybackStatus(mContext, logId, instance.mId, true, AlarmDiagnostics.STATUS_PLAYED, null);
        ArgumentCaptor<ContentValues> updateCaptor = ArgumentCaptor.forClass(ContentValues.class);
        Mockito.verify(mContentResolver).update(eq(AlarmLogColumns.CONTENT_URI), updateCaptor.capture(), anyString(), any());
        assertNotNull(updateCaptor.getValue());

        // Update Playback Stopped
        AlarmDiagnostics.updatePlaybackStopped(mContext, logId, instance.mId, 123456789L);
        ArgumentCaptor<ContentValues> stopCaptor = ArgumentCaptor.forClass(ContentValues.class);
        Mockito.verify(mContentResolver, Mockito.times(2)).update(eq(AlarmLogColumns.CONTENT_URI), stopCaptor.capture(), anyString(), any());
        assertNotNull(stopCaptor.getValue());
    }

    @Test
    public void testPlaybackFailureStatus() {
        AlarmDiagnostics.updatePlaybackStatus(mContext, 100L, 50L, false, AlarmDiagnostics.STATUS_FAILED, "Audio track init failed");
        ArgumentCaptor<ContentValues> updateCaptor = ArgumentCaptor.forClass(ContentValues.class);
        Mockito.verify(mContentResolver).update(eq(AlarmLogColumns.CONTENT_URI), updateCaptor.capture(), anyString(), any());
        assertNotNull(updateCaptor.getValue());
    }

    @Test
    public void testSnoozeDismissMissedLogging() {
        AlarmInstance instance = new AlarmInstance(Calendar.getInstance(), 2L);
        instance.mId = 51;
        instance.mLabel = "Meeting";

        // Snoozed
        AlarmDiagnostics.logAlarmEvent(mContext, instance, AlarmLogColumns.EVENT_SNOOZED, 1000L);
        // Dismissed
        AlarmDiagnostics.logAlarmEvent(mContext, instance, AlarmLogColumns.EVENT_DISMISSED, 0);
        // Missed
        AlarmDiagnostics.logAlarmEvent(mContext, instance, AlarmLogColumns.EVENT_MISSED, 0);

        Mockito.verify(mContentResolver, Mockito.times(3)).insert(eq(AlarmLogColumns.CONTENT_URI), any(ContentValues.class));
    }
}
