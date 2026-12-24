/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.settings.custompreference;

import static android.media.AudioManager.STREAM_ALARM;
import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_ALARM_VOLUME_SETTING;
import static com.qwibbler.salarm.utils.RingtoneUtils.ALARM_PREVIEW_DURATION_MS;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;

import android.content.res.ColorStateList;
import android.graphics.Color;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.slider.Slider;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.data.DataModel;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.databinding.SettingsPreferenceSliderLayoutBinding;
import com.qwibbler.salarm.ringtone.RingtonePreviewKlaxon;
import com.qwibbler.salarm.utils.RingtoneUtils;
import com.qwibbler.salarm.utils.ThemeUtils;

import java.util.Locale;

public class AlarmVolumePreference extends Preference implements SharedPreferences.OnSharedPreferenceChangeListener {

    private final SharedPreferences mPrefs;
    private final AudioManager mAudioManager;
    private final int mMinVolume;
    private final int mMaxVolume;
    private final Handler mRingtoneHandler = new Handler(Looper.getMainLooper());
    private SettingsPreferenceSliderLayoutBinding mBinding;
    private Runnable mRingtoneStopRunnable;
    private boolean mIsPreviewPlaying = false;
    private AutoOverrideManager.IntegerManager mManager;

    public AlarmVolumePreference(Context context, AttributeSet attrs) {
        super(context, attrs);

        mPrefs = getDefaultSharedPreferences(context);
        mAudioManager = context.getApplicationContext().getSystemService(AudioManager.class);

        // Minimum volume for alarm is not 0, calculate it.
        mMinVolume = RingtoneUtils.getAlarmMinVolume(mAudioManager);
        mMaxVolume = mAudioManager.getStreamMaxVolume(STREAM_ALARM) - mMinVolume;
    }

    private void initManager() {
        String key = getKey();
        if (mPrefs == null || key == null) {
            return;
        }
        if (mManager != null && mManager.getOverrideKey().equals(key)) {
            return;
        }
        mManager = new AutoOverrideManager.IntegerManager(mPrefs, KEY_ALARM_VOLUME_SETTING, key, mMaxVolume);
    }

    public boolean isSalah() {
        return getKey() != null && getKey().startsWith("key_salah_");
    }

    public boolean isOverridden() {
        initManager();
        return isSalah() && mManager != null && mManager.isOverridden();
    }

    public void resetToAuto() {
        initManager();
        if (isSalah() && mManager != null) {
            mManager.resetToAuto();
            updateUIState();
        }
    }

    private int getEffectiveVolume() {
        initManager();
        if (isSalah() && mManager != null) {
            if (isOverridden()) {
                return mManager.getEffectiveValue();
            }
            if (mPrefs != null && mPrefs.contains(KEY_ALARM_VOLUME_SETTING)) {
                return SettingsDAO.getAlarmVolume(mPrefs, false);
            }
            int currentStreamVol = mAudioManager.getStreamVolume(STREAM_ALARM);
            int maxStreamVol = mAudioManager.getStreamMaxVolume(STREAM_ALARM);
            return Math.max(mMinVolume, Math.min(currentStreamVol, maxStreamVol));
        }
        int currentStreamVol = mAudioManager.getStreamVolume(STREAM_ALARM);
        int initialVol = getPersistedInt(currentStreamVol);
        int maxStreamVol = mAudioManager.getStreamMaxVolume(STREAM_ALARM);
        return Math.max(mMinVolume, Math.min(initialVol, maxStreamVol));
    }

