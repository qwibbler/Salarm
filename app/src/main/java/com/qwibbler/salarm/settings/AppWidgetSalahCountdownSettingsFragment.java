// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings;

import static android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID;
import static android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID;
import static com.qwibbler.salarm.settings.PreferencesKeys.*;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;

import androidx.core.view.HapticFeedbackConstantsCompat;
import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.base.BaseSettingsScreenFragment;
import com.qwibbler.salarm.data.WidgetDAO;
import com.qwibbler.salarm.settings.custompreference.ColorPickerPreference;
import com.qwibbler.salarm.settings.custompreference.CustomSliderPreference;
import com.qwibbler.salarm.utils.SdkUtils;
import com.qwibbler.salarm.utils.Utils;
import com.qwibbler.salarm.utils.WidgetUtils;
import com.qwibbler.salarm.widgets.SalahCountdownWidgetProvider;

public class AppWidgetSalahCountdownSettingsFragment extends BaseSettingsScreenFragment implements Preference.OnPreferenceChangeListener {

    SwitchPreferenceCompat mDisplayTextUppercasePref;
    SwitchPreferenceCompat mShowCountdownPref;
    SwitchPreferenceCompat mShowSymbolsPref;
    SwitchPreferenceCompat mDisplayTextShadowPref;
    SwitchPreferenceCompat mShowBackgroundPref;
    SwitchPreferenceCompat mCustomizeBackgroundCornerRadiusPref;
    CustomSliderPreference mBackgroundCornerRadiusPref;
    SwitchPreferenceCompat mApplyHorizontalPaddingPref;
    SwitchPreferenceCompat mDefaultBackgroundColorPref;
    ColorPickerPreference mCustomBackgroundColorPref;
    SwitchPreferenceCompat mDefaultTimeColorPref;
    ColorPickerPreference mCustomTimeColorPref;
    SwitchPreferenceCompat mDefaultLabelColorPref;
    ColorPickerPreference mCustomLabelColorPref;
    CustomSliderPreference mMaxFontSizePref;
    SwitchPreferenceCompat mEnableAlertPref;
    CustomSliderPreference mAlertTimingPref;
    SwitchPreferenceCompat mDefaultAlertBackgroundColorPref;
    ColorPickerPreference mCustomAlertBackgroundColorPref;
    SwitchPreferenceCompat mDefaultAlertTimeColorPref;
    ColorPickerPreference mCustomAlertTimeColorPref;
    SwitchPreferenceCompat mDefaultAlertLabelColorPref;
    ColorPickerPreference mCustomAlertLabelColorPref;
    private int mAppWidgetId = INVALID_APPWIDGET_ID;

    @Override
    protected String getFragmentTitle() {
        return getString(R.string.salah_countdown_widget_label);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.settings_customize_salah_countdown_widget);

