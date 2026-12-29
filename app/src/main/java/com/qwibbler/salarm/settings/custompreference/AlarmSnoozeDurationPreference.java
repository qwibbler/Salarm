// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_ALARM_SNOOZE_DURATION;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_ALARM_SNOOZE_DURATION;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;

/**
 * A custom {@link DialogPreference} that allows users to select the snooze duration for alarms.
 * <p>
 * This preference stores the snooze duration in minutes using Android's shared preferences system.
 * When shown in the preferences UI, it opens a custom dialog where the user can input hours and minutes.
 * </p>
 */
public class AlarmSnoozeDurationPreference extends DialogPreference {

    private AutoOverrideManager.IntegerManager mManager;

    /**
     * Constructs a new AlarmSnoozeDurationPreference instance, used to manage user preferences
     * related to alarm snooze duration.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    public AlarmSnoozeDurationPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPersistent(false);
    }

    private void initManager() {
        SharedPreferences prefs = getSharedPreferences();
        String key = getKey();
        if (prefs == null || key == null) {
            return;
        }
        if (mManager != null && mManager.getOverrideKey().equals(key)) {
            return;
        }
        mManager = new AutoOverrideManager.IntegerManager(prefs, KEY_ALARM_SNOOZE_DURATION, key, DEFAULT_ALARM_SNOOZE_DURATION);
    }

    public boolean isSalah() {
        return getKey() != null && getKey().startsWith("key_salah_");
    }

    public boolean isNotOverridden() {
        initManager();
        return !isSalah() || (mManager != null && !mManager.isOverridden());
    }

    public void updateSummary() {
        notifyChanged();
    }

    @Override
    public CharSequence getSummary() {
        initManager();
        boolean isAuto = isSalah() && isNotOverridden();
        int minutes = mManager != null ? mManager.getEffectiveValue() : getSnoozeDuration();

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
        initManager();
        if (mManager != null) {
            return mManager.getEffectiveValue();
        }
        return getPersistedInt(DEFAULT_ALARM_SNOOZE_DURATION);
    }

    /**
     * Persists the snooze delay duration in minutes.
     *
     * @param minutes The snooze duration to be stored, in minutes.
     */
    public void setSnoozeDuration(int minutes) {
        initManager();
        if (mManager != null) {
            mManager.setOverride(minutes);
        } else {
            persistInt(minutes);
        }
        notifyChanged();
    }

    @Override
    public void onDetached() {
        if (mManager != null) {
            mManager.release();
            mManager = null;
        }
        super.onDetached();
    }

}
