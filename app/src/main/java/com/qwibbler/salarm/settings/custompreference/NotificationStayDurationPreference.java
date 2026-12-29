// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import androidx.preference.DialogPreference;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.data.SettingsDAO;

public class NotificationStayDurationPreference extends DialogPreference {

    public NotificationStayDurationPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPersistent(false);
    }

    public int getNotificationStayDuration() {
        SharedPreferences prefs = getSharedPreferences();
        if (prefs == null) return 0;
        return SettingsDAO.getNotificationStayDuration(prefs);
    }

    public void setNotificationStayDuration(int seconds) {
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null && getKey() != null) {
            prefs.edit().putString(getKey(), String.valueOf(seconds)).apply();
        }
        notifyChanged();
    }

    @Override
    public CharSequence getSummary() {
        int seconds = getNotificationStayDuration();
        if (seconds <= 0) {
            return getContext().getString(R.string.notification_stay_duration_indefinite);
        }
        int m = seconds / 60;
        int s = seconds % 60;

        if (m > 0 && s > 0) {
            String minutesString = getContext().getResources().getQuantityString(R.plurals.minutes, m, m);
            String secondsString = getContext().getResources().getQuantityString(R.plurals.seconds, s, s);
            return String.format("%s %s", minutesString, secondsString);
        } else if (m > 0) {
            return getContext().getResources().getQuantityString(R.plurals.minutes, m, m);
        } else {
            return getContext().getResources().getQuantityString(R.plurals.seconds, s, s);
        }
    }
}