        mDisplayTextUppercasePref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_DISPLAY_TEXT_UPPERCASE);
        mShowCountdownPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_SHOW_COUNTDOWN);
        mShowSymbolsPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_SHOW_SYMBOLS);
        mDisplayTextShadowPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_DISPLAY_TEXT_SHADOW);
        mShowBackgroundPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_DISPLAY_BACKGROUND);
        mCustomizeBackgroundCornerRadiusPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS);
        mBackgroundCornerRadiusPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_BACKGROUND_CORNER_RADIUS);
        mApplyHorizontalPaddingPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_APPLY_HORIZONTAL_PADDING);
        mDefaultBackgroundColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_BACKGROUND_COLOR);
        mCustomBackgroundColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_CUSTOM_BACKGROUND_COLOR);
        mDefaultTimeColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_TIME_COLOR);
        mCustomTimeColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_CUSTOM_TIME_COLOR);
        mDefaultLabelColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_LABEL_COLOR);
        mCustomLabelColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_CUSTOM_LABEL_COLOR);
        mMaxFontSizePref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_MAXIMUM_FONT_SIZE);

        mEnableAlertPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_ENABLE_ALERT);
        mAlertTimingPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_ALERT_TIMING);
        mDefaultAlertBackgroundColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_ALERT_BACKGROUND_COLOR);
        mCustomAlertBackgroundColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_CUSTOM_ALERT_BACKGROUND_COLOR);
        mDefaultAlertTimeColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_ALERT_TIME_COLOR);
        mCustomAlertTimeColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_CUSTOM_ALERT_TIME_COLOR);
        mDefaultAlertLabelColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_ALERT_LABEL_COLOR);
        mCustomAlertLabelColorPref = findPreference(KEY_SALAH_COUNTDOWN_WIDGET_CUSTOM_ALERT_LABEL_COLOR);

        setupPreferences();

        WidgetUtils.addFinishOnBackPressedIfLaunchedFromWidget(this);

        requireActivity().setResult(Activity.RESULT_CANCELED);

        Intent intent = requireActivity().getIntent();
        if (intent != null) {
            Bundle extras = intent.getExtras();
            if (extras != null) {
                mAppWidgetId = extras.getInt(EXTRA_APPWIDGET_ID, INVALID_APPWIDGET_ID);
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        saveCheckedPreferenceStates();
        updateWidget();
    }

    @Override
    public void onDestroy() {
        nullifyPreferenceListeners(mDisplayTextUppercasePref, mShowCountdownPref, mShowSymbolsPref, mDisplayTextShadowPref, mShowBackgroundPref,
            mCustomizeBackgroundCornerRadiusPref, mBackgroundCornerRadiusPref, mApplyHorizontalPaddingPref,
            mDefaultBackgroundColorPref, mCustomBackgroundColorPref, mDefaultTimeColorPref, mCustomTimeColorPref,
            mDefaultLabelColorPref, mCustomLabelColorPref, mMaxFontSizePref,
            mEnableAlertPref, mAlertTimingPref, mDefaultAlertBackgroundColorPref, mCustomAlertBackgroundColorPref,
            mDefaultAlertTimeColorPref, mCustomAlertTimeColorPref, mDefaultAlertLabelColorPref, mCustomAlertLabelColorPref);
        nullifyAllPrefs();
        super.onDestroy();
    }

    @Override
    public boolean onPreferenceChange(Preference pref, Object newValue) {
        String key = pref.getKey();
        switch (key) {
            case KEY_SALAH_COUNTDOWN_WIDGET_DISPLAY_TEXT_UPPERCASE, KEY_SALAH_COUNTDOWN_WIDGET_SHOW_COUNTDOWN,
                 KEY_SALAH_COUNTDOWN_WIDGET_SHOW_SYMBOLS,
                 KEY_SALAH_COUNTDOWN_WIDGET_DISPLAY_TEXT_SHADOW,
                 KEY_SALAH_COUNTDOWN_WIDGET_APPLY_HORIZONTAL_PADDING,
                 KEY_SALAH_COUNTDOWN_WIDGET_ALERT_TIMING ->
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

            case KEY_SALAH_COUNTDOWN_WIDGET_ENABLE_ALERT -> {
                boolean alertEnabled = (boolean) newValue;
                updateAlertPreferencesVisibility(alertEnabled);
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            }

            case KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_ALERT_BACKGROUND_COLOR -> {
                boolean alertEnabled = WidgetDAO.isSalahCountdownWidgetAlertEnabled(mPrefs);
                mCustomAlertBackgroundColorPref.setVisible(alertEnabled && !(boolean) newValue);
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            }

            case KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_ALERT_TIME_COLOR -> {
                boolean alertEnabled = WidgetDAO.isSalahCountdownWidgetAlertEnabled(mPrefs);
                mCustomAlertTimeColorPref.setVisible(alertEnabled && !(boolean) newValue);
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            }

            case KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_ALERT_LABEL_COLOR -> {
                boolean alertEnabled = WidgetDAO.isSalahCountdownWidgetAlertEnabled(mPrefs);
                mCustomAlertLabelColorPref.setVisible(alertEnabled && !(boolean) newValue);
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            }

            case KEY_SALAH_COUNTDOWN_WIDGET_DISPLAY_BACKGROUND -> {
                boolean displayBackground = (boolean) newValue;
                boolean isCustomColor = !WidgetDAO.isSalahCountdownWidgetDefaultBackgroundColor(mPrefs);
                boolean isRadiusCustomizable = WidgetDAO.isSalahCountdownWidgetBackgroundCornerRadiusCustomizable(mPrefs);

                mCustomizeBackgroundCornerRadiusPref.setVisible(SdkUtils.isAtLeastAndroid12()
                    ? displayBackground
                    : displayBackground && isCustomColor);
                mBackgroundCornerRadiusPref.setVisible(SdkUtils.isAtLeastAndroid12()
                    ? displayBackground && isRadiusCustomizable
                    : displayBackground && isCustomColor && isRadiusCustomizable);
                mDefaultBackgroundColorPref.setVisible(displayBackground);
                mCustomBackgroundColorPref.setVisible(displayBackground && isCustomColor);

                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            }

            case KEY_SALAH_COUNTDOWN_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS -> {
                mBackgroundCornerRadiusPref.setVisible((boolean) newValue);
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            }

            case KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_BACKGROUND_COLOR -> {
                boolean isCustomColor = !(boolean) newValue;
                boolean displayBackground = WidgetDAO.isBackgroundDisplayedOnSalahCountdownWidget(mPrefs);
                boolean isRadiusCustomizable = WidgetDAO.isSalahCountdownWidgetBackgroundCornerRadiusCustomizable(mPrefs);

                mCustomBackgroundColorPref.setVisible(isCustomColor);
                if (!SdkUtils.isAtLeastAndroid12()) {
                    mCustomizeBackgroundCornerRadiusPref.setVisible(isCustomColor && displayBackground);
                    mBackgroundCornerRadiusPref.setVisible(isCustomColor && displayBackground && isRadiusCustomizable);
                }
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            }

            case KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_TIME_COLOR -> {
                mCustomTimeColorPref.setVisible(!(boolean) newValue);
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            }

            case KEY_SALAH_COUNTDOWN_WIDGET_DEFAULT_LABEL_COLOR -> {
                mCustomLabelColorPref.setVisible(!(boolean) newValue);
                Utils.performHapticFeedback(getView(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            }
        }

        WidgetUtils.scheduleWidgetUpdate(requireContext(), SalahCountdownWidgetProvider.class);
        return true;
    }

    private void setupPreferences() {
        mDisplayTextUppercasePref.setOnPreferenceChangeListener(this);
        mShowCountdownPref.setOnPreferenceChangeListener(this);
        mShowSymbolsPref.setOnPreferenceChangeListener(this);
        mDisplayTextShadowPref.setOnPreferenceChangeListener(this);
        mShowBackgroundPref.setOnPreferenceChangeListener(this);

        boolean isBackgroundVisible = WidgetDAO.isBackgroundDisplayedOnSalahCountdownWidget(mPrefs);
        boolean isRadiusCustomizable = WidgetDAO.isSalahCountdownWidgetBackgroundCornerRadiusCustomizable(mPrefs);
        boolean isCustomColor = !WidgetDAO.isSalahCountdownWidgetDefaultBackgroundColor(mPrefs);

        if (SdkUtils.isAtLeastAndroid12()) {
            mCustomizeBackgroundCornerRadiusPref.setVisible(isBackgroundVisible);
            mBackgroundCornerRadiusPref.setVisible(isBackgroundVisible && isRadiusCustomizable);
        } else {
            mCustomizeBackgroundCornerRadiusPref.setVisible(isBackgroundVisible && isCustomColor);
            mBackgroundCornerRadiusPref.setVisible(isBackgroundVisible && isCustomColor && isRadiusCustomizable);
        }

        mCustomizeBackgroundCornerRadiusPref.setOnPreferenceChangeListener(this);
        mApplyHorizontalPaddingPref.setOnPreferenceChangeListener(this);
        mDefaultBackgroundColorPref.setVisible(isBackgroundVisible);
        mDefaultBackgroundColorPref.setOnPreferenceChangeListener(this);
        mCustomBackgroundColorPref.setVisible(isBackgroundVisible && isCustomColor);
        mCustomBackgroundColorPref.setOnPreferenceChangeListener(this);

        mDefaultTimeColorPref.setOnPreferenceChangeListener(this);
        mCustomTimeColorPref.setVisible(!WidgetDAO.isSalahCountdownWidgetDefaultTimeColor(mPrefs));
        mCustomTimeColorPref.setOnPreferenceChangeListener(this);

        mDefaultLabelColorPref.setOnPreferenceChangeListener(this);
        mCustomLabelColorPref.setVisible(!WidgetDAO.isSalahCountdownWidgetDefaultLabelColor(mPrefs));
        mCustomLabelColorPref.setOnPreferenceChangeListener(this);

        mMaxFontSizePref.setOnPreferenceChangeListener(this);

        mEnableAlertPref.setOnPreferenceChangeListener(this);
        mAlertTimingPref.setOnPreferenceChangeListener(this);
        mDefaultAlertBackgroundColorPref.setOnPreferenceChangeListener(this);
        mCustomAlertBackgroundColorPref.setOnPreferenceChangeListener(this);
        mDefaultAlertTimeColorPref.setOnPreferenceChangeListener(this);
        mCustomAlertTimeColorPref.setOnPreferenceChangeListener(this);
        mDefaultAlertLabelColorPref.setOnPreferenceChangeListener(this);
        mCustomAlertLabelColorPref.setOnPreferenceChangeListener(this);

        updateAlertPreferencesVisibility(WidgetDAO.isSalahCountdownWidgetAlertEnabled(mPrefs));
    }

    private void updateAlertPreferencesVisibility(boolean alertEnabled) {
        mAlertTimingPref.setVisible(alertEnabled);
        mDefaultAlertBackgroundColorPref.setVisible(alertEnabled);
        mCustomAlertBackgroundColorPref.setVisible(alertEnabled && !WidgetDAO.isSalahCountdownWidgetDefaultAlertBackgroundColor(mPrefs));
        mDefaultAlertTimeColorPref.setVisible(alertEnabled);
        mCustomAlertTimeColorPref.setVisible(alertEnabled && !WidgetDAO.isSalahCountdownWidgetDefaultAlertTimeColor(mPrefs));
        mDefaultAlertLabelColorPref.setVisible(alertEnabled);
        mCustomAlertLabelColorPref.setVisible(alertEnabled && !WidgetDAO.isSalahCountdownWidgetDefaultAlertLabelColor(mPrefs));
    }

    private void saveCheckedPreferenceStates() {
        mDisplayTextUppercasePref.setChecked(WidgetDAO.isTextUppercaseDisplayedOnSalahCountdownWidget(mPrefs));
        mShowCountdownPref.setChecked(WidgetDAO.isSalahCountdownWidgetShowCountdown(mPrefs));
        mShowSymbolsPref.setChecked(WidgetDAO.isSalahCountdownWidgetSymbolsVisible(mPrefs));
        mDisplayTextShadowPref.setChecked(WidgetDAO.isTextShadowDisplayedOnSalahCountdownWidget(mPrefs));
        mShowBackgroundPref.setChecked(WidgetDAO.isBackgroundDisplayedOnSalahCountdownWidget(mPrefs));
        mCustomizeBackgroundCornerRadiusPref.setChecked(WidgetDAO.isSalahCountdownWidgetBackgroundCornerRadiusCustomizable(mPrefs));
        mApplyHorizontalPaddingPref.setChecked(WidgetDAO.isSalahCountdownWidgetHorizontalPaddingApplied(mPrefs));
        mDefaultBackgroundColorPref.setChecked(WidgetDAO.isSalahCountdownWidgetDefaultBackgroundColor(mPrefs));
        mDefaultTimeColorPref.setChecked(WidgetDAO.isSalahCountdownWidgetDefaultTimeColor(mPrefs));
        mDefaultLabelColorPref.setChecked(WidgetDAO.isSalahCountdownWidgetDefaultLabelColor(mPrefs));

        mEnableAlertPref.setChecked(WidgetDAO.isSalahCountdownWidgetAlertEnabled(mPrefs));
        mDefaultAlertBackgroundColorPref.setChecked(WidgetDAO.isSalahCountdownWidgetDefaultAlertBackgroundColor(mPrefs));
        mDefaultAlertTimeColorPref.setChecked(WidgetDAO.isSalahCountdownWidgetDefaultAlertTimeColor(mPrefs));
        mDefaultAlertLabelColorPref.setChecked(WidgetDAO.isSalahCountdownWidgetDefaultAlertLabelColor(mPrefs));
    }

    private void updateWidget() {
        AppWidgetManager wm = AppWidgetManager.getInstance(requireContext());
        SalahCountdownWidgetProvider.updateAppWidget(requireContext(), wm, mAppWidgetId);
        Intent result = new Intent();
        result.putExtra(EXTRA_APPWIDGET_ID, mAppWidgetId);
        requireActivity().setResult(Activity.RESULT_OK, result);
    }

    private void nullifyAllPrefs() {
        mDisplayTextUppercasePref = null;
        mShowCountdownPref = null;
        mShowSymbolsPref = null;
        mDisplayTextShadowPref = null;
        mShowBackgroundPref = null;
        mCustomizeBackgroundCornerRadiusPref = null;
        mBackgroundCornerRadiusPref = null;
        mApplyHorizontalPaddingPref = null;
        mDefaultBackgroundColorPref = null;
        mCustomBackgroundColorPref = null;
        mDefaultTimeColorPref = null;
        mCustomTimeColorPref = null;
        mDefaultLabelColorPref = null;
        mCustomLabelColorPref = null;
        mMaxFontSizePref = null;

        mEnableAlertPref = null;
        mAlertTimingPref = null;
        mDefaultAlertBackgroundColorPref = null;
        mCustomAlertBackgroundColorPref = null;
        mDefaultAlertTimeColorPref = null;
        mCustomAlertTimeColorPref = null;
        mDefaultAlertLabelColorPref = null;
        mCustomAlertLabelColorPref = null;
    }
}
