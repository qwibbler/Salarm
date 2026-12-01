/*
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.provider;

import android.content.ContentValues;
import android.content.Context;

import com.qwibbler.salarm.provider.ClockContract.TagLogColumns;
import com.qwibbler.salarm.utils.LogUtils;

public class TagHistoryManager {

    /**
     * Records a tag toggle event when a tag is toggled via the toggle-all button.
     */
    public static void recordTagToggleEvent(Context context, String tag, boolean enabled) {
        if (context == null || tag == null || tag.trim().isEmpty()) return;
        Context appContext = context.getApplicationContext();
        String normalizedTag = tag.trim();
        int eventType = enabled ? TagLogColumns.EVENT_SWITCHED_ON : TagLogColumns.EVENT_SWITCHED_OFF;

        ContentValues values = new ContentValues();
        values.put(TagLogColumns.TAG_NAME, normalizedTag);
        values.put(TagLogColumns.EVENT_TYPE, eventType);
        values.put(TagLogColumns.EVENT_TIME, System.currentTimeMillis());

        try {
            appContext.getContentResolver().insert(TagLogColumns.CONTENT_URI, values);
        } catch (Exception e) {
            LogUtils.e("Error recording tag toggle event", e);
        }
    }
}
