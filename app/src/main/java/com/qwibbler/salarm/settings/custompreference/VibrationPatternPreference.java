// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_VIBRATION_PATTERN;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_VIBRATION_PATTERN;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.VibrationEffect;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;

/**
 * A custom {@link DialogPreference} that allows users to select a vibration pattern.
 * <p>
 * This preference persists the selected pattern as a {@link String}, which can
 * later be retrieved and used to generate a {@link VibrationEffect}.
 */
public class VibrationPatternPreference extends DialogPreference {

    private AutoOverrideManager.StringManager mManager;

    /**
     * Creates a new {@link VibrationPatternPreference} instance.
     *
     * @param context The application context.
     * @param attrs   The attribute set containing custom XML attributes.
     */
    public VibrationPatternPreference(Context context, AttributeSet attrs) {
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
        mManager = new AutoOverrideManager.StringManager(prefs, KEY_VIBRATION_PATTERN, key, DEFAULT_VIBRATION_PATTERN);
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
        String patternKey = getPattern();

        String[] entries = getContext().getResources().getStringArray(R.array.vibration_pattern_entries);
        String[] values = getContext().getResources().getStringArray(R.array.vibration_pattern_values);

        CharSequence formattedSummary = super.getSummary();
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(patternKey)) {
                formattedSummary = entries[i];
                break;
            }
        }

        if (isAuto) {
            return getContext().getString(R.string.salah_alarms_setting_auto_summary, formattedSummary);
        }
        return formattedSummary;
    }

    /**
     * Retrieves the currently persisted vibration pattern key.
     *
     * @return The key corresponding to the selected vibration pattern,
     * or a default value if none has been set.
     */
    public String getPattern() {
        initManager();
        if (mManager != null) {
            return mManager.getEffectiveValue();
        }
        return getPersistedString(DEFAULT_VIBRATION_PATTERN);
    }

    /**
     * Persists the given vibration pattern key.
     *
     * @param patternKey The key of the vibration pattern to store.
     */
    public void setPattern(String patternKey) {
        initManager();
        if (mManager != null) {
            if (patternKey == null || "auto".equals(patternKey)) {
                mManager.resetToAuto();
            } else {
                mManager.setOverride(patternKey);
            }
        } else {
            persistString(patternKey);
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
