package com.qwibbler.salarm.settings;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.*;
import static com.qwibbler.salarm.settings.PreferencesKeys.*;

import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.base.BaseSettingsScreenFragment;
import com.qwibbler.salarm.salah.SalahAlarmSyncManager;

import java.util.Locale;

/**
 * Settings fragment for Salah time rounding configurations.
 */
public class SalahRoundingSettingsFragment extends BaseSettingsScreenFragment implements SharedPreferences.OnSharedPreferenceChangeListener {

    @Override
    protected String getFragmentTitle() {
        return getString(R.string.salah_time_rounding_title);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.salah_rounding_settings);

        Preference tahajjudPref = findPreference("key_salah_tahajjud_settings");
        if (tahajjudPref != null) {
            tahajjudPref.setOnPreferenceClickListener(preference -> {
                animateAndShowFragment(new TahajjudSettingsFragment());
                return true;
            });
        }

        updateAllSummaries();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mPrefs != null) {
            mPrefs.registerOnSharedPreferenceChangeListener(this);
        }
        updateAllSummaries();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mPrefs != null) {
            mPrefs.unregisterOnSharedPreferenceChangeListener(this);
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (key != null) {
            if (key.startsWith("key_salah_rounding_")) {
                updatePreferenceSummary(findPreference(key));
                SalahAlarmSyncManager.recalculateAllActiveRules(requireContext());
            } else if (key.startsWith("key_salah_tahajjud_")) {
                updateTahajjudSummary(findPreference("key_salah_tahajjud_settings"));
            }
        }
    }

    private void updateAllSummaries() {
        updatePreferenceSummary(findPreference(KEY_SALAH_ROUNDING_FAJR));
        updatePreferenceSummary(findPreference(KEY_SALAH_ROUNDING_SUNRISE));
        updatePreferenceSummary(findPreference(KEY_SALAH_ROUNDING_DHUHR));
        updatePreferenceSummary(findPreference(KEY_SALAH_ROUNDING_ASR));
        updatePreferenceSummary(findPreference(KEY_SALAH_ROUNDING_MAGHRIB));
        updatePreferenceSummary(findPreference(KEY_SALAH_ROUNDING_ISHA));
        updateTahajjudSummary(findPreference("key_salah_tahajjud_settings"));
    }

    private void updateTahajjudSummary(Preference pref) {
        if (pref == null || mPrefs == null || !isAdded()) return;

        String option = mPrefs.getString(KEY_SALAH_TAHAJJUD_CALC_OPTION, DEFAULT_SALAH_TAHAJJUD_CALC_OPTION);
        String nightStart = mPrefs.getString(KEY_SALAH_TAHAJJUD_NIGHT_START, DEFAULT_SALAH_TAHAJJUD_NIGHT_START);

        String nightStartLabel = "ISHA".equalsIgnoreCase(nightStart) ? getString(R.string.isha_label) : getString(R.string.maghrib_label);

        String fractionLabel = switch (option) {
            case "ONE_HALF" -> getString(R.string.tahajjud_fraction_half);
            case "FIVE_SIXTHS" -> getString(R.string.tahajjud_fraction_sixth);
            case "CUSTOM" -> {
                int customPercent = 67;
                try {
                    customPercent = mPrefs.getInt(KEY_SALAH_TAHAJJUD_CUSTOM_PERCENT, DEFAULT_SALAH_TAHAJJUD_CUSTOM_PERCENT);
                } catch (ClassCastException e) {
                    try {
                        customPercent = (int) mPrefs.getFloat(KEY_SALAH_TAHAJJUD_CUSTOM_PERCENT, 67.0f);
                    } catch (Exception ignored) {}
                }
                int remainingPercent = 100 - customPercent;
                yield String.format(Locale.US, "%d%%", remainingPercent);
            }
            default -> getString(R.string.tahajjud_fraction_third);
        };

        String summary = getString(R.string.tahajjud_summary_format, fractionLabel, nightStartLabel, getString(R.string.fajr_label));
        pref.setSummary(summary);
    }

    private void updatePreferenceSummary(Preference pref) {
        if (!(pref instanceof ListPreference listPref)) return;
        String value = listPref.getValue();
        if (value == null) return;

        int resId = switch (value) {
            case ROUNDING_TO -> R.string.rounding_nearest_to;
            case ROUNDING_UP -> R.string.rounding_up_to;
            case ROUNDING_DOWN -> R.string.rounding_down_to;
            default -> 0;
        };
        if (resId != 0) {
            listPref.setSummary(resId);
        }
    }
}
