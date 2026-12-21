// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_AUTO_SILENCE_DURATION;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_TIMER_AUTO_SILENCE_DURATION;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.TIMEOUT_END_OF_RINGTONE;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.TIMEOUT_NEVER;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_AUTO_SILENCE_DURATION;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_TIMER_AUTO_SILENCE_DURATION;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;

public class AutoSilenceDurationPreference extends DialogPreference {

    private AutoOverrideManager.IntegerManager mManager;

    /**
     * Constructs a new AutoSilenceDurationPreference instance, used to manage user preferences
     * related to auto silence duration.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    public AutoSilenceDurationPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPersistent(false);
    }

    private void initManager() {
        SharedPreferences prefs = getSharedPreferences();
        String key = getKey();
        if (prefs == null || key == null) {
            return;
        }
        String normalKey = isForTimer() ? KEY_TIMER_AUTO_SILENCE_DURATION : KEY_AUTO_SILENCE_DURATION;
        int defaultVal = isForTimer() ? DEFAULT_TIMER_AUTO_SILENCE_DURATION : DEFAULT_AUTO_SILENCE_DURATION;
        if (mManager != null && mManager.getOverrideKey().equals(key) && mManager.getNormalKey().equals(normalKey)) {
            return;
        }
        mManager = new AutoOverrideManager.IntegerManager(prefs, normalKey, key, defaultVal);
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
        int duration = mManager != null ? mManager.getEffectiveValue() : getAutoSilenceDuration();

        CharSequence formattedSummary;
        if (duration == TIMEOUT_END_OF_RINGTONE) {
            formattedSummary = getContext().getString(R.string.auto_silence_end_of_ringtone);
        } else if (duration == TIMEOUT_NEVER) {
            formattedSummary = getContext().getString(R.string.label_never);
        } else {
            int m = duration / 60;
            int s = duration % 60;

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

    /**
     * Returns the currently persisted auto silence duration
     * For alarms : in minutes.
     * For timers : in seconds.
     *
     * @return The auto silence duration, or none if no value has been previously persisted.
     */
    public int getAutoSilenceDuration() {
        initManager();
        if (mManager != null) {
            return mManager.getEffectiveValue();
        }
        return getPersistedInt(isForTimer()
            ? DEFAULT_TIMER_AUTO_SILENCE_DURATION
            : DEFAULT_AUTO_SILENCE_DURATION);
    }

    /**
     * Persists the auto silence duration.
     *
     * @param duration Duration in seconds (for timers) or minutes (for alarms).
     */
    public void setAutoSilenceDuration(int duration) {
        initManager();
        if (mManager != null) {
            mManager.setOverride(duration);
        } else {
            persistInt(duration);
        }
        notifyChanged();
    }

    /**
     * @return {@code true} if this preference is for timers; {@code false} if it is for alarms.
     */
    public boolean isForTimer() {
        return KEY_TIMER_AUTO_SILENCE_DURATION.equals(getKey());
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
