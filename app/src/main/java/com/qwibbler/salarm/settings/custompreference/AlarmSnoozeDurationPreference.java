// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_ALARM_SNOOZE_DURATION;

import android.content.Context;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.data.SettingsDAO;

/**
 * A custom {@link DialogPreference} that allows users to select the snooze duration for alarms.
 * <p>
 * This preference stores the snooze duration in minutes using Android's shared preferences system.
 * When shown in the preferences UI, it opens a custom dialog where the user can input hours and minutes.
 * </p>
 */
public class AlarmSnoozeDurationPreference extends DialogPreference {

    /**
     * Constructs a new AlarmSnoozeDurationPreference instance, used to manage user preferences
     * related to alarm snooze duration.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    public AlarmSnoozeDurationPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPersistent(true);
    }

    public boolean isSalah() {
        return getKey() != null && getKey().startsWith("key_salah_");
    }

    public boolean isNotOverridden() {
        return !isSalah() || getSharedPreferences() == null || !getSharedPreferences().contains(getKey());
    }

    public void updateSummary() {
        notifyChanged();
    }

    @Override
    public CharSequence getSummary() {
        boolean isAuto = isSalah() && isNotOverridden();
        int minutes = isAuto ? SettingsDAO.getSnoozeLength(getSharedPreferences(), false) : getSnoozeDuration();

        CharSequence formattedSummary;
        if (minutes == ALARM_SNOOZE_DURATION_DISABLED) {
            formattedSummary = getContext().getString(R.string.snooze_duration_none);
        } else {
            int h = minutes / 60;
            int m = minutes % 60;

            if (h > 0 && m > 0) {
                String hoursString = getContext().getResources().getQuantityString(R.plurals.hours, h, h);
                String minutesString = getContext().getResources().getQuantityString(R.plurals.minutes, m, m);
                formattedSummary = String.format("%s %s", hoursString, minutesString);
            } else if (h > 0) {
                formattedSummary = getContext().getResources().getQuantityString(R.plurals.hours, h, h);
            } else {
                formattedSummary = getContext().getResources().getQuantityString(R.plurals.minutes, m, m);
            }
        }

        if (isAuto) {
            return getContext().getString(R.string.salah_alarms_setting_auto_summary, formattedSummary);
        }
        return formattedSummary;
    }

    /**
     * Returns the currently persisted snooze delay duration in minutes.
     *
     * @return The snooze delay in minutes, or 10 if no value has been previously persisted.
     */
    public int getSnoozeDuration() {
        if (isSalah() && isNotOverridden()) {
            return SettingsDAO.getSnoozeLength(getSharedPreferences(), false);
        }
        return getPersistedInt(DEFAULT_ALARM_SNOOZE_DURATION);
    }

    /**
     * Persists the snooze delay duration in minutes.
     *
     * @param minutes The snooze duration to be stored, in minutes.
     */
    public void setSnoozeDuration(int minutes) {
        persistInt(minutes);
        notifyChanged();
    }

}
