package com.qwibbler.salarm.settings;

import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.*;
import static com.qwibbler.salarm.settings.PreferencesKeys.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.base.BaseSettingsScreenFragment;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.salah.SalahAlarmSyncManager;
import com.qwibbler.salarm.utils.WidgetUtils;
import com.qwibbler.salarm.widgets.SalahTimelineWidgetProvider;

public class TahajjudSettingsFragment extends BaseSettingsScreenFragment implements SharedPreferences.OnSharedPreferenceChangeListener, Preference.OnPreferenceChangeListener {

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    @Override
    protected String getFragmentTitle() {
        return getString(R.string.tahajjud_settings_title);
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        addPreferencesFromResource(R.xml.tahajjud_settings);

        ListPreference optionPref = findPreference(KEY_SALAH_TAHAJJUD_CALC_OPTION);
        if (optionPref != null) {
            optionPref.setOnPreferenceChangeListener(this);
        }

        ListPreference nightStartPref = findPreference(KEY_SALAH_TAHAJJUD_NIGHT_START);
        if (nightStartPref != null) {
            nightStartPref.setOnPreferenceChangeListener(this);
        }

        updateUiStates();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        updateUiStates();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mPrefs != null) {
            mPrefs.registerOnSharedPreferenceChangeListener(this);
        }
        updateUiStates();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mPrefs != null) {
            mPrefs.unregisterOnSharedPreferenceChangeListener(this);
        }
    }

    private void updateUiStates() {
        if (!isAdded()) return;
        SharedPreferences prefs = mPrefs != null ? mPrefs : getDefaultSharedPreferences(requireContext());

        String option = prefs.getString(KEY_SALAH_TAHAJJUD_CALC_OPTION, DEFAULT_SALAH_TAHAJJUD_CALC_OPTION);
        boolean isCustom = "CUSTOM".equals(option);

        Preference customSliderPref = findPreference("key_salah_tahajjud_custom_slider_pref");
        if (customSliderPref != null) {
            customSliderPref.setVisible(isCustom);
        }

        boolean isCapEnabled = SettingsDAO.isSalahAlarmShowCapEnabled(prefs);
        Preference cappingPref = findPreference("key_salah_tahajjud_capping_info");
        if (cappingPref != null) {
            cappingPref.setVisible(!isCapEnabled);
        }

        ListPreference optionPref = findPreference(KEY_SALAH_TAHAJJUD_CALC_OPTION);
        if (optionPref != null) {
            optionPref.setValue(option);
            if (optionPref.getEntry() != null) {
                optionPref.setSummary(optionPref.getEntry());
            }
        }

        ListPreference nightStartPref = findPreference(KEY_SALAH_TAHAJJUD_NIGHT_START);
        if (nightStartPref != null) {
            String nightStart = prefs.getString(KEY_SALAH_TAHAJJUD_NIGHT_START, DEFAULT_SALAH_TAHAJJUD_NIGHT_START);
            nightStartPref.setValue(nightStart);
            if (nightStartPref.getEntry() != null) {
                nightStartPref.setSummary(nightStartPref.getEntry());
            }
        }
    }

    @Override
    public boolean onPreferenceChange(@NonNull Preference preference, Object newValue) {
        String key = preference.getKey();
        if (KEY_SALAH_TAHAJJUD_CALC_OPTION.equals(key) || KEY_SALAH_TAHAJJUD_NIGHT_START.equals(key)) {
            mPrefs.edit().putString(key, (String) newValue).apply();
            mHandler.post(this::updateUiStates);
            notifyTahajjudConfigChanged();
            return true;
        }
        return false;
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (KEY_SALAH_TAHAJJUD_CALC_OPTION.equals(key) || KEY_SALAH_TAHAJJUD_NIGHT_START.equals(key)
                || KEY_SALAH_TAHAJJUD_CUSTOM_PERCENT.equals(key) || KEY_SALAH_ALARM_SHOW_CAP.equals(key)) {
            mHandler.post(this::updateUiStates);
        }
    }

    private void notifyTahajjudConfigChanged() {
        Context context = getContext();
        if (context == null) return;
        SalahAlarmSyncManager.recalculateAllActiveRules(context);
        WidgetUtils.scheduleWidgetUpdate(context, SalahTimelineWidgetProvider.class);
    }
}
