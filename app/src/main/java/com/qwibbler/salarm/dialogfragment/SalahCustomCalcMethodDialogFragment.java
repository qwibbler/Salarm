// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.dialogfragment;

import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.salah.SalahAlarmSyncManager;
import com.qwibbler.salarm.salah.SalahUtils;
import com.qwibbler.salarm.settings.PreferencesDefaultValues;
import com.qwibbler.salarm.settings.PreferencesKeys;
import com.qwibbler.salarm.utils.Utils;

import java.util.Locale;

public class SalahCustomCalcMethodDialogFragment extends DialogFragment {

    public static final String TAG = "salah_custom_calc_method_dialog";
    public static final String REQUEST_KEY = "salah_custom_calc_saved";

    private static final String ARG_FAJR_ANGLE = "arg_fajr_angle";
    private static final String ARG_ISHA_ANGLE = "arg_isha_angle";
    private static final String ARG_ISHA_INTERVAL = "arg_isha_interval";

    public interface OnCustomAnglesSavedListener {
        void onCustomAnglesSaved(double fajrAngle, double ishaAngle, int ishaInterval, String encodedCustomStr);
    }

    private OnCustomAnglesSavedListener mListener;

    private TextInputLayout mFajrLayout;
    private TextInputEditText mFajrEdit;
    private RadioGroup mIshaRadioGroup;
    private TextInputLayout mIshaAngleLayout;
    private TextInputEditText mIshaAngleEdit;
    private TextInputLayout mIshaIntervalLayout;
    private TextInputEditText mIshaIntervalEdit;

    public static SalahCustomCalcMethodDialogFragment newInstance() {
        return new SalahCustomCalcMethodDialogFragment();
    }

    public static SalahCustomCalcMethodDialogFragment newInstance(double fajrAngle, double ishaAngle, int ishaInterval) {
        Bundle args = new Bundle();
        args.putDouble(ARG_FAJR_ANGLE, fajrAngle);
        args.putDouble(ARG_ISHA_ANGLE, ishaAngle);
        args.putInt(ARG_ISHA_INTERVAL, ishaInterval);
        SalahCustomCalcMethodDialogFragment frag = new SalahCustomCalcMethodDialogFragment();
        frag.setArguments(args);
        return frag;
    }

    public static void show(FragmentManager manager, SalahCustomCalcMethodDialogFragment fragment) {
        Utils.showDialogFragment(manager, fragment, TAG);
    }

