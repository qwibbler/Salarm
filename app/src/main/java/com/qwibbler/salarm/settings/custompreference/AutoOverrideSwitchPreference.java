// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.TooltipCompat;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;

import com.qwibbler.salarm.R;

public class AutoOverrideSwitchPreference extends SwitchPreferenceCompat
    implements SharedPreferences.OnSharedPreferenceChangeListener {

    private String mNormalKey;
    private boolean mDefaultValue = false;
    private ImageView mResetButton;
    private boolean mIsUpdatingState = false;

    public AutoOverrideSwitchPreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setPersistent(false);
        setWidgetLayoutResource(R.layout.settings_preference_switch_auto_override_widget);

        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.AutoOverrideSwitchPreference);
            mNormalKey = a.getString(R.styleable.AutoOverrideSwitchPreference_normalKey);
            a.recycle();
            mDefaultValue = attrs.getAttributeBooleanValue("http://schemas.android.com/apk/res/android", "defaultValue", false);
        }
    }

    public AutoOverrideSwitchPreference(@NonNull Context context) {
        this(context, null);
    }

    public String getNormalKey() {
        return mNormalKey;
    }

    public void setNormalKey(String normalKey) {
        mNormalKey = normalKey;
        updateState();
    }

    public void setDefaultValue(boolean defaultValue) {
        mDefaultValue = defaultValue;
        updateState();
    }

    public boolean isOverridden() {
        SharedPreferences prefs = getSharedPreferences();
        return prefs != null && prefs.contains(getKey());
    }

    public boolean getEffectiveValue() {
        SharedPreferences prefs = getSharedPreferences();
        if (prefs == null) {
            return isChecked();
        }
        if (isOverridden()) {
            return prefs.getBoolean(getKey(), mDefaultValue);
        }
        if (mNormalKey != null) {
            return prefs.getBoolean(mNormalKey, mDefaultValue);
        }
        return isChecked();
    }

    public void resetToAuto() {
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null) {
            prefs.edit().remove(getKey()).apply();
            if (mResetButton != null) {
                mResetButton.setVisibility(View.GONE);
            }
            updateState();
            callChangeListener(null);
        }
    }

    public void updateState() {
        if (mIsUpdatingState) return;
        mIsUpdatingState = true;
        try {
            boolean effectiveValue = getEffectiveValue();
            super.setChecked(effectiveValue);
            if (mResetButton != null) {
                mResetButton.setVisibility(isOverridden() ? View.VISIBLE : View.GONE);
            }
        } finally {
            mIsUpdatingState = false;
        }
    }

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);

        mResetButton = (ImageView) holder.findViewById(R.id.reset_button);
        if (mResetButton != null) {
            mResetButton.setVisibility(isOverridden() ? View.VISIBLE : View.GONE);
            CharSequence hintText = getContext().getString(R.string.salah_alarms_setting_auto_reset_hint);
            mResetButton.setContentDescription(hintText);
            TooltipCompat.setTooltipText(mResetButton, hintText);

            mResetButton.setOnClickListener(v -> resetToAuto());
            mResetButton.setOnTouchListener((v, event) -> {
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    v.performClick();
                }
                return true;
            });
        }

        updateState();
    }

    @Override
    protected void onClick() {
        boolean currentEffective = getEffectiveValue();
        boolean newValue = !currentEffective;
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null) {
            prefs.edit().putBoolean(getKey(), newValue).apply();
        }
        callChangeListener(newValue);
        updateState();
    }

    @Override
    protected void onAttachedToHierarchy(@NonNull PreferenceManager preferenceManager) {
        super.onAttachedToHierarchy(preferenceManager);
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null) {
            prefs.registerOnSharedPreferenceChangeListener(this);
        }
        updateState();
    }

    @Override
    public void onDetached() {
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(this);
        }
        super.onDetached();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (key != null && (key.equals(getKey()) || key.equals(mNormalKey))) {
            updateState();
        }
    }
}
