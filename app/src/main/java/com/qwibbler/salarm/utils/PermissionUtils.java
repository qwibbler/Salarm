// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.utils;

import static android.Manifest.permission.ACCESS_COARSE_LOCATION;
import static android.Manifest.permission.ACCESS_FINE_LOCATION;
import static android.Manifest.permission.CAMERA;
import static android.Manifest.permission.POST_NOTIFICATIONS;

import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.PowerManager;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

public class PermissionUtils {

    public enum LocationPermissionState {
        NONE,
        COARSE_ONLY,
        FINE
    }

    private static final String PERMISSION_POWER_OFF_ALARM = "org.codeaurora.permission.POWER_OFF_ALARM";

    /**
     * @return {@code true} when Ignore Battery Optimizations permission is granted;
     * {@code false} otherwise.
     */
    public static boolean isIgnoringBatteryOptimizations(Context context) {
        final PowerManager powerManager = context.getApplicationContext().getSystemService(PowerManager.class);
        return powerManager.isIgnoringBatteryOptimizations(context.getPackageName());
    }

    /**
     * @return {@code true} when Notifications permission is granted; {@code false} otherwise.
     */
    public static boolean areNotificationsEnabled(Context context) {
        if (SdkUtils.isAtLeastAndroid13()) {
            return ContextCompat.checkSelfPermission(context, POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        } else {
            return NotificationManagerCompat.from(context).areNotificationsEnabled();
        }
    }

    /**
     * @return {@code true} when Full Screen Notifications permission is granted for Android 14+;
     * {@code false} otherwise.
     */
    public static boolean areFullScreenNotificationsEnabled(Context context) {
        if (SdkUtils.isAtLeastAndroid14()) {
            final NotificationManager notificationManager = context.getApplicationContext().getSystemService(NotificationManager.class);
            return notificationManager.canUseFullScreenIntent();
        }

        return false;
    }

    /**
     * @return {@code true} when Fine Location permission is granted; {@code false} otherwise.
     */
    public static boolean isFineLocationGranted(Context context) {
        return ContextCompat.checkSelfPermission(context, ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * @return {@code true} when Coarse Location permission is granted; {@code false} otherwise.
     */
    public static boolean isCoarseLocationGranted(Context context) {
        return ContextCompat.checkSelfPermission(context, ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * @return {@code true} when any location permission (Coarse or Fine) is granted; {@code false} otherwise.
     */
    public static boolean isLocationPermissionGranted(Context context) {
        return isCoarseLocationGranted(context) || isFineLocationGranted(context);
    }

    /**
     * @return the detailed {@link LocationPermissionState} (NONE, COARSE_ONLY, or FINE).
     */
    public static LocationPermissionState getLocationPermissionState(Context context) {
        if (isFineLocationGranted(context)) {
            return LocationPermissionState.FINE;
        } else if (isCoarseLocationGranted(context)) {
            return LocationPermissionState.COARSE_ONLY;
        } else {
            return LocationPermissionState.NONE;
        }
    }

    /**
     * @return {@code true} when Camera permission is granted; {@code false} otherwise.
     */
    public static boolean isCameraPermissionGranted(Context context) {
        return ContextCompat.checkSelfPermission(context, CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * @return {@code true} when DND (Notification Policy Access) permission is granted; {@code false} otherwise.
     */
    public static boolean isDndPermissionGranted(Context context) {
        final NotificationManager notificationManager = context.getApplicationContext().getSystemService(NotificationManager.class);
        return notificationManager != null && notificationManager.isNotificationPolicyAccessGranted();
    }

    /**
     * @return {@code true} when essential permissions are not granted; {@code false} otherwise.
     */
    public static boolean areEssentialPermissionsNotGranted(Context context) {
        return !isIgnoringBatteryOptimizations(context)
            || !areNotificationsEnabled(context)
            || SdkUtils.isAtLeastAndroid14() && !areFullScreenNotificationsEnabled(context);
    }

    /**
     * Grant or revoke Power-off alarm permission (available only on specific devices).
     */
    public static void grantPowerOffAlarmPermission(FragmentActivity activity) {
        int powerOffAlarmCode = 1001;

        if (activity.checkSelfPermission(PERMISSION_POWER_OFF_ALARM) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{PERMISSION_POWER_OFF_ALARM}, powerOffAlarmCode);
        }
    }

}
