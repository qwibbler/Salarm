// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings;

import static android.app.Activity.RESULT_OK;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_ALARM_VOLUME;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_VIBRATION_START_DELAY;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.TIMEOUT_NEVER;
import static com.qwibbler.salarm.settings.PreferencesKeys.*;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.view.HapticFeedbackConstantsCompat;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.SwitchPreferenceCompat;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.alarms.AlarmUpdateHandler;
import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.base.BaseSettingsScreenFragment;
import com.qwibbler.salarm.data.DataModel;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.data.Weekdays;
import com.qwibbler.salarm.dialogfragment.AlarmSnoozeDurationDialogFragment;
import com.qwibbler.salarm.dialogfragment.AutoSilenceDurationDialogFragment;
import com.qwibbler.salarm.dialogfragment.DismissAfterDialogFragment;
import com.qwibbler.salarm.dialogfragment.VibrationPatternDialogFragment;
import com.qwibbler.salarm.dialogfragment.VibrationStartDelayDialogFragment;
import com.qwibbler.salarm.dialogfragment.VolumeCrescendoDurationDialogFragment;
import com.qwibbler.salarm.provider.Alarm;
import com.qwibbler.salarm.ringtone.RingtonePickerActivity;
import com.qwibbler.salarm.settings.custompreference.AlarmSnoozeDurationPreference;
import com.qwibbler.salarm.settings.custompreference.AlarmVolumePreference;
import com.qwibbler.salarm.settings.custompreference.AutoSilenceDurationPreference;
import com.qwibbler.salarm.settings.custompreference.CustomSliderPreference;
import com.qwibbler.salarm.settings.custompreference.DismissAfterPreference;
import com.qwibbler.salarm.settings.custompreference.VibrationPatternPreference;
import com.qwibbler.salarm.settings.custompreference.VibrationStartDelayPreference;
import com.qwibbler.salarm.settings.custompreference.VolumeCrescendoDurationPreference;
import com.qwibbler.salarm.uicomponents.CustomDialog;
import com.qwibbler.salarm.uicomponents.toast.CustomToast;
import com.qwibbler.salarm.utils.DeviceUtils;
import com.qwibbler.salarm.utils.FileUtils;
import com.qwibbler.salarm.utils.LogUtils;
import com.qwibbler.salarm.utils.RingtoneUtils;
import com.qwibbler.salarm.utils.ThemeUtils;
import com.qwibbler.salarm.utils.Utils;

import java.util.List;

