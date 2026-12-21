// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_VOLUME_CRESCENDO_DURATION;

import android.content.Context;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.data.SettingsDAO;

public class VolumeCrescendoDurationPreference extends DialogPreference {

    /**
     * Constructs a new VolumeCrescendoDurationPreference instance, used to manage user preferences
     * related to volume crescendo duration.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    public VolumeCrescendoDurationPreference(Context context, AttributeSet attrs) {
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
        int seconds = isAuto ? SettingsDAO.getAlarmVolumeCrescendoDuration(getSharedPreferences(), false) : getVolumeCrescendoDuration();

        CharSequence formattedSummary;
        if (seconds == DEFAULT_VOLUME_CRESCENDO_DURATION) {
            formattedSummary = getContext().getString(R.string.label_off);
        } else {
            int m = seconds / 60;
            int s = seconds % 60;

            if (m > 0 && s > 0) {
                String minutesString = getContext().getResources().getQuantityString(R.plurals.minutes, m, m);
                String secondsString = getContext().getResources().getQuantityString(R.plurals.seconds, s, s);
                formattedSummary = String.format("%s %s", minutesString, secondsString);
            } else if (m > 0) {
                formattedSummary = getContext().getResources().getQuantityString(R.plurals.minutes, m, m);
            } else {
                formattedSummary = getContext().getResources().getQuantityString(R.plurals.seconds, s, s);
            }
        }

        if (isAuto) {
            return getContext().getString(R.string.salah_alarms_setting_auto_summary, formattedSummary);
        }
        return formattedSummary;
    }

    public int getVolumeCrescendoDuration() {
        if (isSalah() && isNotOverridden()) {
            return SettingsDAO.getAlarmVolumeCrescendoDuration(getSharedPreferences(), false);
        }
        return getPersistedInt(DEFAULT_VOLUME_CRESCENDO_DURATION);
    }

    /**
     * Persists the volume crescendo duration in seconds.
     *
     * @param seconds The volume crescendo duration to be stored, in seconds.
     */
    public void setVolumeCrescendoDuration(int seconds) {
        persistInt(seconds);
        notifyChanged();
    }

}
