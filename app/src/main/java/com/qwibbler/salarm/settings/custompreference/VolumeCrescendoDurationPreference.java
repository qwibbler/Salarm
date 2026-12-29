// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_VOLUME_CRESCENDO_DURATION;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_ALARM_VOLUME_CRESCENDO_DURATION;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;

public class VolumeCrescendoDurationPreference extends DialogPreference {

    private AutoOverrideManager.IntegerManager mManager;

    /**
     * Constructs a new VolumeCrescendoDurationPreference instance, used to manage user preferences
     * related to volume crescendo duration.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    public VolumeCrescendoDurationPreference(Context context, AttributeSet attrs) {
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
        mManager = new AutoOverrideManager.IntegerManager(prefs, KEY_ALARM_VOLUME_CRESCENDO_DURATION, key, DEFAULT_VOLUME_CRESCENDO_DURATION);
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
        int seconds = mManager != null ? mManager.getEffectiveValue() : getVolumeCrescendoDuration();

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
        initManager();
        if (mManager != null) {
            return mManager.getEffectiveValue();
        }
        return getPersistedInt(DEFAULT_VOLUME_CRESCENDO_DURATION);
    }

    /**
     * Persists the volume crescendo duration in seconds.
     *
     * @param seconds The volume crescendo duration to be stored, in seconds.
     */
    public void setVolumeCrescendoDuration(int seconds) {
        initManager();
        if (mManager != null) {
            mManager.setOverride(seconds);
        } else {
            persistInt(seconds);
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
