// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.dialogfragment;

import static androidx.core.util.TypedValueCompat.dpToPx;
import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_VIBRATION_START_DELAY;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.databinding.VibrationStartDelayDialogBinding;
import com.qwibbler.salarm.uicomponents.CustomDialog;
import com.qwibbler.salarm.utils.ThemeUtils;
import com.qwibbler.salarm.utils.Utils;
import com.google.android.material.color.MaterialColors;

import java.util.Objects;

/**
 * DialogFragment to set a new vibration start delay.
 */
public class VibrationStartDelayDialogFragment extends DialogFragment {

    /**
     * The tag that identifies instances of VibrationStartDelayDialogFragment in the fragment manager.
     */
    private static final String TAG = "vibration_start_delay_dialog";

    private static final String VIBRATION_START_DELAY = "vibration_start_delay_";
    private static final String ARG_PREF_KEY = VIBRATION_START_DELAY + "arg_pref_key";
    private static final String ARG_EDIT_MINUTES = VIBRATION_START_DELAY + "arg_edit_minutes";
    private static final String ARG_VIBRATION_DELAY_NONE = "arg_vibration_delay_none";
    private static final String ARG_SELECTED_RADIO_ID = VIBRATION_START_DELAY + "arg_selected_radio_id";
    public static final String RESULT_PREF_KEY = VIBRATION_START_DELAY + "result_pref_key";
    public static final String REQUEST_KEY = VIBRATION_START_DELAY + "request_key";
    public static final String VIBRATION_DELAY_VALUE = VIBRATION_START_DELAY + "value";

    private VibrationStartDelayDialogBinding mBinding;

    private Button mOkButton;
    private Button mDefaultButton;
    private Typeface mTypeFace;
    private final TextWatcher mTextWatcher = new TextChangeListener();
    private InputMethodManager mInput;

    /**
     * Creates a new instance of {@link VibrationStartDelayDialogFragment} for use
     * in the settings screen, where the crescendo duration is configured independently
     * of a specific alarm.
     *
     * @param key          The shared preference key used to identify the setting.
     * @param totalSeconds The crescendo duration in seconds.
     */
    public static VibrationStartDelayDialogFragment newInstance(String key, int totalSeconds, boolean isNone) {
        Bundle args = new Bundle();

        int minutes = totalSeconds / 60;

        args.putString(ARG_PREF_KEY, key);
        args.putInt(ARG_EDIT_MINUTES, minutes);
        args.putBoolean(ARG_VIBRATION_DELAY_NONE, isNone);

        VibrationStartDelayDialogFragment frag = new VibrationStartDelayDialogFragment();
        frag.setArguments(args);
        return frag;
    }

