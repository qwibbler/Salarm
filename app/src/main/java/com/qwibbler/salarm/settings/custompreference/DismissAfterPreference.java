// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_ALARM_DISMISS_AFTER;

import android.content.Context;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.data.SettingsDAO;

/**
 * A custom {@link DialogPreference} that allows users to select the automatic dismissal duration for alarms.
 */
public class DismissAfterPreference extends DialogPreference {

    public DismissAfterPreference(Context context, AttributeSet attrs) {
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
        int value = isAuto ? SettingsDAO.getAlarmDismissAfter(getSharedPreferences(), false) : getDismissAfter();

        CharSequence formattedSummary;
        if (value == 0) {
            formattedSummary = getContext().getString(R.string.dismiss_after_never);
        } else if (value > 0) {
            formattedSummary = getContext().getResources().getQuantityString(R.plurals.dismiss_after_minutes, value, value);
        } else {
            int snoozeCount = Math.abs(value);
            formattedSummary = getContext().getResources().getQuantityString(R.plurals.dismiss_after_snoozing, snoozeCount, snoozeCount);
        }

        if (isAuto) {
            return getContext().getString(R.string.salah_alarms_setting_auto_summary, formattedSummary);
        }
        return formattedSummary;
    }

    public int getDismissAfter() {
        if (isSalah() && isNotOverridden()) {
            return SettingsDAO.getAlarmDismissAfter(getSharedPreferences(), false);
        }
        return getPersistedInt(DEFAULT_ALARM_DISMISS_AFTER);
    }

    public void setDismissAfter(int value) {
        persistInt(value);
        notifyChanged();
    }

}
