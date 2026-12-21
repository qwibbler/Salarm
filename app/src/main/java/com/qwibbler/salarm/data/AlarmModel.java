/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.Settings;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.SalarmApplication;
import com.qwibbler.salarm.settings.PreferencesKeys;
import com.qwibbler.salarm.utils.RingtoneUtils;

/**
 * All alarm data will eventually be accessed via this model.
 */
final class AlarmModel {

    private final SharedPreferences mPrefs;

    /**
     * The model from which ringtone data are fetched.
     */
    private final RingtoneModel mRingtoneModel;

    /**
     * The uri of the default ringtone to use for alarms until the user explicitly chooses one.
     */
    private Uri mDefaultAlarmSettingsRingtoneUri;

    /**
     * The uri of the ringtone from settings to play for all alarms.
     */
    private Uri mAlarmRingtoneUriFromSettings;

    AlarmModel(SharedPreferences prefs, RingtoneModel ringtoneModel) {
        mPrefs = prefs;
        mRingtoneModel = ringtoneModel;
    }

    /**
     * @return the uri of the default ringtone to play for all alarms when no user selection exists
     */
    Uri getDefaultAlarmRingtoneUriFromSettings() {
        if (mDefaultAlarmSettingsRingtoneUri == null) {
            mDefaultAlarmSettingsRingtoneUri = Settings.System.DEFAULT_ALARM_ALERT_URI;
        }
        return mDefaultAlarmSettingsRingtoneUri;
    }

    /**
     * @return the uri of the ringtone to play for all alarms
     */
    Uri getAlarmRingtoneUriFromSettings() {
        return getAlarmRingtoneUriFromSettings(false);
    }

    /**
     * @param uri the uri of the ringtone from the settings to play for all alarms
     */
    void setAlarmRingtoneUriFromSettings(Uri uri) {
        SettingsDAO.setAlarmRingtoneUriFromSettings(mPrefs, uri);

        mAlarmRingtoneUriFromSettings = null;
    }

    Uri getAlarmRingtoneUriFromSettings(boolean isSalah) {
        if (isSalah) {
            return SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, getDefaultAlarmRingtoneUriFromSettings(), true);
        }

        if (mAlarmRingtoneUriFromSettings == null) {
            mAlarmRingtoneUriFromSettings = SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, getDefaultAlarmRingtoneUriFromSettings());
        }

        return mAlarmRingtoneUriFromSettings;
    }

    /**
     * @return the title of the ringtone that is played for all alarms
     */
    String getAlarmRingtoneTitle(boolean isSalah) {
        if (isSalah) {
            final String uriString = mPrefs.getString(PreferencesKeys.KEY_SALAH_DEFAULT_ALARM_RINGTONE, null);
            if (uriString == null || "same_as_normal".equals(uriString) || RingtoneUtils.SAME_AS_NORMAL_RINGTONE.toString().equals(uriString)) {
                Uri normalUri = getAlarmRingtoneUriFromSettings(false);
                String normalTitle = mRingtoneModel.getRingtoneTitle(normalUri);
                Context context = SalarmApplication.getAppContext();
                return context.getString(R.string.salah_alarms_setting_auto_summary, normalTitle);
            }
        }
        final Uri uri = isSalah
            ? SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, getDefaultAlarmRingtoneUriFromSettings(), true)
            : getAlarmRingtoneUriFromSettings();
        return mRingtoneModel.getRingtoneTitle(uri);
    }

    void setSalahAlarmRingtoneUriFromSettings(Uri uri) {
        SettingsDAO.setSalahAlarmRingtoneUriFromSettings(mPrefs, uri);
    }

}
