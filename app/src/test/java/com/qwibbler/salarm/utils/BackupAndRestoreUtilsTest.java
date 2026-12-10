/*
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.qwibbler.salarm.utils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;

import com.qwibbler.salarm.provider.ClockContract.TagLogColumns;

import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class BackupAndRestoreUtilsTest {

    private Context mContext;
    private SharedPreferences mPrefs;
    private ContentResolver mContentResolver;

    @Before
    public void setUp() {
        mContext = mock(Context.class);
        mPrefs = mock(SharedPreferences.class);
        mContentResolver = mock(ContentResolver.class);

        SharedPreferences.Editor editor = mock(SharedPreferences.Editor.class);
        when(mContext.getPackageName()).thenReturn("com.qwibbler.salarm");
        when(mContext.getContentResolver()).thenReturn(mContentResolver);
        when(mPrefs.edit()).thenReturn(editor);
        when(editor.remove(any())).thenReturn(editor);
        when(editor.putBoolean(any(), any(Boolean.class))).thenReturn(editor);
        when(editor.putString(any(), any())).thenReturn(editor);
        when(editor.putInt(any(), any(Integer.class))).thenReturn(editor);
        when(editor.putLong(any(), any(Long.class))).thenReturn(editor);
        when(editor.putStringSet(any(), any())).thenReturn(editor);
        when(mPrefs.getAll()).thenReturn(Collections.emptyMap());
    }

    @Test
    public void testSettingsToJsonStream_QueriesTagLogs() {
        Cursor mockCursor = mock(Cursor.class);
        when(mockCursor.getColumnIndex(TagLogColumns._ID)).thenReturn(0);
        when(mockCursor.getColumnIndex(TagLogColumns.TAG_NAME)).thenReturn(1);
        when(mockCursor.getColumnIndex(TagLogColumns.EVENT_TYPE)).thenReturn(2);
        when(mockCursor.getColumnIndex(TagLogColumns.EVENT_TIME)).thenReturn(3);

        when(mockCursor.moveToNext()).thenReturn(true, false);
        when(mockCursor.getLong(0)).thenReturn(1L);
        when(mockCursor.getString(1)).thenReturn("WorkTag");
        when(mockCursor.getInt(2)).thenReturn(TagLogColumns.EVENT_SWITCHED_ON);
        when(mockCursor.getLong(3)).thenReturn(1600000000000L);

        when(mContentResolver.query(eq(TagLogColumns.CONTENT_URI), any(), any(), any(), any())).thenReturn(mockCursor);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Map<String, Object> settings = new HashMap<>();

        try {
            BackupAndRestoreUtils.settingsToJsonStream(mContext, mPrefs, settings, out);
        } catch (Exception ignored) {
            // Android stub org.json may throw in pure unit test environment without Robolectric
        }

        verify(mContentResolver, atLeastOnce()).query(eq(TagLogColumns.CONTENT_URI), any(), any(), any(), any());
    }
}
