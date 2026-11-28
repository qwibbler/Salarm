// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings;

import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_ALARM_NOTIFICATION_REMINDER;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_COMPACT_NOTIFICATIONS;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_NOTIFICATION_STAY_DURATION;

import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentManager;
import androidx.preference.EditTextPreference;
import androidx.preference.Preference;
import androidx.preference.TwoStatePreference;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.alarms.AlarmUpdateHandler;
import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.base.BaseSettingsScreenFragment;
import com.qwibbler.salarm.dialogfragment.AlarmNotificationReminderDialogFragment;
import com.qwibbler.salarm.provider.Alarm;
import com.qwibbler.salarm.settings.custompreference.AlarmNotificationReminderPreference;

import java.util.List;

public final class NotificationSettingsFragment extends BaseSettingsScreenFragment implements Preference.OnPreferenceClickListener {

    private AlarmUpdateHandler mAlarmUpdateHandler;

    @Override
    protected String getFragmentTitle() {
        return getString(R.string.notification_settings);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mAlarmUpdateHandler = new AlarmUpdateHandler(requireContext(), null, null);

        addPreferencesFromResource(R.xml.settings_notifications);

        AlarmNotificationReminderPreference reminderPref = findPreference(KEY_ALARM_NOTIFICATION_REMINDER);
        if (reminderPref != null) {
            reminderPref.setOnPreferenceClickListener(this);
        }

        TwoStatePreference compactPref = findPreference(KEY_COMPACT_NOTIFICATIONS);
        EditTextPreference stayDurationPref = findPreference(KEY_NOTIFICATION_STAY_DURATION);

        if (compactPref != null && stayDurationPref != null) {
            stayDurationPref.setEnabled(!compactPref.isChecked());
            compactPref.setOnPreferenceChangeListener((preference, newValue) -> {
                boolean isCompact = (Boolean) newValue;
                stayDurationPref.setEnabled(!isCompact);
                return true;
            });
        }

        if (stayDurationPref != null) {
            stayDurationPref.setOnBindEditTextListener(editText ->
                editText.setInputType(InputType.TYPE_CLASS_NUMBER));
            stayDurationPref.setSummaryProvider(preference -> {
                String val = stayDurationPref.getText();
                int seconds;
                if (!TextUtils.isEmpty(val)) {
                    try {
                        seconds = Integer.parseInt(val.trim());
                    } catch (NumberFormatException e) {
                        seconds = 0;
                    }
                } else {
                    seconds = 0;
                }
                if (seconds <= 0) {
                    return getString(R.string.notification_stay_duration_indefinite);
                }
                int m = seconds / 60;
                int s = seconds % 60;
                if (m > 0 && s > 0) {
                    String minutesString = getResources().getQuantityString(R.plurals.minutes, m, m);
                    String secondsString = getResources().getQuantityString(R.plurals.seconds, s, s);
                    return String.format("%s %s", minutesString, secondsString);
                } else if (m > 0) {
                    return getResources().getQuantityString(R.plurals.minutes, m, m);
                } else {
                    return getResources().getQuantityString(R.plurals.seconds, s, s);
                }
            });
        }

        FragmentManager parentFragmentManager = getParentFragmentManager();
        parentFragmentManager.setFragmentResultListener(AlarmNotificationReminderDialogFragment.REQUEST_KEY, this, (requestKey, bundle) -> {
            String key = bundle.getString(AlarmNotificationReminderDialogFragment.RESULT_PREF_KEY);
            int newValue = bundle.getInt(AlarmNotificationReminderDialogFragment.ALARM_NOTIFICATION_REMINDER_VALUE);

            if (key != null) {
                AlarmNotificationReminderPreference pref = findPreference(key);
                if (pref != null) {
                    pref.setAlarmNotificationReminderTime(newValue);

                    AppExecutors.getDiskIO().execute(() -> {
                        if (isAdded() && getContext() != null) {
                            List<Alarm> currentAlarms = Alarm.getAlarms(requireContext().getContentResolver(), null);
                            for (Alarm alarm : currentAlarms) {
                                if (alarm.enabled && mAlarmUpdateHandler != null) {
                                    mAlarmUpdateHandler.asyncUpdateAlarm(alarm, false, false);
                                }
                            }
                        }
                    });
                }
            }
        });
    }

    @Override
    public void onDisplayPreferenceDialog(@NonNull Preference pref) {
        if (pref instanceof AlarmNotificationReminderPreference alarmNotificationReminderPreference) {
            int currentValue = alarmNotificationReminderPreference.getAlarmNotificationReminderTime();
            AlarmNotificationReminderDialogFragment dialogFragment =
                AlarmNotificationReminderDialogFragment.newInstance(pref.getKey(), currentValue);
            AlarmNotificationReminderDialogFragment.show(getParentFragmentManager(), dialogFragment);
        } else {
            super.onDisplayPreferenceDialog(pref);
        }
    }

    @Override
    public boolean onPreferenceClick(@NonNull Preference pref) {
        if (pref instanceof AlarmNotificationReminderPreference) {
            onDisplayPreferenceDialog(pref);
            return true;
        }
        return false;
    }

    @Override
    public void onDestroy() {
        mAlarmUpdateHandler = null;
        AlarmNotificationReminderPreference reminderPref = findPreference(KEY_ALARM_NOTIFICATION_REMINDER);
        if (reminderPref != null) {
            reminderPref.setOnPreferenceClickListener(null);
        }
        super.onDestroy();
    }
}
