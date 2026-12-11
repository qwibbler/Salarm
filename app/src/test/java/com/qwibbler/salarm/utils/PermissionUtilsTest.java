package com.qwibbler.salarm.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;

import org.junit.Test;

public class PermissionUtilsTest {

    @Test
    public void testLocationPermissionState_None() {
        Context context = mock(Context.class);
        when(context.checkPermission(eq(Manifest.permission.ACCESS_FINE_LOCATION), anyInt(), anyInt()))
                .thenReturn(PackageManager.PERMISSION_DENIED);
        when(context.checkPermission(eq(Manifest.permission.ACCESS_COARSE_LOCATION), anyInt(), anyInt()))
                .thenReturn(PackageManager.PERMISSION_DENIED);

        assertFalse(PermissionUtils.isFineLocationGranted(context));
        assertFalse(PermissionUtils.isCoarseLocationGranted(context));
        assertFalse(PermissionUtils.isLocationPermissionGranted(context));
        assertEquals(PermissionUtils.LocationPermissionState.NONE, PermissionUtils.getLocationPermissionState(context));
    }

    @Test
    public void testLocationPermissionState_CoarseOnly() {
        Context context = mock(Context.class);
        when(context.checkPermission(eq(Manifest.permission.ACCESS_FINE_LOCATION), anyInt(), anyInt()))
                .thenReturn(PackageManager.PERMISSION_DENIED);
        when(context.checkPermission(eq(Manifest.permission.ACCESS_COARSE_LOCATION), anyInt(), anyInt()))
                .thenReturn(PackageManager.PERMISSION_GRANTED);

        assertFalse(PermissionUtils.isFineLocationGranted(context));
        assertTrue(PermissionUtils.isCoarseLocationGranted(context));
        assertTrue(PermissionUtils.isLocationPermissionGranted(context));
        assertEquals(PermissionUtils.LocationPermissionState.COARSE_ONLY, PermissionUtils.getLocationPermissionState(context));
    }

    @Test
    public void testLocationPermissionState_Fine() {
        Context context = mock(Context.class);
        when(context.checkPermission(eq(Manifest.permission.ACCESS_FINE_LOCATION), anyInt(), anyInt()))
                .thenReturn(PackageManager.PERMISSION_GRANTED);
        when(context.checkPermission(eq(Manifest.permission.ACCESS_COARSE_LOCATION), anyInt(), anyInt()))
                .thenReturn(PackageManager.PERMISSION_GRANTED);

        assertTrue(PermissionUtils.isFineLocationGranted(context));
        assertTrue(PermissionUtils.isCoarseLocationGranted(context));
        assertTrue(PermissionUtils.isLocationPermissionGranted(context));
        assertEquals(PermissionUtils.LocationPermissionState.FINE, PermissionUtils.getLocationPermissionState(context));
    }
}
