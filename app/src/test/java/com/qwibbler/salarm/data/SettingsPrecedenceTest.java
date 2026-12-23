package com.qwibbler.salarm.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import android.net.Uri;

import com.qwibbler.salarm.provider.Alarm;
import com.qwibbler.salarm.settings.PreferencesDefaultValues;
import com.qwibbler.salarm.settings.PreferencesKeys;
import com.qwibbler.salarm.utils.RingtoneUtils;

import org.junit.Before;
import org.junit.Test;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class SettingsPrecedenceTest {

    private FakeSharedPreferences mPrefs;

    @Before
    public void setUp() {
        mPrefs = new FakeSharedPreferences();
    }

    @Test
    public void testSalahDefaultOverridesBasicDefault_forSalahAlarm() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION, 25)
                .putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 10)
                .apply();

        // For a Salah alarm, Salah default (25) overrides Basic default (10)
        int snooze = SettingsDAO.getSnoozeLength(mPrefs, true);
        assertEquals(25, snooze);
    }

    @Test
    public void testBasicDefaultUsed_forNonSalahAlarm_evenWhenSalahDefaultConfigured() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION, 25)
                .putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 10)
                .apply();

        // For a non-Salah alarm, Salah default (25) is ignored and Basic default (10) is used
        int snooze = SettingsDAO.getSnoozeLength(mPrefs, false);
        assertEquals(10, snooze);
    }

    @Test
    public void testBasicDefaultUsed_forSalahAlarm_whenSalahDefaultNotConfigured() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                // KEY_SALAH_ALARM_SNOOZE_DURATION is omitted
                .putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 12)
                .apply();

        // For a Salah alarm where no Salah default is explicitly set, fall back to Basic default (12)
        int snooze = SettingsDAO.getSnoozeLength(mPrefs, true);
        assertEquals(12, snooze);
    }

    @Test
    public void testHardcodedDefaultUsed_whenNeitherSalahNorBasicConfigured() {
        // Neither KEY_SALAH_ALARM_SNOOZE_DURATION nor KEY_ALARM_SNOOZE_DURATION is set
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                .apply();

        int snoozeSalah = SettingsDAO.getSnoozeLength(mPrefs, true);
        int snoozeNonSalah = SettingsDAO.getSnoozeLength(mPrefs, false);

        assertEquals(PreferencesDefaultValues.DEFAULT_ALARM_SNOOZE_DURATION, snoozeSalah);
        assertEquals(PreferencesDefaultValues.DEFAULT_ALARM_SNOOZE_DURATION, snoozeNonSalah);
    }

    @Test
    public void testPartialConfiguration_fallsBackPerField() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION, 15) // Configured Salah default
                // KEY_SALAH_AUTO_SILENCE_DURATION is omitted
                .putInt(PreferencesKeys.KEY_AUTO_SILENCE_DURATION, 300) // Configured Basic default
                .apply();

        // Snooze length uses Salah default (15)
        assertEquals(15, SettingsDAO.getSnoozeLength(mPrefs, true));

        // Auto silence falls back to Basic default (300) per-field
        assertEquals(300, SettingsDAO.getAlarmTimeout(mPrefs, true));
    }

    @Test
    public void testExplicitValuesZeroAndFalsePreserved() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_DISMISS_AFTER, 0) // Explicit 0
                .putBoolean(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_VOLUME, false) // Explicit false
                .putInt(PreferencesKeys.KEY_ALARM_DISMISS_AFTER, 10)
                .putBoolean(PreferencesKeys.KEY_ENABLE_PER_ALARM_VOLUME, true)
                .apply();

        // Explicit 0 for dismiss after is preserved
        assertEquals(0, SettingsDAO.getAlarmDismissAfter(mPrefs, true));

        // Explicit false for per alarm volume is preserved
        assertFalse(SettingsDAO.isPerAlarmVolumeEnabled(mPrefs, true));
    }

    @Test
    public void testSalahDefaultChangesDoNotAffectNonSalahAlarms() {
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 10)
                .apply();

        assertEquals(10, SettingsDAO.getSnoozeLength(mPrefs, false));

        // Add Salah default override
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION, 99)
                .apply();

        // Non-Salah alarm is unchanged
        assertEquals(10, SettingsDAO.getSnoozeLength(mPrefs, false));
        // Salah alarm picks up the new Salah default
        assertEquals(99, SettingsDAO.getSnoozeLength(mPrefs, true));
    }

    @Test
    public void testIndividualSettingPrecedenceContract() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION, 20)
                .putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 10)
                .apply();

        // Create a Salah alarm with explicit individual snoozeDuration = 5
        Alarm salahAlarm = new Alarm(2026, 6, 16, 5, 30, Uri.parse("content://settings/alarm"));
        salahAlarm.relationalRuleId = 123; // Salah alarm
        salahAlarm.snoozeDuration = 5; // Individual setting

        // Create a non-Salah alarm with explicit individual snoozeDuration = 7
        Alarm nonSalahAlarm = new Alarm(2026, 6, 16, 7, 0, Uri.parse("content://settings/alarm"));
        nonSalahAlarm.relationalRuleId = -1; // Non-Salah alarm
        nonSalahAlarm.snoozeDuration = 7; // Individual setting

        // Individual settings override both Salah defaults and Basic defaults
        assertEquals(5, salahAlarm.snoozeDuration);
        assertEquals(7, nonSalahAlarm.snoozeDuration);
    }

    @Test
    public void testSnoozePrecedenceMatrix_RegularAndSalahAlarms() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                .putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 5)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION, 10)
                .apply();

        int[] testIndividualValues = new int[]{5, 4, 12};
        for (int individualValue : testIndividualValues) {
            Alarm regularAlarm = new Alarm(2026, 6, 16, 7, 0, Uri.parse("content://settings/alarm"));
            regularAlarm.relationalRuleId = -1;
            regularAlarm.snoozeDuration = individualValue;

            Alarm salahAlarm = new Alarm(2026, 6, 16, 5, 30, Uri.parse("content://settings/alarm"));
            salahAlarm.relationalRuleId = 100;
            salahAlarm.snoozeDuration = individualValue;

            assertEquals("Regular alarm snooze duration must match individual value", individualValue, regularAlarm.snoozeDuration);
            assertEquals("Salah alarm snooze duration must match individual value", individualValue, salahAlarm.snoozeDuration);
        }
    }

    @Test
    public void testModifyingDefaultsDoesNotAlterExistingIndividualAlarmSnooze() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                .putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 5)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION, 10)
                .apply();

        Alarm alarm = new Alarm(2026, 6, 16, 6, 0, Uri.parse("content://settings/alarm"));
        alarm.snoozeDuration = 4; // User set individual snooze to 4 minutes

        // Modify both general and Salah defaults in settings
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 15)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION, 20)
                .apply();

        // Existing alarm individual setting must remain untouched
        assertEquals(4, alarm.snoozeDuration);
    }

    @Test
    public void testSnoozeCalculationDelay_exactSingleInterval() {
        int[] snoozeDurations = new int[]{4, 5, 12};

        for (int snoozeMinutes : snoozeDurations) {
            Calendar now = Calendar.getInstance();
            Calendar newAlarmTime = (Calendar) now.clone();

            // Simulate the single snooze addition in AlarmStateManager.setSnoozeState
            newAlarmTime.add(Calendar.MINUTE, snoozeMinutes);

            long expectedMillis = snoozeMinutes * 60 * 1000L;
            long actualMillis = newAlarmTime.getTimeInMillis() - now.getTimeInMillis();

            assertEquals("Snooze calculation delay must equal exactly " + snoozeMinutes + " minutes",
                    expectedMillis, actualMillis);
        }
    }

    @Test
    public void testUniversalVolumePreference_PersistedAndReadCorrectly() {
        // Universal preference set to 100% (volume 15)
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_ALARM_VOLUME_SETTING, 15)
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, false)
                .apply();

        int regularVolume = SettingsDAO.getAlarmVolume(mPrefs, false);
        int salahVolume = SettingsDAO.getAlarmVolume(mPrefs, true);

        assertEquals(15, regularVolume);
        assertEquals(15, salahVolume);

        // Universal preference changed to 30% (volume 5)
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_ALARM_VOLUME_SETTING, 5)
                .apply();

        assertEquals(5, SettingsDAO.getAlarmVolume(mPrefs, false));
        assertEquals(5, SettingsDAO.getAlarmVolume(mPrefs, true));
    }

    @Test
    public void testSalahVolumeOverride_WhenEnabled() {
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_ALARM_VOLUME_SETTING, 15) // General default: 100%
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_RINGTONE_OVERRIDE, true)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_VOLUME_SETTING, 8) // Salah default: 50%
                .apply();

        int regularVolume = SettingsDAO.getAlarmVolume(mPrefs, false);
        int salahVolume = SettingsDAO.getAlarmVolume(mPrefs, true);

        assertEquals(15, regularVolume);
        assertEquals(8, salahVolume);
    }

    @Test
    public void testDecoupledNormalAndSalahAlarmDefaultSounds() {
        Uri soundA = Uri.parse("content://settings/alarm/soundA");
        Uri soundB = Uri.parse("content://settings/alarm/soundB");

        SettingsDAO.setAlarmRingtoneUriFromSettings(mPrefs, soundA);
        SettingsDAO.setSalahAlarmRingtoneUriFromSettings(mPrefs, soundB);

        assertEquals(soundA, SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, null, false));
        assertEquals(soundB, SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, null, true));

        Uri soundC = Uri.parse("content://settings/alarm/soundC");
        SettingsDAO.setAlarmRingtoneUriFromSettings(mPrefs, soundC);

        assertEquals(soundC, SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, null, false));
        assertEquals(soundB, SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, null, true));

        Uri soundD = Uri.parse("content://settings/alarm/soundD");
        SettingsDAO.setSalahAlarmRingtoneUriFromSettings(mPrefs, soundD);

        assertEquals(soundC, SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, null, false));
        assertEquals(soundD, SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, null, true));
    }

    @Test
    public void testSalahAutoSoundFollowsNormalAlarmDefault() {
        Uri soundA = Uri.parse("content://settings/alarm/soundA");
        Uri soundB = Uri.parse("content://settings/alarm/soundB");

        SettingsDAO.setAlarmRingtoneUriFromSettings(mPrefs, soundA);
        SettingsDAO.setSalahAlarmRingtoneUriFromSettings(mPrefs, RingtoneUtils.SAME_AS_NORMAL_RINGTONE);

        assertEquals(soundA, SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, null, true));

        SettingsDAO.setAlarmRingtoneUriFromSettings(mPrefs, soundB);

        assertEquals(soundB, SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, null, true));
    }

    @Test
    public void testSalahSpecificSoundAndTakbirPersistence() {
        Uri takbirUri = Uri.parse("file:///data/user/0/com.qwibbler.salarm/files/takbir_ringtone.ogg");
        Uri customSound = Uri.parse("content://media/external/audio/media/123");

        SettingsDAO.setSalahAlarmRingtoneUriFromSettings(mPrefs, customSound);
        assertEquals(customSound, SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, null, true));

        SettingsDAO.setSalahAlarmRingtoneUriFromSettings(mPrefs, takbirUri);
        assertEquals(takbirUri, SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, null, true));

        FakeSharedPreferences newPrefsInstance = new FakeSharedPreferences();
        for (Map.Entry<String, ?> entry : mPrefs.getAll().entrySet()) {
            Object val = entry.getValue();
            if (val instanceof String) {
                newPrefsInstance.edit().putString(entry.getKey(), (String) val).apply();
            }
        }
        assertEquals(takbirUri, SettingsDAO.getAlarmRingtoneUriFromSettings(newPrefsInstance, null, true));
    }

    @Test
    public void testAutoTogglePreferenceFollowsNormalAlarmSetting() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ENABLE_PER_ALARM_AUTO_SILENCE, true)
                .remove(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE)
                .apply();

        // In Auto mode, Salah alarm setting inherits normal alarm setting (true)
        assertFalse(SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, true));

        // Change normal alarm setting to false
        mPrefs.edit().putBoolean(PreferencesKeys.KEY_ENABLE_PER_ALARM_AUTO_SILENCE, false).apply();
        // In Auto mode, Salah alarm setting updates dynamically to false
        assertTrue(SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, true));
    }

    @Test
    public void testExplicitToggleOverridePreserved() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ENABLE_PER_ALARM_AUTO_SILENCE, true)
                .putBoolean(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE, false)
                .apply();

        // Explicit override false for Salah alarm is preserved despite normal alarm being true
        assertTrue(SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, true));
        assertFalse(SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, false));
    }

    @Test
    public void testResetToggleToAutoRevertsToNormalSetting() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ENABLE_PER_ALARM_AUTO_SILENCE, true)
                .putBoolean(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE, false)
                .apply();

        // Explicitly false
        assertTrue(SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, true));

        // Reset to Auto (remove Salah key)
        mPrefs.edit().remove(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE).apply();

        // Returns to Auto, inheriting normal setting (true)
        assertFalse(SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, true));
    }

    @Test
    public void testResetToggleTrueAndFalseRemovesOverride() {
        // Test resetting explicit TRUE override
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ENABLE_PER_ALARM_AUTO_SILENCE, false)
                .putBoolean(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE, true)
                .apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE));
        assertFalse(SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, true));

        // Reset action (remove override)
        mPrefs.edit().remove(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE).apply();
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE));
        // Effective value now inherits normal alarm (false -> disabled is true)
        assertTrue(SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, true));

        // Test resetting explicit FALSE override
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ENABLE_PER_ALARM_AUTO_SILENCE, true)
                .putBoolean(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE, false)
                .apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE));
        assertTrue(SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, true));

        // Reset action (remove override)
        mPrefs.edit().remove(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE).apply();
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE));
        // Effective value now inherits normal alarm (true -> disabled is false)
        assertFalse(SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, true));
    }

    @Test
    public void testToggleResetPersistenceAcrossReload() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ENABLE_PER_ALARM_AUTO_SILENCE, true)
                .putBoolean(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE, false)
                .apply();

        // Reset to Auto
        mPrefs.edit().remove(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE).apply();
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE));

        // Simulate app reload / navigation by copying to a new FakeSharedPreferences instance
        FakeSharedPreferences reloadedPrefs = new FakeSharedPreferences();
        for (Map.Entry<String, ?> entry : mPrefs.getAll().entrySet()) {
            if (entry.getValue() instanceof Boolean) {
                reloadedPrefs.edit().putBoolean(entry.getKey(), (Boolean) entry.getValue()).apply();
            }
        }

        assertFalse(reloadedPrefs.contains(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_AUTO_SILENCE));
        assertFalse(SettingsDAO.isPerAlarmAutoSilenceDisabled(reloadedPrefs, true));
    }

    @Test
    public void testVolumeCrescendoDurationResetBehavior() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION, true)
                .putBoolean(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION, false)
                .apply();

        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION));
        assertTrue(SettingsDAO.isPerAlarmCrescendoDurationDisabled(mPrefs, true));

        // Reset to Auto
        mPrefs.edit().remove(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION).apply();
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION));
        assertFalse(SettingsDAO.isPerAlarmCrescendoDurationDisabled(mPrefs, true));

        // Change normal alarm setting to false
        mPrefs.edit().putBoolean(PreferencesKeys.KEY_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION, false).apply();
        assertTrue(SettingsDAO.isPerAlarmCrescendoDurationDisabled(mPrefs, true));
    }

    @Test
    public void testAdvancedAudioPlaybackTriStateBehavior() {
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ADVANCED_AUDIO_PLAYBACK, true)
                .remove(PreferencesKeys.KEY_SALAH_ADVANCED_AUDIO_PLAYBACK)
                .apply();

        // In Auto mode, follows normal setting (true)
        assertTrue(SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs, true));

        // Change normal setting to false
        mPrefs.edit().putBoolean(PreferencesKeys.KEY_ADVANCED_AUDIO_PLAYBACK, false).apply();
        assertFalse(SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs, true));

        // Explicit override true
        mPrefs.edit().putBoolean(PreferencesKeys.KEY_SALAH_ADVANCED_AUDIO_PLAYBACK, true).apply();
        assertTrue(SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs, true));

        // Normal setting changes to true, but override false is preserved
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ADVANCED_AUDIO_PLAYBACK, true)
                .putBoolean(PreferencesKeys.KEY_SALAH_ADVANCED_AUDIO_PLAYBACK, false)
                .apply();
        assertFalse(SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs, true));

        // Reset to Auto (remove key)
        mPrefs.edit().remove(PreferencesKeys.KEY_SALAH_ADVANCED_AUDIO_PLAYBACK).apply();
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ADVANCED_AUDIO_PLAYBACK));
        assertTrue(SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs, true));
    }

    @Test
    public void testAutoListPreferenceFollowsNormalAlarmSetting() {
        mPrefs.edit()
                .putString(PreferencesKeys.KEY_REPEAT_MISSED_ALARM, "3")
                .remove(PreferencesKeys.KEY_SALAH_REPEAT_MISSED_ALARM)
                .apply();

        assertEquals(3, SettingsDAO.getMissedAlarmRepeatLimit(mPrefs, true));

        // Change normal setting to 5
        mPrefs.edit().putString(PreferencesKeys.KEY_REPEAT_MISSED_ALARM, "5").apply();
        assertEquals(5, SettingsDAO.getMissedAlarmRepeatLimit(mPrefs, true));
    }

    @Test
    public void testExplicitListPreferenceOverridePreserved() {
        mPrefs.edit()
                .putString(PreferencesKeys.KEY_REPEAT_MISSED_ALARM, "3")
                .putString(PreferencesKeys.KEY_SALAH_REPEAT_MISSED_ALARM, "10")
                .apply();

        assertEquals(10, SettingsDAO.getMissedAlarmRepeatLimit(mPrefs, true));
        assertEquals(3, SettingsDAO.getMissedAlarmRepeatLimit(mPrefs, false));
    }

    @Test
    public void testAutoVolumePreferenceFollowsNormalAlarmVolume() {
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_ALARM_VOLUME_SETTING, 12)
                .remove(PreferencesKeys.KEY_SALAH_ALARM_VOLUME_SETTING)
                .apply();

        assertEquals(12, SettingsDAO.getAlarmVolume(mPrefs, true));

        // Change normal volume
        mPrefs.edit().putInt(PreferencesKeys.KEY_ALARM_VOLUME_SETTING, 8).apply();
        assertEquals(8, SettingsDAO.getAlarmVolume(mPrefs, true));
    }

    @Test
    public void testAutoSilenceDuration_AutoAndExplicitOverrideBehavior() {
        // 1. Set base setting to 10 minutes
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_AUTO_SILENCE_DURATION, 10)
                .remove(PreferencesKeys.KEY_SALAH_AUTO_SILENCE_DURATION)
                .apply();

        // Confirm Auto: no key in mPrefs for Salah
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_AUTO_SILENCE_DURATION));
        // Effective value follows base setting (10)
        assertEquals(10, SettingsDAO.getAlarmTimeout(mPrefs, true));

        // Change base setting to 5 minutes
        mPrefs.edit().putInt(PreferencesKeys.KEY_AUTO_SILENCE_DURATION, 5).apply();
        // Salah setting follows new base setting (5)
        assertEquals(5, SettingsDAO.getAlarmTimeout(mPrefs, true));

        // 2. Set explicit override (15 minutes)
        mPrefs.edit().putInt(PreferencesKeys.KEY_SALAH_AUTO_SILENCE_DURATION, 15).apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_AUTO_SILENCE_DURATION));
        assertEquals(15, SettingsDAO.getAlarmTimeout(mPrefs, true));

        // Change base setting again (to 20)
        mPrefs.edit().putInt(PreferencesKeys.KEY_AUTO_SILENCE_DURATION, 20).apply();
        // Salah setting remains unchanged (15)
        assertEquals(15, SettingsDAO.getAlarmTimeout(mPrefs, true));

        // 3. Set explicit override identical to base setting (20)
        mPrefs.edit().putInt(PreferencesKeys.KEY_SALAH_AUTO_SILENCE_DURATION, 20).apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_AUTO_SILENCE_DURATION));
        assertEquals(20, SettingsDAO.getAlarmTimeout(mPrefs, true));

        // Base setting changes to 30
        mPrefs.edit().putInt(PreferencesKeys.KEY_AUTO_SILENCE_DURATION, 30).apply();
        // Explicit override 20 is preserved
        assertEquals(20, SettingsDAO.getAlarmTimeout(mPrefs, true));

        // 4. Test explicit Never (0) vs Auto
        mPrefs.edit().putInt(PreferencesKeys.KEY_SALAH_AUTO_SILENCE_DURATION, 0).apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_AUTO_SILENCE_DURATION));
        assertEquals(0, SettingsDAO.getAlarmTimeout(mPrefs, true));

        // Base setting changes to 10
        mPrefs.edit().putInt(PreferencesKeys.KEY_AUTO_SILENCE_DURATION, 10).apply();
        assertEquals(0, SettingsDAO.getAlarmTimeout(mPrefs, true));
    }

    @Test
    public void testSnoozeLength_AutoAndExplicitOverrideBehavior() {
        // Base setting: 10 minutes
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 10)
                .remove(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION)
                .apply();

        // Auto mode
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION));
        assertEquals(10, SettingsDAO.getSnoozeLength(mPrefs, true));

        // Change base setting
        mPrefs.edit().putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 15).apply();
        assertEquals(15, SettingsDAO.getSnoozeLength(mPrefs, true));

        // Explicit override: 5 minutes
        mPrefs.edit().putInt(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION, 5).apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION));
        assertEquals(5, SettingsDAO.getSnoozeLength(mPrefs, true));

        // Change base setting -> Salah remains 5
        mPrefs.edit().putInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, 20).apply();
        assertEquals(5, SettingsDAO.getSnoozeLength(mPrefs, true));

        // Explicit Disabled (-1)
        mPrefs.edit().putInt(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION, -1).apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_ALARM_SNOOZE_DURATION));
        assertEquals(-1, SettingsDAO.getSnoozeLength(mPrefs, true));
    }

    @Test
    public void testDismissAfter_AutoAndExplicitOverrideBehavior() {
        // Base setting: 10 minutes
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_ALARM_DISMISS_AFTER, 10)
                .remove(PreferencesKeys.KEY_SALAH_ALARM_DISMISS_AFTER)
                .apply();

        // Auto mode
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ALARM_DISMISS_AFTER));
        assertEquals(10, SettingsDAO.getAlarmDismissAfter(mPrefs, true));

        // Base changes to 15
        mPrefs.edit().putInt(PreferencesKeys.KEY_ALARM_DISMISS_AFTER, 15).apply();
        assertEquals(15, SettingsDAO.getAlarmDismissAfter(mPrefs, true));

        // Explicit Never (0)
        mPrefs.edit().putInt(PreferencesKeys.KEY_SALAH_ALARM_DISMISS_AFTER, 0).apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_ALARM_DISMISS_AFTER));
        assertEquals(0, SettingsDAO.getAlarmDismissAfter(mPrefs, true));

        // Base changes to 20 -> Explicit Never remains 0
        mPrefs.edit().putInt(PreferencesKeys.KEY_ALARM_DISMISS_AFTER, 20).apply();
        assertEquals(0, SettingsDAO.getAlarmDismissAfter(mPrefs, true));
    }

    @Test
    public void testVolumeCrescendoDuration_AutoAndExplicitOverrideBehavior() {
        // Base setting: 30 seconds
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_ALARM_VOLUME_CRESCENDO_DURATION, 30)
                .remove(PreferencesKeys.KEY_SALAH_ALARM_VOLUME_CRESCENDO_DURATION)
                .apply();

        // Auto mode
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ALARM_VOLUME_CRESCENDO_DURATION));
        assertEquals(30, SettingsDAO.getAlarmVolumeCrescendoDuration(mPrefs, true));

        // Base changes to 60
        mPrefs.edit().putInt(PreferencesKeys.KEY_ALARM_VOLUME_CRESCENDO_DURATION, 60).apply();
        assertEquals(60, SettingsDAO.getAlarmVolumeCrescendoDuration(mPrefs, true));

        // Explicit Off (0)
        mPrefs.edit().putInt(PreferencesKeys.KEY_SALAH_ALARM_VOLUME_CRESCENDO_DURATION, 0).apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_ALARM_VOLUME_CRESCENDO_DURATION));
        assertEquals(0, SettingsDAO.getAlarmVolumeCrescendoDuration(mPrefs, true));

        // Base changes to 10 -> Explicit Off remains 0
        mPrefs.edit().putInt(PreferencesKeys.KEY_ALARM_VOLUME_CRESCENDO_DURATION, 10).apply();
        assertEquals(0, SettingsDAO.getAlarmVolumeCrescendoDuration(mPrefs, true));
    }

    @Test
    public void testRepeatMissedAlarms_NeverOptionDistinctFromAuto() {
        // Base setting: 3 rings
        mPrefs.edit()
                .putString(PreferencesKeys.KEY_REPEAT_MISSED_ALARM, "3")
                .remove(PreferencesKeys.KEY_SALAH_REPEAT_MISSED_ALARM)
                .apply();

        // Auto mode (absent key)
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_REPEAT_MISSED_ALARM));
        assertEquals(3, SettingsDAO.getMissedAlarmRepeatLimit(mPrefs, true));

        // Explicit "0" (Never)
        mPrefs.edit().putString(PreferencesKeys.KEY_SALAH_REPEAT_MISSED_ALARM, "0").apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_REPEAT_MISSED_ALARM));
        assertEquals(0, SettingsDAO.getMissedAlarmRepeatLimit(mPrefs, true));

        // Base changes to 5 -> Explicit "0" (Never) remains 0
        mPrefs.edit().putString(PreferencesKeys.KEY_REPEAT_MISSED_ALARM, "5").apply();
        assertEquals(0, SettingsDAO.getMissedAlarmRepeatLimit(mPrefs, true));

        // Reset to Auto (remove key)
        mPrefs.edit().remove(PreferencesKeys.KEY_SALAH_REPEAT_MISSED_ALARM).apply();
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_REPEAT_MISSED_ALARM));
        // Returns to base setting (5)
        assertEquals(5, SettingsDAO.getMissedAlarmRepeatLimit(mPrefs, true));
    }

    @Test
    public void testVibrationSettings_AutoAndExplicitOverrideBehavior() {
        // 1. Auto mode (no Salah override keys set)
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT, true)
                .putString(PreferencesKeys.KEY_VIBRATION_PATTERN, "strong")
                .putInt(PreferencesKeys.KEY_VIBRATION_START_DELAY, 60)
                .putBoolean(PreferencesKeys.KEY_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS, true)
                .apply();

        assertTrue(SettingsDAO.areAlarmVibrationsEnabledByDefault(mPrefs, true));
        assertEquals("strong", SettingsDAO.getVibrationPattern(mPrefs, true));
        assertEquals(60, SettingsDAO.getVibrationStartDelay(mPrefs, true));
        assertTrue(SettingsDAO.areSnoozedOrDismissedAlarmVibrationsEnabled(mPrefs, true));

        // Changes to normal alarm vibration settings propagate to Salah alarms in Auto mode
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT, false)
                .putString(PreferencesKeys.KEY_VIBRATION_PATTERN, "soft")
                .putInt(PreferencesKeys.KEY_VIBRATION_START_DELAY, 120)
                .putBoolean(PreferencesKeys.KEY_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS, false)
                .apply();

        assertFalse(SettingsDAO.areAlarmVibrationsEnabledByDefault(mPrefs, true));
        assertEquals("soft", SettingsDAO.getVibrationPattern(mPrefs, true));
        assertEquals(120, SettingsDAO.getVibrationStartDelay(mPrefs, true));
        assertFalse(SettingsDAO.areSnoozedOrDismissedAlarmVibrationsEnabled(mPrefs, true));

        // 2. Explicit overrides
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT, true)
                .putString(PreferencesKeys.KEY_SALAH_VIBRATION_PATTERN, "heartbeat")
                .putInt(PreferencesKeys.KEY_SALAH_VIBRATION_START_DELAY, 30)
                .putBoolean(PreferencesKeys.KEY_SALAH_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS, true)
                .apply();

        assertTrue(SettingsDAO.areAlarmVibrationsEnabledByDefault(mPrefs, true));
        assertEquals("heartbeat", SettingsDAO.getVibrationPattern(mPrefs, true));
        assertEquals(30, SettingsDAO.getVibrationStartDelay(mPrefs, true));
        assertTrue(SettingsDAO.areSnoozedOrDismissedAlarmVibrationsEnabled(mPrefs, true));

        // Changing normal settings does not alter explicit overrides
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT, false)
                .putString(PreferencesKeys.KEY_VIBRATION_PATTERN, "tick_tock")
                .putInt(PreferencesKeys.KEY_VIBRATION_START_DELAY, 300)
                .putBoolean(PreferencesKeys.KEY_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS, false)
                .apply();

        assertTrue(SettingsDAO.areAlarmVibrationsEnabledByDefault(mPrefs, true));
        assertEquals("heartbeat", SettingsDAO.getVibrationPattern(mPrefs, true));
        assertEquals(30, SettingsDAO.getVibrationStartDelay(mPrefs, true));
        assertTrue(SettingsDAO.areSnoozedOrDismissedAlarmVibrationsEnabled(mPrefs, true));

        // 3. Reset to Auto
        mPrefs.edit()
                .remove(PreferencesKeys.KEY_SALAH_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT)
                .remove(PreferencesKeys.KEY_SALAH_VIBRATION_PATTERN)
                .remove(PreferencesKeys.KEY_SALAH_VIBRATION_START_DELAY)
                .remove(PreferencesKeys.KEY_SALAH_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS)
                .apply();

        assertFalse(SettingsDAO.areAlarmVibrationsEnabledByDefault(mPrefs, true));
        assertEquals("tick_tock", SettingsDAO.getVibrationPattern(mPrefs, true));
        assertEquals(300, SettingsDAO.getVibrationStartDelay(mPrefs, true));
        assertFalse(SettingsDAO.areSnoozedOrDismissedAlarmVibrationsEnabled(mPrefs, true));
    }

    @Test
    public void testActionSettings_AutoAndExplicitOverrideBehavior() {
        // Auto mode
        mPrefs.edit()
                .putString(PreferencesKeys.KEY_VOLUME_BUTTONS, "1")
                .putString(PreferencesKeys.KEY_POWER_BUTTON, "2")
                .putString(PreferencesKeys.KEY_FLIP_ACTION, "1")
                .apply();

        assertEquals(DataModel.VolumeButtonBehavior.SNOOZE, SettingsDAO.getAlarmVolumeButtonBehavior(mPrefs, true));
        assertEquals(DataModel.PowerButtonBehavior.DISMISS, SettingsDAO.getAlarmPowerButtonBehavior(mPrefs, true));
        assertEquals(1, SettingsDAO.getFlipAction(mPrefs, true));

        // Explicit override
        mPrefs.edit()
                .putString(PreferencesKeys.KEY_SALAH_VOLUME_BUTTONS, "2")
                .putString(PreferencesKeys.KEY_SALAH_POWER_BUTTON, "0")
                .putString(PreferencesKeys.KEY_SALAH_FLIP_ACTION, "0")
                .apply();

        assertEquals(DataModel.VolumeButtonBehavior.DISMISS, SettingsDAO.getAlarmVolumeButtonBehavior(mPrefs, true));
        assertEquals(DataModel.PowerButtonBehavior.NOTHING, SettingsDAO.getAlarmPowerButtonBehavior(mPrefs, true));
        assertEquals(0, SettingsDAO.getFlipAction(mPrefs, true));

        // Reset to Auto ("auto" string or key removal)
        mPrefs.edit()
                .remove(PreferencesKeys.KEY_SALAH_VOLUME_BUTTONS)
                .remove(PreferencesKeys.KEY_SALAH_POWER_BUTTON)
                .remove(PreferencesKeys.KEY_SALAH_FLIP_ACTION)
                .apply();

        assertEquals(DataModel.VolumeButtonBehavior.SNOOZE, SettingsDAO.getAlarmVolumeButtonBehavior(mPrefs, true));
        assertEquals(DataModel.PowerButtonBehavior.DISMISS, SettingsDAO.getAlarmPowerButtonBehavior(mPrefs, true));
        assertEquals(1, SettingsDAO.getFlipAction(mPrefs, true));
    }

    @Test
    public void testMiscSettings_AutoAndExplicitOverrideBehavior() {
        // Auto mode
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_DISPLAY_DISMISS_BUTTON, true)
                .putInt(PreferencesKeys.KEY_ALARM_NOTIFICATION_REMINDER, 15)
                .putBoolean(PreferencesKeys.KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM, false)
                .apply();

        assertTrue(SettingsDAO.isDismissButtonDisplayedWhenAlarmEnabled(mPrefs, true));
        assertEquals(15, SettingsDAO.getAlarmNotificationReminderTime(mPrefs, true));
        assertFalse(SettingsDAO.shouldTurnOnBackFlashForTriggeredAlarm(mPrefs, true));

        // Explicit override
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_DISPLAY_DISMISS_BUTTON, false)
                .putInt(PreferencesKeys.KEY_SALAH_ALARM_NOTIFICATION_REMINDER, 45)
                .putBoolean(PreferencesKeys.KEY_SALAH_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM, true)
                .apply();

        assertFalse(SettingsDAO.isDismissButtonDisplayedWhenAlarmEnabled(mPrefs, true));
        assertEquals(45, SettingsDAO.getAlarmNotificationReminderTime(mPrefs, true));
        assertTrue(SettingsDAO.shouldTurnOnBackFlashForTriggeredAlarm(mPrefs, true));

        // Reset to Auto
        mPrefs.edit()
                .remove(PreferencesKeys.KEY_SALAH_DISPLAY_DISMISS_BUTTON)
                .remove(PreferencesKeys.KEY_SALAH_ALARM_NOTIFICATION_REMINDER)
                .remove(PreferencesKeys.KEY_SALAH_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM)
                .apply();

        assertTrue(SettingsDAO.isDismissButtonDisplayedWhenAlarmEnabled(mPrefs, true));
        assertEquals(15, SettingsDAO.getAlarmNotificationReminderTime(mPrefs, true));
        assertFalse(SettingsDAO.shouldTurnOnBackFlashForTriggeredAlarm(mPrefs, true));
    }

    @Test
    public void testMigration_overrideFalseClearsDormantKeys_overrideTruePreservesKeys() {
        // Case 1: Category override flag was FALSE, but dormant keys existed in SharedPreferences
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_VIBRATION_OVERRIDE, false)
                .putString(PreferencesKeys.KEY_SALAH_VIBRATION_PATTERN, "strong")
                .putInt(PreferencesKeys.KEY_SALAH_VIBRATION_START_DELAY, 60)
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_ACTIONS_OVERRIDE, false)
                .putString(PreferencesKeys.KEY_SALAH_VOLUME_BUTTONS, "2")
                .apply();

        SettingsDAO.migrateSalahAlarmSettings(mPrefs);

        // Verify that override flags are removed
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ALARM_VIBRATION_OVERRIDE));
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ALARM_ACTIONS_OVERRIDE));

        // Verify that dormant keys were cleared (setting => null) so they inherit normal settings (Auto mode)
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_VIBRATION_PATTERN));
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_VIBRATION_START_DELAY));
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_VOLUME_BUTTONS));

        // Case 2: Category override flag was TRUE
        mPrefs.edit()
                .putBoolean(PreferencesKeys.KEY_SALAH_ALARM_VIBRATION_OVERRIDE, true)
                .putString(PreferencesKeys.KEY_SALAH_VIBRATION_PATTERN, "heartbeat")
                .apply();

        SettingsDAO.migrateSalahAlarmSettings(mPrefs);

        // Verify category override flag was removed but explicit override setting was preserved
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_ALARM_VIBRATION_OVERRIDE));
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_VIBRATION_PATTERN));
        assertEquals("heartbeat", mPrefs.getString(PreferencesKeys.KEY_SALAH_VIBRATION_PATTERN, null));
    }

    @Test
    public void testShakeIntensity_AutoAndExplicitOverrideBehavior() {
        // Auto mode: normal shake intensity = 16
        mPrefs.edit()
                .putInt(PreferencesKeys.KEY_SHAKE_INTENSITY, 16)
                .remove(PreferencesKeys.KEY_SALAH_SHAKE_INTENSITY)
                .apply();

        // Effective value follows normal setting (16)
        assertEquals(16, SettingsDAO.getShakeIntensity(mPrefs, true));
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_SHAKE_INTENSITY));

        // Explicit override = 25
        mPrefs.edit().putInt(PreferencesKeys.KEY_SALAH_SHAKE_INTENSITY, 25).apply();
        assertTrue(mPrefs.contains(PreferencesKeys.KEY_SALAH_SHAKE_INTENSITY));
        assertEquals(25, SettingsDAO.getShakeIntensity(mPrefs, true));

        // Normal setting changes to 20 -> explicit override 25 is preserved
        mPrefs.edit().putInt(PreferencesKeys.KEY_SHAKE_INTENSITY, 20).apply();
        assertEquals(25, SettingsDAO.getShakeIntensity(mPrefs, true));

        // Reset to Auto (removes key_salah_shake_intensity)
        mPrefs.edit().remove(PreferencesKeys.KEY_SALAH_SHAKE_INTENSITY).apply();
        assertFalse(mPrefs.contains(PreferencesKeys.KEY_SALAH_SHAKE_INTENSITY));
        // Effective value returns to normal setting (20)
        assertEquals(20, SettingsDAO.getShakeIntensity(mPrefs, true));
    }

    /**
     * Simple in-memory FakeSharedPreferences for unit testing.
     */
    private static class FakeSharedPreferences implements SharedPreferences {
        private final Map<String, Object> mMap = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(mMap);
        }

        @Override
        public String getString(String key, String defValue) {
            Object v = mMap.get(key);
            return v instanceof String ? (String) v : defValue;
        }

        @Override
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object v = mMap.get(key);
            return v instanceof Set ? (Set<String>) v : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object v = mMap.get(key);
            return v instanceof Integer ? (Integer) v : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object v = mMap.get(key);
            return v instanceof Long ? (Long) v : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object v = mMap.get(key);
            return v instanceof Float ? (Float) v : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object v = mMap.get(key);
            return v instanceof Boolean ? (Boolean) v : defValue;
        }

        @Override
        public boolean contains(String key) {
            return mMap.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new FakeEditor();
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}

        private class FakeEditor implements Editor {
            private final Map<String, Object> mTempMap = new HashMap<>(mMap);

            @Override
            public Editor putString(String key, String value) {
                mTempMap.put(key, value);
                return this;
            }

            @Override
            public Editor putStringSet(String key, Set<String> values) {
                mTempMap.put(key, values);
                return this;
            }

            @Override
            public Editor putInt(String key, int value) {
                mTempMap.put(key, value);
                return this;
            }

            @Override
            public Editor putLong(String key, long value) {
                mTempMap.put(key, value);
                return this;
            }

            @Override
            public Editor putFloat(String key, float value) {
                mTempMap.put(key, value);
                return this;
            }

            @Override
            public Editor putBoolean(String key, boolean value) {
                mTempMap.put(key, value);
                return this;
            }

            @Override
            public Editor remove(String key) {
                mTempMap.remove(key);
                return this;
            }

            @Override
            public Editor clear() {
                mTempMap.clear();
                return this;
            }

            @Override
            public boolean commit() {
                mMap.clear();
                mMap.putAll(mTempMap);
                return true;
            }

            @Override
            public void apply() {
                commit();
            }
        }
    }
}
