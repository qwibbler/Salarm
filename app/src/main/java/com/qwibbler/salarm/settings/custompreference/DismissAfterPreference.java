// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_ALARM_DISMISS_AFTER;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_ALARM_DISMISS_AFTER;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;

/**
 * A custom {@link DialogPreference} that allows users to select the automatic dismissal duration for alarms.
 */
public class DismissAfterPreference extends DialogPreference {

    private AutoOverrideManager.IntegerManager mManager;

    public DismissAfterPreference(Context context, AttributeSet attrs) {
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
        mManager = new AutoOverrideManager.IntegerManager(prefs, KEY_ALARM_DISMISS_AFTER, key, DEFAULT_ALARM_DISMISS_AFTER);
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
        int value = mManager != null ? mManager.getEffectiveValue() : getDismissAfter();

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
        initManager();
        if (mManager != null) {
            return mManager.getEffectiveValue();
        }
        return getPersistedInt(DEFAULT_ALARM_DISMISS_AFTER);
    }

    public void setDismissAfter(int value) {
        initManager();
        if (mManager != null) {
            mManager.setOverride(value);
        } else {
            persistInt(value);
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
