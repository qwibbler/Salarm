/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.settings;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_TAB_TO_DISPLAY_INTEGER;
import static com.qwibbler.salarm.settings.PreferencesKeys.*;
import static com.qwibbler.salarm.utils.NotificationUtils.EXTRA_UPDATE_ALARM_NOTIFICATIONS;
import static com.qwibbler.salarm.utils.WidgetUtils.EXTRA_UPDATE_WIDGETS;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.service.quicksettings.TileService;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;

import com.qwibbler.salarm.SalarmActivity;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.base.BaseSettingsScreenFragment;

import com.qwibbler.salarm.data.DataModel;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.provider.Alarm;
import com.qwibbler.salarm.salah.Masjid;
import com.qwibbler.salarm.salah.SalahAlarmSyncManager;
import com.qwibbler.salarm.salah.SalahDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;
import com.qwibbler.salarm.tiles.AlarmTileService;
import com.qwibbler.salarm.tiles.StopwatchTileService;
import com.qwibbler.salarm.tiles.TimerTileService;
import com.qwibbler.salarm.uicomponents.CollapsingToolbarBaseActivity;
import com.qwibbler.salarm.uicomponents.CustomDialog;
import com.qwibbler.salarm.uicomponents.toast.CustomToast;
import com.qwibbler.salarm.uidata.UiDataModel;
import com.qwibbler.salarm.utils.BackupAndRestoreUtils;
import com.qwibbler.salarm.utils.FileUtils;
import com.qwibbler.salarm.utils.LogUtils;
import com.qwibbler.salarm.utils.NotificationUtils;
import com.qwibbler.salarm.utils.PermissionUtils;
import com.qwibbler.salarm.utils.SdkUtils;
import com.qwibbler.salarm.utils.ThemeUtils;
import com.qwibbler.salarm.utils.Utils;

import org.json.JSONException;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Date;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Application settings
 */
public final class SettingsActivity extends CollapsingToolbarBaseActivity {

    public static final String KEY_SHOW_SALAH_SETTINGS = "show_salah_settings";
    private static final String KEY_APPBAR_EXPANDED = "key_appbar_expanded";
    private boolean mIsAppBarExpanded = true;

