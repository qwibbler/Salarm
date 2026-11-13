// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.alarms;

import static android.app.Activity.RESULT_OK;
import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static androidx.core.util.TypedValueCompat.dpToPx;
import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.*;
import static com.qwibbler.salarm.settings.PreferencesKeys.FILE_SPECIFIC_ALARM_BACKGROUND;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.TooltipCompat;
import androidx.core.content.IntentCompat;
import androidx.core.graphics.Insets;
import androidx.core.os.BundleCompat;
import androidx.core.util.Pair;
import androidx.core.view.HapticFeedbackConstantsCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.SalarmActivity;
import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.data.DataModel;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.data.TimeZones;
import com.qwibbler.salarm.data.Weekdays;
import com.qwibbler.salarm.data.WidgetDAO;
import com.qwibbler.salarm.databinding.AlarmEditBottomSheetBinding;
import com.qwibbler.salarm.dialogfragment.AlarmDelayPickerDialogFragment;
import com.qwibbler.salarm.dialogfragment.AlarmMissedRepeatLimitDialogFragment;
import com.qwibbler.salarm.dialogfragment.AlarmSnoozeDurationDialogFragment;
import com.qwibbler.salarm.dialogfragment.AlarmVolumeDialogFragment;
import com.qwibbler.salarm.dialogfragment.AutoSilenceDurationDialogFragment;
import com.qwibbler.salarm.dialogfragment.BlurIntensityDialogFragment;
import com.qwibbler.salarm.dialogfragment.DatePickerDialogFragment;
import com.qwibbler.salarm.dialogfragment.DismissAfterDialogFragment;
import com.qwibbler.salarm.dialogfragment.LabelDialogFragment;
import com.qwibbler.salarm.dialogfragment.MaterialTimePickerDialogFragment;
import com.qwibbler.salarm.dialogfragment.SpinnerDatePickerDialogFragment;
import com.qwibbler.salarm.dialogfragment.SpinnerTimePickerDialogFragment;
import com.qwibbler.salarm.dialogfragment.TagSelectionDialogFragment;
import com.qwibbler.salarm.dialogfragment.TimezonePickerDialogFragment;
import com.qwibbler.salarm.dialogfragment.VibrationPatternDialogFragment;
import com.qwibbler.salarm.dialogfragment.VolumeCrescendoDurationDialogFragment;
import com.qwibbler.salarm.events.Events;
import com.qwibbler.salarm.provider.Alarm;
import com.qwibbler.salarm.ringtone.RingtonePickerActivity;
import com.qwibbler.salarm.salah.RelationalRule;
import com.qwibbler.salarm.salah.SalahAlarmDialogFragment;
import com.qwibbler.salarm.salah.SalahDatabase;
import com.qwibbler.salarm.settings.AlarmDisplayPreviewActivity;
import com.qwibbler.salarm.uicomponents.CustomTooltip;
import com.qwibbler.salarm.uicomponents.toast.CustomToast;
import com.qwibbler.salarm.uidata.UiDataModel;
import com.qwibbler.salarm.utils.AlarmUtils;
import com.qwibbler.salarm.utils.DeviceUtils;
import com.qwibbler.salarm.utils.FileUtils;
import com.qwibbler.salarm.utils.InsetsUtils;
import com.qwibbler.salarm.utils.RingtoneUtils;
import com.qwibbler.salarm.utils.SdkUtils;
import com.qwibbler.salarm.utils.ThemeUtils;
import com.qwibbler.salarm.utils.Utils;
import com.qwibbler.salarm.utils.WidgetUtils;
import com.qwibbler.salarm.widgets.DigitalAppWidgetProvider;
import com.qwibbler.salarm.widgets.NextAlarmAppWidgetProvider;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public class AlarmEditBottomSheetFragment extends BottomSheetDialogFragment {

    public static final String TAG = "alarm_edit_bottom_sheet";
    public static final String ARG_ALARM = "arg_alarm";
    public static final String ARG_ALARM_ID = "arg_alarm_id";
    public static final String ARG_IS_NEW_ALARM = "arg_is_new_alarm";
    public static final String ARG_TAG = "arg_tag";
    public static final String ARG_OPEN_TAGS = "arg_open_tags";
    public static final String SCROLL_TO_ALARM_ID = "scroll_to_alarm_id";
    public static final String REQUEST_KEY = "alarm_saved";

    private AlarmEditBottomSheetBinding mBinding;
    private SharedPreferences mPrefs;
    private Typeface mGeneralTypeface;
    private Typeface mAlarmBoldTypeface;
    private DisplayMetrics mDisplayMetrics;
    private Alarm mAlarm;
    private Alarm mOriginalAlarm;
    private RelationalRule mSalahRule;
    private AlarmUpdateHandler mAlarmUpdateHandler;
    private String mTag;
    private boolean mIsNewAlarm;
    private boolean mIsDeleted;
    private boolean mIsSalah;
    private int mScreenHeight;
    private int mVisualPadding;

    public static AlarmEditBottomSheetFragment newInstance(Alarm alarm, long alarmId, String tag, boolean isNewAlarm, boolean openTags) {

        final Bundle args = new Bundle();

        args.putParcelable(ARG_ALARM, alarm);
        args.putLong(ARG_ALARM_ID, alarmId);
        args.putString(ARG_TAG, tag);
        args.putBoolean(ARG_IS_NEW_ALARM, isNewAlarm);
        args.putBoolean(ARG_OPEN_TAGS, openTags);

        final AlarmEditBottomSheetFragment fragment = new AlarmEditBottomSheetFragment();
        fragment.setArguments(args);
        return fragment;
    }

    public static void show(FragmentManager manager, AlarmEditBottomSheetFragment fragment) {
        Utils.showDialogFragment(manager, fragment, TAG);
    }

    private final ActivityResultLauncher<Intent> mRingtonePickerLauncher = registerForActivityResult(
        new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                Uri uri = IntentCompat.getParcelableExtra(result.getData(), RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri.class);

                mAlarm.alert = (uri != null) ? uri : RingtoneUtils.RINGTONE_SILENT;

                bindRingtone();
            }
        }
    );

    private final ActivityResultLauncher<Intent> mImagePickerLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() != RESULT_OK) {
                return;
            }

            Intent intent = result.getData();
            final Uri sourceUri = intent == null ? null : intent.getData();
            if (sourceUri == null) {
                return;
            }

            final Context appContext = requireContext().getApplicationContext();

            // Take persistent permission
            appContext.getContentResolver().takePersistableUriPermission(sourceUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);

            String safeTitle = FileUtils.toSafeFileName(
                FILE_SPECIFIC_ALARM_BACKGROUND + "_" + mAlarm.id + "_" + System.currentTimeMillis()
            );
            String oldImagePath = mAlarm.backgroundImage;

            AppExecutors.getDiskIO().execute(() -> {
                // Delete the old image if it exists
                FileUtils.clearFile(oldImagePath);

                // Copy the new image to the device's protected storage
                Uri copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle);

                // Save the new path
                if (copiedUri != null) {
                    mAlarm.backgroundImage = copiedUri.getPath();
                }

                AppExecutors.getMainThread().post(() -> {
                    if (copiedUri != null) {
                        CustomToast.show(appContext, R.string.background_image_toast_message_selected);
                    } else {
                        CustomToast.show(appContext, "Error importing image");
                    }

                    if (!isAdded() || mBinding == null) {
                        return;
                    }

                    if (copiedUri != null) {
                        bindAlarmBackgroundImage();
                        bindBlurIntensity();
                        updateFourthGroup();
                    }
                });
            });
        });

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mTag = requireArguments().getString(ARG_TAG);
        mIsNewAlarm = requireArguments().getBoolean(ARG_IS_NEW_ALARM, false);

        mPrefs = getDefaultSharedPreferences(requireContext());
        mGeneralTypeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(mPrefs));

        mDisplayMetrics = getResources().getDisplayMetrics();
        mScreenHeight = Resources.getSystem().getDisplayMetrics().heightPixels;
        mVisualPadding = (int) dpToPx(8, mDisplayMetrics);

        setupFragmentResultListeners();
    }

    @Override
    public void onStart() {
        super.onStart();

        final FragmentActivity hostActivity = getActivity();
        final View snackbarAnchor;
        if (hostActivity instanceof SalarmActivity) {
            snackbarAnchor = ((SalarmActivity) hostActivity).getSalarmActivityBinding().contentView;
        } else if (hostActivity != null) {
            snackbarAnchor = hostActivity.findViewById(android.R.id.content);
        } else {
            snackbarAnchor = null;
        }

        if (snackbarAnchor instanceof ViewGroup group) {
            mAlarmUpdateHandler = new AlarmUpdateHandler(requireContext(), null, group);
        }
    }

    @Override
    public void onDestroyView() {
        nullifyClickListeners(mBinding.digitalClock, mBinding.scheduleAlarmLayout, mBinding.pauseAlarmLayout, mBinding.editLabel,
            mBinding.chooseRingtone, mBinding.vibrationPatternLayout, mBinding.autoSilenceDurationLayout, mBinding.snoozeDurationLayout,
            mBinding.dismissAfterLayout,
            mBinding.missedAlarmRepeatLimitLayout, mBinding.crescendoDurationLayout, mBinding.alarmVolumeLayout,
            mBinding.alarmBackgroundImageLayout, mBinding.alarmBackgroundImageButton, mBinding.alarmBlurIntensityLayout,
            mBinding.deleteButton, mBinding.duplicateButton, mBinding.previewButton, mBinding.saveButton);

        mAlarmUpdateHandler = null;

        mBinding = null;

        super.onDestroyView();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        // As long as this dialog exists, save its state.
        if (mAlarm != null) {
            outState.putParcelable(ARG_ALARM, mAlarm);
        }
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(savedInstanceState);

        Window window = dialog.getWindow();
        if (window != null) {
            // Display within the cutout area
            ThemeUtils.allowDisplayCutout(window);

            // To prevent flickering when a 'MaterialAlertDialog' opens on top of this BottomSheet, remove the background dimming
            // caused by the BottomSheet. The 'MaterialAlertDialog' will handle this dimming.
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);

            // Prevent the BottomSheet from moving when the keyboard opens (for example, when editing the alarm label).
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        }

        final Bundle bundleToUse = (savedInstanceState != null) ? savedInstanceState : requireArguments();
        Alarm alarmFromArguments = BundleCompat.getParcelable(bundleToUse, ARG_ALARM, Alarm.class);

        if (alarmFromArguments == null) {
            dismiss();
            return dialog;
        }

        mOriginalAlarm = new Alarm(alarmFromArguments);
        mAlarm = new Alarm(alarmFromArguments);
        mIsSalah = mAlarm.relationalRuleId != -1;

        mAlarmBoldTypeface = ThemeUtils.boldTypeface(SettingsDAO.getAlarmFont(mPrefs, mIsSalah));

        mBinding = AlarmEditBottomSheetBinding.inflate(getLayoutInflater());

        dialog.setContentView(mBinding.getRoot());

        BottomSheetBehavior<?> behavior = dialog.getBehavior();
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        behavior.setSkipCollapsed(true);

        InsetsUtils.doOnApplyWindowInsets(mBinding.getRoot(), (v, insets) -> {
            Insets statusBars = insets.getInsets(WindowInsetsCompat.Type.statusBars());
            int statusBarHeight = statusBars.top;

            behavior.setMaxHeight(mScreenHeight - statusBarHeight - mVisualPadding);
        });

        bindCustomDragHandleTooltip();
        bindClock();
        bindDaysOfWeekButtons();
        bindSelectedDate();
        bindPauseAlarm();
        bindTimezoneLock();
        bindSalahRule();
        bindLabel();
        bindTags();
        bindRingtone();
        bindVibrator();
        bindVibrationPattern();
        bindFlash();
        bindDeleteOccasionalAlarmAfterUse();
        bindAutoSilenceValue();
        bindSnoozeDurationValue();
        bindDismissAfterValue();
        bindMissedAlarmRepeatLimit();
        bindCrescendoDuration();
        bindAlarmVolume();
        bindSpace();
        bindAlarmBackgroundImage();
        bindBlurIntensity();
        bindDeleteButton();
        bindDuplicateButton();
        bindPreviewButton();
        bindSaveButton();

        updateAllGroupBackgrounds();

        boolean openTags = bundleToUse.getBoolean(ARG_OPEN_TAGS, false);
        if (openTags) {
            mBinding.editTags.post(() -> mBinding.editTags.performClick());
        }

        dialog.setOnShowListener(dialogInterface -> {
            BottomSheetDialog d = (BottomSheetDialog) dialogInterface;

            if (d.getWindow() != null) {
                Utils.setupTapToDismissKeyboard(d.getWindow());
            }

            View bottomSheetInternal = d.findViewById(com.google.android.material.R.id.design_bottom_sheet);

            if (bottomSheetInternal != null) {
                bottomSheetInternal.setElevation(dpToPx(12, mDisplayMetrics));
            }
        });

        return dialog;
    }

    @Override
    public void onResume() {
        super.onResume();

        restoreMaterialTimePickerListener();
        restoreMaterialDatePickerListener();
        restoreMaterialDateRangePickerListener();
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        if (getActivity() != null && !getActivity().isChangingConfigurations()) {
            saveAlarmSettings();
        }

        // When the per-alarm volume feature is enabled, AlarmFragment temporarily "freezes"
        // its volume warning banner.
        // This prevents the banner from glitching or disappearing when the user tests
        // the alarm volume in the sub-dialog (AlarmVolumeDialogFragment).
        // Therefore, when this BottomSheet is fully dismissed, we must force the parent
        // AlarmFragment to re-evaluate the actual system volume.
        // This catches any system volume changes the user might have made
        // (e.g., using hardware buttons) while the UI was frozen, ensuring the banner state
        // remains perfectly synchronized.
        if (SettingsDAO.isPerAlarmVolumeEnabled(mPrefs, mIsSalah)) {
            Fragment parentFragment = getParentFragmentManager().findFragmentByTag(mTag);
            if (parentFragment instanceof AlarmFragment alarmFragment) {
                alarmFragment.updateWarningBannerVisibility();
            }
        }

        super.onDismiss(dialog);
    }

    private void bindCustomDragHandleTooltip() {
        CharSequence nativeText = mBinding.dragHandle.getContentDescription();
        String tooltipText = nativeText != null ? nativeText.toString() : "";

        TooltipCompat.setTooltipText(mBinding.dragHandle, null);

        mBinding.dragHandle.setOnLongClickListener(v -> {
            if (!tooltipText.isEmpty()) {
                CustomTooltip.showBelow(v, tooltipText);
            }
            return true;
        });
    }

    private void bindClock() {
        mBinding.digitalClock.setTime(mAlarm.hour, mAlarm.minutes);
        mBinding.digitalClock.setTypeface(mAlarmBoldTypeface);

        if (mAlarm.relationalRuleId > 0) {
            mBinding.digitalClock.setOnClickListener(null);
            mBinding.digitalClock.setOnLongClickListener(null);
            mBinding.digitalClock.setClickable(false);
            mBinding.digitalClock.setBackground(null);
        } else {
            mBinding.digitalClock.setBackground(ThemeUtils.pillRippleDrawable(requireContext(), Color.TRANSPARENT));
            mBinding.digitalClock.setOnClickListener(v -> {
                Events.sendAlarmEvent(R.string.action_set_time, R.string.label_salarm);

                if (SettingsDAO.getMaterialTimePickerStyle(mPrefs).equals(SPINNER_TIME_PICKER_STYLE)) {
                    final SpinnerTimePickerDialogFragment fragment = SpinnerTimePickerDialogFragment.newInstance(mAlarm.hour, mAlarm.minutes);
                    SpinnerTimePickerDialogFragment.show(getChildFragmentManager(), fragment);
                } else {
                    MaterialTimePickerDialogFragment.show(
                        requireContext(), getChildFragmentManager(), TAG, mAlarm.hour, mAlarm.minutes, mPrefs);
                }
            });

            mBinding.digitalClock.setOnLongClickListener(v -> {
                Events.sendAlarmEvent(R.string.action_set_delay, R.string.label_salarm);

                final AlarmDelayPickerDialogFragment fragment = AlarmDelayPickerDialogFragment.newInstance(0, 0);
                AlarmDelayPickerDialogFragment.show(getChildFragmentManager(), fragment);

                return true;
            });
        }
    }

    private void bindDaysOfWeekButtons() {
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        List<Integer> weekdays = SettingsDAO.getWeekdayOrder(mPrefs).getCalendarDays();

        mBinding.repeatDaysGroup.removeAllViews();

        final MaterialButton[] dayButtons = new MaterialButton[7];

        for (int i = 0; i < 7; i++) {
            MaterialButton dayButton = (MaterialButton) inflater.inflate(R.layout.day_button, mBinding.repeatDaysGroup, false);
            int weekday = weekdays.get(i);

            dayButton.setId(View.generateViewId());
            dayButton.setTypeface(mGeneralTypeface);
            dayButton.setText(UiDataModel.getUiDataModel().getShortWeekday(weekday));
            dayButton.setContentDescription(UiDataModel.getUiDataModel().getLongWeekday(weekday));

            mBinding.repeatDaysGroup.addView(dayButton);
            dayButtons[i] = dayButton;

            boolean isChecked = mAlarm.daysOfWeek.isBitOn(weekday);

            if (isChecked) {
                mBinding.repeatDaysGroup.check(dayButton.getId());
            }

            updateDaysOfWeekButtonVisuals(dayButtons[i], isChecked);
        }

        mBinding.repeatDaysGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            for (int i = 0; i < dayButtons.length; i++) {
                if (dayButtons[i].getId() == checkedId) {
                    Utils.performHapticFeedback(dayButtons[i], HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                    int weekday = weekdays.get(i);
                    mAlarm.daysOfWeek = mAlarm.daysOfWeek.setBit(weekday, isChecked);
                    updateDaysOfWeekButtonVisuals(dayButtons[i], isChecked);

                    if (!mAlarm.daysOfWeek.isRepeating()) {
                        mAlarm.pauseStartDate = 0;
                        mAlarm.pauseEndDate = 0;
                    }

                    if (mAlarm.daysOfWeek.getBits() == mOriginalAlarm.daysOfWeek.getBits()) {
                        // If the user has set the days exactly as they were originally, restore the original date to undo the change
                        // when saving the alarm.
                        mAlarm.year = mOriginalAlarm.year;
                        mAlarm.month = mOriginalAlarm.month;
                        mAlarm.day = mOriginalAlarm.day;
                    } else {
                        // Otherwise, set the date to today.
                        final Calendar now = Calendar.getInstance();
                        mAlarm.year = now.get(Calendar.YEAR);
                        mAlarm.month = now.get(Calendar.MONTH);
                        mAlarm.day = now.get(Calendar.DAY_OF_MONTH);
                    }

                    bindSelectedDate();
                    bindPauseAlarm();
                    bindDeleteOccasionalAlarmAfterUse();
                    break;
                }
            }
        });
    }

    private void bindSelectedDate() {
        int openCalendarText = R.string.schedule_alarm_title;

        mBinding.scheduleAlarm.setTypeface(mGeneralTypeface);

        mBinding.scheduleAlarmLayout.setOnClickListener(v ->
            DatePickerDialogFragment.show(
                getChildFragmentManager(),
                mPrefs,
                mAlarm,
                this::applyDate)
        );

        if (mAlarm.daysOfWeek.isRepeating()) {
            clearSelectedDate(openCalendarText);
        } else if (mAlarm.isSpecifiedDate()) {
            if (mAlarm.isDateInThePast()) {
                clearSelectedDate(openCalendarText);
            } else {
                mBinding.scheduleAlarm.setText(AlarmUtils.formatAlarmDate(mAlarm));

                mBinding.cancelScheduledAlarm.setTypeface(mGeneralTypeface);
                mBinding.cancelScheduledAlarm.setOnClickListener(v -> {
                    Calendar now = Calendar.getInstance();
                    mAlarm.year = now.get(Calendar.YEAR);
                    mAlarm.month = now.get(Calendar.MONTH);
                    mAlarm.day = now.get(Calendar.DAY_OF_MONTH);

                    bindSelectedDate();
                });
                mBinding.cancelScheduledAlarm.setVisibility(VISIBLE);
            }
        } else {
            clearSelectedDate(openCalendarText);
        }
    }

    private void bindPauseAlarm() {
        boolean isRepeating = mAlarm.daysOfWeek.isRepeating();
        boolean isSalahAlarm = mAlarm.relationalRuleId > 0;

        mBinding.pauseAlarmLayout.setEnabled(isRepeating || isSalahAlarm);
        mBinding.pauseAlarm.setEnabled(isRepeating || isSalahAlarm);
        mBinding.pauseAlarm.setTypeface(mGeneralTypeface);

        mAlarm.clearPauseIfExpired();

        if ((isRepeating || isSalahAlarm) && mAlarm.isPauseSet()) {
            String dateRangeStr = AlarmUtils.formatPauseDateRange(requireContext(), mAlarm.pauseStartDate, mAlarm.pauseEndDate);

            mBinding.pauseAlarm.setText(getString(R.string.pause_alarm_range, dateRangeStr));

            mBinding.cancelPauseAlarm.setTypeface(mGeneralTypeface);
            mBinding.cancelPauseAlarm.setVisibility(VISIBLE);
        } else {
            mBinding.pauseAlarm.setText(getString(R.string.pause_alarm_title));

            mBinding.cancelPauseAlarm.setVisibility(GONE);
        }

        if (isRepeating || isSalahAlarm) {
            mBinding.pauseAlarmLayout.setOnClickListener(v -> DatePickerDialogFragment.showMaterialDateRangePicker(
                getChildFragmentManager(),
                mPrefs,
                mAlarm,
                (start, end) -> {
                    mAlarm.pauseStartDate = start;
                    mAlarm.pauseEndDate = end;
                    bindPauseAlarm();
                }
            ));

            mBinding.cancelPauseAlarm.setOnClickListener(v -> {
                mAlarm.pauseStartDate = 0;
                mAlarm.pauseEndDate = 0;
                bindPauseAlarm();
            });
        } else {
            mBinding.pauseAlarmLayout.setOnClickListener(null);
        }
    }

    private void bindTimezoneLock() {
        mBinding.lockTimezoneText.setTypeface(mGeneralTypeface);

        if (mAlarm.isLockedToTimezone()) {
            TimeZones timeZones = SettingsDAO.getTimeZones(requireContext(), System.currentTimeMillis());
            CharSequence tzName = timeZones.getTimeZoneName(mAlarm.timezoneId);
            if (tzName == null) {
                tzName = mAlarm.timezoneId;
            }
            mBinding.lockTimezoneText.setText(getString(R.string.locked_to_timezone, tzName));

            mBinding.cancelTimezoneLock.setTypeface(mGeneralTypeface);
            mBinding.cancelTimezoneLock.setVisibility(VISIBLE);
            mBinding.cancelTimezoneLock.setOnClickListener(v -> {
                mAlarm.timezoneId = null;
                if (mAlarm.tags != null) {
                    String intlTag = SettingsDAO.getAutoTagInternationalName(mPrefs);
                    if (intlTag != null && !intlTag.trim().isEmpty()) {
                        mAlarm.tags.remove(intlTag.trim());
                    }
                    mAlarm.tags.remove("International");
                }
                bindTimezoneLock();
                bindTags();
            });
        } else {
            mBinding.lockTimezoneText.setText(getString(R.string.lock_to_timezone));
            mBinding.cancelTimezoneLock.setVisibility(GONE);
        }

        mBinding.timezoneAlarmLayout.setOnClickListener(v -> {
            TimezonePickerDialogFragment fragment = TimezonePickerDialogFragment.newInstance();
            fragment.show(getChildFragmentManager(), "timezone_picker");
        });
    }

    private void bindSalahRule() {
        if (mAlarm.relationalRuleId == -1) {
            mIsSalah = false;
            AppExecutors.getMainThread().post(() -> {
                mBinding.salahRuleDescription.setVisibility(GONE);
                bindDismissAfterValue();
                updateAllGroupBackgrounds();
            });
            return;
        }

        mIsSalah = true;
        final Context appContext = requireContext().getApplicationContext();
        AppExecutors.getDiskIO().execute(() -> {
            mSalahRule = SalahDatabase.getDatabase(appContext).relationalRuleDao().getById(mAlarm.relationalRuleId);
            if (mSalahRule != null) {
                // Reload alarm to get potentially updated time and silence duration
                Alarm reloadedAlarm = Alarm.getAlarm(appContext.getContentResolver(), mAlarm.id);
                if (reloadedAlarm != null) {
                    mAlarm.hour = reloadedAlarm.hour;
                    mAlarm.minutes = reloadedAlarm.minutes;
                    mAlarm.year = reloadedAlarm.year;
                    mAlarm.month = reloadedAlarm.month;
                    mAlarm.day = reloadedAlarm.day;
                    mAlarm.autoSilenceDuration = reloadedAlarm.autoSilenceDuration;
                    mAlarm.tags = reloadedAlarm.tags;
                    mAlarm.label = reloadedAlarm.label;
                    mAlarm.syncByLabel = reloadedAlarm.syncByLabel;
                    if (mOriginalAlarm != null) {
                        mOriginalAlarm.label = reloadedAlarm.label;
                        mOriginalAlarm.syncByLabel = reloadedAlarm.syncByLabel;
                    }
                }

                String description = mSalahRule.getRuleDescription(requireContext());

                AppExecutors.getMainThread().post(() -> {
                    if (!isAdded() || mBinding == null) return;
                    mBinding.salahRuleDescription.setVisibility(VISIBLE);
                    mBinding.salahRuleDescription.setTypeface(mGeneralTypeface);
                    mBinding.salahRuleDescription.setText(description);
                    mBinding.salahRuleDescription.setOnClickListener(v -> {
                        if (mAlarm != null) {
                            AppExecutors.getDiskIO().execute(() -> {
                                mAlarm.updateAlarm(appContext.getContentResolver());
                                AppExecutors.getMainThread().post(() -> {
                                    if (isAdded()) {
                                        SalahAlarmDialogFragment.show(getChildFragmentManager(), mAlarm.relationalRuleId);
                                    }
                                });
                            });
                        }
                    });

                    bindClock();
                    bindLabel();
                    bindTags();
                    bindAutoSilenceValue();
                    bindDismissAfterValue();
                    updateAllGroupBackgrounds();
                });
            } else {
                AppExecutors.getMainThread().post(() -> {
                    mBinding.salahRuleDescription.setVisibility(GONE);
                    bindDismissAfterValue();
                    updateAllGroupBackgrounds();
                });
            }
        });
    }

    private void bindLabel() {
        final boolean alarmLabelIsEmpty = mAlarm.label == null || mAlarm.label.isEmpty();

        mBinding.editLabel.setText(alarmLabelIsEmpty ? getString(R.string.add_label) : mAlarm.label);
        mBinding.editLabel.setTypeface(mGeneralTypeface);
        mBinding.editLabel.setContentDescription(alarmLabelIsEmpty
            ? getString(R.string.no_label_specified)
            : getString(R.string.label_description) + " " + mAlarm.label);

        mBinding.editLabel.setOnClickListener(v -> {
            Events.sendAlarmEvent(R.string.action_set_label, R.string.label_salarm);

            final LabelDialogFragment fragment = LabelDialogFragment.newInstance(mAlarm.label, mAlarm.syncByLabel);
            LabelDialogFragment.show(getChildFragmentManager(), fragment);
        });
    }

    private void bindTags() {
        boolean noTags = mAlarm.tags == null || mAlarm.tags.isEmpty();
        if (!noTags) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < mAlarm.tags.size(); i++) {
                sb.append("#").append(mAlarm.tags.get(i));
                if (i < mAlarm.tags.size() - 1) {
                    sb.append(" ");
                }
            }
            mBinding.editTags.setText(sb.toString());
        } else {
            mBinding.editTags.setText(getString(R.string.add_tags));
        }
        mBinding.editTags.setAlpha(1f);
        mBinding.editTags.setTypeface(mGeneralTypeface);

        mBinding.editTags.setOnClickListener(v -> {
            Utils.performHapticFeedback(v, HapticFeedbackConstantsCompat.VIRTUAL_KEY);

            final TagSelectionDialogFragment fragment = TagSelectionDialogFragment.newInstance(new ArrayList<>(mAlarm.tags));
            Utils.showDialogFragment(getChildFragmentManager(), fragment, "tag_selection_dialog");
        });
    }

    private void bindRingtone() {
        final String title = DataModel.getDataModel().getRingtoneTitle(mAlarm.alert);
        mBinding.chooseRingtone.setText(title);
        mBinding.chooseRingtone.setTypeface(mGeneralTypeface);

        final String description = getString(R.string.ringtone_description);
        mBinding.chooseRingtone.setContentDescription(description + " " + title);

        final Drawable iconRingtone;
        if (RingtoneUtils.RINGTONE_SILENT.equals(mAlarm.alert)) {
            iconRingtone = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_ringtone_silent);
        } else if (RingtoneUtils.isRandomRingtone(mAlarm.alert) || RingtoneUtils.isRandomCustomRingtone(mAlarm.alert)) {
            iconRingtone = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_random);
        } else {
            iconRingtone = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_ringtone);
        }

        mBinding.chooseRingtone.setCompoundDrawablesRelativeWithIntrinsicBounds(iconRingtone, null, null, null);

        mBinding.chooseRingtone.setOnClickListener(v -> {
            Events.sendAlarmEvent(R.string.action_set_ringtone, R.string.label_salarm);
            final Intent intent = RingtonePickerActivity.createAlarmRingtonePickerIntent(requireContext(), mAlarm);
            mRingtonePickerLauncher.launch(intent);
        });
    }

    private void bindVibrator() {
        if (!DeviceUtils.hasVibrator(requireContext())) {
            mBinding.vibrateOnOff.setVisibility(GONE);
            mBinding.vibrationPatternLayout.setVisibility(GONE);
            return;
        }

        mBinding.vibrateOnOff.setTypeface(mGeneralTypeface);
        mBinding.vibrateOnOff.setVisibility(VISIBLE);

        mBinding.vibrateOnOff.setOnCheckedChangeListener(null);
        mBinding.vibrateOnOff.setChecked(mAlarm.vibrate);

        mBinding.vibrateOnOff.setOnCheckedChangeListener((buttonView, isChecked) -> {
            Events.sendAlarmEvent(R.string.action_toggle_vibrate, R.string.label_salarm);
            mAlarm.vibrate = isChecked;
            bindVibrationPattern();
            updateSecondGroup();
            if (isChecked) {
                Utils.setVibrationTime(requireContext(), 300);
            }
        });
    }

    private void bindVibrationPattern() {
        if (!mAlarm.vibrate || !SettingsDAO.isPerAlarmVibrationPatternEnabled(mPrefs, mIsSalah)) {
            mBinding.vibrationPatternLayout.setVisibility(GONE);
            return;
        }

        mBinding.vibrationPatternTitle.setTypeface(mGeneralTypeface);
        mBinding.vibrationPatternValue.setTypeface(mGeneralTypeface);
        mBinding.vibrationPatternLayout.setVisibility(VISIBLE);

        String vibrationPatternText = mAlarm.vibrationPattern;
        switch (vibrationPatternText) {
            case VIBRATION_PATTERN_SOFT -> mBinding.vibrationPatternValue.setText(getString(R.string.vibration_pattern_soft));
            case VIBRATION_PATTERN_STRONG -> mBinding.vibrationPatternValue.setText(getString(R.string.vibration_pattern_strong));
            case VIBRATION_PATTERN_HEARTBEAT -> mBinding.vibrationPatternValue.setText(getString(R.string.vibration_pattern_heartbeat));
            case VIBRATION_PATTERN_ESCALATING -> mBinding.vibrationPatternValue.setText(getString(R.string.vibration_pattern_escalating));
            case VIBRATION_PATTERN_TICK_TOCK -> mBinding.vibrationPatternValue.setText(getString(R.string.vibration_pattern_tick_tock));
            default -> mBinding.vibrationPatternValue.setText(getString(R.string.label_default));
        }

        View.OnClickListener openVibrationPatternFragment = v -> {
            Events.sendAlarmEvent(R.string.action_set_vibration_pattern, R.string.label_salarm);

            final VibrationPatternDialogFragment fragment = VibrationPatternDialogFragment.newInstance(mAlarm.vibrationPattern);
            VibrationPatternDialogFragment.show(getChildFragmentManager(), fragment);
        };

        mBinding.vibrationPatternLayout.setOnClickListener(openVibrationPatternFragment);
    }

    private void bindFlash() {
        if (!DeviceUtils.hasBackFlash(requireContext())) {
            mBinding.flashOnOff.setVisibility(GONE);
            return;
        }

        mBinding.flashOnOff.setTypeface(mGeneralTypeface);
        mBinding.flashOnOff.setVisibility(VISIBLE);
        mBinding.flashOnOff.setOnCheckedChangeListener(null);
        mBinding.flashOnOff.setChecked(mAlarm.flash);
        mBinding.flashOnOff.setOnCheckedChangeListener((buttonView, isChecked) -> {
            Utils.performHapticFeedback(buttonView, HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            Events.sendAlarmEvent(R.string.action_toggle_flash, R.string.label_salarm);
            mAlarm.flash = isChecked;
        });
    }

    private void bindDeleteOccasionalAlarmAfterUse() {
        final boolean isRepeating = mAlarm.daysOfWeek.isRepeating();

        mBinding.deleteOccasionalAlarmAfterUse.setTypeface(mGeneralTypeface);
        mBinding.deleteOccasionalAlarmAfterUse.setEnabled(!isRepeating);
        mBinding.deleteOccasionalAlarmAfterUse.setOnCheckedChangeListener(null);
        mBinding.deleteOccasionalAlarmAfterUse.setChecked(!isRepeating && mAlarm.deleteAfterUse);

        mBinding.deleteOccasionalAlarmAfterUse.setOnCheckedChangeListener((buttonView, isChecked) -> {
            Utils.performHapticFeedback(buttonView, HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            mAlarm.deleteAfterUse = isChecked;
        });
    }

    private void bindAutoSilenceValue() {
        if (SettingsDAO.isPerAlarmAutoSilenceDisabled(mPrefs, mIsSalah)) {
            mBinding.autoSilenceDurationLayout.setVisibility(GONE);
            return;
        }

        mBinding.autoSilenceDurationTitle.setTypeface(mGeneralTypeface);
        mBinding.autoSilenceDurationValue.setTypeface(mGeneralTypeface);

        int autoSilenceDuration = mAlarm.autoSilenceDuration;

        if (autoSilenceDuration == TIMEOUT_NEVER) {
            mBinding.autoSilenceDurationValue.setText(getString(R.string.label_never));
        } else if (autoSilenceDuration == TIMEOUT_END_OF_RINGTONE) {
            mBinding.autoSilenceDurationValue.setText(getString(R.string.auto_silence_end_of_ringtone));
        } else {
            int m = autoSilenceDuration / 60;
            int s = autoSilenceDuration % 60;

            if (m > 0 && s > 0) {
                String minutesString = getResources().getQuantityString(R.plurals.minutes_short, m, m);
                String secondsString = s + " " + getString(R.string.seconds_label);
                mBinding.autoSilenceDurationValue.setText(String.format("%s %s", minutesString, secondsString));
            } else if (m > 0) {
                mBinding.autoSilenceDurationValue.setText(getResources().getQuantityString(R.plurals.minutes_short, m, m));
            } else {
                String secondsString = s + " " + getString(R.string.seconds_label);
                mBinding.autoSilenceDurationValue.setText(secondsString);
            }
        }

        mBinding.autoSilenceDurationLayout.setVisibility(VISIBLE);

        View.OnClickListener openAutoSilenceDurationFragment = v -> {
            Events.sendAlarmEvent(R.string.action_set_auto_silence_duration, R.string.label_salarm);

            final AutoSilenceDurationDialogFragment fragment = AutoSilenceDurationDialogFragment.newInstance(mAlarm.autoSilenceDuration);
            AutoSilenceDurationDialogFragment.show(getChildFragmentManager(), fragment);
        };

        mBinding.autoSilenceDurationLayout.setOnClickListener(openAutoSilenceDurationFragment);
    }

    private void bindSnoozeDurationValue() {
        if (SettingsDAO.isPerAlarmSnoozeDurationDisabled(mPrefs, mIsSalah)) {
            mBinding.snoozeDurationLayout.setVisibility(GONE);
            return;
        }

        mBinding.snoozeDurationTitle.setTypeface(mGeneralTypeface);
        mBinding.snoozeDurationValue.setTypeface(mGeneralTypeface);

        int snoozeDuration = mAlarm.snoozeDuration;

        if (snoozeDuration == ALARM_SNOOZE_DURATION_DISABLED) {
            mBinding.snoozeDurationValue.setText(getString(R.string.snooze_duration_none));
        } else {
            int h = snoozeDuration / 60;
            int m = snoozeDuration % 60;

            if (h > 0 && m > 0) {
                String hoursString = getResources().getQuantityString(R.plurals.hours_short, h, h);
                String minutesString = getResources().getQuantityString(R.plurals.minutes_short, m, m);
                mBinding.snoozeDurationValue.setText(String.format("%s %s", hoursString, minutesString));
            } else if (h > 0) {
                mBinding.snoozeDurationValue.setText(getResources().getQuantityString(R.plurals.hours_short, h, h));
            } else {
                mBinding.snoozeDurationValue.setText(getResources().getQuantityString(R.plurals.minutes_short, m, m));
            }
        }

        mBinding.snoozeDurationLayout.setVisibility(VISIBLE);

        View.OnClickListener openAlarmSnoozeDurationFragment = v -> {
            Events.sendAlarmEvent(R.string.action_set_snooze_duration, R.string.label_salarm);

            final AlarmSnoozeDurationDialogFragment fragment = AlarmSnoozeDurationDialogFragment.newInstance(mAlarm.snoozeDuration);
            AlarmSnoozeDurationDialogFragment.show(getChildFragmentManager(), fragment);
        };

        mBinding.snoozeDurationLayout.setOnClickListener(openAlarmSnoozeDurationFragment);
    }

    private void bindDismissAfterValue() {
        mBinding.dismissAfterTitle.setTypeface(mGeneralTypeface);
        mBinding.dismissAfterValue.setTypeface(mGeneralTypeface);

        int dismissAfter = mAlarm.dismissAfter;

        if (dismissAfter == 0) {
            mBinding.dismissAfterValue.setText(getString(R.string.dismiss_after_never));
        } else if (dismissAfter > 0) {
            mBinding.dismissAfterValue.setText(getResources().getQuantityString(R.plurals.dismiss_after_minutes, dismissAfter, dismissAfter));
        } else {
            int snoozeCount = Math.abs(dismissAfter);
            mBinding.dismissAfterValue.setText(getResources().getQuantityString(R.plurals.dismiss_after_snoozing, snoozeCount, snoozeCount));
        }

        mBinding.dismissAfterLayout.setVisibility(VISIBLE);

        boolean isAutostopEnabled = mSalahRule != null && mSalahRule.autostopEnabled;
        mBinding.dismissAfterLayout.setEnabled(!isAutostopEnabled);
        mBinding.dismissAfterLayout.setAlpha(isAutostopEnabled ? 0.4f : 1.0f);

        if (isAutostopEnabled) {
            mBinding.dismissAfterLayout.setOnClickListener(null);
        } else {
            View.OnClickListener openDismissAfterFragment = v -> {
                Events.sendAlarmEvent(R.string.dismiss_after_title, R.string.label_salarm);

                final DismissAfterDialogFragment fragment = DismissAfterDialogFragment.newInstance(mAlarm.dismissAfter);
                DismissAfterDialogFragment.show(getChildFragmentManager(), fragment);
            };

            mBinding.dismissAfterLayout.setOnClickListener(openDismissAfterFragment);
        }
    }

    private void bindMissedAlarmRepeatLimit() {
        if (SettingsDAO.isPerAlarmMissedRepeatLimitDisabled(mPrefs, mIsSalah)
            || mAlarm.autoSilenceDuration == TIMEOUT_NEVER
            || mAlarm.snoozeDuration == ALARM_SNOOZE_DURATION_DISABLED) {
            mBinding.missedAlarmRepeatLimitLayout.setVisibility(GONE);
            return;
        }

        mBinding.missedAlarmRepeatLimitTitle.setTypeface(mGeneralTypeface);
        mBinding.missedAlarmRepeatLimitValue.setTypeface(mGeneralTypeface);

        int missedAlarmRepeatLimit = mAlarm.missedAlarmRepeatLimit;

        switch (missedAlarmRepeatLimit) {
            case 0 -> mBinding.missedAlarmRepeatLimitValue.setText(getString(R.string.label_never));
            case 1 -> mBinding.missedAlarmRepeatLimitValue.setText(getString(R.string.missed_alarm_repeat_limit_1_time));
            case 3 -> mBinding.missedAlarmRepeatLimitValue.setText(getString(R.string.missed_alarm_repeat_limit_3_times));
            case 5 -> mBinding.missedAlarmRepeatLimitValue.setText(getString(R.string.missed_alarm_repeat_limit_5_times));
            case 10 -> mBinding.missedAlarmRepeatLimitValue.setText(getString(R.string.missed_alarm_repeat_limit_10_times));
            default -> mBinding.missedAlarmRepeatLimitValue.setText(getString(R.string.label_indefinitely));
        }

        mBinding.missedAlarmRepeatLimitLayout.setVisibility(VISIBLE);

        View.OnClickListener openAlarmMissedRepeatLimitFragment = v -> {
            Events.sendAlarmEvent(R.string.action_set_missed_alarm_repeat_limit, R.string.label_salarm);

            final AlarmMissedRepeatLimitDialogFragment fragment =
                AlarmMissedRepeatLimitDialogFragment.newInstance(mAlarm.missedAlarmRepeatLimit);

            AlarmMissedRepeatLimitDialogFragment.show(getChildFragmentManager(), fragment);
        };

        mBinding.missedAlarmRepeatLimitLayout.setOnClickListener(openAlarmMissedRepeatLimitFragment);
    }

    private void bindCrescendoDuration() {
        if (!SettingsDAO.isPerAlarmCrescendoDurationEnabled(mPrefs, mIsSalah)) {
            mBinding.crescendoDurationLayout.setVisibility(GONE);
            return;
        }

        mBinding.crescendoDurationTitle.setTypeface(mGeneralTypeface);
        mBinding.crescendoDurationValue.setTypeface(mGeneralTypeface);

        int crescendoDuration = mAlarm.crescendoDuration;

        if (crescendoDuration == DEFAULT_VOLUME_CRESCENDO_DURATION) {
            mBinding.crescendoDurationValue.setText(getString(R.string.label_off));
        } else {
            int m = crescendoDuration / 60;
            int s = crescendoDuration % 60;

            if (m > 0 && s > 0) {
                String minutesString = getResources().getQuantityString(R.plurals.minutes_short, m, m);
                String secondsString = s + " " + getString(R.string.seconds_label);
                mBinding.crescendoDurationValue.setText(String.format("%s %s", minutesString, secondsString));
            } else if (m > 0) {
                mBinding.crescendoDurationValue.setText(getResources().getQuantityString(R.plurals.minutes_short, m, m));
            } else {
                String secondsString = s + " " + getString(R.string.seconds_label);
                mBinding.crescendoDurationValue.setText(secondsString);
            }
        }

        mBinding.crescendoDurationLayout.setVisibility(VISIBLE);

        View.OnClickListener openVolumeCrescendoFragment = v -> {
            Events.sendAlarmEvent(R.string.action_set_crescendo_duration, R.string.label_salarm);

            final VolumeCrescendoDurationDialogFragment fragment =
                VolumeCrescendoDurationDialogFragment.newInstance(mAlarm.crescendoDuration);

            VolumeCrescendoDurationDialogFragment.show(getChildFragmentManager(), fragment);
        };

        mBinding.crescendoDurationLayout.setOnClickListener(openVolumeCrescendoFragment);
    }

    private void bindAlarmVolume() {
        if (!SettingsDAO.isPerAlarmVolumeEnabled(mPrefs, mIsSalah)) {
            mBinding.alarmVolumeLayout.setVisibility(GONE);
            return;
        }

        mBinding.alarmVolumeTitle.setTypeface(mGeneralTypeface);
        mBinding.alarmVolumeValue.setTypeface(mGeneralTypeface);

        final AudioManager audioManager = requireContext().getApplicationContext().getSystemService(AudioManager.class);
        final int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM);
        final int currentVolume = Math.min(mAlarm.alarmVolume, maxVolume);

        int volumePercent = (int) (((float) currentVolume / maxVolume) * 100);
        String formatted = String.format(Locale.getDefault(), "%d%%", volumePercent);
        mBinding.alarmVolumeValue.setText(formatted);

        Drawable icon = AppCompatResources.getDrawable(requireContext(), volumePercent < 50
            ? R.drawable.ic_volume_down
            : R.drawable.ic_volume_up);

        if (icon != null) {
            mBinding.alarmVolumeTitle.setCompoundDrawablesWithIntrinsicBounds(icon, null, null, null);
        }

        mBinding.alarmVolumeLayout.setVisibility(VISIBLE);

        View.OnClickListener openVolumeFragment = v -> {
            Events.sendAlarmEvent(R.string.action_set_alarm_volume, R.string.label_salarm);

            final AlarmVolumeDialogFragment fragment = AlarmVolumeDialogFragment.newInstance(mAlarm.alarmVolume, mAlarm.alert);
            AlarmVolumeDialogFragment.show(getChildFragmentManager(), fragment);
        };

        mBinding.alarmVolumeLayout.setOnClickListener(openVolumeFragment);
    }

    private void bindSpace() {
        if (mBinding.autoSilenceDurationLayout.getVisibility() == GONE
            && mBinding.snoozeDurationLayout.getVisibility() == GONE
            && mBinding.missedAlarmRepeatLimitLayout.getVisibility() == GONE
            && mBinding.crescendoDurationLayout.getVisibility() == GONE
            && mBinding.alarmVolumeLayout.getVisibility() == GONE) {
            mBinding.space.setVisibility(GONE);
            return;
        }

        mBinding.space.setVisibility(VISIBLE);
    }

    private void bindAlarmBackgroundImage() {
        if (!SettingsDAO.isPerAlarmBackgroundImageEnable(mPrefs, mIsSalah)) {
            mBinding.alarmBackgroundImageLayout.setVisibility(GONE);
            return;
        }

        mBinding.alarmBackgroundImageTitle.setTypeface(mGeneralTypeface);
        mBinding.alarmBackgroundImageButton.setTypeface(mGeneralTypeface);

        if (TextUtils.isEmpty(mAlarm.backgroundImage)) {
            mBinding.alarmBackgroundImageButton.setVisibility(GONE);
        } else {
            mBinding.alarmBackgroundImageButton.setVisibility(VISIBLE);
        }

        mBinding.alarmBackgroundImageLayout.setOnClickListener(v -> {
            Events.sendAlarmEvent(R.string.action_set_background_image, R.string.label_salarm);
            FileUtils.selectFile(mImagePickerLauncher, false);
        });

        mBinding.alarmBackgroundImageButton.setOnClickListener(v -> {
            Utils.performHapticFeedback(v, HapticFeedbackConstantsCompat.VIRTUAL_KEY);

            FileUtils.deleteCustomFile(requireContext().getApplicationContext(), mAlarm.backgroundImage, false);
            mAlarm.backgroundImage = DEFAULT_SPECIFIC_ALARM_BACKGROUND_IMAGE;
            bindAlarmBackgroundImage();
            bindBlurIntensity();
            updateFourthGroup();
        });
    }

    private void bindBlurIntensity() {
        final boolean hasGlobalImage = !TextUtils.isEmpty(SettingsDAO.getAlarmBackgroundImage(mPrefs, mIsSalah));
        final boolean hasSpecificImage = !TextUtils.isEmpty(mAlarm.backgroundImage);

        if (SdkUtils.isBeforeAndroid12()
            || !SettingsDAO.isPerAlarmBackgroundImageEnable(mPrefs, mIsSalah)
            || (!hasGlobalImage && !hasSpecificImage)) {
            mBinding.alarmBlurIntensityLayout.setVisibility(GONE);
            return;
        }

        mBinding.alarmBlurIntensityTitle.setTypeface(mGeneralTypeface);
        mBinding.alarmBlurIntensityValue.setTypeface(mGeneralTypeface);

        int blurIntensity = mAlarm.blurIntensity;

        if (blurIntensity == DEFAULT_BLUR_INTENSITY) {
            mBinding.alarmBlurIntensityValue.setText(getString(R.string.label_none));
        } else {
            mBinding.alarmBlurIntensityValue.setText(String.valueOf(blurIntensity));
        }

        Drawable icon = AppCompatResources.getDrawable(requireContext(), blurIntensity == DEFAULT_BLUR_INTENSITY
            ? R.drawable.ic_blur_off
            : blurIntensity < 50
              ? R.drawable.ic_blur_decrease
              : R.drawable.ic_blur_increase
        );

        if (icon != null) {
            mBinding.alarmBlurIntensityTitle.setCompoundDrawablesWithIntrinsicBounds(icon, null, null, null);
        }

        mBinding.alarmBlurIntensityLayout.setVisibility(VISIBLE);

        View.OnClickListener openBlurIntensityFragment = v -> {
            Events.sendAlarmEvent(R.string.action_set_blur_intensity, R.string.label_salarm);

            final BlurIntensityDialogFragment fragment = BlurIntensityDialogFragment.newInstance(mAlarm.blurIntensity);
            BlurIntensityDialogFragment.show(getChildFragmentManager(), fragment);
        };

        mBinding.alarmBlurIntensityLayout.setOnClickListener(openBlurIntensityFragment);
    }

    private void bindDeleteButton() {
        mBinding.deleteButton.setOnClickListener(v -> {
            Utils.performHapticFeedback(v, HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            mIsDeleted = true;
            Events.sendAlarmEvent(R.string.action_delete, R.string.label_salarm);
            mAlarmUpdateHandler.asyncDeleteAlarm(mAlarm);
            dismiss();
        });
    }

    private void bindDuplicateButton() {
        mBinding.duplicateButton.setOnClickListener(v -> {
            Utils.performHapticFeedback(v, HapticFeedbackConstantsCompat.VIRTUAL_KEY);

            Events.sendAlarmEvent(R.string.action_duplicate, R.string.label_salarm);

            if (mAlarmUpdateHandler != null) {
                mAlarmUpdateHandler.asyncDuplicateAlarm(mAlarm);
            }

            dismiss();
        });
    }

    private void bindPreviewButton() {
        mBinding.previewButton.setOnClickListener(v -> {
            Utils.performHapticFeedback(v, HapticFeedbackConstantsCompat.VIRTUAL_KEY);

            Intent previewIntent = new Intent(requireContext(), AlarmDisplayPreviewActivity.class);
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_HOUR, mAlarm.hour);
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_MINUTE, mAlarm.minutes);
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_LABEL, mAlarm.label);
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_RINGTONE, mAlarm.alert);
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_BACKGROUND_IMAGE, mAlarm.backgroundImage);
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_BLUR_INTENSITY, mAlarm.blurIntensity);

            if (RingtoneUtils.RINGTONE_SILENT.equals(mAlarm.alert)) {
                previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_RINGTONE, "");
            } else {
                previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_RINGTONE, mAlarm.alert.toString());
            }

            ThemeUtils.startActivityWithTransition(requireContext(), previewIntent);
        });
    }

    private void bindSaveButton() {
        mBinding.saveButton.setOnClickListener(v -> {
            Utils.performHapticFeedback(v, HapticFeedbackConstantsCompat.VIRTUAL_KEY);

            Events.sendAlarmEvent(R.string.action_save, R.string.label_salarm);

            dismiss();
        });
    }

    // ********************
    // ** HELPER METHODS **
    // ********************

    private void setupFragmentResultListeners() {
        FragmentManager childFragmentManager = getChildFragmentManager();

        childFragmentManager.setFragmentResultListener(MaterialTimePickerDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                int h = bundle.getInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_HOURS);
                int m = bundle.getInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_MINUTES);
                applyTime(h, m, false);
            });

        childFragmentManager.setFragmentResultListener(SpinnerTimePickerDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                int h = bundle.getInt(SpinnerTimePickerDialogFragment.BUNDLE_KEY_HOURS);
                int m = bundle.getInt(SpinnerTimePickerDialogFragment.BUNDLE_KEY_MINUTES);
                applyTime(h, m, false);
            });

        childFragmentManager.setFragmentResultListener(AlarmDelayPickerDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                int h = bundle.getInt(AlarmDelayPickerDialogFragment.BUNDLE_KEY_HOURS);
                int m = bundle.getInt(AlarmDelayPickerDialogFragment.BUNDLE_KEY_MINUTES);
                applyDelay(h, m);
            });

        childFragmentManager.setFragmentResultListener(SpinnerDatePickerDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                int year = bundle.getInt(SpinnerDatePickerDialogFragment.BUNDLE_KEY_YEAR);
                int month = bundle.getInt(SpinnerDatePickerDialogFragment.BUNDLE_KEY_MONTH);
                int day = bundle.getInt(SpinnerDatePickerDialogFragment.BUNDLE_KEY_DAY);

                applyDate(year, month, day);
            });

        childFragmentManager.setFragmentResultListener(LabelDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                mAlarm.label = bundle.getString(LabelDialogFragment.RESULT_LABEL);
                mAlarm.syncByLabel = bundle.getBoolean(LabelDialogFragment.RESULT_SYNC, false);
                bindLabel();
                if (mAlarm != null && mAlarm.relationalRuleId > 0) {
                    final Context appContext = requireContext().getApplicationContext();
                    AppExecutors.getDiskIO().execute(() -> mAlarm.updateAlarm(appContext.getContentResolver()));
                }
            });

        childFragmentManager.setFragmentResultListener(TagSelectionDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                ArrayList<String> tags = bundle.getStringArrayList(TagSelectionDialogFragment.RESULT_TAGS);
                if (tags != null) {
                    mAlarm.tags = tags;
                    bindTags();
                }
            });

        childFragmentManager.setFragmentResultListener(VibrationPatternDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                String selectedPattern = bundle.getString(VibrationPatternDialogFragment.RESULT_PATTERN_KEY);
                if (selectedPattern != null) {
                    mAlarm.vibrationPattern = selectedPattern;
                    bindVibrationPattern();
                }
            });

        childFragmentManager.setFragmentResultListener(AutoSilenceDurationDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                mAlarm.autoSilenceDuration = bundle.getInt(AutoSilenceDurationDialogFragment.AUTO_SILENCE_DURATION_VALUE);
                bindAutoSilenceValue();
                bindMissedAlarmRepeatLimit();
                updateThirdGroup();
            });

        childFragmentManager.setFragmentResultListener(AlarmSnoozeDurationDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                mAlarm.snoozeDuration = bundle.getInt(AlarmSnoozeDurationDialogFragment.ALARM_SNOOZE_DURATION_VALUE);
                bindSnoozeDurationValue();
                bindMissedAlarmRepeatLimit();
                updateThirdGroup();
            });

        childFragmentManager.setFragmentResultListener(AlarmMissedRepeatLimitDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                mAlarm.missedAlarmRepeatLimit = bundle.getInt(AlarmMissedRepeatLimitDialogFragment.RESULT_MISSED_REPEAT_LIMIT);
                bindMissedAlarmRepeatLimit();
            });

        childFragmentManager.setFragmentResultListener(VolumeCrescendoDurationDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                mAlarm.crescendoDuration = bundle.getInt(VolumeCrescendoDurationDialogFragment.VOLUME_CRESCENDO_DURATION_VALUE);
                bindCrescendoDuration();
            });

        childFragmentManager.setFragmentResultListener(AlarmVolumeDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                mAlarm.alarmVolume = bundle.getInt(AlarmVolumeDialogFragment.RESULT_VOLUME_VALUE);
                bindAlarmVolume();
            });

        childFragmentManager.setFragmentResultListener(SalahAlarmDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                long alarmId = bundle.getLong(ARG_ALARM_ID, -1);
                if (alarmId > 0) {
                    final Context appContext = requireContext().getApplicationContext();
                    AppExecutors.getDiskIO().execute(() -> {
                        Alarm reloaded = Alarm.getAlarm(appContext.getContentResolver(), alarmId);
                        if (reloaded != null) {
                            mAlarm = reloaded;
                            if (mOriginalAlarm != null) {
                                mOriginalAlarm.label = reloaded.label;
                            }
                        }
                        AppExecutors.getMainThread().post(this::bindSalahRule);
                    });
                } else {
                    bindSalahRule();
                }
            });

        childFragmentManager.setFragmentResultListener(BlurIntensityDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                mAlarm.blurIntensity = bundle.getInt(BlurIntensityDialogFragment.RESULT_BLUR_INTENSITY_VALUE);
                bindBlurIntensity();
            });

        childFragmentManager.setFragmentResultListener(DismissAfterDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                mAlarm.dismissAfter = bundle.getInt(DismissAfterDialogFragment.DISMISS_AFTER_VALUE);
                bindDismissAfterValue();
            });

        childFragmentManager.setFragmentResultListener(TimezonePickerDialogFragment.REQUEST_KEY, this,
            (requestKey, bundle) -> {
                String tzId = bundle.getString(TimezonePickerDialogFragment.RESULT_TIMEZONE_ID);
                if (tzId != null) {
                    boolean wasLockedToTimezone = mAlarm.isLockedToTimezone();
                    mAlarm.timezoneId = tzId;
                    if (!wasLockedToTimezone) {
                        AlarmUtils.syncInternationalAutoTag(mPrefs, mAlarm);
                    }
                    bindTimezoneLock();
                    bindTags();
                }
            });
    }

    /**
     * Restores the positive button click listener for the Material time picker.
     *
     * <p>This ensures that the time selection callback is not lost and remains
     * functional after a configuration change, such as a screen rotation.</p>
     */
    private void restoreMaterialTimePickerListener() {
        Fragment fragment = getChildFragmentManager().findFragmentByTag(TAG);

        if (fragment instanceof MaterialTimePicker materialTimePicker) {
            materialTimePicker.clearOnPositiveButtonClickListeners();

            materialTimePicker.addOnPositiveButtonClickListener(dialog -> {
                Bundle result = new Bundle();
                result.putInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_HOURS, materialTimePicker.getHour());
                result.putInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_MINUTES, materialTimePicker.getMinute());

                getChildFragmentManager().setFragmentResult(MaterialTimePickerDialogFragment.REQUEST_KEY, result);
            });
        }
    }

    /**
     * Restores the positive button click listener for the single date Material picker.
     *
     * <p>This prevents the dialog's confirmation button from becoming unresponsive
     * if the device is rotated while the picker is open.</p>
     */
    private void restoreMaterialDatePickerListener() {
        Fragment fragment = getChildFragmentManager().findFragmentByTag(DatePickerDialogFragment.TAG_DATE_PICKER);

        if (fragment instanceof MaterialDatePicker) {
            @SuppressWarnings("unchecked")
            MaterialDatePicker<Long> materialDatePicker = (MaterialDatePicker<Long>) fragment;

            materialDatePicker.clearOnPositiveButtonClickListeners();

            materialDatePicker.addOnPositiveButtonClickListener(selection -> {
                Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                calendar.setTimeInMillis(selection);

                applyDate(
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH)
                );
            });
        }
    }

    /**
     * Restores the positive button click listener for the Material date range picker.
     *
     * <p>This guarantees that the selected start and end dates are properly captured
     * and processed, even if a configuration change occurs while the dialog is visible.</p>
     */
    private void restoreMaterialDateRangePickerListener() {
        Fragment fragment = getChildFragmentManager().findFragmentByTag(DatePickerDialogFragment.TAG_DATE_RANGE_PICKER);

        if (fragment instanceof MaterialDatePicker) {
            @SuppressWarnings("unchecked")
            MaterialDatePicker<Pair<Long, Long>> materialDatePicker = (MaterialDatePicker<Pair<Long, Long>>) fragment;

            materialDatePicker.clearOnPositiveButtonClickListeners();

            materialDatePicker.addOnPositiveButtonClickListener(selection -> {
                if (selection.first != null && selection.second != null) {
                    mAlarm.pauseStartDate = selection.first;
                    mAlarm.pauseEndDate = selection.second;
                    bindPauseAlarm();
                }
            });
        }
    }

    private void applyDelay(int hoursToAdd, int minutesToAdd) {
        Calendar alarmTime = Calendar.getInstance();
        alarmTime.add(Calendar.HOUR_OF_DAY, hoursToAdd);
        alarmTime.add(Calendar.MINUTE, minutesToAdd);

        applyTime(alarmTime.get(Calendar.HOUR_OF_DAY), alarmTime.get(Calendar.MINUTE), true);
    }

    private void applyTime(int hour, int minute, boolean isFromDelay) {
        mAlarm.hour = hour;
        mAlarm.minutes = minute;

        if (isFromDelay) {
            mAlarm.daysOfWeek = Weekdays.fromBits(0);
        }

        Calendar currentCalendar = Calendar.getInstance();

        // Necessary when an existing alarm has been created in the past, and it is not enabled.
        // Even if the date is not specified, it is saved in AlarmInstance; we need to make
        // sure that the date is not in the past when changing time, in which case we reset
        // to the current date (an alarm cannot be scheduled in the past).
        // This is due to the change in the code made with commit : 6ac23cf.
        // Fix https://github.com/BlackyHawky/Clock/issues/299
        boolean mustResetDate = mAlarm.isDateInThePast() || (isFromDelay && mAlarm.isSpecifiedDate());

        if (mustResetDate) {
            mAlarm.year = currentCalendar.get(Calendar.YEAR);
            mAlarm.month = currentCalendar.get(Calendar.MONTH);
            mAlarm.day = currentCalendar.get(Calendar.DAY_OF_MONTH);

            bindSelectedDate();
        }

        if (isFromDelay) {
            bindDaysOfWeekButtons();
            bindDeleteOccasionalAlarmAfterUse();
        }

        bindClock();
    }

    private void applyDate(int year, int month, int day) {
        if (mAlarm.daysOfWeek.isRepeating()) {
            mAlarm.daysOfWeek = Weekdays.NONE;
        }

        if (mAlarm.isPauseSet()) {
            mAlarm.pauseStartDate = 0;
            mAlarm.pauseEndDate = 0;
        }

        mAlarm.year = year;
        mAlarm.month = month;
        mAlarm.day = day;

        bindSelectedDate();
        bindDaysOfWeekButtons();
        bindPauseAlarm();
        bindDeleteOccasionalAlarmAfterUse();
    }

    private void updateDaysOfWeekButtonVisuals(MaterialButton dayButton, boolean isSelected) {
        final int backgroundColor = isSelected
            ? MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorTertiary, Color.BLACK)
            : Color.TRANSPARENT;

        final ColorStateList strokeColor = ColorStateList.valueOf(MaterialColors.getColor(requireContext(), isSelected
            ? com.google.android.material.R.attr.colorTertiary
            : com.google.android.material.R.attr.colorOnSurfaceVariant, Color.BLACK)
        );

        final int textColor = MaterialColors.getColor(requireContext(), isSelected
            ? com.google.android.material.R.attr.colorSurfaceContainerLowest
            : com.google.android.material.R.attr.colorOnSurfaceVariant, Color.BLACK);

        dayButton.setBackgroundTintList(ColorStateList.valueOf(backgroundColor));
        dayButton.setStrokeColor(strokeColor);
        dayButton.setTextColor(textColor);
    }

    private void clearSelectedDate(@StringRes int text) {
        mBinding.cancelScheduledAlarm.setVisibility(GONE);
        mBinding.scheduleAlarm.setText(getString(text));
    }

    private void saveAlarmSettings() {
        if (mIsDeleted || mAlarm == null || mOriginalAlarm == null) {
            return;
        }

        boolean timeChanged = mAlarm.hasTimeChanged(mOriginalAlarm);
        boolean minorFieldsChanged = mAlarm.hasMinorFieldsChanged(mOriginalAlarm);
        boolean isNewAlarmCreated = mIsNewAlarm && mAlarm.enabled;

        if (!timeChanged && !minorFieldsChanged) {
            if (isNewAlarmCreated) {
                mAlarmUpdateHandler.asyncUpdateAlarm(mAlarm, true, false);
            }
            return;
        }

        boolean updateWidgets = !Objects.equals(mAlarm.label, mOriginalAlarm.label);
        boolean minorUpdate = !timeChanged;
        boolean popToast = timeChanged || isNewAlarmCreated;

        if (timeChanged) {
            mAlarm.enabled = true;
        }

        AlarmVisualCache.invalidate(mAlarm.id);

        mAlarmUpdateHandler.asyncUpdateAlarm(mAlarm, popToast, minorUpdate);

        if (isAdded()) {
            Bundle result = new Bundle();
            result.putLong(SCROLL_TO_ALARM_ID, mAlarm.id);
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
        }

        if (updateWidgets) {
            Context appContext = requireContext().getApplicationContext();

            if (WidgetDAO.isNextAlarmDisplayedOnDigitalWidget(mPrefs) && WidgetDAO.isNextAlarmTitleDisplayedOnDigitalWidget(mPrefs)) {
                WidgetUtils.updateWidget(appContext, DigitalAppWidgetProvider.class);
            }

            WidgetUtils.updateWidget(appContext, NextAlarmAppWidgetProvider.class);
        }
    }

    private void updateSecondGroup() {
        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mPrefs,
            mBinding.vibrateOnOff,
            mBinding.vibrationPatternLayout,
            mBinding.flashOnOff,
            mBinding.deleteOccasionalAlarmAfterUse
        );
    }

    private void updateThirdGroup() {
        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mPrefs,
            mBinding.autoSilenceDurationLayout,
            mBinding.snoozeDurationLayout,
            mBinding.dismissAfterLayout,
            mBinding.missedAlarmRepeatLimitLayout,
            mBinding.crescendoDurationLayout,
            mBinding.alarmVolumeLayout
        );
    }

    private void updateFourthGroup() {
        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mPrefs,
            mBinding.alarmBackgroundImageLayout,
            mBinding.alarmBlurIntensityLayout
        );
    }

    private void updateAllGroupBackgrounds() {
        if (mBinding == null) return;

        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mPrefs,
            mBinding.scheduleAlarmLayout,
            mBinding.pauseAlarmLayout,
            mBinding.timezoneAlarmLayout
        );

        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mPrefs,
            mBinding.salahRuleDescription,
            mBinding.editLabel,
            mBinding.editTags,
            mBinding.chooseRingtone
        );

        updateSecondGroup();

        updateThirdGroup();

        updateFourthGroup();
    }

    private void nullifyClickListeners(View... views) {
        mBinding.digitalClock.setOnLongClickListener(null);

        for (View view : views) {
            if (view != null) {
                view.setOnClickListener(null);
            }
        }
    }

}