    public void updateUIState() {
        if (mBinding == null) {
            return;
        }

        int effectiveVolume = getEffectiveVolume();
        mBinding.slider.setValue((float) (effectiveVolume - mMinVolume));
        updateSliderSummary(mBinding.summary);
        updateSliderButtonStates();

        if (isSalah()) {
            mBinding.resetSliderValue.setVisibility(VISIBLE);
            boolean overridden = isOverridden();
            mBinding.resetSliderValue.setEnabled(overridden);

            if (overridden) {
                int enabledColor = MaterialColors.getColor(getContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK);
                mBinding.resetSliderValue.setTextColor(enabledColor);
                TextViewCompat.setCompoundDrawableTintList(mBinding.resetSliderValue, ColorStateList.valueOf(enabledColor));
            } else {
                int disabledColor = ContextCompat.getColor(getContext(), R.color.colorDisabled);
                mBinding.resetSliderValue.setTextColor(disabledColor);
                TextViewCompat.setCompoundDrawableTintList(mBinding.resetSliderValue, ColorStateList.valueOf(disabledColor));
            }
        } else {
            mBinding.resetSliderValue.setVisibility(GONE);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        if (holder.itemView.isInEditMode()) {
            // Skip logic during Android Studio preview
            return;
        }

        super.onBindViewHolder(holder);

        mBinding = SettingsPreferenceSliderLayoutBinding.bind(holder.itemView);

        mBinding.resetSliderValue.setOnClickListener(v -> {
            if (isOverridden()) {
                resetToAuto();
            }
        });

        // Disable click feedback for this preference.
        holder.itemView.setClickable(false);

        mBinding.slider.setValueTo(mMaxVolume);
        mBinding.slider.setValueFrom(0f);
        mBinding.slider.setStepSize(1f);

        mBinding.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.ic_volume_down));
        mBinding.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.ic_volume_up));

        setupVolumeSliderButton(mBinding.sliderMinusIcon, -1);
        setupVolumeSliderButton(mBinding.sliderPlusIcon, +1);

        updateUIState();

        final ContentObserver volumeObserver = new ContentObserver(mBinding.slider.getHandler()) {
            @Override
            public void onChange(boolean selfChange) {
                // Volume was changed elsewhere, update our slider.
                if (!isSalah()) {
                    int currentVolume = mAudioManager.getStreamVolume(STREAM_ALARM);
                    mBinding.slider.setValue((float) (currentVolume - mMinVolume));
                    persistInt(currentVolume);
                    updateSliderSummary(mBinding.summary);
                }
            }
        };

        mBinding.slider.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
                getContext().getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, volumeObserver);
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                getContext().getContentResolver().unregisterContentObserver(volumeObserver);
            }
        });

        mBinding.slider.addOnChangeListener((slider, progress, fromUser) -> {
            if (fromUser) {
                int newVolume = (int) progress + mMinVolume;
                initManager();
                if (isSalah() && mManager != null) {
                    mManager.setOverride(newVolume);
                } else {
                    mAudioManager.setStreamVolume(STREAM_ALARM, newVolume, 0);
                    persistInt(newVolume);
                }
                updateUIState();
            }
        });

        mBinding.slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(@NonNull Slider slider) {
                startRingtonePreview();
            }

            @Override
            public void onStopTrackingTouch(@NonNull Slider slider) {
            }
        });
    }

    /**
     * Updates the summary text view to show the current alarm volume as a percentage.
     */
    @Override
    protected void onAttachedToHierarchy(@NonNull PreferenceManager preferenceManager) {
        super.onAttachedToHierarchy(preferenceManager);
        if (mPrefs != null) {
            mPrefs.registerOnSharedPreferenceChangeListener(this);
        }
    }

    @Override
    public void onDetached() {
        if (mManager != null) {
            mManager.release();
            mManager = null;
        }
        if (mPrefs != null) {
            mPrefs.unregisterOnSharedPreferenceChangeListener(this);
        }
        super.onDetached();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (key != null && (key.equals(getKey()) || key.equals(KEY_ALARM_VOLUME_SETTING))) {
            updateUIState();
        }
    }

    private void updateSliderSummary(TextView sliderSummary) {
        int effectiveVolume = getEffectiveVolume();
        int maxVolume = mAudioManager.getStreamMaxVolume(STREAM_ALARM);
        int volumePercentage = (int) (((float) effectiveVolume / maxVolume) * 100);

        String formattedText = String.format(Locale.getDefault(), "%d%%", volumePercentage);
        if (isSalah() && !isOverridden()) {
            formattedText = getContext().getString(R.string.salah_alarms_setting_auto_summary, formattedText);
        }

        final String finalFormattedText = formattedText;
        sliderSummary.post(() -> sliderSummary.setText(finalFormattedText));
    }

    /**
     * Configures the minus or plus button to adjust the alarm volume when clicked.
     *
     * @param button the ImageView button (minus or plus)
     * @param delta  +1 to increase volume, -1 to decrease
     */
    private void setupVolumeSliderButton(@NonNull ImageView button, int delta) {
        button.setOnClickListener(v -> {
            int current = (int) mBinding.slider.getValue();
            int max = (int) mBinding.slider.getValueTo();

            int newValue = Math.min(Math.max(current + delta, 0), max);
            if (newValue != current) {
                mBinding.slider.setValue(newValue);
                updateVolume(mAudioManager);
                startRingtonePreview();
                updateSliderButtonStates();
            }
        });
    }

    /**
     * Enables or disables the minus and plus buttons based on the current slider value
     * and the enabled state of the preference.
     */
    private void updateSliderButtonStates() {
        boolean isPrefEnabled = isEnabled();
        int progress = (int) mBinding.slider.getValue();
        int max = (int) mBinding.slider.getValueTo();

        ThemeUtils.updateSliderButtonEnabledState(getContext(), mBinding.sliderMinusIcon, isPrefEnabled
            && progress > 0
            && !RingtoneUtils.hasExternalAudioDeviceConnected(getContext(), mPrefs));
        ThemeUtils.updateSliderButtonEnabledState(getContext(), mBinding.sliderPlusIcon, isPrefEnabled
            && progress < max
            && !RingtoneUtils.hasExternalAudioDeviceConnected(getContext(), mPrefs));
    }

    private void updateVolume(AudioManager audioManager) {
        int newVolume = (int) mBinding.slider.getValue() + mMinVolume;
        initManager();
        if (isSalah() && mManager != null) {
            mManager.setOverride(newVolume);
            updateUIState();
        } else {
            audioManager.setStreamVolume(STREAM_ALARM, newVolume, 0);
            persistInt(newVolume);
        }
    }

    private void startRingtonePreview() {
        if (mRingtoneStopRunnable != null) {
            mRingtoneHandler.removeCallbacks(mRingtoneStopRunnable);
        }

        // If we are not currently playing, start.
        Uri ringtoneUri = DataModel.getDataModel().getAlarmRingtoneUriFromSettings();
        if (RingtoneUtils.isRandomRingtone(ringtoneUri)) {
            ringtoneUri = RingtoneUtils.getRandomRingtoneUri();
        } else if (RingtoneUtils.isRandomCustomRingtone(ringtoneUri)) {
            ringtoneUri = RingtoneUtils.getRandomCustomRingtoneUri();
        }

        RingtonePreviewKlaxon.start(ringtoneUri);
        mIsPreviewPlaying = true;

        mRingtoneStopRunnable = this::stopRingtonePreview;
        // Stop the preview after 5 seconds
        mRingtoneHandler.postDelayed(mRingtoneStopRunnable, ALARM_PREVIEW_DURATION_MS);
    }

    public void stopRingtonePreview() {
        if (!mIsPreviewPlaying) {
            return;
        }

        if (mRingtoneStopRunnable != null) {
            mRingtoneHandler.removeCallbacks(mRingtoneStopRunnable);
        }

        RingtonePreviewKlaxon.stop();
        RingtonePreviewKlaxon.releaseResources();

        mIsPreviewPlaying = false;
    }

}
