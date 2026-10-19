// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_CAMERA_PERMISSION;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_DND_PERMISSION;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_ENABLE_FOREGROUND_SERVICE;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_FULL_SCREEN_NOTIFICATION_PERMISSION;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_IGNORE_BATTERY_OPTIMIZATIONS;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_INTERNET_ACCESS_ALLOWED;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_LOCATION_PERMISSION;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_NOTIFICATION_PERMISSION;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_SHOW_LOCKSCREEN_PERMISSION;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.databinding.SettingsPreferencePermissionBinding;
import com.qwibbler.salarm.uicomponents.CustomDialog;
import com.qwibbler.salarm.utils.PermissionUtils;
import com.qwibbler.salarm.utils.ThemeUtils;

public class PermissionsManagementPreference extends Preference {

    private final Typeface mRegularTypeface;
    private SettingsPreferencePermissionBinding mBinding;
    private AlertDialog mActiveDialog = null;

    public PermissionsManagementPreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);

        mRegularTypeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(getDefaultSharedPreferences(context)));
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        if (holder.itemView.isInEditMode()) {
            // Skip logic during Android Studio preview
            return;
        }

        super.onBindViewHolder(holder);

        mBinding = SettingsPreferencePermissionBinding.bind(holder.itemView);

        mBinding.requirementTitle.setTypeface(mRegularTypeface);
        mBinding.requirementAdvice.setTypeface(mRegularTypeface);
        mBinding.statusTitle.setTypeface(mRegularTypeface);
        mBinding.statusState.setTypeface(mRegularTypeface);

        // Requirement advice and color
        int recommendationTextRes;
        boolean alertColor = false;

        if (isCameraPermissionPreference()) {
            recommendationTextRes = R.string.permission_not_recommended;
        } else if (isDndPermissionPreference() || isInternetAccessPreference()) {
            recommendationTextRes = R.string.permission_optional;
        } else if (isEnableForegroundServicePreference()) {
            recommendationTextRes = R.string.permission_conditional;
        } else {
            recommendationTextRes = R.string.permission_highly_recommended;
            alertColor = true;
        }

        mBinding.requirementAdvice.setText(getContext().getString(recommendationTextRes));
        if (alertColor) {
            mBinding.requirementAdvice.setTextColor(ContextCompat.getColor(getContext(), R.color.colorAlert));
        } else {
            mBinding.requirementAdvice.setTextColor(mBinding.requirementTitle.getTextColors());
        }

        if (isShowLockScreenPermissionPreference()) {
            mBinding.statusTitle.setText(getContext().getString(R.string.permission_info_title));
            mBinding.statusState.setVisibility(GONE);
        } else {
            mBinding.statusTitle.setText(getContext().getString(R.string.permission_status_title));

            if (isIgnoreBatteryOptimizationsPreference()) {
                setStatusText(PermissionUtils.isIgnoringBatteryOptimizations(getContext()));
            } else if (isNotificationPermissionPreference()) {
                setStatusText(PermissionUtils.areNotificationsEnabled(getContext()));
            } else if (isFullScreenNotificationPermissionPreference()) {
                setStatusText(PermissionUtils.areFullScreenNotificationsEnabled(getContext()));
            } else if (isLocationPermissionPreference()) {
                setStatusText(PermissionUtils.isLocationPermissionGranted(getContext()));
            } else if (isCameraPermissionPreference()) {
                setStatusText(PermissionUtils.isCameraPermissionGranted(getContext()));
            } else if (isDndPermissionPreference()) {
                setStatusText(PermissionUtils.isDndPermissionGranted(getContext()));
            } else if (isInternetAccessPreference()) {
                setStatusText(getDefaultSharedPreferences(getContext()).getBoolean(KEY_INTERNET_ACCESS_ALLOWED, false));
            } else if (isEnableForegroundServicePreference()) {
                setStatusText(getDefaultSharedPreferences(getContext()).getBoolean(KEY_ENABLE_FOREGROUND_SERVICE, false));
            }

            mBinding.statusState.setVisibility(VISIBLE);
        }

        mBinding.detailsButton.setOnClickListener(v -> displayPermissionDetailsDialog());
    }

    @Override
    protected Parcelable onSaveInstanceState() {
        final Parcelable superState = super.onSaveInstanceState();

        if (mActiveDialog == null || !mActiveDialog.isShowing()) {
            return superState;
        }

        final SavedState myState = new SavedState(superState);
        myState.isDialogShowing = true;
        return myState;
    }

    @Override
    protected void onRestoreInstanceState(Parcelable state) {
        if (state == null || !state.getClass().equals(SavedState.class)) {
            super.onRestoreInstanceState(state);
            return;
        }

        SavedState myState = (SavedState) state;
        super.onRestoreInstanceState(myState.getSuperState());

        if (myState.isDialogShowing) {
            displayPermissionDetailsDialog();
        }
    }

    @Override
    public void onDetached() {
        if (mActiveDialog != null && mActiveDialog.isShowing()) {
            mActiveDialog.dismiss();
            mActiveDialog = null;
        }
        super.onDetached();
    }

    /**
     * Sets the permission status text.
     */
    public void setStatusText(boolean isGranted) {
        if (isGranted) {
            mBinding.statusState.setText(getContext().getString(R.string.permission_granted));
            mBinding.statusState.setTextColor(ContextCompat.getColor(getContext(), R.color.colorGranted));
        } else {
            mBinding.statusState.setText(getContext().getString(R.string.permission_denied));
            mBinding.statusState.setTextColor(ContextCompat.getColor(getContext(), R.color.colorAlert));
        }
    }

    /**
     * @return {@code true} if the current preference is related to the battery optimizations;
     * {@code false} otherwise.
     */
    private boolean isIgnoreBatteryOptimizationsPreference() {
        return getKey().equals(KEY_IGNORE_BATTERY_OPTIMIZATIONS);
    }

    /**
     * @return {@code true} if the current preference is related to the notification permission;
     * {@code false} otherwise.
     */
    private boolean isNotificationPermissionPreference() {
        return getKey().equals(KEY_NOTIFICATION_PERMISSION);
    }

    /**
     * @return {@code true} if the current preference is related to the full screen notification
     * permission; {@code false} otherwise.
     */
    private boolean isFullScreenNotificationPermissionPreference() {
        return getKey().equals(KEY_FULL_SCREEN_NOTIFICATION_PERMISSION);
    }

    /**
     * @return {@code true} if the current preference is related to the location permission;
     * {@code false} otherwise.
     */
    private boolean isLocationPermissionPreference() {
        return getKey().equals(KEY_LOCATION_PERMISSION);
    }

    /**
     * @return {@code true} if the current preference is related to the camera permission;
     * {@code false} otherwise.
     */
    private boolean isCameraPermissionPreference() {
        return getKey().equals(KEY_CAMERA_PERMISSION);
    }

    /**
     * @return {@code true} if the current preference is related to the DND permission;
     * {@code false} otherwise.
     */
    private boolean isDndPermissionPreference() {
        return getKey().equals(KEY_DND_PERMISSION);
    }

    /**
     * @return {@code true} if the current preference is related to the internet access setting;
     * {@code false} otherwise.
     */
    private boolean isInternetAccessPreference() {
        return getKey().equals(KEY_INTERNET_ACCESS_ALLOWED);
    }

    /**
     * @return {@code true} if the current preference is related to the foreground service setting;
     * {@code false} otherwise.
     */
    private boolean isEnableForegroundServicePreference() {
        return getKey().equals(KEY_ENABLE_FOREGROUND_SERVICE);
    }

    /**
     * @return {@code true} if the current preference is related to the "Show lockscreen" permission
     * for MIUI devices; {@code false} otherwise.
     */
    private boolean isShowLockScreenPermissionPreference() {
        return getKey().equals(KEY_SHOW_LOCKSCREEN_PERMISSION);
    }

    /**
     * Display dialog when user wants to read the permission details.
     */
    private void displayPermissionDetailsDialog() {
        int iconId;
        int titleId;
        int messageId;

        if (isIgnoreBatteryOptimizationsPreference()) {
            iconId = R.drawable.ic_battery_settings;
            titleId = R.string.ignore_battery_optimizations_dialog_title;
            messageId = R.string.ignore_battery_optimizations_dialog_text;
        } else if (isNotificationPermissionPreference()) {
            iconId = R.drawable.ic_notifications;
            titleId = R.string.notifications_dialog_title;
            messageId = R.string.notifications_dialog_text;
        } else if (isFullScreenNotificationPermissionPreference()) {
            iconId = R.drawable.ic_fullscreen;
            titleId = R.string.FSN_dialog_title;
            messageId = R.string.FSN_dialog_text;
        } else if (isLocationPermissionPreference()) {
            iconId = R.drawable.ic_search;
            titleId = R.string.location_dialog_title;
            messageId = R.string.location_dialog_text;
        } else if (isCameraPermissionPreference()) {
            iconId = R.drawable.ic_qr_code;
            titleId = R.string.camera_dialog_title;
            messageId = R.string.camera_dialog_text;
        } else if (isDndPermissionPreference()) {
            iconId = R.drawable.ic_notifications;
            titleId = R.string.dnd_dialog_title;
            messageId = R.string.dnd_dialog_text;
        } else if (isInternetAccessPreference()) {
            iconId = R.drawable.ic_search;
            titleId = R.string.internet_access_title;
            messageId = R.string.internet_access_summary;
        } else if (isEnableForegroundServicePreference()) {
            iconId = R.drawable.ic_notifications;
            titleId = R.string.foreground_service_title;
            messageId = R.string.foreground_service_dialog_message;
        } else {
            iconId = R.drawable.ic_screen_lock;
            titleId = R.string.show_lockscreen_dialog_title;
            messageId = R.string.show_lockscreen_dialog_text;
        }

        mActiveDialog = CustomDialog.create(
            getContext(),
            null,
            AppCompatResources.getDrawable(getContext(), iconId),
            getContext().getString(titleId),
            getContext().getString(messageId),
            null,
            getContext().getString(R.string.dialog_close),
            null,
            null,
            null,
            null,
            null,
            null,
            CustomDialog.SoftInputMode.NONE
        );

        mActiveDialog.show();
    }

    public void refreshState() {
        notifyChanged();
    }

    private static class SavedState extends BaseSavedState {
        public static final Creator<SavedState> CREATOR =
            new Creator<>() {
                @Override
                public SavedState[] newArray(int size) {
                    return new SavedState[size];
                }

                @Override
                public SavedState createFromParcel(Parcel source) {
                    return new SavedState(source);
                }
            };
        boolean isDialogShowing;

        public SavedState(Parcelable superState) {
            super(superState);
        }

        public SavedState(Parcel source) {
            super(source);

            isDialogShowing = source.readInt() == 1;
        }

        @Override
        public void writeToParcel(Parcel dest, int flags) {
            super.writeToParcel(dest, flags);

            dest.writeInt(isDialogShowing ? 1 : 0);
        }
    }

}
