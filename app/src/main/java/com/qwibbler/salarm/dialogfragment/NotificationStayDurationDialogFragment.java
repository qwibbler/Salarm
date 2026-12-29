// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.dialogfragment;

import static androidx.core.util.TypedValueCompat.dpToPx;
import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;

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

import com.google.android.material.color.MaterialColors;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.databinding.NotificationStayDurationDialogBinding;
import com.qwibbler.salarm.uicomponents.CustomDialog;
import com.qwibbler.salarm.utils.ThemeUtils;
import com.qwibbler.salarm.utils.Utils;

import java.util.Objects;

/**
 * DialogFragment to set the notification stay duration.
 */
public class NotificationStayDurationDialogFragment extends DialogFragment {

    private static final String TAG = "set_notification_stay_duration_dialog";

    private static final String NOTIFICATION_STAY_DURATION = "notification_stay_duration_";
    public static final String RESULT_PREF_KEY = NOTIFICATION_STAY_DURATION + "result_pref_key";
    public static final String REQUEST_KEY = NOTIFICATION_STAY_DURATION + "request_key";
    public static final String STAY_DURATION_VALUE = NOTIFICATION_STAY_DURATION + "value";
    private static final String ARG_PREF_KEY = NOTIFICATION_STAY_DURATION + "arg_pref_key";
    private static final String ARG_EDIT_MINUTES = NOTIFICATION_STAY_DURATION + "arg_edit_minutes";
    private static final String ARG_EDIT_SECONDS = NOTIFICATION_STAY_DURATION + "arg_edit_seconds";
    private static final String ARG_INDEFINITE = NOTIFICATION_STAY_DURATION + "arg_indefinite";
    private static final String ARG_SELECTED_RADIO_ID = NOTIFICATION_STAY_DURATION + "arg_selected_radio_id";

    private final TextWatcher mTextWatcher = new TextChangeListener();
    private NotificationStayDurationDialogBinding mBinding;
    private String mPrefKey;
    private Button mOkButton;
    private Button mDefaultButton;
    private Typeface mTypeFace;
    private InputMethodManager mInput;

    public static NotificationStayDurationDialogFragment newInstance(String key, int totalSeconds) {
        Bundle args = new Bundle();

        boolean isIndefinite = totalSeconds <= 0;

        int minutes = 0;
        int seconds = 0;

        if (!isIndefinite) {
            minutes = totalSeconds / 60;
            seconds = totalSeconds % 60;
        }

        args.putString(ARG_PREF_KEY, key);
        args.putInt(ARG_EDIT_MINUTES, minutes);
        args.putInt(ARG_EDIT_SECONDS, seconds);
        args.putBoolean(ARG_INDEFINITE, isIndefinite);

        NotificationStayDurationDialogFragment frag = new NotificationStayDurationDialogFragment();
        frag.setArguments(args);
        return frag;
    }

