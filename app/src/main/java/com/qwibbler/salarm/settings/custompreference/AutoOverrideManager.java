// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public abstract class AutoOverrideManager<T> implements SharedPreferences.OnSharedPreferenceChangeListener {
    protected final SharedPreferences mPrefs;
    protected final String mNormalKey;
    protected final String mOverrideKey;
    protected final T mDefaultValue;
    private OnPreferenceChangeListener<T> mListener;

    public AutoOverrideManager(@NonNull SharedPreferences prefs, @NonNull String normalKey, @NonNull String overrideKey, T defaultValue) {
        mPrefs = prefs;
        mNormalKey = normalKey;
        mOverrideKey = overrideKey;
        mDefaultValue = defaultValue;
        mPrefs.registerOnSharedPreferenceChangeListener(this);
    }

    public void setListener(OnPreferenceChangeListener<T> listener) {
        mListener = listener;
        notifyChanged();
    }

    public String getNormalKey() {
        return mNormalKey;
    }

    public String getOverrideKey() {
        return mOverrideKey;
    }

    public boolean isOverridden() {
        return mPrefs != null && mPrefs.contains(mOverrideKey);
    }

    @Nullable
    public abstract T getOverrideValue();

    @Nullable
    public abstract T getNormalValue();

    public T getEffectiveValue() {
        if (isOverridden()) {
            T override = getOverrideValue();
            if (override != null) {
                return override;
            }
        }
        T normal = getNormalValue();
        return normal != null ? normal : mDefaultValue;
    }

    public abstract void setOverride(T value);

    public void resetToAuto() {
        if (mPrefs != null) {
            mPrefs.edit().remove(mOverrideKey).apply();
            notifyChanged();
        }
    }

    public void release() {
        if (mPrefs != null) {
            mPrefs.unregisterOnSharedPreferenceChangeListener(this);
        }
    }

    protected void notifyChanged() {
        if (mListener != null) {
            mListener.onPreferenceChanged(getEffectiveValue(), isOverridden());
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (key != null && (key.equals(mOverrideKey) || key.equals(mNormalKey))) {
            notifyChanged();
        }
    }

    public interface OnPreferenceChangeListener<T> {
        void onPreferenceChanged(T effectiveValue, boolean isOverridden);
    }

    public static class BooleanManager extends AutoOverrideManager<Boolean> {
        public BooleanManager(@NonNull SharedPreferences prefs, @NonNull String normalKey, @NonNull String overrideKey, boolean defaultValue) {
            super(prefs, normalKey, overrideKey, defaultValue);
        }

        @Override
        public Boolean getOverrideValue() {
            if (mPrefs == null) return null;
            return mPrefs.getBoolean(mOverrideKey, mDefaultValue);
        }

        @Override
        public Boolean getNormalValue() {
            if (mPrefs == null) return mDefaultValue;
            return mPrefs.getBoolean(mNormalKey, mDefaultValue);
        }

        @Override
        public void setOverride(Boolean value) {
            if (mPrefs != null && value != null) {
                mPrefs.edit().putBoolean(mOverrideKey, value).apply();
                notifyChanged();
            }
        }
    }

    public static class IntegerManager extends AutoOverrideManager<Integer> {
        public IntegerManager(@NonNull SharedPreferences prefs, @NonNull String normalKey, @NonNull String overrideKey, int defaultValue) {
            super(prefs, normalKey, overrideKey, defaultValue);
        }

        @Override
        public Integer getOverrideValue() {
            if (mPrefs == null) return null;
            return mPrefs.getInt(mOverrideKey, mDefaultValue);
        }

        @Override
        public Integer getNormalValue() {
            if (mPrefs == null) return mDefaultValue;
            return mPrefs.getInt(mNormalKey, mDefaultValue);
        }

        @Override
        public void setOverride(Integer value) {
            if (mPrefs != null && value != null) {
                mPrefs.edit().putInt(mOverrideKey, value).apply();
                notifyChanged();
            }
        }
    }

    public static class StringManager extends AutoOverrideManager<String> {
        public StringManager(@NonNull SharedPreferences prefs, @NonNull String normalKey, @NonNull String overrideKey, String defaultValue) {
            super(prefs, normalKey, overrideKey, defaultValue);
        }

        @Override
        public String getOverrideValue() {
            if (mPrefs == null) return null;
            return mPrefs.getString(mOverrideKey, mDefaultValue);
        }

        @Override
        public String getNormalValue() {
            if (mPrefs == null) return mDefaultValue;
            return mPrefs.getString(mNormalKey, mDefaultValue);
        }

        @Override
        public void setOverride(String value) {
            if (mPrefs != null && value != null) {
                mPrefs.edit().putString(mOverrideKey, value).apply();
                notifyChanged();
            }
        }
    }
}