public class AlarmSettingsFragment extends BaseSettingsScreenFragment
    implements Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

    private static final String KEY_PENDING_DIALOG_PREF_KEY = "pending_dialog_pref_key";
    Preference mAlarmDisplayCustomizationPref;
    Preference mAlarmFontPref;
    private final ActivityResultLauncher<Intent> fontPickerLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() != RESULT_OK) {
                return;
            }

            Intent intent = result.getData();
            final Uri sourceUri = intent == null ? null : intent.getData();
            if (sourceUri == null) {
                return;
            }

            final Context appContext = requireContext().getApplicationContext();

            // Take persistent permission
            appContext.getContentResolver().takePersistableUriPermission(sourceUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);

            String safeTitle = FileUtils.toSafeFileName(FILE_ALARM_FONT);
            String oldFontPath = mPrefs.getString(KEY_ALARM_FONT, null);

            AppExecutors.getDiskIO().execute(() -> {
                // Delete the old font if it exists
                FileUtils.clearFile(oldFontPath);

                // Clear the font cache
                ThemeUtils.removeFontFromCache(oldFontPath);

                // Copy the new font to the device's protected storage
                Uri copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle);

                // Save the new path
                if (copiedUri != null) {
                    mPrefs.edit().putString(KEY_ALARM_FONT, copiedUri.getPath()).apply();
                }

                AppExecutors.getMainThread().post(() -> {
                    if (copiedUri != null) {
                        CustomToast.show(appContext, R.string.custom_font_toast_message_selected);
                    } else {
                        CustomToast.show(appContext, "Error importing font");
                    }

                    if (!isAdded() || mAlarmFontPref == null) {
                        return;
                    }

                    if (copiedUri != null) {
                        mAlarmFontPref.setTitle(getString(R.string.custom_font_title_variant));
                    } else {
                        mAlarmFontPref.setTitle(getString(R.string.custom_font_title));
                    }
                });
            });
        });
    ListPreference mMaterialTimePickerStylePref;
    ListPreference mMaterialDatePickerStylePref;
    Preference mAlarmRingtonePref;
    AutoSilenceDurationPreference mAlarmAutoSilencePref;
    SwitchPreferenceCompat mEnablePerAlarmAutoSilencePref;
    AlarmSnoozeDurationPreference mAlarmSnoozeDurationPref;
    SwitchPreferenceCompat mEnablePerAlarmSnoozeDurationPref;
    DismissAfterPreference mDismissAfterPref;
    SwitchPreferenceCompat mEnablePerAlarmDismissAfterPref;
    ListPreference mRepeatMissedAlarmPref;
    SwitchPreferenceCompat mEnablePerAlarmMissedRepeatLimitPref;
    AlarmVolumePreference mAlarmVolumePref;
    SwitchPreferenceCompat mEnablePerAlarmVolumePref;
    VolumeCrescendoDurationPreference mAlarmVolumeCrescendoDurationPref;
    SwitchPreferenceCompat mEnablePerAlarmVolumeCrescendoDurationPref;
    SwitchPreferenceCompat mAdvancedAudioPlaybackPref;
    SwitchPreferenceCompat mAutoRoutingToExternalAudioDevicePref;
    SwitchPreferenceCompat mSystemMediaVolumePref;
    CustomSliderPreference mExternalAudioDeviceVolumePref;
    PreferenceCategory mAlarmVibrationCategory;
    VibrationPatternPreference mVibrationPatternPref;
    SwitchPreferenceCompat mEnablePerAlarmVibrationPatternPref;
    SwitchPreferenceCompat mEnableAlarmVibrationsByDefaultPref;
    SwitchPreferenceCompat mEnableSnoozedOrDismissedAlarmVibrationsPref;
    ListPreference mVolumeButtonsPref;
    ListPreference mPowerButtonPref;
    ListPreference mHeadphonesButtonPref;
    ListPreference mFlipActionPref;
    ListPreference mShakeActionPref;
    CustomSliderPreference mShakeIntensityPref;
    ListPreference mSortAlarmPref;
    SwitchPreferenceCompat mDisplayEnabledAlarmsFirstPref;
    SwitchPreferenceCompat mEnableAlarmFabLongPressPref;
    ListPreference mWeekStartPref;
    SwitchPreferenceCompat mDisplayDismissButtonPref;
    SwitchPreferenceCompat mTurnOnBackFlashForTriggeredAlarmPref;
    SwitchPreferenceCompat mDeleteOccasionalAlarmByDefaultPref;
    SwitchPreferenceCompat mDisplayLowAlarmVolumeWarningPref;
    SwitchPreferenceCompat mDisplayAlarmTagsPref;
    SwitchPreferenceCompat mAutoTagAlarmsPref;
    EditTextPreference mAutoTagSalahNamePref;
    EditTextPreference mAutoTagMasjidNamePref;
    EditTextPreference mAutoTagInternationalNamePref;
    private String mPendingDialogPrefKey = null;
    private AudioManager mAudioManager;
    private AudioDeviceCallback mAudioDeviceCallback;
    private AlarmUpdateHandler mAlarmUpdateHandler;
    private boolean mHasExternalAudioDeviceConnected;

    @Override
    protected String getFragmentTitle() {
        return getString(R.string.alarm_settings);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mAudioManager = requireContext().getApplicationContext().getSystemService(AudioManager.class);
        mHasExternalAudioDeviceConnected = RingtoneUtils.hasExternalAudioDeviceConnected(requireContext(), mPrefs);
        mAlarmUpdateHandler = new AlarmUpdateHandler(requireContext(), null, null);

        addPreferencesFromResource(R.xml.settings_alarm);

        mAlarmDisplayCustomizationPref = findPreference(KEY_ALARM_DISPLAY_CUSTOMIZATION);
        mAlarmFontPref = findPreference(KEY_ALARM_FONT);
        mMaterialTimePickerStylePref = findPreference(KEY_MATERIAL_TIME_PICKER_STYLE);
        mMaterialDatePickerStylePref = findPreference(KEY_MATERIAL_DATE_PICKER_STYLE);
        mAlarmRingtonePref = findPreference(KEY_DEFAULT_ALARM_RINGTONE);
        mAlarmAutoSilencePref = findPreference(KEY_AUTO_SILENCE_DURATION);
        mEnablePerAlarmAutoSilencePref = findPreference(KEY_ENABLE_PER_ALARM_AUTO_SILENCE);
        mAlarmSnoozeDurationPref = findPreference(KEY_ALARM_SNOOZE_DURATION);
        mEnablePerAlarmSnoozeDurationPref = findPreference(KEY_ENABLE_PER_ALARM_SNOOZE_DURATION);
        mDismissAfterPref = findPreference(KEY_ALARM_DISMISS_AFTER);
        mEnablePerAlarmDismissAfterPref = findPreference(KEY_ENABLE_PER_ALARM_DISMISS_AFTER);
        mRepeatMissedAlarmPref = findPreference(KEY_REPEAT_MISSED_ALARM);
        mEnablePerAlarmMissedRepeatLimitPref = findPreference(KEY_ENABLE_PER_ALARM_MISSED_REPEAT_LIMIT);
        mAlarmVolumePref = findPreference(KEY_ALARM_VOLUME_SETTING);
        mEnablePerAlarmVolumePref = findPreference(KEY_ENABLE_PER_ALARM_VOLUME);
        mAlarmVolumeCrescendoDurationPref = findPreference(KEY_ALARM_VOLUME_CRESCENDO_DURATION);
        mEnablePerAlarmVolumeCrescendoDurationPref = findPreference(KEY_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION);
        mAdvancedAudioPlaybackPref = findPreference(KEY_ADVANCED_AUDIO_PLAYBACK);
        mAutoRoutingToExternalAudioDevicePref = findPreference(KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE);
        mSystemMediaVolumePref = findPreference(KEY_SYSTEM_MEDIA_VOLUME);
        mExternalAudioDeviceVolumePref = findPreference(KEY_EXTERNAL_AUDIO_DEVICE_VOLUME);
        mAlarmVibrationCategory = findPreference(KEY_ALARM_VIBRATION_CATEGORY);
        mEnableAlarmVibrationsByDefaultPref = findPreference(KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT);
        mVibrationPatternPref = findPreference(KEY_VIBRATION_PATTERN);
        mEnablePerAlarmVibrationPatternPref = findPreference(KEY_ENABLE_PER_ALARM_VIBRATION_PATTERN);
        mEnableSnoozedOrDismissedAlarmVibrationsPref = findPreference(KEY_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS);
        mVolumeButtonsPref = findPreference(KEY_VOLUME_BUTTONS);
        mPowerButtonPref = findPreference(KEY_POWER_BUTTON);
        mHeadphonesButtonPref = findPreference(KEY_HEADPHONES_BUTTON);
        mFlipActionPref = findPreference(KEY_FLIP_ACTION);
        mShakeActionPref = findPreference(KEY_SHAKE_ACTION);
        mShakeIntensityPref = findPreference(KEY_SHAKE_INTENSITY);
        mSortAlarmPref = findPreference(KEY_SORT_ALARM);
        mDisplayEnabledAlarmsFirstPref = findPreference(KEY_DISPLAY_ENABLED_ALARMS_FIRST);
        mEnableAlarmFabLongPressPref = findPreference(KEY_ENABLE_ALARM_FAB_LONG_PRESS);
        mWeekStartPref = findPreference(KEY_WEEK_START);
        mDisplayDismissButtonPref = findPreference(KEY_DISPLAY_DISMISS_BUTTON);
        mTurnOnBackFlashForTriggeredAlarmPref = findPreference(KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM);
        mDeleteOccasionalAlarmByDefaultPref = findPreference(KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT);
        mDisplayLowAlarmVolumeWarningPref = findPreference(KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING);
        mDisplayAlarmTagsPref = findPreference(KEY_DISPLAY_ALARM_TAGS);
        mAutoTagAlarmsPref = findPreference(KEY_AUTO_TAG_ALARMS);
        mAutoTagSalahNamePref = findPreference(KEY_AUTO_TAG_SALAH_NAME);
        mAutoTagMasjidNamePref = findPreference(KEY_AUTO_TAG_MASJID_NAME);
        mAutoTagInternationalNamePref = findPreference(KEY_AUTO_TAG_INTERNATIONAL_NAME);

        if (savedInstanceState != null) {
            mPendingDialogPrefKey = savedInstanceState.getString(KEY_PENDING_DIALOG_PREF_KEY, null);
        }

        setupPreferences();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        outState.putString(KEY_PENDING_DIALOG_PREF_KEY, mPendingDialogPrefKey);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        setupFragmentResultListeners();
    }

    @Override
    public void onResume() {
        super.onResume();

        if (mPendingDialogPrefKey != null && (mActiveDialog == null || !mActiveDialog.isShowing())) {
            triggerDisableSettingDialog(mPendingDialogPrefKey);
        }

        restoreCustomFileDialogIfNeeded(KEY_ALARM_FONT, mAlarmFontPref, fontPickerLauncher, null);

        updateRingtonePreferences();

        if (mHasExternalAudioDeviceConnected) {
            mAlarmVolumePref.setTitle(R.string.disconnect_external_audio_device_title);
            mExternalAudioDeviceVolumePref.setTitle(R.string.external_audio_device_volume_title);
        } else {
            mAlarmVolumePref.setTitle(R.string.alarm_volume_title);
            mExternalAudioDeviceVolumePref.setTitle(R.string.connect_external_audio_device_title);
        }

        if (mAudioDeviceCallback == null) {
            initAudioDeviceCallback();
        }
    }

    @Override
    public void onStop() {
        super.onStop();

        stopRingtonePreview();

        if (mAudioDeviceCallback != null) {
            mAudioManager.unregisterAudioDeviceCallback(mAudioDeviceCallback);
            mAudioDeviceCallback = null;
        }
    }

    @Override
    public void onDestroy() {
        nullifyPreferenceListeners(mAlarmDisplayCustomizationPref, mAlarmFontPref, mMaterialTimePickerStylePref,
            mMaterialDatePickerStylePref, mAlarmRingtonePref, mAlarmAutoSilencePref, mEnablePerAlarmAutoSilencePref,
            mAlarmSnoozeDurationPref, mEnablePerAlarmSnoozeDurationPref, mDismissAfterPref, mEnablePerAlarmDismissAfterPref,
            mRepeatMissedAlarmPref, mEnablePerAlarmMissedRepeatLimitPref,
            mAlarmVolumePref, mEnablePerAlarmVolumePref, mAlarmVolumeCrescendoDurationPref, mEnablePerAlarmVolumeCrescendoDurationPref,
            mAdvancedAudioPlaybackPref, mAutoRoutingToExternalAudioDevicePref, mSystemMediaVolumePref, mExternalAudioDeviceVolumePref,
            mAlarmVibrationCategory, mEnableAlarmVibrationsByDefaultPref, mVibrationPatternPref, mEnablePerAlarmVibrationPatternPref,
            mEnableSnoozedOrDismissedAlarmVibrationsPref, mVolumeButtonsPref, mPowerButtonPref, mHeadphonesButtonPref, mFlipActionPref,
            mShakeActionPref, mShakeIntensityPref, mSortAlarmPref, mDisplayEnabledAlarmsFirstPref, mEnableAlarmFabLongPressPref,
            mWeekStartPref, mDisplayDismissButtonPref, mTurnOnBackFlashForTriggeredAlarmPref, mDeleteOccasionalAlarmByDefaultPref,
            mDisplayLowAlarmVolumeWarningPref);

        mAudioManager = null;
        mAlarmUpdateHandler = null;

        nullifyAllPrefs();

        super.onDestroy();
    }

    @Override
    public boolean onPreferenceChange(Preference pref, Object newValue) {
        switch (pref.getKey()) {
            case KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING, KEY_DISPLAY_ENABLED_ALARMS_FIRST, KEY_ENABLE_ALARM_FAB_LONG_PRESS,
                 KEY_DISPLAY_DISMISS_BUTTON, KEY_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS, KEY_DISPLAY_ALARM_TAGS,
                 KEY_AUTO_TAG_ALARMS -> Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

            case KEY_AUTO_TAG_SALAH_NAME -> {
                if (mAutoTagSalahNamePref != null) {
                    mAutoTagSalahNamePref.setSummary((String) newValue);
                }
            }

            case KEY_AUTO_TAG_MASJID_NAME -> {
                if (mAutoTagMasjidNamePref != null) {
                    mAutoTagMasjidNamePref.setSummary((String) newValue);
                }
            }

            case KEY_AUTO_TAG_INTERNATIONAL_NAME -> {
                if (mAutoTagInternationalNamePref != null) {
                    mAutoTagInternationalNamePref.setSummary((String) newValue);
                }
            }

            case KEY_ENABLE_PER_ALARM_AUTO_SILENCE -> {
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                if ((boolean) newValue) {
                    AppExecutors.getDiskIO().execute(() -> {
                        List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                        for (Alarm alarm : currentAlarms) {
                            alarm.autoSilenceDuration = SettingsDAO.getAlarmTimeout(mPrefs);
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        }
                    });
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_PER_ALARM_AUTO_SILENCE);
                    return false;
                }
            }

            case KEY_ENABLE_PER_ALARM_SNOOZE_DURATION -> {
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                if ((boolean) newValue) {
                    AppExecutors.getDiskIO().execute(() -> {
                        List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                        for (Alarm alarm : currentAlarms) {
                            alarm.snoozeDuration = SettingsDAO.getSnoozeLength(mPrefs);
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        }
                    });
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_PER_ALARM_SNOOZE_DURATION);
                    return false;
                }
            }

            case KEY_ENABLE_PER_ALARM_DISMISS_AFTER -> {
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                if ((boolean) newValue) {
                    AppExecutors.getDiskIO().execute(() -> {
                        List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                        for (Alarm alarm : currentAlarms) {
                            alarm.dismissAfter = SettingsDAO.getAlarmDismissAfter(mPrefs);
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        }
                    });
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_PER_ALARM_DISMISS_AFTER);
                    return false;
                }
            }

            case KEY_ENABLE_PER_ALARM_MISSED_REPEAT_LIMIT -> {
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                if ((boolean) newValue) {
                    AppExecutors.getDiskIO().execute(() -> {
                        List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                        for (Alarm alarm : currentAlarms) {
                            alarm.missedAlarmRepeatLimit = SettingsDAO.getMissedAlarmRepeatLimit(mPrefs);
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        }
                    });
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_PER_ALARM_MISSED_REPEAT_LIMIT);
                    return false;
                }
            }

            case KEY_REPEAT_MISSED_ALARM -> {
                final int index = mRepeatMissedAlarmPref.findIndexOfValue((String) newValue);
                mRepeatMissedAlarmPref.setSummary(mRepeatMissedAlarmPref.getEntries()[index]);

                AppExecutors.getDiskIO().execute(() -> {
                    List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                    for (Alarm alarm : currentAlarms) {
                        boolean isSalah = alarm.relationalRuleId != -1;
                        if (!isSalah && SettingsDAO.isPerAlarmMissedRepeatLimitDisabled(mPrefs, false)) {
                            alarm.missedAlarmRepeatLimit = Integer.parseInt((String) newValue);
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        } else if (isSalah && SettingsDAO.isPerAlarmMissedRepeatLimitDisabled(mPrefs, true)) {
                            alarm.missedAlarmRepeatLimit = SettingsDAO.getMissedAlarmRepeatLimit(mPrefs, true);
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        }
                    }
                });
            }

            case KEY_ENABLE_PER_ALARM_VOLUME -> {
                stopRingtonePreview();

                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                if ((boolean) newValue) {
                    AppExecutors.getDiskIO().execute(() -> {
                        List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                        for (Alarm alarm : currentAlarms) {
                            alarm.alarmVolume = mAudioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        }
                    });
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_PER_ALARM_VOLUME);
                    return false;
                }
            }

            case KEY_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION -> {
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                if ((boolean) newValue) {
                    AppExecutors.getDiskIO().execute(() -> {
                        List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                        for (Alarm alarm : currentAlarms) {
                            alarm.crescendoDuration = SettingsDAO.getAlarmVolumeCrescendoDuration(mPrefs);
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        }
                    });
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION);
                    return false;
                }
            }

            case KEY_ENABLE_PER_ALARM_VIBRATION_PATTERN -> {
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                if ((boolean) newValue) {
                    AppExecutors.getDiskIO().execute(() -> {
                        List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                        for (Alarm alarm : currentAlarms) {
                            alarm.vibrationPattern = SettingsDAO.getVibrationPattern(mPrefs);
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        }
                    });
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_PER_ALARM_VIBRATION_PATTERN);
                    return false;
                }
            }

            case KEY_ADVANCED_AUDIO_PLAYBACK -> {
                stopRingtonePreview();

                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                boolean isAdvancedAudioPlaybackEnabled = (boolean) newValue;

                mAutoRoutingToExternalAudioDevicePref.setVisible(isAdvancedAudioPlaybackEnabled);
                mSystemMediaVolumePref.setVisible(isAdvancedAudioPlaybackEnabled && SettingsDAO.isAutoRoutingToExternalAudioDevice(mPrefs));
                mExternalAudioDeviceVolumePref.setVisible(isAdvancedAudioPlaybackEnabled
                    && SettingsDAO.isAutoRoutingToExternalAudioDevice(mPrefs)
                    && SettingsDAO.shouldUseCustomMediaVolume(mPrefs));
                mHeadphonesButtonPref.setVisible(isAdvancedAudioPlaybackEnabled
                    && SettingsDAO.isAutoRoutingToExternalAudioDevice(mPrefs));
            }

            case KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE -> {
                stopRingtonePreview();

                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                boolean isAutoRoutingToExternalAudioDevice = (boolean) newValue;

                mSystemMediaVolumePref.setVisible(isAutoRoutingToExternalAudioDevice);
                mExternalAudioDeviceVolumePref.setVisible(isAutoRoutingToExternalAudioDevice
                    && SettingsDAO.shouldUseCustomMediaVolume(mPrefs));
                mHeadphonesButtonPref.setVisible(isAutoRoutingToExternalAudioDevice);
            }

            case KEY_SYSTEM_MEDIA_VOLUME -> {
                stopRingtonePreview();
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
                mExternalAudioDeviceVolumePref.setVisible(!(boolean) newValue);
            }

            case KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT -> {
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                if ((boolean) newValue) {
                    AppExecutors.getDiskIO().execute(() -> {
                        List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                        for (Alarm alarm : currentAlarms) {
                            alarm.vibrate = true;
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        }
                    });
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT);
                    return false;
                }
            }

            case KEY_VOLUME_BUTTONS, KEY_POWER_BUTTON, KEY_HEADPHONES_BUTTON, KEY_FLIP_ACTION, KEY_MATERIAL_TIME_PICKER_STYLE,
                 KEY_MATERIAL_DATE_PICKER_STYLE, KEY_SORT_ALARM, KEY_VIBRATION_PATTERN -> {
                final ListPreference preference = (ListPreference) pref;
                final int index = preference.findIndexOfValue((String) newValue);
                preference.setSummary(preference.getEntries()[index]);
            }

            case KEY_SHAKE_ACTION -> {
                final int index = mShakeActionPref.findIndexOfValue((String) newValue);
                mShakeActionPref.setSummary(mShakeActionPref.getEntries()[index]);
                // index == 2 --> Nothing
                mShakeIntensityPref.setVisible(index != 2);
            }

            case KEY_WEEK_START -> {
                final int index = mWeekStartPref.findIndexOfValue((String) newValue);
                mWeekStartPref.setSummary(mWeekStartPref.getEntries()[index]);
            }

            case KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM -> {
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                AppExecutors.getDiskIO().execute(() -> {
                    List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                    for (Alarm alarm : currentAlarms) {
                        alarm.flash = (boolean) newValue;
                        mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                    }
                });
            }

            case KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT -> {
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                if ((boolean) newValue) {
                    AppExecutors.getDiskIO().execute(() -> {
                        List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                        for (Alarm alarm : currentAlarms) {
                            alarm.deleteAfterUse = true;
                            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                        }
                    });
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT);
                    return false;
                }
            }
        }

        return true;
    }

    @Override
    public boolean onPreferenceClick(@NonNull Preference pref) {
        final Context context = getActivity();
        if (context == null) {
            return false;
        }

        switch (pref.getKey()) {
            case KEY_ALARM_DISPLAY_CUSTOMIZATION -> animateAndShowFragment(new AlarmDisplayCustomizationFragment());

            case KEY_ALARM_FONT -> selectCustomFile(mAlarmFontPref, fontPickerLauncher, SettingsDAO.getAlarmFont(mPrefs), KEY_ALARM_FONT,
                true, null);

            case KEY_DEFAULT_ALARM_RINGTONE -> startActivity(RingtonePickerActivity.createAlarmRingtonePickerIntentForSettings(context));
        }

        return true;
    }

    @Override
    public void onDisplayPreferenceDialog(@NonNull Preference pref) {
        if (pref instanceof AutoSilenceDurationPreference autoSilenceDurationPreference) {
            int currentValue = autoSilenceDurationPreference.getAutoSilenceDuration();
            AutoSilenceDurationDialogFragment dialogFragment = AutoSilenceDurationDialogFragment.newInstance(pref.getKey(), currentValue);
            AutoSilenceDurationDialogFragment.show(getParentFragmentManager(), dialogFragment);
        } else if (pref instanceof AlarmSnoozeDurationPreference alarmSnoozeDurationPreference) {
            int currentValue = alarmSnoozeDurationPreference.getSnoozeDuration();
            AlarmSnoozeDurationDialogFragment dialogFragment = AlarmSnoozeDurationDialogFragment.newInstance(pref.getKey(), currentValue);
            AlarmSnoozeDurationDialogFragment.show(getParentFragmentManager(), dialogFragment);
        } else if (pref instanceof DismissAfterPreference dismissAfterPreference) {
            int currentValue = dismissAfterPreference.getDismissAfter();
            DismissAfterDialogFragment dialogFragment = DismissAfterDialogFragment.newInstance(pref.getKey(), currentValue);
            DismissAfterDialogFragment.show(getParentFragmentManager(), dialogFragment);
        } else if (pref instanceof VolumeCrescendoDurationPreference volumeCrescendoDurationPreference) {
            int currentValue = volumeCrescendoDurationPreference.getVolumeCrescendoDuration();
            VolumeCrescendoDurationDialogFragment dialogFragment =
                VolumeCrescendoDurationDialogFragment.newInstance(pref.getKey(), currentValue);
            VolumeCrescendoDurationDialogFragment.show(getParentFragmentManager(), dialogFragment);
        } else if (pref instanceof VibrationPatternPreference vibrationPatternPreference) {
            String currentValue = vibrationPatternPreference.getPattern();
            VibrationPatternDialogFragment dialogFragment = VibrationPatternDialogFragment.newInstance(pref.getKey(), currentValue);
            VibrationPatternDialogFragment.show(getParentFragmentManager(), dialogFragment);
        } else if (pref instanceof VibrationStartDelayPreference vibrationStartDelayPreference) {
            int currentValue = vibrationStartDelayPreference.getVibrationStartDelay();
            VibrationStartDelayDialogFragment dialogFragment = VibrationStartDelayDialogFragment.newInstance(pref.getKey(), currentValue,
                currentValue == DEFAULT_VIBRATION_START_DELAY);
            VibrationStartDelayDialogFragment.show(getParentFragmentManager(), dialogFragment);
        } else {
            super.onDisplayPreferenceDialog(pref);
        }
    }

    private void setupPreferences() {
        final boolean isAdvancedAudioPlaybackEnabled = SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs);
        final boolean isAutoRoutingToExternalAudioDevice = SettingsDAO.isAutoRoutingToExternalAudioDevice(mPrefs);

        mAlarmDisplayCustomizationPref.setOnPreferenceClickListener(this);

        mAlarmFontPref.setTitle(getString(SettingsDAO.getAlarmFont(mPrefs) == null
            ? R.string.custom_font_title
            : R.string.custom_font_title_variant));
        mAlarmFontPref.setOnPreferenceClickListener(this);

        mMaterialTimePickerStylePref.setOnPreferenceChangeListener(this);
        mMaterialTimePickerStylePref.setSummary(mMaterialTimePickerStylePref.getEntry());

        mMaterialDatePickerStylePref.setOnPreferenceChangeListener(this);
        mMaterialDatePickerStylePref.setSummary(mMaterialDatePickerStylePref.getEntry());

        mAlarmRingtonePref.setOnPreferenceClickListener(this);

        mEnablePerAlarmAutoSilencePref.setOnPreferenceChangeListener(this);

        mEnablePerAlarmSnoozeDurationPref.setOnPreferenceChangeListener(this);

        mEnablePerAlarmDismissAfterPref.setOnPreferenceChangeListener(this);

        updateMissedAlarmPrefsVisibility(SettingsDAO.getAlarmTimeout(mPrefs), SettingsDAO.getSnoozeLength(mPrefs));

        mRepeatMissedAlarmPref.setOnPreferenceChangeListener(this);
        mRepeatMissedAlarmPref.setSummary(mRepeatMissedAlarmPref.getEntry());

        mEnablePerAlarmMissedRepeatLimitPref.setOnPreferenceChangeListener(this);

        if (mAlarmVolumePref.isVisible()) {
            mAlarmVolumePref.setEnabled(!mHasExternalAudioDeviceConnected);
        }

        mEnablePerAlarmVolumePref.setOnPreferenceChangeListener(this);

        mEnablePerAlarmVolumeCrescendoDurationPref.setOnPreferenceChangeListener(this);

        mAdvancedAudioPlaybackPref.setOnPreferenceChangeListener(this);

        mAutoRoutingToExternalAudioDevicePref.setVisible(isAdvancedAudioPlaybackEnabled);
        mAutoRoutingToExternalAudioDevicePref.setEnabled(mHasExternalAudioDeviceConnected);
        mAutoRoutingToExternalAudioDevicePref.setOnPreferenceChangeListener(this);

        mSystemMediaVolumePref.setVisible(isAdvancedAudioPlaybackEnabled && isAutoRoutingToExternalAudioDevice);
        mSystemMediaVolumePref.setOnPreferenceChangeListener(this);

        mExternalAudioDeviceVolumePref.setVisible(isAdvancedAudioPlaybackEnabled
            && isAutoRoutingToExternalAudioDevice
            && SettingsDAO.shouldUseCustomMediaVolume(mPrefs));
        mExternalAudioDeviceVolumePref.setEnabled(mExternalAudioDeviceVolumePref.isVisible() && mHasExternalAudioDeviceConnected);

        mAlarmVibrationCategory.setVisible(DeviceUtils.hasVibrator(requireContext()));

        mEnableAlarmVibrationsByDefaultPref.setOnPreferenceChangeListener(this);

        mEnablePerAlarmVibrationPatternPref.setOnPreferenceChangeListener(this);

        mEnableSnoozedOrDismissedAlarmVibrationsPref.setOnPreferenceChangeListener(this);

        mVolumeButtonsPref.setOnPreferenceChangeListener(this);
        mVolumeButtonsPref.setSummary(mVolumeButtonsPref.getEntry());

        mPowerButtonPref.setOnPreferenceChangeListener(this);
        mPowerButtonPref.setSummary(mPowerButtonPref.getEntry());

        mHeadphonesButtonPref.setVisible(isAdvancedAudioPlaybackEnabled && isAutoRoutingToExternalAudioDevice);
        mHeadphonesButtonPref.setOnPreferenceChangeListener(this);
        mHeadphonesButtonPref.setSummary(mHeadphonesButtonPref.getEntry());

        SensorManager sensorManager = requireContext().getApplicationContext().getSystemService(SensorManager.class);
        if (sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) == null) {
            mFlipActionPref.setValue("0");
            mShakeActionPref.setValue("0");
            mFlipActionPref.setVisible(false);
            mShakeActionPref.setVisible(false);
        } else {
            mFlipActionPref.setSummary(mFlipActionPref.getEntry());
            mFlipActionPref.setOnPreferenceChangeListener(this);
            mShakeActionPref.setSummary(mShakeActionPref.getEntry());
            mShakeActionPref.setOnPreferenceChangeListener(this);

            // shakeActionIndex == 2 --> Nothing
            final int shakeActionIndex = mShakeActionPref.findIndexOfValue(String.valueOf(SettingsDAO.getShakeAction(mPrefs)));
            mShakeIntensityPref.setVisible(shakeActionIndex != 2);
        }

        mSortAlarmPref.setOnPreferenceChangeListener(this);
        mSortAlarmPref.setSummary(mSortAlarmPref.getEntry());

        mDisplayEnabledAlarmsFirstPref.setOnPreferenceChangeListener(this);

        mEnableAlarmFabLongPressPref.setOnPreferenceChangeListener(this);

        // Set the default first day of the week programmatically
        final Weekdays.Order weekdayOrder = SettingsDAO.getWeekdayOrder(mPrefs);
        final Integer firstDay = weekdayOrder.getCalendarDays().get(0);
        final String value = String.valueOf(firstDay);
        final int index = mWeekStartPref.findIndexOfValue(value);
        mWeekStartPref.setValueIndex(index);
        mWeekStartPref.setSummary(mWeekStartPref.getEntries()[index]);
        mWeekStartPref.setOnPreferenceChangeListener(this);

        mDisplayDismissButtonPref.setOnPreferenceChangeListener(this);

        mTurnOnBackFlashForTriggeredAlarmPref.setVisible(DeviceUtils.hasBackFlash(requireContext()));
        mTurnOnBackFlashForTriggeredAlarmPref.setOnPreferenceChangeListener(this);

        mDeleteOccasionalAlarmByDefaultPref.setOnPreferenceChangeListener(this);

        mDisplayLowAlarmVolumeWarningPref.setOnPreferenceChangeListener(this);

        mDisplayAlarmTagsPref.setOnPreferenceChangeListener(this);
        mAutoTagAlarmsPref.setOnPreferenceChangeListener(this);
        mAutoTagSalahNamePref.setOnPreferenceChangeListener(this);
        mAutoTagMasjidNamePref.setOnPreferenceChangeListener(this);
        mAutoTagInternationalNamePref.setOnPreferenceChangeListener(this);

        updateSummaries();
    }

    private void updateSummaries() {
        if (mAutoTagSalahNamePref != null) {
            mAutoTagSalahNamePref.setSummary(SettingsDAO.getAutoTagSalahName(mPrefs));
        }
        if (mAutoTagMasjidNamePref != null) {
            mAutoTagMasjidNamePref.setSummary(SettingsDAO.getAutoTagMasjidName(mPrefs));
        }
        if (mAutoTagInternationalNamePref != null) {
            mAutoTagInternationalNamePref.setSummary(SettingsDAO.getAutoTagInternationalName(mPrefs));
        }
    }

    private void setupFragmentResultListeners() {
        FragmentManager parentFragmentManager = getParentFragmentManager();
        LifecycleOwner viewLifecycleOwner = getViewLifecycleOwner();

        // Alarm auto silence duration preference
        parentFragmentManager.setFragmentResultListener(AutoSilenceDurationDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            (requestKey, bundle) -> {
                String key = bundle.getString(AutoSilenceDurationDialogFragment.RESULT_PREF_KEY);
                int newValue = bundle.getInt(AutoSilenceDurationDialogFragment.AUTO_SILENCE_DURATION_VALUE);

                if (key != null) {
                    AutoSilenceDurationPreference pref = findPreference(key);
                    if (pref != null) {
                        pref.setAutoSilenceDuration(newValue);

                        updateMissedAlarmPrefsVisibility(newValue, SettingsDAO.getSnoozeLength(mPrefs));

                        AppExecutors.getDiskIO().execute(() -> {
                            List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                            for (Alarm alarm : currentAlarms) {
                                boolean isSalah = alarm.relationalRuleId != -1;
                                if (!isSalah && SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, false)) {
                                    alarm.autoSilenceDuration = newValue;
                                    mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                                } else if (isSalah && SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, true)) {
                                    alarm.autoSilenceDuration = SettingsDAO.getAlarmTimeout(mPrefs, true);
                                    mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                                }
                            }
                        });
                    }
                }
            });

        // Alarm snooze duration preference
        parentFragmentManager.setFragmentResultListener(AlarmSnoozeDurationDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            (requestKey, bundle) -> {
                String key = bundle.getString(AlarmSnoozeDurationDialogFragment.RESULT_PREF_KEY);
                int newValue = bundle.getInt(AlarmSnoozeDurationDialogFragment.ALARM_SNOOZE_DURATION_VALUE);

                if (key != null) {
                    AlarmSnoozeDurationPreference pref = findPreference(key);
                    if (pref != null) {
                        pref.setSnoozeDuration(newValue);

                        updateMissedAlarmPrefsVisibility(SettingsDAO.getAlarmTimeout(mPrefs), newValue);

                        AppExecutors.getDiskIO().execute(() -> {
                            List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                            for (Alarm alarm : currentAlarms) {
                                boolean isSalah = alarm.relationalRuleId != -1;
                                if (!isSalah && SettingsDAO.isPerAlarmSnoozeDurationDisabled(mPrefs, false)) {
                                    alarm.snoozeDuration = newValue;
                                    mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                                } else if (isSalah && SettingsDAO.isPerAlarmSnoozeDurationDisabled(mPrefs, true)) {
                                    alarm.snoozeDuration = SettingsDAO.getSnoozeLength(mPrefs, true);
                                    mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                                }
                            }
                        });
                    }
                }
            });

        // Alarm dismiss after preference
        parentFragmentManager.setFragmentResultListener(DismissAfterDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            (requestKey, bundle) -> {
                String key = bundle.getString(DismissAfterDialogFragment.RESULT_PREF_KEY);
                int newValue = bundle.getInt(DismissAfterDialogFragment.DISMISS_AFTER_VALUE);

                if (key != null) {
                    DismissAfterPreference pref = findPreference(key);
                    if (pref != null) {
                        pref.setDismissAfter(newValue);

                        AppExecutors.getDiskIO().execute(() -> {
                            List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                            for (Alarm alarm : currentAlarms) {
                                boolean isSalah = alarm.relationalRuleId != -1;
                                if (!isSalah && SettingsDAO.isPerAlarmDismissAfterDisabled(mPrefs, false)) {
                                    alarm.dismissAfter = newValue;
                                    mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                                } else if (isSalah && SettingsDAO.isPerAlarmDismissAfterDisabled(mPrefs, true)) {
                                    alarm.dismissAfter = SettingsDAO.getAlarmDismissAfter(mPrefs, true);
                                    mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                                }
                            }
                        });
                    }
                }
            });

        // Alarm volume crescendo duration preference
        parentFragmentManager.setFragmentResultListener(VolumeCrescendoDurationDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            (requestKey, bundle) -> {
                String key = bundle.getString(VolumeCrescendoDurationDialogFragment.RESULT_PREF_KEY);
                int newValue = bundle.getInt(VolumeCrescendoDurationDialogFragment.VOLUME_CRESCENDO_DURATION_VALUE);

                if (key != null) {
                    VolumeCrescendoDurationPreference pref = findPreference(key);
                    if (pref != null) {
                        pref.setVolumeCrescendoDuration(newValue);

                        AppExecutors.getDiskIO().execute(() -> {
                            List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                            for (Alarm alarm : currentAlarms) {
                                boolean isSalah = alarm.relationalRuleId != -1;
                                if (!isSalah && SettingsDAO.isPerAlarmCrescendoDurationDisabled(mPrefs, false)) {
                                    alarm.crescendoDuration = newValue;
                                    mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                                } else if (isSalah && SettingsDAO.isPerAlarmCrescendoDurationDisabled(mPrefs, true)) {
                                    alarm.crescendoDuration = SettingsDAO.getAlarmVolumeCrescendoDuration(mPrefs, true);
                                    mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                                }
                            }
                        });
                    }
                }
            });

        // Vibration pattern preference
        parentFragmentManager.setFragmentResultListener(VibrationPatternDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            (requestKey, bundle) -> {
                String key = bundle.getString(VibrationPatternDialogFragment.RESULT_PREF_KEY);
                String newValue = bundle.getString(VibrationPatternDialogFragment.RESULT_PATTERN_KEY);

                if (key != null) {
                    VibrationPatternPreference pref = findPreference(key);
                    if (pref != null) {
                        pref.setPattern(newValue);

                        if (!SettingsDAO.isPerAlarmVibrationPatternEnabled(mPrefs)) {
                            AppExecutors.getDiskIO().execute(() -> {
                                List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                                for (Alarm alarm : currentAlarms) {
                                    alarm.vibrationPattern = newValue;
                                    mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                                }
                            });
                        }
                    }
                }
            });

        // Vibration start delay preference
        parentFragmentManager.setFragmentResultListener(VibrationStartDelayDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            (requestKey, bundle) -> {
                String key = bundle.getString(VibrationStartDelayDialogFragment.RESULT_PREF_KEY);
                int newValue = bundle.getInt(VibrationStartDelayDialogFragment.VIBRATION_DELAY_VALUE);

                if (key != null) {
                    VibrationStartDelayPreference pref = findPreference(key);
                    if (pref != null) {
                        pref.setVibrationStartDelay(newValue);
                    }
                }
            });
    }

    private void updateMissedAlarmPrefsVisibility(int autoSilenceDuration, int snoozeDuration) {
        boolean isVisible = autoSilenceDuration != TIMEOUT_NEVER && snoozeDuration != ALARM_SNOOZE_DURATION_DISABLED;

        mEnablePerAlarmMissedRepeatLimitPref.setVisible(isVisible);
        mRepeatMissedAlarmPref.setVisible(isVisible);
    }

    private void triggerDisableSettingDialog(String prefKey) {
        AppExecutors.getDiskIO().execute(() -> {
            boolean hasAlarms = false;

            try (Cursor cursor = requireContext().getContentResolver().query(
                Alarm.CONTENT_URI,
                new String[]{Alarm._ID},
                null,
                null,
                null)) {

                hasAlarms = cursor != null && cursor.getCount() > 0;

            } catch (Exception e) {
                LogUtils.e("Error checking for the presence of alarms", e);
            }

            final boolean finalHasAlarms = hasAlarms;

            AppExecutors.getMainThread().post(() -> {
                if (!isAdded() || isDetached()) {
                    return;
                }

                if (finalHasAlarms) {
                    mPendingDialogPrefKey = prefKey;

                    switch (prefKey) {
                        case KEY_ENABLE_PER_ALARM_AUTO_SILENCE ->
                            showDisablePerAlarmSettingDialog(R.string.enable_per_alarm_auto_silence_dialog_message,
                                KEY_ENABLE_PER_ALARM_AUTO_SILENCE, mEnablePerAlarmAutoSilencePref,
                                mAlarmAutoSilencePref, alarm -> alarm.autoSilenceDuration = SettingsDAO.getAlarmTimeout(mPrefs));

                        case KEY_ENABLE_PER_ALARM_SNOOZE_DURATION ->
                            showDisablePerAlarmSettingDialog(R.string.enable_per_alarm_snooze_duration_dialog_message,
                                KEY_ENABLE_PER_ALARM_SNOOZE_DURATION, mEnablePerAlarmSnoozeDurationPref, mAlarmSnoozeDurationPref,
                                alarm -> alarm.snoozeDuration = SettingsDAO.getSnoozeLength(mPrefs));

                        case KEY_ENABLE_PER_ALARM_DISMISS_AFTER ->
                            showDisablePerAlarmSettingDialog(R.string.enable_per_alarm_dismiss_after_dialog_message,
                                KEY_ENABLE_PER_ALARM_DISMISS_AFTER, mEnablePerAlarmDismissAfterPref, mDismissAfterPref,
                                alarm -> alarm.dismissAfter = SettingsDAO.getAlarmDismissAfter(mPrefs));

                        case KEY_ENABLE_PER_ALARM_MISSED_REPEAT_LIMIT ->
                            showDisablePerAlarmSettingDialog(R.string.enable_per_alarm_missed_repeat_limit_dialog_message,
                                KEY_ENABLE_PER_ALARM_MISSED_REPEAT_LIMIT, mEnablePerAlarmMissedRepeatLimitPref, mRepeatMissedAlarmPref,
                                alarm -> alarm.missedAlarmRepeatLimit = SettingsDAO.getMissedAlarmRepeatLimit(mPrefs));

                        case KEY_ENABLE_PER_ALARM_VOLUME ->
                            showDisablePerAlarmSettingDialog(R.string.enable_per_alarm_volume_dialog_message,
                                KEY_ENABLE_PER_ALARM_VOLUME, mEnablePerAlarmVolumePref, mAlarmVolumePref,
                                alarm -> alarm.alarmVolume = DEFAULT_ALARM_VOLUME);

                        case KEY_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION ->
                            showDisablePerAlarmSettingDialog(R.string.enable_per_alarm_crescendo_duration_dialog_message,
                                KEY_ENABLE_PER_ALARM_VOLUME_CRESCENDO_DURATION, mEnablePerAlarmVolumeCrescendoDurationPref,
                                mAlarmVolumeCrescendoDurationPref, alarm ->
                                    alarm.crescendoDuration = SettingsDAO.getAlarmVolumeCrescendoDuration(mPrefs));

                        case KEY_ENABLE_PER_ALARM_VIBRATION_PATTERN ->
                            showDisablePerAlarmSettingDialog(R.string.enable_per_alarm_vibration_pattern_dialog_message,
                                KEY_ENABLE_PER_ALARM_VIBRATION_PATTERN, mEnablePerAlarmVibrationPatternPref, mVibrationPatternPref,
                                alarm -> alarm.vibrationPattern = SettingsDAO.getVibrationPattern(mPrefs));

                        case KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT ->
                            showDisablePerAlarmSettingDialog(R.string.enable_alarm_vibrations_by_default_dialog_message,
                                KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT, mEnableAlarmVibrationsByDefaultPref, null,
                                alarm -> alarm.vibrate = false);

                        case KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT ->
                            showDisablePerAlarmSettingDialog(R.string.enable_delete_occasional_alarm_by_default_dialog_message,
                                KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT, mDeleteOccasionalAlarmByDefaultPref, null,
                                alarm -> alarm.deleteAfterUse = false);
                    }
                } else {
                    mPrefs.edit().putBoolean(prefKey, false).apply();

                    Preference pref = findPreference(prefKey);
                    if (pref instanceof SwitchPreferenceCompat switchPreferenceCompat) {
                        switchPreferenceCompat.setChecked(false);
                    }
                }
            });
        });
    }

    private void showDisablePerAlarmSettingDialog(@StringRes int messageResId, String prefKey, SwitchPreferenceCompat switchPref,
                                                  @Nullable Preference dependentPref, AlarmUpdater alarmUpdater) {

        String confirmAction = getString(R.string.confirm_action_prompt);

        mActiveDialog = CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_error),
            getString(R.string.warning),
            getString(messageResId, confirmAction),
            null,
            getString(android.R.string.ok),
            (d, w) -> {
                AppExecutors.getDiskIO().execute(() -> {
                    List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                    for (Alarm alarm : currentAlarms) {
                        alarmUpdater.update(alarm);
                        mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, true);
                    }
                });

                mPrefs.edit().putBoolean(prefKey, false).apply();
                switchPref.setChecked(false);
                if (dependentPref != null) {
                    dependentPref.setVisible(true);
                }
            },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            (alertDialog -> alertDialog.setOnDismissListener(d -> mPendingDialogPrefKey = null)),
            CustomDialog.SoftInputMode.NONE
        );

        mActiveDialog.show();
    }

    private void initAudioDeviceCallback() {
        if (mAudioDeviceCallback != null) {
            return;
        }

        mAudioDeviceCallback = new AudioDeviceCallback() {
            @Override
            public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
                super.onAudioDevicesAdded(addedDevices);

                mAlarmVolumePref.stopRingtonePreview();

                for (AudioDeviceInfo device : addedDevices) {
                    if (RingtoneUtils.isExternalAudioDevice(device)) {
                        mAlarmVolumePref.setEnabled(false);
                        mAlarmVolumePref.setTitle(R.string.disconnect_external_audio_device_title);
                        mExternalAudioDeviceVolumePref.setEnabled(true);
                        mExternalAudioDeviceVolumePref.setTitle(R.string.external_audio_device_volume_title);
                    }
                }
            }

            @Override
            public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
                mExternalAudioDeviceVolumePref.stopRingtonePreviewForExternalAudioDevices();

                for (AudioDeviceInfo device : removedDevices) {
                    if (RingtoneUtils.isExternalAudioDevice(device)) {
                        mAlarmVolumePref.setEnabled(true);
                        mAlarmVolumePref.setTitle(R.string.alarm_volume_title);
                        mExternalAudioDeviceVolumePref.setEnabled(false);
                        mExternalAudioDeviceVolumePref.setTitle(R.string.connect_external_audio_device_title);
                    }
                }
            }
        };

        mAudioManager.registerAudioDeviceCallback(mAudioDeviceCallback, new Handler(Looper.getMainLooper()));
    }

    private void stopRingtonePreview() {
        if (mHasExternalAudioDeviceConnected) {
            mExternalAudioDeviceVolumePref.stopRingtonePreviewForExternalAudioDevices();
        } else {
            mAlarmVolumePref.stopRingtonePreview();
        }
    }

    private void updateRingtonePreferences() {
        mAlarmRingtonePref.setSummary(DataModel.getDataModel().getAlarmRingtoneTitle());
        mAlarmRingtonePref.setIntent(RingtonePickerActivity.createAlarmRingtonePickerIntentForSettings(requireContext()));
    }

    private void nullifyAllPrefs() {
        mAlarmDisplayCustomizationPref = null;
        mAlarmFontPref = null;
        mMaterialTimePickerStylePref = null;
        mMaterialDatePickerStylePref = null;
        mAlarmRingtonePref = null;
        mAlarmAutoSilencePref = null;
        mEnablePerAlarmAutoSilencePref = null;
        mAlarmSnoozeDurationPref = null;
        mEnablePerAlarmSnoozeDurationPref = null;
        mDismissAfterPref = null;
        mEnablePerAlarmDismissAfterPref = null;
        mRepeatMissedAlarmPref = null;
        mEnablePerAlarmMissedRepeatLimitPref = null;
        mAlarmVolumePref = null;
        mEnablePerAlarmVolumePref = null;
        mAlarmVolumeCrescendoDurationPref = null;
        mEnablePerAlarmVolumeCrescendoDurationPref = null;
        mAdvancedAudioPlaybackPref = null;
        mAutoRoutingToExternalAudioDevicePref = null;
        mSystemMediaVolumePref = null;
        mExternalAudioDeviceVolumePref = null;
        mAlarmVibrationCategory = null;
        mEnableAlarmVibrationsByDefaultPref = null;
        mVibrationPatternPref = null;
        mEnablePerAlarmVibrationPatternPref = null;
        mEnableSnoozedOrDismissedAlarmVibrationsPref = null;
        mVolumeButtonsPref = null;
        mPowerButtonPref = null;
        mHeadphonesButtonPref = null;
        mFlipActionPref = null;
        mShakeActionPref = null;
        mShakeIntensityPref = null;
        mSortAlarmPref = null;
        mDisplayEnabledAlarmsFirstPref = null;
        mEnableAlarmFabLongPressPref = null;
        mWeekStartPref = null;
        mDisplayDismissButtonPref = null;
        mTurnOnBackFlashForTriggeredAlarmPref = null;
        mDeleteOccasionalAlarmByDefaultPref = null;
        mDisplayLowAlarmVolumeWarningPref = null;
        mDisplayAlarmTagsPref = null;
        mAutoTagAlarmsPref = null;
        mAutoTagSalahNamePref = null;
        mAutoTagMasjidNamePref = null;
        mAutoTagInternationalNamePref = null;
    }

    /**
     * Interface for updating alarm properties when pressing the OK button in the dialog box
     * that appears when the "per alarm" settings are disabled.
     */
    private interface AlarmUpdater {
        void update(Alarm alarm);
    }

}