    @Override
    protected String getActivityTitle() {
        // Already defined in the fragment.
        return null;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mBaseBinding.appBar.addOnOffsetChangedListener((appBarLayout, verticalOffset) -> {
            // verticalOffset == 0 when extended, negative when collapsed
            mIsAppBarExpanded = (verticalOffset == 0);
        });

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                .replace(R.id.content_frame, new SettingsFragment())
                .disallowAddToBackStack()
                .commit();
        }
    }

    @Override
    protected void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);

        if (savedInstanceState != null && savedInstanceState.containsKey(KEY_APPBAR_EXPANDED)) {
            final boolean shouldExpand = savedInstanceState.getBoolean(KEY_APPBAR_EXPANDED);
            mBaseBinding.appBar.setExpanded(shouldExpand, false);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_APPBAR_EXPANDED, mIsAppBarExpanded);
    }

    public static class SettingsFragment extends BaseSettingsScreenFragment implements Preference.OnPreferenceClickListener {

        private static final String BACKUP_JSON_FILE_NAME = "settings.json";

        private static final String KEY_SHOW_BACKUP_RESTORE_DIALOG = "show_backup_restore_dialog";

        private boolean mShowBackupRestoreDialog = false;

        Preference mInterfaceCustomizationPref;
        Preference mClockSettingsPref;
        Preference mAlarmSettingsPref;
        Preference mNotificationSettingsPref;
        Preference mTimerSettingsPref;
        Preference mStopwatchSettingsPref;
        Preference mSalahSettingsPref;
        Preference mSalahAlarmSettingsPref;
        Preference mScreensaverSettings;
        Preference mWidgetsSettings;
        Preference mPermissionsManagement;
        Preference mPermissionMessage;
        Preference mBackupRestorePref;
        Preference mAlarmLogPref;

        private AlertDialog mRestartDialog;

        /**
         * Callback for getting the backup result.
         */
        private final ActivityResultLauncher<Intent> backupToFile = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), (result) -> {
                if (result.getResultCode() != RESULT_OK) {
                    return;
                }

                Intent intent = result.getData();
                final Uri uri = intent == null ? null : intent.getData();
                if (uri == null) {
                    return;
                }

                final Context appContext = requireContext().getApplicationContext();

                AppExecutors.getDiskIO().execute(() -> {
                    try {
                        backupPreferences(appContext, uri);

                        AppExecutors.getMainThread().post(() -> CustomToast.show(appContext, R.string.toast_message_for_backup));
                    } catch (Exception e) {
                        LogUtils.e("Error during backup", e);

                        AppExecutors.getMainThread().post(() -> CustomToast.show(appContext, R.string.toast_message_backup_error));
                    }
                });
            });

        /**
         * Callback for getting the restoration result.
         */
        private final ActivityResultLauncher<Intent> restoreFromFile = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), (result) -> {
                if (result.getResultCode() != RESULT_OK) {
                    return;
                }

                Intent intent = result.getData();
                final Uri uri = intent == null ? null : intent.getData();
                if (uri == null) {
                    return;
                }

                final Context appContext = requireContext().getApplicationContext();

                BackupAndRestoreUtils.isRestoringBackupOrIsResettingApp = true;

                AppExecutors.getDiskIO().execute(() -> {
                    try {
                        wipeCustomMediaBeforeRestore(appContext);

                        restorePreferences(appContext, uri);

                        AppExecutors.getMainThread().post(() -> {
                            applySettingsAfterRestore(appContext);

                            BackupAndRestoreUtils.appNeedsRestart = true;

                            if (isAdded() && getActivity() != null && !getActivity().isFinishing()) {
                                mRestartDialog = restartAppDialog(appContext, false);
                                mRestartDialog.show();
                            } else {
                                // If the user has left the screen, clear the notifications and force a restart without the dialog.
                                NotificationUtils.clearAllNotifications(appContext);

                                Utils.applyAppLanguage(appContext, false);

                                Intent restartIntent = new Intent(appContext, SalarmActivity.class);
                                restartIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                restartIntent.putExtra(EXTRA_UPDATE_WIDGETS, true);
                                restartIntent.putExtra(EXTRA_UPDATE_ALARM_NOTIFICATIONS, true);

                                appContext.startActivity(restartIntent);
                                Runtime.getRuntime().exit(0);
                            }
                        });
                    } catch (Exception e) {
                        LogUtils.e("Error reading the restore file", e);

                        AppExecutors.getMainThread().post(() -> {
                            BackupAndRestoreUtils.isRestoringBackupOrIsResettingApp = false;

                            CustomToast.show(appContext, R.string.toast_message_restore_error);
                        });
                    }
                });
            });

        @Override
        protected String getFragmentTitle() {
            return getString(Utils.getStringResByBuildType(
                R.string.settings, R.string.setting_debug_title, R.string.setting_nightly_title));
        }

        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);

            addPreferencesFromResource(R.xml.settings);

            mInterfaceCustomizationPref = findPreference(KEY_INTERFACE_CUSTOMIZATION);
            mClockSettingsPref = findPreference(KEY_CLOCK_SETTINGS);
            mAlarmSettingsPref = findPreference(KEY_ALARM_SETTINGS);
            mNotificationSettingsPref = findPreference(KEY_NOTIFICATION_SETTINGS);
            mTimerSettingsPref = findPreference(KEY_TIMER_SETTINGS);
            mStopwatchSettingsPref = findPreference(KEY_STOPWATCH_SETTINGS);
            mSalahSettingsPref = findPreference(KEY_SALAH_SETTINGS);
            mSalahAlarmSettingsPref = findPreference(KEY_SALAH_ALARM_SETTINGS);
            mScreensaverSettings = findPreference(KEY_SCREENSAVER_SETTINGS);
            mWidgetsSettings = findPreference(KEY_WIDGETS_SETTINGS);
            mPermissionsManagement = findPreference(KEY_PERMISSIONS_MANAGEMENT);
            mPermissionMessage = findPreference(KEY_PERMISSION_MESSAGE);
            mBackupRestorePref = findPreference(KEY_BACKUP_RESTORE_PREFERENCES);
            mAlarmLogPref = findPreference(KEY_ALARM_LOG);

            if (savedInstanceState != null) {
                mShowBackupRestoreDialog = savedInstanceState.getBoolean(KEY_SHOW_BACKUP_RESTORE_DIALOG, false);
            }

            setupPreferences();

            updateSettingsVisibility();

            requireActivity().getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {
                    ThemeUtils.finishActivityWithTransition(requireActivity());
                }
            });
        }

        @Override
        public void onSaveInstanceState(@NonNull Bundle outState) {
            super.onSaveInstanceState(outState);

            outState.putBoolean(KEY_SHOW_BACKUP_RESTORE_DIALOG, mShowBackupRestoreDialog);
        }

        @Override
        public void onResume() {
            super.onResume();

            if (requireActivity().getIntent().getBooleanExtra(KEY_SHOW_SALAH_SETTINGS, false)) {
                requireActivity().getIntent().removeExtra(KEY_SHOW_SALAH_SETTINGS);
                animateAndShowFragment(new SalahSettingsFragment());
            }

            if (BackupAndRestoreUtils.appNeedsRestart && (mRestartDialog == null || !mRestartDialog.isShowing())) {
                mRestartDialog = restartAppDialog(requireContext().getApplicationContext(), false);
                mRestartDialog.show();
            } else if (mShowBackupRestoreDialog && (mActiveDialog == null || !mActiveDialog.isShowing())) {
                showBackupRestoreDialog();
            }

            updateSettingsVisibility();

            displayWarningIfEssentialPermissionAreNotGranted();
        }

        @Override
        public void onDestroyView() {
            if (mRestartDialog != null && mRestartDialog.isShowing()) {
                mRestartDialog.dismiss();
                mRestartDialog = null;
            }

            super.onDestroyView();
        }

        @Override
        public void onDestroy() {
            nullifyPreferenceListeners(mInterfaceCustomizationPref, mClockSettingsPref, mAlarmSettingsPref, mNotificationSettingsPref,
                mTimerSettingsPref, mStopwatchSettingsPref, mScreensaverSettings, mWidgetsSettings, mPermissionsManagement,
                mPermissionMessage, mBackupRestorePref);

            nullifyAllPrefs();

            super.onDestroy();
        }

        @Override
        public boolean onPreferenceClick(@NonNull Preference pref) {
            switch (pref.getKey()) {
                case KEY_INTERFACE_CUSTOMIZATION -> animateAndShowFragment(new InterfaceCustomizationFragment());

                case KEY_CLOCK_SETTINGS -> animateAndShowFragment(new ClockSettingsFragment());

                case KEY_ALARM_SETTINGS -> animateAndShowFragment(new AlarmSettingsFragment());

                case KEY_NOTIFICATION_SETTINGS -> animateAndShowFragment(new NotificationSettingsFragment());

                case KEY_TIMER_SETTINGS -> animateAndShowFragment(new TimerSettingsFragment());

                case KEY_STOPWATCH_SETTINGS -> animateAndShowFragment(new StopwatchSettingsFragment());

                case KEY_SALAH_SETTINGS -> animateAndShowFragment(new SalahSettingsFragment());

                case KEY_SALAH_ALARM_SETTINGS -> animateAndShowFragment(new SalahAlarmSettingsFragment());

                case KEY_SCREENSAVER_SETTINGS -> animateAndShowFragment(new ScreensaverSettingsActivity.ScreensaverSettingsFragment());

                case KEY_WIDGETS_SETTINGS -> animateAndShowFragment(new WidgetSettingsFragment());

                case KEY_PERMISSION_MESSAGE, KEY_PERMISSIONS_MANAGEMENT ->
                    animateAndShowFragment(new PermissionsManagementActivity.PermissionsManagementFragment());

                case KEY_BACKUP_RESTORE_PREFERENCES -> showBackupRestoreDialog();

                case KEY_ALARM_LOG -> animateAndShowFragment(new AlarmLogFragment());
            }

            return true;
        }

        private void setupPreferences() {
            mPermissionMessage.setVisible(PermissionUtils.areEssentialPermissionsNotGranted(requireContext()));

            mInterfaceCustomizationPref.setOnPreferenceClickListener(this);

            mClockSettingsPref.setOnPreferenceClickListener(this);

            mAlarmSettingsPref.setOnPreferenceClickListener(this);

            if (mNotificationSettingsPref != null) {
                mNotificationSettingsPref.setOnPreferenceClickListener(this);
            }

            mTimerSettingsPref.setOnPreferenceClickListener(this);

            mStopwatchSettingsPref.setOnPreferenceClickListener(this);

            mSalahSettingsPref.setOnPreferenceClickListener(this);

            mSalahAlarmSettingsPref.setOnPreferenceClickListener(this);

            mScreensaverSettings.setOnPreferenceClickListener(this);

            mWidgetsSettings.setOnPreferenceClickListener(this);

            mPermissionsManagement.setOnPreferenceClickListener(this);

            mBackupRestorePref.setOnPreferenceClickListener(this);

            if (mAlarmLogPref != null) {
                mAlarmLogPref.setOnPreferenceClickListener(this);
            }
        }

        private void updateSettingsVisibility() {
            mClockSettingsPref.setVisible(SettingsDAO.isClockTabVisible(mPrefs));
            mAlarmSettingsPref.setVisible(SettingsDAO.isAlarmTabVisible(mPrefs));
            mTimerSettingsPref.setVisible(SettingsDAO.isTimerTabVisible(mPrefs));
            mStopwatchSettingsPref.setVisible(SettingsDAO.isStopwatchTabVisible(mPrefs));
        }

        private void displayWarningIfEssentialPermissionAreNotGranted() {
            if (PermissionUtils.areEssentialPermissionsNotGranted(requireContext())) {
                mPermissionMessage.setVisible(true);
                final SpannableStringBuilder builderPermissionMessage = new SpannableStringBuilder();
                final String messagePermission = requireContext().getString(R.string.settings_permission_message);
                final Spannable spannableMessagePermission = new SpannableString(messagePermission);
                spannableMessagePermission.setSpan(new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.colorAlert)),
                    0, messagePermission.length(), 0);
                spannableMessagePermission.setSpan(new StyleSpan(Typeface.BOLD), 0, messagePermission.length(), 0);
                builderPermissionMessage.append(spannableMessagePermission);
                mPermissionMessage.setTitle(builderPermissionMessage);
                mPermissionMessage.setOnPreferenceClickListener(this);
            } else {
                mPermissionMessage.setVisible(false);
            }
        }

        private void showBackupRestoreDialog() {
            mShowBackupRestoreDialog = true;

            mActiveDialog = CustomDialog.create(
                requireContext(),
                null,
                AppCompatResources.getDrawable(requireContext(), R.drawable.ic_backup_restore),
                getString(R.string.backup_restore_title),
                getString(R.string.backup_restore_dialog_message),
                null,
                getString(android.R.string.cancel),
                null,
                getString(R.string.backup_button_title),
                (d, w) -> {
                    String currentDateAndTime = DateFormat.format("yyyy_MM_dd_HH-mm-ss", new Date()).toString();
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_TITLE, requireContext().getString(R.string.app_label)
                            + "_backup_" + currentDateAndTime + ".zip")
                        .setType("application/zip");
                    backupToFile.launch(intent);
                },
                getString(R.string.restore_button_title),
                (d, w) -> {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/zip");
                    restoreFromFile.launch(intent);
                },
                (alertDialog -> alertDialog.setOnDismissListener(d -> mShowBackupRestoreDialog = false)),
                CustomDialog.SoftInputMode.NONE
            );

            mActiveDialog.show();
        }

        private void backupPreferences(Context context, Uri uri) throws IOException, JSONException {
            try (OutputStream outputStream = context.getContentResolver().openOutputStream(uri);
                 ZipOutputStream zipOutputStream = new ZipOutputStream(outputStream)) {
                // The JSON file that contains all the settings
                ZipEntry jsonEntry = new ZipEntry(BACKUP_JSON_FILE_NAME);
                zipOutputStream.putNextEntry(jsonEntry);

                BackupAndRestoreUtils.settingsToJsonStream(context, mPrefs, mPrefs.getAll(), zipOutputStream);

                zipOutputStream.closeEntry();

                // Other files for the general font, alarm font, alarm background image, etc
                appendFileToZip(zipOutputStream, mPrefs.getString(KEY_GENERAL_FONT, null));
                appendFileToZip(zipOutputStream, mPrefs.getString(KEY_ALARM_FONT, null));
                appendFileToZip(zipOutputStream, mPrefs.getString(KEY_ALARM_BACKGROUND_IMAGE, null));
                appendFileToZip(zipOutputStream, mPrefs.getString(KEY_TIMER_DURATION_FONT, null));
                appendFileToZip(zipOutputStream, mPrefs.getString(KEY_TIMER_BACKGROUND_IMAGE, null));
                appendFileToZip(zipOutputStream, mPrefs.getString(KEY_SW_FONT, null));
                appendFileToZip(zipOutputStream, mPrefs.getString(KEY_DIGITAL_CLOCK_FONT, null));
                appendFileToZip(zipOutputStream, mPrefs.getString(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT, null));
                appendFileToZip(zipOutputStream, mPrefs.getString(KEY_SCREENSAVER_BACKGROUND_IMAGE, null));

                List<Alarm> alarms = Alarm.getAlarms(context.getContentResolver(), null);
                for (Alarm alarm : alarms) {
                    if (!TextUtils.isEmpty(alarm.backgroundImage)) {
                        appendFileToZip(zipOutputStream, alarm.backgroundImage);
                    }
                }

                try {
                    List<Masjid> masjids = SalahDatabase.getDatabase(context).masjidDao().getAll();
                    for (Masjid masjid : masjids) {
                        if (!TextUtils.isEmpty(masjid.iconUri)) {
                            try {
                                String path = Uri.parse(masjid.iconUri).getPath();
                                if (!TextUtils.isEmpty(path)) {
                                    appendFileToZip(zipOutputStream, path);
                                }
                            } catch (Exception e) {
                                LogUtils.e("Error appending masjid icon to zip", e);
                            }
                        }
                    }
                } catch (Exception e) {
                    LogUtils.e("Error querying masjids during backup", e);
                }

                try {
                    SalahDatabase.closeDatabase();
                } catch (Exception e) {
                    LogUtils.e("Error closing salah database before backup", e);
                }
                File salahDbFile = context.getDatabasePath("salah_database");
                if (salahDbFile.exists()) {
                    appendFileToZip(zipOutputStream, salahDbFile.getAbsolutePath());
                }
            }
        }

        private void appendFileToZip(ZipOutputStream zipOutputStream, String filePath) throws IOException {
            if (filePath == null) {
                return;
            }

            File file = new File(filePath);
            if (!file.exists()) {
                return;
            }

            ZipEntry zipEntry = new ZipEntry(file.getName());
            zipOutputStream.putNextEntry(zipEntry);

            try (FileInputStream fileInputStream = new FileInputStream(file)) {
                byte[] buffer = new byte[4096];
                int length;
                while ((length = fileInputStream.read(buffer)) > 0) {
                    zipOutputStream.write(buffer, 0, length);
                }
            }

            zipOutputStream.closeEntry();
        }

        @SuppressLint("ApplySharedPref")
        private void wipeCustomMediaBeforeRestore(Context context) {
            SharedPreferences.Editor editor = mPrefs.edit();
            editor.remove(KEY_GENERAL_FONT);
            editor.remove(KEY_ALARM_FONT);
            editor.remove(KEY_ALARM_BACKGROUND_IMAGE);
            editor.remove(KEY_TIMER_DURATION_FONT);
            editor.remove(KEY_TIMER_BACKGROUND_IMAGE);
            editor.remove(KEY_SW_FONT);
            editor.remove(KEY_DIGITAL_CLOCK_FONT);
            editor.remove(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT);
            editor.remove(KEY_SCREENSAVER_BACKGROUND_IMAGE);
            editor.commit();

            FileUtils.wipeAllCustomFiles(context);
        }

        private void restorePreferences(Context context, Uri uri) throws IOException, JSONException {
            try (InputStream inputStream = context.getContentResolver().openInputStream(uri);
                 ZipInputStream zipInputStream = new ZipInputStream(inputStream)) {

                ZipEntry zipEntry;

                while ((zipEntry = zipInputStream.getNextEntry()) != null) {
                    if (zipEntry.getName().equals(BACKUP_JSON_FILE_NAME)) {
                        BackupAndRestoreUtils.readJson(context, mPrefs, zipInputStream);
                    } else if (zipEntry.getName().equals("salah_database")) {
                        restoreSalahDatabase(context, zipInputStream);
                    } else {
                        restoreFileFromZip(context, zipInputStream, zipEntry.getName());
                    }

                    zipInputStream.closeEntry();
                }
            }

            // Update masjid icon URIs to point to the restored files location
            try {
                SalahDatabase db = SalahDatabase.getDatabase(context);
                List<Masjid> masjids = db.masjidDao().getAll();
                File iconDir = new File(Utils.getSafeStorageContext(context).getFilesDir(), "masjid_icons");
                for (Masjid masjid : masjids) {
                    if (!TextUtils.isEmpty(masjid.iconUri)) {
                        try {
                            String fileName = new File(Uri.parse(masjid.iconUri).getPath()).getName();
                            File restoredFile = new File(iconDir, fileName);
                            if (restoredFile.exists()) {
                                masjid.iconUri = Uri.fromFile(restoredFile).toString();
                                db.masjidDao().update(masjid);
                            }
                        } catch (Exception e) {
                            LogUtils.e("Error updating restored masjid icon URI", e);
                        }
                    }
                }
            } catch (Exception e) {
                LogUtils.e("Error updating masjid icon URIs after restore", e);
            }
        }

        private void restoreSalahDatabase(Context context, InputStream inputStream) throws IOException {
            SalahDatabase.closeDatabase();
            File dbFile = context.getDatabasePath("salah_database");
            File shmFile = context.getDatabasePath("salah_database-shm");
            File walFile = context.getDatabasePath("salah_database-wal");
            if (dbFile.exists()) {
                boolean ignored = dbFile.delete();
            }
            if (shmFile.exists()) {
                boolean ignored = shmFile.delete();
            }
            if (walFile.exists()) {
                boolean ignored = walFile.delete();
            }
            File parentDir = dbFile.getParentFile();
            if (parentDir != null) {
                boolean ignored = parentDir.mkdirs();
            }

            try (FileOutputStream fos = new FileOutputStream(dbFile)) {
                byte[] buffer = new byte[4096];
                int length;
                while ((length = inputStream.read(buffer)) > 0) {
                    fos.write(buffer, 0, length);
                }
            }

            SalahAlarmSyncManager.recalculateAllActiveRules(context);
        }

        private void restoreFileFromZip(Context context, ZipInputStream zipInputStream, String fileName) throws IOException {

            final Context safeContext = Utils.getSafeStorageContext(context);
            File outputFile;
            if (fileName.startsWith("masjid_icon_")) {
                File iconDir = new File(safeContext.getFilesDir(), "masjid_icons");
                if (!iconDir.exists()) {
                    boolean ignored = iconDir.mkdirs();
                }
                outputFile = new File(iconDir, fileName);
            } else {
                outputFile = new File(safeContext.getFilesDir(), fileName);
            }

            try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                byte[] buffer = new byte[4096];
                int length;
                while ((length = zipInputStream.read(buffer)) > 0) {
                    fos.write(buffer, 0, length);
                }
            }

            final String prefKey = FileUtils.getCustomFilePrefKey(fileName);

            if (prefKey != null) {
                String oldFilePath = mPrefs.getString(prefKey, null);

                if (oldFilePath != null && !oldFilePath.equals(outputFile.getAbsolutePath())) {
                    FileUtils.clearFile(oldFilePath);
                }

                mPrefs.edit().putString(prefKey, outputFile.getAbsolutePath()).apply();
            }
        }

        private void applySettingsAfterRestore(Context context) {
            // Required to update the timer list.
            DataModel.getDataModel().loadTimers();

            // Required to update the tab to display.
            final int tabToDisplay = SettingsDAO.getTabToDisplay(mPrefs);
            if (tabToDisplay != DEFAULT_TAB_TO_DISPLAY_INTEGER) {
                UiDataModel.getUiDataModel().setSelectedTab(UiDataModel.Tab.values()[tabToDisplay]);
            }



            // Required to update the tiles
            if (SdkUtils.isAtLeastAndroid7()) {
                TileService.requestListeningState(context, new ComponentName(context, AlarmTileService.class));
                TileService.requestListeningState(context, new ComponentName(context, TimerTileService.class));
                TileService.requestListeningState(context, new ComponentName(context, StopwatchTileService.class));
            }
        }

        private void nullifyAllPrefs() {
            mInterfaceCustomizationPref = null;
            mClockSettingsPref = null;
            mAlarmSettingsPref = null;
            mNotificationSettingsPref = null;
            mTimerSettingsPref = null;
            mStopwatchSettingsPref = null;
            mSalahSettingsPref = null;
            mSalahAlarmSettingsPref = null;
            mScreensaverSettings = null;
            mWidgetsSettings = null;
            mPermissionsManagement = null;
            mPermissionMessage = null;
            mBackupRestorePref = null;
        }
    }

}