    public void setOnCustomAnglesSavedListener(OnCustomAnglesSavedListener listener) {
        mListener = listener;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Context context = requireContext();
        SharedPreferences prefs = getDefaultSharedPreferences(context);

        View view = getLayoutInflater().inflate(R.layout.dialog_salah_custom_calc_method, null);

        mFajrLayout = view.findViewById(R.id.fajr_angle_layout);
        mFajrEdit = view.findViewById(R.id.fajr_angle_edit);
        mIshaRadioGroup = view.findViewById(R.id.isha_mode_radio_group);
        MaterialRadioButton radioIshaAngle = view.findViewById(R.id.radio_isha_angle);
        MaterialRadioButton radioIshaInterval = view.findViewById(R.id.radio_isha_interval);
        mIshaAngleLayout = view.findViewById(R.id.isha_angle_layout);
        mIshaAngleEdit = view.findViewById(R.id.isha_angle_edit);
        mIshaIntervalLayout = view.findViewById(R.id.isha_interval_layout);
        mIshaIntervalEdit = view.findViewById(R.id.isha_interval_edit);

        Bundle args = getArguments();
        String currentFajr;
        String currentIshaAngle;
        String currentIshaIntervalStr;

        if (args != null && args.containsKey(ARG_FAJR_ANGLE)) {
            double argFajr = args.getDouble(ARG_FAJR_ANGLE, 18.0);
            double argIsha = args.getDouble(ARG_ISHA_ANGLE, 18.0);
            int argInterval = args.getInt(ARG_ISHA_INTERVAL, 0);

            currentFajr = String.format(Locale.US, "%.1f", argFajr);
            currentIshaAngle = String.format(Locale.US, "%.1f", argIsha);
            currentIshaIntervalStr = String.valueOf(argInterval);
        } else {
            currentFajr = prefs.getString(PreferencesKeys.KEY_SALAH_CUSTOM_FAJR_ANGLE, PreferencesDefaultValues.DEFAULT_SALAH_CUSTOM_FAJR_ANGLE);
            currentIshaAngle = prefs.getString(PreferencesKeys.KEY_SALAH_CUSTOM_ISHA_ANGLE, PreferencesDefaultValues.DEFAULT_SALAH_CUSTOM_ISHA_ANGLE);
            currentIshaIntervalStr = prefs.getString(PreferencesKeys.KEY_SALAH_CUSTOM_ISHA_INTERVAL, PreferencesDefaultValues.DEFAULT_SALAH_CUSTOM_ISHA_INTERVAL);
        }

        int ishaInterval = 0;
        try {
            ishaInterval = Integer.parseInt(currentIshaIntervalStr);
        } catch (NumberFormatException ignored) {}

        mFajrEdit.setText(currentFajr);
        mIshaAngleEdit.setText(currentIshaAngle);
        mIshaIntervalEdit.setText(ishaInterval > 0 ? String.valueOf(ishaInterval) : "90");

        if (ishaInterval > 0) {
            radioIshaInterval.setChecked(true);
            mIshaAngleLayout.setVisibility(View.GONE);
            mIshaIntervalLayout.setVisibility(View.VISIBLE);
        } else {
            radioIshaAngle.setChecked(true);
            mIshaAngleLayout.setVisibility(View.VISIBLE);
            mIshaIntervalLayout.setVisibility(View.GONE);
        }

        mIshaRadioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.radio_isha_angle) {
                mIshaAngleLayout.setVisibility(View.VISIBLE);
                mIshaIntervalLayout.setVisibility(View.GONE);
            } else if (checkedId == R.id.radio_isha_interval) {
                mIshaAngleLayout.setVisibility(View.GONE);
                mIshaIntervalLayout.setVisibility(View.VISIBLE);
            }
        });

        return new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.custom_calc_method_dialog_title)
                .setView(view)
                .setPositiveButton(R.string.masjid_save, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
    }

    @Override
    public void onStart() {
        super.onStart();
        AlertDialog dialog = (AlertDialog) getDialog();
        if (dialog != null) {
            Button positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (positiveButton != null) {
                positiveButton.setOnClickListener(v -> {
                    if (saveCustomAngles()) {
                        dismiss();
                    }
                });
            }
        }
    }

    private boolean saveCustomAngles() {
        Context context = requireContext();
        SharedPreferences prefs = getDefaultSharedPreferences(context);

        mFajrLayout.setError(null);
        mIshaAngleLayout.setError(null);
        mIshaIntervalLayout.setError(null);

        String fajrText = mFajrEdit.getText() != null ? mFajrEdit.getText().toString().trim() : "";
        double fajrVal = -1;
        try {
            fajrVal = Double.parseDouble(fajrText);
        } catch (NumberFormatException ignored) {}

        if (fajrVal < 0 || fajrVal > 30) {
            mFajrLayout.setError(getString(R.string.custom_calc_invalid_fajr_angle));
            return false;
        }

        boolean isAngleMode = mIshaRadioGroup.getCheckedRadioButtonId() == R.id.radio_isha_angle;
        double ishaAngleVal = 18.0;
        int ishaIntervalVal = 0;

        if (isAngleMode) {
            String ishaAngleText = mIshaAngleEdit.getText() != null ? mIshaAngleEdit.getText().toString().trim() : "";
            try {
                ishaAngleVal = Double.parseDouble(ishaAngleText);
            } catch (NumberFormatException ignored) {
                ishaAngleVal = -1;
            }

            if (ishaAngleVal < 0 || ishaAngleVal > 30) {
                mIshaAngleLayout.setError(getString(R.string.custom_calc_invalid_isha_angle));
                return false;
            }
        } else {
            String ishaIntervalText = mIshaIntervalEdit.getText() != null ? mIshaIntervalEdit.getText().toString().trim() : "";
            try {
                ishaIntervalVal = Integer.parseInt(ishaIntervalText);
            } catch (NumberFormatException ignored) {
                ishaIntervalVal = -1;
            }

            if (ishaIntervalVal <= 0 || ishaIntervalVal > 300) {
                mIshaIntervalLayout.setError(getString(R.string.custom_calc_invalid_isha_interval));
                return false;
            }
        }

        String encodedStr = SalahUtils.encodeCustomCalcMethod(fajrVal, ishaAngleVal, ishaIntervalVal);

        prefs.edit()
                .putString(PreferencesKeys.KEY_SALAH_CUSTOM_FAJR_ANGLE, String.format(Locale.US, "%.1f", fajrVal))
                .putString(PreferencesKeys.KEY_SALAH_CUSTOM_ISHA_ANGLE, String.format(Locale.US, "%.1f", ishaAngleVal))
                .putString(PreferencesKeys.KEY_SALAH_CUSTOM_ISHA_INTERVAL, String.valueOf(ishaIntervalVal))
                .putString(PreferencesKeys.KEY_SALAH_CALC_METHOD, "OTHER")
                .apply();

        SalahAlarmSyncManager.recalculateAllActiveRules(context);

        Bundle resultBundle = new Bundle();
        resultBundle.putString("encoded_custom_calc", encodedStr);
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, resultBundle);

        if (mListener != null) {
            mListener.onCustomAnglesSaved(fajrVal, ishaAngleVal, ishaIntervalVal, encodedStr);
        }

        return true;
    }
}
