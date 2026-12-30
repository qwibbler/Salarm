package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;
import static com.qwibbler.salarm.settings.PreferencesKeys.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.google.android.material.slider.Slider;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.salah.SalahAlarmSyncManager;
import com.qwibbler.salarm.salah.SalahCalculator;
import com.qwibbler.salarm.salah.SalahUtils;
import com.qwibbler.salarm.utils.WidgetUtils;
import com.qwibbler.salarm.widgets.SalahTimelineWidgetProvider;

import java.util.Date;

public class TahajjudCustomSliderPreference extends Preference {

    private SharedPreferences mPrefs;

    public TahajjudCustomSliderPreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public TahajjudCustomSliderPreference(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        try {
            mPrefs = getDefaultSharedPreferences(context);
        } catch (Exception e) {
            mPrefs = null;
        }
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        View itemView = holder.itemView;
        if (itemView == null) return;

        Slider slider = itemView.findViewById(R.id.tahajjud_slider);
        SharedPreferences prefs = mPrefs != null ? mPrefs : getDefaultSharedPreferences(holder.itemView.getContext());
        if (slider != null && prefs != null) {
            int currentPercent = 67;
            try {
                currentPercent = prefs.getInt(KEY_SALAH_TAHAJJUD_CUSTOM_PERCENT, 67);
            } catch (ClassCastException e) {
                try {
                    currentPercent = (int) prefs.getFloat(KEY_SALAH_TAHAJJUD_CUSTOM_PERCENT, 67.0f);
                } catch (Exception ignored) {}
            }

            slider.setValueFrom(0f);
            slider.setValueTo(100f);
            slider.setStepSize(1f);
            slider.setValue(Math.max(0.0f, Math.min(100.0f, (float) currentPercent)));

            TextView summaryText = itemView.findViewById(R.id.tahajjud_slider_summary);
            TextView resultingTimeText = itemView.findViewById(R.id.tahajjud_resulting_time_text);

            updateSliderTexts(currentPercent, summaryText, resultingTimeText);

            slider.clearOnChangeListeners();
            slider.addOnChangeListener((s, value, fromUser) -> {
                if (fromUser) {
                    int val = (int) value;
                    prefs.edit().putInt(KEY_SALAH_TAHAJJUD_CUSTOM_PERCENT, val).apply();
                    updateSliderTexts(val, summaryText, resultingTimeText);
                    Context context = getContext();
                    if (context != null) {
                        try {
                            SalahAlarmSyncManager.recalculateAllActiveRules(context);
                            WidgetUtils.scheduleWidgetUpdate(context, SalahTimelineWidgetProvider.class);
                        } catch (Exception ignored) {}
                    }
                }
            });
        }
    }

    private void updateSliderTexts(int elapsedPercent, TextView summaryText, TextView resultingTimeText) {
        Context context = getContext();
        if (context == null) return;

        int remainingPercent = 100 - elapsedPercent;
        if (summaryText != null) {
            try {
                summaryText.setText(context.getString(R.string.tahajjud_custom_slider_summary, (float) elapsedPercent, (float) remainingPercent));
            } catch (Exception ignored) {}
        }

        if (resultingTimeText != null) {
            try {
                double[] coords = SalahUtils.getCoordinates(context);
                Date today = new Date();
                SalahCalculator.SalahTimes times = SalahCalculator.calculateAllSalahTimes(context, today, coords[0], coords[1], SalahUtils.getCalculationMethod(context));
                if (times != null && times.tahajjud != null) {
                    String formatted = DateFormat.getTimeFormat(context).format(times.tahajjud);
                    resultingTimeText.setText(context.getString(R.string.tahajjud_time_today, formatted));
                } else {
                    resultingTimeText.setText("");
                }
            } catch (Exception e) {
                resultingTimeText.setText("");
            }
        }
    }
}
