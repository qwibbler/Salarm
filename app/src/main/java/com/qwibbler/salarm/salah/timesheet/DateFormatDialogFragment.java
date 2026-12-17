package com.qwibbler.salarm.salah.timesheet;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.uicomponents.CustomDialog;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class DateFormatDialogFragment extends DialogFragment {

    public interface OnDateFormatSavedListener {
        void onDateFormatSaved();
    }

    private OnDateFormatSavedListener mListener;
    private String mSelectedFormat = TimesheetRepository.DEFAULT_DATE_FORMAT;
    private Date mSampleDate;

    private TextView mPreviewText;
    private RadioGroup mRadioGroup;
    private TextInputLayout mCustomInputLayout;
    private TextInputEditText mCustomInputEdit;

    public void setOnDateFormatSavedListener(OnDateFormatSavedListener listener) {
        this.mListener = listener;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Context context = requireContext();

        Calendar sampleCal = Calendar.getInstance();
        sampleCal.set(2026, Calendar.DECEMBER, 17, 12, 0, 0);
        mSampleDate = sampleCal.getTime();

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_date_format, null, false);

        mPreviewText = view.findViewById(R.id.date_format_preview);
        mRadioGroup = view.findViewById(R.id.date_format_radio_group);
        mCustomInputLayout = view.findViewById(R.id.custom_format_input_layout);
        mCustomInputEdit = view.findViewById(R.id.custom_format_input);

        String currentSavedFormat = TimesheetRepository.loadDateFormat(context);
        mSelectedFormat = currentSavedFormat;

        setupRadioAndInput(currentSavedFormat);

        AlertDialog dialog = CustomDialog.create(
                context,
                null,
                null,
                getString(R.string.salah_timesheet_date_format_title),
                null,
                view,
                getString(R.string.save),
                (d, which) -> saveAndDismiss(),
                getString(R.string.cancel),
                null,
                null,
                null,
                null,
                CustomDialog.SoftInputMode.NONE
        );

        return dialog;
    }

    private void setupRadioAndInput(String currentFormat) {
        boolean matchedPreset = false;
        int count = mRadioGroup.getChildCount();

        for (int i = 0; i < count; i++) {
            View child = mRadioGroup.getChildAt(i);
            if (child instanceof RadioButton rb) {
                Object tag = rb.getTag();
                if (tag != null && tag.toString().equals(currentFormat)) {
                    rb.setChecked(true);
                    matchedPreset = true;
                    break;
                }
            }
        }

        if (!matchedPreset) {
            RadioButton customRb = mRadioGroup.findViewById(R.id.radio_custom);
            if (customRb != null) {
                customRb.setChecked(true);
            }
            mCustomInputLayout.setVisibility(View.VISIBLE);
            mCustomInputEdit.setText(currentFormat);
        }

        updatePreview(mSelectedFormat);

        mRadioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            View checkedView = group.findViewById(checkedId);
            if (checkedId == R.id.radio_custom) {
                mCustomInputLayout.setVisibility(View.VISIBLE);
                CharSequence customText = mCustomInputEdit.getText();
                String customStr = customText != null ? customText.toString().trim() : "";
                mSelectedFormat = customStr;
                updatePreview(customStr);
            } else if (checkedView != null && checkedView.getTag() != null) {
                mCustomInputLayout.setVisibility(View.GONE);
                mCustomInputLayout.setError(null);
                mSelectedFormat = checkedView.getTag().toString();
                updatePreview(mSelectedFormat);
            }
        });

        mCustomInputEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (mRadioGroup.getCheckedRadioButtonId() == R.id.radio_custom) {
                    String text = s != null ? s.toString().trim() : "";
                    mSelectedFormat = text;
                    updatePreview(text);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private boolean updatePreview(String pattern) {
        if (pattern == null || pattern.trim().isEmpty()) {
            mPreviewText.setText(getString(R.string.salah_timesheet_date_format_preview, "---"));
            if (mCustomInputLayout.getVisibility() == View.VISIBLE) {
                mCustomInputLayout.setError(getString(R.string.salah_timesheet_invalid_date_format));
            }
            setPositiveButtonEnabled(false);
            return false;
        }

        try {
            SimpleDateFormat sdf = new SimpleDateFormat(pattern.trim(), Locale.US);
            String formatted = sdf.format(mSampleDate);
            mPreviewText.setText(getString(R.string.salah_timesheet_date_format_preview, formatted));
            mCustomInputLayout.setError(null);
            setPositiveButtonEnabled(true);
            return true;
        } catch (IllegalArgumentException e) {
            mPreviewText.setText(getString(R.string.salah_timesheet_date_format_preview, getString(R.string.salah_timesheet_invalid_date_format)));
            if (mCustomInputLayout.getVisibility() == View.VISIBLE) {
                mCustomInputLayout.setError(getString(R.string.salah_timesheet_invalid_date_format));
            }
            setPositiveButtonEnabled(false);
            return false;
        }
    }

    private void setPositiveButtonEnabled(boolean enabled) {
        Dialog dialog = getDialog();
        if (dialog instanceof AlertDialog alertDialog) {
            View button = alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
            if (button != null) {
                button.setEnabled(enabled);
            }
        }
    }

    private void saveAndDismiss() {
        Context context = getContext();
        if (context == null) return;

        final String formatToSave = mSelectedFormat;
        AppExecutors.getDiskIO().execute(() -> {
            TimesheetRepository.saveDateFormat(context, formatToSave);
            AppExecutors.getMainThread().post(() -> {
                if (mListener != null) {
                    mListener.onDateFormatSaved();
                }
                dismiss();
            });
        });
    }
}
