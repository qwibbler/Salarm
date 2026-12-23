// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_VIBRATION_START_DELAY;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_VIBRATION_START_DELAY;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;

/**
 * A custom {@link DialogPreference} that allows users to select a vibration start delay.
 */
public class VibrationStartDelayPreference extends DialogPreference {

    private AutoOverrideManager.IntegerManager mManager;

    /**
     * Constructs a new {@link VibrationStartDelayPreference} instance, used to manage user preferences
     * related to vibration start delay.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    public VibrationStartDelayPreference(Context context, AttributeSet attrs) {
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
        mManager = new AutoOverrideManager.IntegerManager(prefs, KEY_VIBRATION_START_DELAY, key, DEFAULT_VIBRATION_START_DELAY);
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

    /**
     * Returns the currently persisted vibration start delay in seconds.
     *
     * @return The vibration start delay in seconds, or none if no value has been previously persisted.
     */
    public int getVibrationStartDelay() {
        initManager();
        if (mManager != null) {
            return mManager.getEffectiveValue();
        }
        return getPersistedInt(DEFAULT_VIBRATION_START_DELAY);
    }

    /**
     * Persists the vibration start delay in seconds.
     *
     * @param seconds The vibration start delay to be stored, in seconds.
     */
    public void setVibrationStartDelay(int seconds) {
        initManager();
        if (mManager != null) {
            mManager.setOverride(seconds);
        } else {
            persistInt(seconds);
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
    public CharSequence getSummary() {
        initManager();
        boolean isAuto = isSalah() && isNotOverridden();
        int seconds = mManager != null ? mManager.getEffectiveValue() : getVibrationStartDelay();

        CharSequence formattedSummary;
        if (seconds == DEFAULT_VIBRATION_START_DELAY) {
            formattedSummary = getContext().getString(R.string.label_none);
        } else {
            int minutes = seconds / 60;
            formattedSummary = getContext().getResources().getQuantityString(R.plurals.minutes, minutes, minutes);
        }

        if (isAuto) {
            return getContext().getString(R.string.salah_alarms_setting_auto_summary, formattedSummary);
        }
        return formattedSummary;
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
