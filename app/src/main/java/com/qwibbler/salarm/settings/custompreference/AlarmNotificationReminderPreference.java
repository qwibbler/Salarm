// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_ALARM_NOTIFICATION_REMINDER;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_ALARM_NOTIFICATION_REMINDER;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;

/**
 * A custom {@link DialogPreference} that allows users to select the notification reminder time for alarms.
 *
 * <p>This preference stores the notification reminder time in minutes using Android's shared preferences system.
 * When shown in the preferences UI, it opens a custom dialog where the user can input hours and minutes.</p>
 */
public class AlarmNotificationReminderPreference extends DialogPreference {

    private AutoOverrideManager.IntegerManager mManager;

    /**
     * Constructs a new AlarmNotificationReminderPreference instance, used to manage user preferences
     * related to notification reminder time.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    public AlarmNotificationReminderPreference(Context context, AttributeSet attrs) {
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
        mManager = new AutoOverrideManager.IntegerManager(prefs, KEY_ALARM_NOTIFICATION_REMINDER, key, DEFAULT_ALARM_NOTIFICATION_REMINDER);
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
        int minutes = mManager != null ? mManager.getEffectiveValue() : getAlarmNotificationReminderTime();

        int h = minutes / 60;
        int m = minutes % 60;

        CharSequence formattedSummary;
        if (h > 0 && m > 0) {
            String hoursString = getContext().getResources().getQuantityString(R.plurals.hours, h, h);
            String minutesString = getContext().getResources().getQuantityString(R.plurals.minutes, m, m);
            formattedSummary = String.format("%s %s", hoursString, minutesString);
        } else if (h > 0) {
            formattedSummary = getContext().getResources().getQuantityString(R.plurals.hours, h, h);
        } else {
            formattedSummary = getContext().getResources().getQuantityString(R.plurals.minutes, m, m);
        }

        if (isAuto) {
            return getContext().getString(R.string.salah_alarms_setting_auto_summary, formattedSummary);
        }
        return formattedSummary;
    }

    /**
     * Returns the currently persisted notification reminder time in minutes.
     *
     * @return The notification reminder time in minutes, or 30 if no value has been previously persisted.
     */
    public int getAlarmNotificationReminderTime() {
        initManager();
        if (mManager != null) {
            return mManager.getEffectiveValue();
        }
        return getPersistedInt(DEFAULT_ALARM_NOTIFICATION_REMINDER);
    }

    /**
     * Persists the notification reminder time in minutes.
     *
     * @param minutes The notification reminder time to be stored, in minutes.
     */
    public void setAlarmNotificationReminderTime(int minutes) {
        initManager();
        if (mManager != null) {
            mManager.setOverride(minutes);
        } else {
            persistInt(minutes);
        }
        notifyChanged();
    }

    public void resetToAuto() {
        initManager();
        if (mManager != null) {
            mManager.resetToAuto();
        } else {
            SharedPreferences prefs = getSharedPreferences();
            if (prefs != null) {
                prefs.edit().remove(getKey()).apply();
            }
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