    /**
     * Displays {@link VibrationStartDelayDialogFragment}.
     */
    public static void show(FragmentManager manager, VibrationStartDelayDialogFragment fragment) {
        Utils.showDialogFragment(manager, fragment, TAG);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        // As long as this dialog exists, save its state.
        String minutesStr = mBinding.editMinutes.getText() != null ? mBinding.editMinutes.getText().toString() : "";
        int minutes = minutesStr.isEmpty() ? 0 : Integer.parseInt(minutesStr);

        outState.putInt(ARG_EDIT_MINUTES, minutes);
        outState.putInt(ARG_SELECTED_RADIO_ID, mBinding.vibrationStartDelayRadioGroup.getCheckedRadioButtonId());
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        SharedPreferences prefs = getDefaultSharedPreferences(requireContext());
        mTypeFace = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs));

        final Bundle args = requireArguments();
        int editMinutes = args.getInt(ARG_EDIT_MINUTES, 0);
        boolean isNone = args.getBoolean(ARG_VIBRATION_DELAY_NONE, true);
        int selectedRadioId = -1;

        if (savedInstanceState != null) {
            editMinutes = savedInstanceState.getInt(ARG_EDIT_MINUTES, editMinutes);
            selectedRadioId = savedInstanceState.getInt(ARG_SELECTED_RADIO_ID, -1);
        }

        mInput = (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);

        mBinding = VibrationStartDelayDialogBinding.inflate(getLayoutInflater());

        String prefKey = args.getString(ARG_PREF_KEY, null);
        boolean isSalah = prefKey != null && prefKey.startsWith("key_salah_");
        boolean isAuto = isSalah && !prefs.contains(prefKey);

        if (isSalah) {
            mBinding.vibrationStartDelayAutoRadio.setVisibility(View.VISIBLE);
            mBinding.vibrationStartDelayAutoRadio.setTypeface(mTypeFace);
        }

        mBinding.vibrationStartDelayNoneRadio.setTypeface(mTypeFace);
        mBinding.vibrationStartDelayCustomRadio.setText(getString(R.string.custom_max_time_format,
            getResources().getQuantityString(R.plurals.minutes, 10, "10")));
        mBinding.vibrationStartDelayCustomRadio.setTypeface(mTypeFace);

        if (selectedRadioId != -1) {
            mBinding.vibrationStartDelayRadioGroup.check(selectedRadioId);
        } else if (isAuto) {
            mBinding.vibrationStartDelayAutoRadio.setChecked(true);
        } else if (isNone) {
            mBinding.vibrationStartDelayNoneRadio.setChecked(true);
        } else {
            mBinding.vibrationStartDelayCustomRadio.setChecked(true);
        }

        if (editMinutes == DEFAULT_VIBRATION_START_DELAY) {
            mBinding.editMinutes.setText("");
        } else {
            mBinding.editMinutes.setText(String.valueOf(editMinutes));
        }
        mBinding.editMinutes.setTypeface(mTypeFace);

        updateInputSate();

        mBinding.editMinutes.selectAll();
        mBinding.editMinutes.requestFocus();
        mBinding.editMinutes.setInputType(InputType.TYPE_CLASS_NUMBER);
        mBinding.editMinutes.setImeOptions(EditorInfo.IME_ACTION_DONE);
        mBinding.editMinutes.setOnEditorActionListener(new ImeDoneListener());
        mBinding.editMinutes.addTextChangedListener(mTextWatcher);

        mBinding.vibrationStartDelayRadioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            updateInputSate();
            if (checkedId == R.id.vibration_start_delay_custom_radio) {
                maybeRequestMinutesFocus();
            }
        });

        return CustomDialog.create(
            requireContext(),
            null,
            null,
            getString(R.string.vibration_start_delay_title),
            null,
            mBinding.getRoot(),
            getString(android.R.string.ok),
            (d, w) -> setVibrationStartDelayInSeconds(),
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            (d, w) -> applyVibrationStartDelayInSeconds(DEFAULT_VIBRATION_START_DELAY),
            alertDialog -> {
                mOkButton = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
                mDefaultButton = alertDialog.getButton(AlertDialog.BUTTON_NEUTRAL);

                String minutesText = mBinding.editMinutes.getText() != null ? mBinding.editMinutes.getText().toString() : "";

                mOkButton.setEnabled(!isInvalidInput(minutesText));
                mDefaultButton.setEnabled(isNotDefaultVibrationStartDelay(minutesText));
            },
            CustomDialog.SoftInputMode.SHOW_KEYBOARD
        );
    }

    @Override
    public void onResume() {
        super.onResume();

        if (mBinding.vibrationStartDelayCustomRadio.isChecked()) {
            mBinding.editMinutes.requestFocus();
            mBinding.editMinutes.postDelayed(() -> {
                if (mInput != null) {
                    mInput.showSoftInput(mBinding.editMinutes, InputMethodManager.SHOW_IMPLICIT);
                }
            }, 200);
        }
    }

    @Override
    public void onDestroyView() {
        // Stop callbacks from the IME since there is no view to process them.
        mBinding.editMinutes.setOnEditorActionListener(null);
        mBinding.editMinutes.removeTextChangedListener(mTextWatcher);

        mBinding.vibrationStartDelayRadioGroup.setOnCheckedChangeListener(null);

        mInput = null;

        mBinding = null;

        mOkButton = null;
        mDefaultButton = null;

        mTypeFace = null;

        super.onDestroyView();
    }

    /**
     * Updates the enabled state and helper text of the input fields based on the state
     * of the custom radio button.
     */
    private void updateInputSate() {
        boolean isCustom = mBinding.vibrationStartDelayCustomRadio.isChecked();

        mBinding.textInputLayoutMinutes.setTypeface(mTypeFace);
        mBinding.textInputLayoutMinutes.setEnabled(isCustom);

        if (!isCustom) {
            mBinding.textInputLayoutMinutes.setHelperText(null);
            mBinding.editMinutes.setText("");
        } else {
            mBinding.textInputLayoutMinutes.setHelperText(getString(R.string.vibration_start_delay_warning_box_text));
            TextView minuteHelper = mBinding.textInputLayoutMinutes.findViewById(com.google.android.material.R.id.textinput_helper_text);
            if (minuteHelper != null) minuteHelper.setTypeface(mTypeFace);
        }
    }

    /**
     * Requests focus for the minutes input field and shows the keyboard
     * if the custom radio button is selected.
     */
    private void maybeRequestMinutesFocus() {
        if (mBinding.vibrationStartDelayCustomRadio.isChecked()) {
            mBinding.editMinutes.requestFocus();
            mInput.showSoftInput(mBinding.editMinutes, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    /**
     * Set the vibration start delay in seconds for alarms.
     */
    private void setVibrationStartDelayInSeconds() {
        String prefKey = requireArguments().getString(ARG_PREF_KEY, null);
        if (mBinding.vibrationStartDelayAutoRadio.isChecked() && prefKey != null && prefKey.startsWith("key_salah_")) {
            SharedPreferences p = getDefaultSharedPreferences(requireContext());
            p.edit().remove(prefKey).apply();
            Bundle result = new Bundle();
            result.putString(RESULT_PREF_KEY, prefKey);
            result.putInt(VIBRATION_DELAY_VALUE, SettingsDAO.getVibrationStartDelay(p, false));
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
            return;
        }

        int minutes = 0;
        int vibrationStartDelayInSeconds;

        if (mBinding.vibrationStartDelayNoneRadio.isChecked()) {
            vibrationStartDelayInSeconds = DEFAULT_VIBRATION_START_DELAY;
        } else {
            String minutesText = mBinding.editMinutes.getText() != null ? mBinding.editMinutes.getText().toString() : "";

            if (!minutesText.isEmpty()) {
                minutes = Integer.parseInt(minutesText);
            }

            if (minutes == 0) {
                mBinding.vibrationStartDelayNoneRadio.setChecked(true);
                vibrationStartDelayInSeconds = DEFAULT_VIBRATION_START_DELAY;
            } else {
                vibrationStartDelayInSeconds = minutes * 60;
            }
        }

        applyVibrationStartDelayInSeconds(vibrationStartDelayInSeconds);
    }

    /**
     * Apply the vibration start delay in seconds for alarms.
     */
    private void applyVibrationStartDelayInSeconds(int vibrationStartDelayInSeconds) {
        Bundle result = new Bundle();
        result.putInt(VIBRATION_DELAY_VALUE, vibrationStartDelayInSeconds);
        result.putString(RESULT_PREF_KEY, requireArguments().getString(ARG_PREF_KEY));
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
    }

    /**
     * @return {@code true} if minutes are less than 0 or greater than 10; {@code false} otherwise.
     */
    private boolean isInvalidInput(String minutesText) {
        int minutes = 0;

        if (!minutesText.isEmpty()) {
            minutes = Integer.parseInt(minutesText);
        }

        return minutes < 0 || minutes > 10;
    }

    /**
     * Update the dialog icon, title, and OK button for invalid entries.
     * The outline color of the edit box and the hint color are also changed.
     */
    private void updateDialogForInvalidInput() {
        AlertDialog alertDialog = (AlertDialog) requireDialog();

        TextView titleText = alertDialog.findViewById(R.id.dialog_title);
        if (titleText != null) {
            titleText.setCompoundDrawablesWithIntrinsicBounds(AppCompatResources.getDrawable(
                requireContext(), R.drawable.ic_error), null, null, null);
            titleText.setCompoundDrawablePadding((int) dpToPx(18, getResources().getDisplayMetrics()));
            titleText.setText(getString(R.string.timer_time_warning_box_title));
        }

        String minutesText = Objects.requireNonNull(mBinding.editMinutes.getText()).toString();
        boolean minutesInvalid = (!minutesText.isEmpty() && Integer.parseInt(minutesText) < 0)
            || (!minutesText.isEmpty() && Integer.parseInt(minutesText) > 10);
        int invalidColor = ContextCompat.getColor(requireContext(), R.color.md_theme_error);
        int validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK);

        mBinding.textInputLayoutMinutes.setBoxStrokeColor(minutesInvalid ? invalidColor : validColor);
        mBinding.textInputLayoutMinutes.setHintTextColor(minutesInvalid
            ? ColorStateList.valueOf(invalidColor)
            : ColorStateList.valueOf(validColor));

        if (mOkButton != null) {
            mOkButton.setEnabled(false);
        }
    }

    /**
     * Update the dialog icon, title, and OK button for valid entries.
     * The dialog default button is enabled if the typed value is not the default value.
     * The outline color of the edit box and the hint color are also changed.
     */
    private void updateDialogForValidInput() {
        AlertDialog alertDialog = (AlertDialog) requireDialog();

        TextView titleText = alertDialog.findViewById(R.id.dialog_title);
        if (titleText != null) {
            titleText.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null);
            titleText.setText(getString(R.string.vibration_start_delay_title));
        }

        int validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK);

        mBinding.textInputLayoutMinutes.setBoxStrokeColor(validColor);
        mBinding.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(validColor));
        mBinding.textInputLayoutMinutes.setEnabled(mBinding.vibrationStartDelayCustomRadio.isChecked());

        if (mOkButton != null) {
            mOkButton.setEnabled(true);
        }

        if (mDefaultButton != null) {
            String minutesText = mBinding.editMinutes.getText() != null ? mBinding.editMinutes.getText().toString() : "";
            mDefaultButton.setEnabled(isNotDefaultVibrationStartDelay(minutesText));
        }
    }

    /**
     * @return {@code true} if the alarm vibration start delay is not the default value;
     * {@code false} otherwise.
     */
    private boolean isNotDefaultVibrationStartDelay(String minutesText) {
        int minutes = minutesText.isEmpty() ? 0 : Integer.parseInt(minutesText);

        int vibrationStartDelay = minutes * 60;

        return vibrationStartDelay != DEFAULT_VIBRATION_START_DELAY;
    }

    /**
     * Alters the UI to indicate when input is valid or invalid.
     * Note: In the hours field, if the minutes are equal to 10, the entry can be validated with
     * the enter key, otherwise the enter key will switch to the seconds field.
     */
    private class TextChangeListener implements TextWatcher {

        @Override
        public void onTextChanged(CharSequence charSequence, int start, int before, int count) {
            if (!mBinding.vibrationStartDelayCustomRadio.isChecked()) {
                updateDialogForValidInput();
                return;
            }

            String minutesText = mBinding.editMinutes.getText() != null ? mBinding.editMinutes.getText().toString() : "";

            if (isInvalidInput(minutesText)) {
                updateDialogForInvalidInput();
                return;
            }

            updateDialogForValidInput();
        }

        @Override
        public void beforeTextChanged(CharSequence charSequence, int start, int count, int after) {
        }

        @Override
        public void afterTextChanged(Editable editable) {
        }
    }

    /**
     * Handles completing the new vibration start delay from the IME keyboard.
     */
    private class ImeDoneListener implements TextView.OnEditorActionListener {

        @Override
        public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                String inputMinutesText = Objects.requireNonNull(mBinding.editMinutes.getText()).toString();
                if (isInvalidInput(inputMinutesText)) {
                    updateDialogForInvalidInput();
                } else {
                    setVibrationStartDelayInSeconds();
                    dismiss();
                }
                return true;
            }

            return false;
        }
    }
}