    public static void show(FragmentManager manager, NotificationStayDurationDialogFragment fragment) {
        Utils.showDialogFragment(manager, fragment, TAG);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        String minutesStr = mBinding.editMinutes.getText() != null ? mBinding.editMinutes.getText().toString() : "";
        String secondsStr = mBinding.editSeconds.getText() != null ? mBinding.editSeconds.getText().toString() : "";

        int minutes = minutesStr.isEmpty() ? 0 : Integer.parseInt(minutesStr);
        int seconds = secondsStr.isEmpty() ? 0 : Integer.parseInt(secondsStr);

        outState.putInt(ARG_EDIT_MINUTES, minutes);
        outState.putInt(ARG_EDIT_SECONDS, seconds);
        outState.putInt(ARG_SELECTED_RADIO_ID, mBinding.stayDurationRadioGroup.getCheckedRadioButtonId());
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        SharedPreferences prefs = getDefaultSharedPreferences(requireContext());
        mTypeFace = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs));

        final Bundle args = requireArguments();

        mPrefKey = args.getString(ARG_PREF_KEY, null);
        int editMinutes = args.getInt(ARG_EDIT_MINUTES, 0);
        int editSeconds = args.getInt(ARG_EDIT_SECONDS, 0);
        boolean isIndefinite = args.getBoolean(ARG_INDEFINITE, true);
        int selectedRadioId = -1;

        if (savedInstanceState != null) {
            editMinutes = savedInstanceState.getInt(ARG_EDIT_MINUTES, editMinutes);
            editSeconds = savedInstanceState.getInt(ARG_EDIT_SECONDS, editSeconds);
            selectedRadioId = savedInstanceState.getInt(ARG_SELECTED_RADIO_ID, -1);
        }

        mInput = (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        mBinding = NotificationStayDurationDialogBinding.inflate(getLayoutInflater());

        mBinding.stayDurationIndefiniteRadio.setTypeface(mTypeFace);
        mBinding.stayDurationCustomRadio.setText(getString(R.string.custom_max_time_format,
            getResources().getQuantityString(R.plurals.hours, 1, "1")));
        mBinding.stayDurationCustomRadio.setTypeface(mTypeFace);

        if (selectedRadioId != -1) {
            mBinding.stayDurationRadioGroup.check(selectedRadioId);
        } else if (isIndefinite) {
            mBinding.stayDurationIndefiniteRadio.setChecked(true);
        } else {
            mBinding.stayDurationCustomRadio.setChecked(true);
        }

        mBinding.editMinutes.setText(String.valueOf(editMinutes));
        mBinding.editMinutes.setTypeface(mTypeFace);

        mBinding.editSeconds.setTypeface(mTypeFace);
        if (!isIndefinite) {
            mBinding.editSeconds.setText(String.valueOf(editSeconds));
        }

        updateInputState();

        mBinding.editMinutes.selectAll();
        mBinding.editMinutes.requestFocus();
        mBinding.editMinutes.setOnEditorActionListener(new ImeDoneListener());
        mBinding.editMinutes.addTextChangedListener(mTextWatcher);
        mBinding.editMinutes.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                mBinding.editMinutes.selectAll();
            }
        });

        mBinding.editSeconds.selectAll();
        mBinding.editSeconds.setInputType(InputType.TYPE_CLASS_NUMBER);
        mBinding.editSeconds.setOnEditorActionListener(new ImeDoneListener());
        mBinding.editSeconds.addTextChangedListener(mTextWatcher);
        mBinding.editSeconds.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                mBinding.editSeconds.selectAll();
            }
        });

        mBinding.stayDurationRadioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            updateInputState();
            if (checkedId == R.id.stay_duration_custom_radio) {
                maybeRequestMinutesFocus();
            }
        });

        return CustomDialog.create(
            requireContext(),
            null,
            null,
            getString(R.string.notification_stay_duration_title),
            null,
            mBinding.getRoot(),
            getString(android.R.string.ok),
            (d, w) -> setStayDurationInSeconds(),
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            (d, w) -> applyStayDurationInSeconds(0),
            alertDialog -> {
                mOkButton = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
                mDefaultButton = alertDialog.getButton(AlertDialog.BUTTON_NEUTRAL);

                String inputMinutesText = mBinding.editMinutes.getText() != null ? mBinding.editMinutes.getText().toString() : "";
                String inputSecondsText = mBinding.editSeconds.getText() != null ? mBinding.editSeconds.getText().toString() : "";

                mOkButton.setEnabled(!isInvalidInput(inputMinutesText, inputSecondsText));
            },
            CustomDialog.SoftInputMode.SHOW_KEYBOARD
        );
    }

    @Override
    public void onResume() {
        super.onResume();

        if (mBinding.stayDurationCustomRadio.isChecked()) {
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
        mBinding.editMinutes.setOnEditorActionListener(null);
        mBinding.editMinutes.removeTextChangedListener(mTextWatcher);
        mBinding.editMinutes.setOnFocusChangeListener(null);

        mBinding.editSeconds.setOnEditorActionListener(null);
        mBinding.editSeconds.removeTextChangedListener(mTextWatcher);
        mBinding.editSeconds.setOnFocusChangeListener(null);

        mBinding.stayDurationRadioGroup.setOnCheckedChangeListener(null);

        mInput = null;
        mBinding = null;
        mOkButton = null;
        mDefaultButton = null;
        mTypeFace = null;

        super.onDestroyView();
    }

    private void updateInputState() {
        boolean isCustom = mBinding.stayDurationCustomRadio.isChecked();

        mBinding.textInputLayoutMinutes.setTypeface(mTypeFace);
        mBinding.textInputLayoutSeconds.setTypeface(mTypeFace);

        mBinding.textInputLayoutMinutes.setEnabled(isCustom);
        mBinding.textInputLayoutSeconds.setEnabled(isCustom);

        if (!isCustom) {
            mBinding.textInputLayoutMinutes.setHelperText(null);
            mBinding.textInputLayoutSeconds.setHelperText(null);
            mBinding.editMinutes.setText("");
            mBinding.editSeconds.setText("");
        } else {
            mBinding.textInputLayoutMinutes.setHelperText(getString(R.string.timer_button_time_minutes_warning_box_text));
            mBinding.textInputLayoutSeconds.setHelperText(getString(R.string.timer_button_time_seconds_warning_box_text));

            TextView minutesHelper = mBinding.textInputLayoutMinutes.findViewById(com.google.android.material.R.id.textinput_helper_text);
            if (minutesHelper != null) minutesHelper.setTypeface(mTypeFace);

            TextView secondsHelper = mBinding.textInputLayoutSeconds.findViewById(com.google.android.material.R.id.textinput_helper_text);
            if (secondsHelper != null) secondsHelper.setTypeface(mTypeFace);

            String minutesText = mBinding.editMinutes.getText() != null ? mBinding.editMinutes.getText().toString() : "";
            String secondsText = mBinding.editSeconds.getText() != null ? mBinding.editSeconds.getText().toString() : "";

            if ("60".equals(minutesText)) {
                mBinding.editMinutes.setImeOptions(EditorInfo.IME_ACTION_DONE);
                mBinding.editMinutes.setOnEditorActionListener(new ImeDoneListener());
                mBinding.textInputLayoutSeconds.setEnabled(false);

                String secText = mBinding.editSeconds.getText() != null ? mBinding.editSeconds.getText().toString() : "";
                if (!"0".equals(secText)) {
                    mBinding.editSeconds.setText("0");
                }
            } else {
                mBinding.editMinutes.setImeOptions(EditorInfo.IME_ACTION_NEXT);
                mBinding.textInputLayoutSeconds.setEnabled(true);
            }

            mBinding.editMinutes.setInputType(InputType.TYPE_CLASS_NUMBER);
        }
    }

    private void maybeRequestMinutesFocus() {
        if (mBinding.stayDurationCustomRadio.isChecked()) {
            mBinding.editMinutes.requestFocus();
            if (mInput != null) {
                mInput.showSoftInput(mBinding.editMinutes, InputMethodManager.SHOW_IMPLICIT);
            }
        }
    }

    private void setStayDurationInSeconds() {
        int minutes = 0;
        int seconds = 0;
        int totalSeconds;

        if (mBinding.stayDurationIndefiniteRadio.isChecked()) {
            totalSeconds = 0;
        } else {
            String minutesText = mBinding.editMinutes.getText() != null ? mBinding.editMinutes.getText().toString() : "";
            String secondsText = mBinding.editSeconds.getText() != null ? mBinding.editSeconds.getText().toString() : "";

            if (!minutesText.isEmpty()) {
                minutes = Integer.parseInt(minutesText);
            }

            if (!secondsText.isEmpty()) {
                seconds = Integer.parseInt(secondsText);
            }

            if (minutes == 0 && seconds == 0) {
                mBinding.stayDurationIndefiniteRadio.setChecked(true);
                totalSeconds = 0;
            } else {
                totalSeconds = minutes * 60 + seconds;
            }
        }

        applyStayDurationInSeconds(totalSeconds);
    }

    private void applyStayDurationInSeconds(int totalSeconds) {
        Bundle result = new Bundle();
        result.putInt(STAY_DURATION_VALUE, totalSeconds);
        if (mPrefKey != null) {
            result.putString(RESULT_PREF_KEY, mPrefKey);
        }
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
    }

    private boolean isInvalidInput(String minutesText, String secondsText) {
        int minutes = 0;
        int seconds = 0;

        if (!minutesText.isEmpty()) {
            minutes = Integer.parseInt(minutesText);
        }

        if (!secondsText.isEmpty()) {
            seconds = Integer.parseInt(secondsText);
        }

        return minutes < 0 || minutes > 60 || seconds < 0 || seconds > 59;
    }

    private void updateDialogForInvalidInput() {
        AlertDialog alertDialog = (AlertDialog) requireDialog();

        TextView titleText = alertDialog.findViewById(R.id.dialog_title);
        if (titleText != null) {
            titleText.setCompoundDrawablesWithIntrinsicBounds(AppCompatResources.getDrawable(
                requireContext(), R.drawable.ic_error), null, null, null);
            titleText.setText(getString(R.string.timer_time_warning_box_title));
        }

        String minutesText = Objects.requireNonNull(mBinding.editMinutes.getText()).toString();
        String secondsText = Objects.requireNonNull(mBinding.editSeconds.getText()).toString();
        boolean minutesInvalid = (!minutesText.isEmpty() && Integer.parseInt(minutesText) < 0)
            || (!minutesText.isEmpty() && Integer.parseInt(minutesText) > 60);
        boolean secondsInvalid = (!secondsText.isEmpty() && Integer.parseInt(secondsText) < 0)
            || (!secondsText.isEmpty() && Integer.parseInt(secondsText) > 59);
        int invalidColor = ContextCompat.getColor(requireContext(), R.color.md_theme_error);
        int validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK);

        mBinding.textInputLayoutMinutes.setBoxStrokeColor(minutesInvalid ? invalidColor : validColor);
        mBinding.textInputLayoutMinutes.setHintTextColor(minutesInvalid
            ? ColorStateList.valueOf(invalidColor)
            : ColorStateList.valueOf(validColor));
        mBinding.textInputLayoutMinutes.setEnabled(!secondsInvalid);

        mBinding.textInputLayoutSeconds.setBoxStrokeColor(secondsInvalid ? invalidColor : validColor);
        mBinding.textInputLayoutSeconds.setHintTextColor(secondsInvalid
            ? ColorStateList.valueOf(invalidColor)
            : ColorStateList.valueOf(validColor));
        mBinding.textInputLayoutSeconds.setEnabled(!minutesInvalid);

        if (mOkButton != null) {
            mOkButton.setEnabled(false);
        }
    }

    private void updateDialogForValidInput() {
        AlertDialog alertDialog = (AlertDialog) requireDialog();

        TextView titleText = alertDialog.findViewById(R.id.dialog_title);
        if (titleText != null) {
            titleText.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null);
            titleText.setText(getString(R.string.notification_stay_duration_title));
        }

        int validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK);

        mBinding.textInputLayoutMinutes.setBoxStrokeColor(validColor);
        mBinding.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(validColor));
        mBinding.textInputLayoutMinutes.setEnabled(mBinding.stayDurationCustomRadio.isChecked());

        mBinding.textInputLayoutSeconds.setBoxStrokeColor(validColor);
        mBinding.textInputLayoutSeconds.setHintTextColor(ColorStateList.valueOf(validColor));
        mBinding.textInputLayoutSeconds.setEnabled(mBinding.stayDurationCustomRadio.isChecked());

        if (mOkButton != null) {
            mOkButton.setEnabled(true);
        }
    }

    private class TextChangeListener implements TextWatcher {

        @Override
        public void onTextChanged(CharSequence charSequence, int start, int before, int count) {
            if (!mBinding.stayDurationCustomRadio.isChecked()) {
                updateDialogForValidInput();
                return;
            }

            String minutesText = mBinding.editMinutes.getText() != null ? mBinding.editMinutes.getText().toString() : "";
            String secondsText = mBinding.editSeconds.getText() != null ? mBinding.editSeconds.getText().toString() : "";

            if (isInvalidInput(minutesText, secondsText)) {
                updateDialogForInvalidInput();
                return;
            }

            updateDialogForValidInput();

            int minutes = 0;

            if (!minutesText.isEmpty()) {
                minutes = Integer.parseInt(minutesText);
            }

            if (minutes == 60) {
                mBinding.editMinutes.setImeOptions(EditorInfo.IME_ACTION_DONE);
                mBinding.editMinutes.setOnEditorActionListener(new ImeDoneListener());

                mBinding.textInputLayoutSeconds.setEnabled(false);

                String secText = mBinding.editSeconds.getText() != null ? mBinding.editSeconds.getText().toString() : "";
                if (!"0".equals(secText)) {
                    mBinding.editSeconds.setText("0");
                }
            } else {
                mBinding.editMinutes.setImeOptions(EditorInfo.IME_ACTION_NEXT);
                mBinding.textInputLayoutSeconds.setEnabled(true);
            }

            mBinding.editMinutes.setInputType(InputType.TYPE_CLASS_NUMBER);
            mInput.restartInput(mBinding.editMinutes);
        }

        @Override
        public void beforeTextChanged(CharSequence charSequence, int start, int count, int after) {
        }

        @Override
        public void afterTextChanged(Editable editable) {
        }
    }

    private class ImeDoneListener implements TextView.OnEditorActionListener {

        @Override
        public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                String inputMinutesText = Objects.requireNonNull(mBinding.editMinutes.getText()).toString();
                String inputSecondsText = Objects.requireNonNull(mBinding.editSeconds.getText()).toString();
                if (isInvalidInput(inputMinutesText, inputSecondsText)) {
                    updateDialogForInvalidInput();
                } else {
                    setStayDurationInSeconds();
                    dismiss();
                }
                return true;
            }

            return false;
        }
    }
}
