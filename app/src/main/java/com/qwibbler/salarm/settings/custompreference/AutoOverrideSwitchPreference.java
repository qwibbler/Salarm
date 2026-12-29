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
import com.qwibbler.salarm.utils.ThemeUtils;

public class AutoOverrideSwitchPreference extends SwitchPreferenceCompat {

    private String mNormalKey;
    private boolean mDefaultValue = false;
    private ImageView mResetButton;
    private AutoOverrideManager.BooleanManager mManager;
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
        initManager();
        updateState();
    }

    public void setDefaultValue(boolean defaultValue) {
        mDefaultValue = defaultValue;
        initManager();
        updateState();
    }

    private void initManager() {
        SharedPreferences prefs = getSharedPreferences();
        String key = getKey();
        if (prefs == null || key == null || mNormalKey == null) {
            return;
        }
        if (mManager != null && mManager.getOverrideKey().equals(key) && mManager.getNormalKey().equals(mNormalKey)) {
            return;
        }
        mManager = new AutoOverrideManager.BooleanManager(prefs, mNormalKey, key, mDefaultValue);
        mManager.setListener((effectiveValue, isOverridden) -> updateState());
    }

    public boolean isOverridden() {
        initManager();
        return mManager != null && mManager.isOverridden();
    }

    public boolean getEffectiveValue() {
        initManager();
        if (mManager != null) {
            return mManager.getEffectiveValue();
        }
        SharedPreferences prefs = getSharedPreferences();
        if (prefs == null) {
            return isChecked();
        }
        if (prefs.contains(getKey())) {
            return prefs.getBoolean(getKey(), mDefaultValue);
        }
        if (mNormalKey != null) {
            return prefs.getBoolean(mNormalKey, mDefaultValue);
        }
        return isChecked();
    }

    public void resetToAuto() {
        if (!callChangeListener(null)) {
            return;
        }
        initManager();
        if (mManager != null) {
            mManager.resetToAuto();
        } else {
            SharedPreferences prefs = getSharedPreferences();
            if (prefs != null) {
                prefs.edit().remove(getKey()).apply();
            }
        }
        updateState();
    }

    public void updateState() {
        if (mIsUpdatingState) return;
        mIsUpdatingState = true;
        try {
            boolean effectiveValue = getEffectiveValue();
            super.setChecked(effectiveValue);
            if (mResetButton != null) {
                mResetButton.setVisibility(View.VISIBLE);
                ThemeUtils.updateSliderButtonEnabledState(getContext(), mResetButton, isOverridden());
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
            mResetButton.setVisibility(View.VISIBLE);
            CharSequence hintText = getContext().getString(R.string.salah_alarms_setting_auto_reset_hint);
            mResetButton.setContentDescription(hintText);
            TooltipCompat.setTooltipText(mResetButton, hintText);

            mResetButton.setOnClickListener(v -> {
                if (isOverridden()) {
                    resetToAuto();
                }
            });
            mResetButton.setOnTouchListener((v, event) -> {
                if (event.getAction() == MotionEvent.ACTION_UP && isOverridden()) {
                    v.performClick();
                }
                return true;
            });
        }

        initManager();
        updateState();
    }

    @Override
    protected void onClick() {
        boolean currentEffective = getEffectiveValue();
        boolean newValue = !currentEffective;
        if (!callChangeListener(newValue)) {
            return;
        }
        initManager();
        if (mManager != null) {
            mManager.setOverride(newValue);
        } else {
            SharedPreferences prefs = getSharedPreferences();
            if (prefs != null) {
                prefs.edit().putBoolean(getKey(), newValue).apply();
            }
        }
        updateState();
    }

    @Override
    protected void onAttachedToHierarchy(@NonNull PreferenceManager preferenceManager) {
        super.onAttachedToHierarchy(preferenceManager);
        initManager();
        updateState();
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
