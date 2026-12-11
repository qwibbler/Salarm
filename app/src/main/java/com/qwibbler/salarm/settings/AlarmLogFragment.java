/*
 * Copyright (C) 2026 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.settings;

import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.media.AudioManager;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.tabs.TabLayout;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.alarms.AlarmDiagnostics;
import com.qwibbler.salarm.base.BaseSettingsScreenFragment;
import com.qwibbler.salarm.dialogfragment.TrackTagSelectionDialogFragment;
import com.qwibbler.salarm.provider.ClockContract.AlarmLogColumns;
import com.qwibbler.salarm.provider.ClockContract.TagLogColumns;
import com.qwibbler.salarm.uicomponents.CollapsingToolbarBaseActivity;
import com.qwibbler.salarm.uicomponents.CustomDialog;
import com.qwibbler.salarm.utils.AlarmUtils;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AlarmLogFragment extends BaseSettingsScreenFragment {

    private LogAdapter mAlarmAdapter;
    private TagLogAdapter mTagAdapter;
    private Spinner mWindowSpinner;
    private TabLayout mTabLayout;
    private View mAlarmLogControls;
    private View mTagLogContainer;
    private RecyclerView mAlarmRecyclerView;
    private RecyclerView mTagRecyclerView;
    private TextView mTagLogEmptyText;

    private long mWindowMillis = 24 * 60 * 60 * 1000L;
    private String mTrackedTag;

    @Override
    protected String getFragmentTitle() {
        return getString(R.string.alarm_log_title);
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        // No-op for this fragment as it doesn't use standard preferences
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getChildFragmentManager().setFragmentResultListener(
            TrackTagSelectionDialogFragment.REQUEST_KEY,
            this,
            (requestKey, bundle) -> {
                String selectedTag = bundle.getString(TrackTagSelectionDialogFragment.RESULT_SELECTED_TAG);
                setTrackedTag(selectedTag);
            }
        );
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_alarm_log, container, false);

        SharedPreferences prefs = getDefaultSharedPreferences(requireContext());
        mTrackedTag = prefs.getString(PreferencesKeys.KEY_TRACKED_TAG, null);

        mAlarmRecyclerView = view.findViewById(R.id.log_recycler_view);
        mAlarmRecyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        mAlarmAdapter = new LogAdapter();
        mAlarmRecyclerView.setAdapter(mAlarmAdapter);

        mTagLogContainer = view.findViewById(R.id.tag_log_container);
        mTagRecyclerView = view.findViewById(R.id.tag_log_recycler_view);
        mTagRecyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        mTagAdapter = new TagLogAdapter();
        mTagRecyclerView.setAdapter(mTagAdapter);

        mTagLogEmptyText = view.findViewById(R.id.tag_log_empty_text);
        mAlarmLogControls = view.findViewById(R.id.alarm_log_controls);
        mWindowSpinner = view.findViewById(R.id.window_spinner);
        Button trackTagButton = view.findViewById(R.id.track_tag_button);
        Button clearTagButton = view.findViewById(R.id.clear_tag_button);
        mTabLayout = view.findViewById(R.id.tab_layout);

        trackTagButton.setOnClickListener(v -> showTrackTagSelectionDialog());
        clearTagButton.setOnClickListener(v -> showClearTagConfirmDialog());
        view.findViewById(R.id.clear_button).setOnClickListener(v -> showClearConfirmDialog());

        setupSpinner();
        setupTabs();

        updateTabVisibility();
        loadLogs();

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        CollapsingToolbarBaseActivity activity = (CollapsingToolbarBaseActivity) requireActivity();
        if (activity.getBaseBinding() != null) {
            activity.getBaseBinding().collapsingToolbar.setTitle(getFragmentTitle());
            activity.getBaseBinding().appBar.setExpanded(true, true);
        }
    }

    private void setupSpinner() {
        String[] options = {
                getString(R.string.alarm_log_window_24h),
                getString(R.string.alarm_log_window_3d),
                getString(R.string.alarm_log_window_7d),
                getString(R.string.alarm_log_window_14d)
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mWindowSpinner.setAdapter(adapter);

        mWindowSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                switch (position) {
                    case 0 -> mWindowMillis = 24 * 60 * 60 * 1000L;
                    case 1 -> mWindowMillis = 3 * 24 * 60 * 60 * 1000L;
                    case 2 -> mWindowMillis = 7 * 24 * 60 * 60 * 1000L;
                    case 3 -> mWindowMillis = 14 * 24 * 60 * 60 * 1000L;
                }
                loadLogs();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void setupTabs() {
        mTabLayout.removeAllTabs();
        mTabLayout.addTab(mTabLayout.newTab().setText(R.string.alarm_log_title));
        mTabLayout.addTab(mTabLayout.newTab().setText(R.string.tag_history_title));

        mTabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                switchTabContent(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void updateTabVisibility() {
        if (mTrackedTag == null || mTrackedTag.trim().isEmpty()) {
            mTabLayout.setVisibility(View.GONE);
            switchTabContent(0);
        } else {
            mTabLayout.setVisibility(View.VISIBLE);
            int selectedTab = mTabLayout.getSelectedTabPosition();
            if (selectedTab < 0) selectedTab = 0;
            switchTabContent(selectedTab);
        }
    }

    private void switchTabContent(int position) {
        if (position == 0) {
            // Alarm History Tab
            mAlarmLogControls.setVisibility(View.VISIBLE);
            mAlarmRecyclerView.setVisibility(View.VISIBLE);
            mTagLogContainer.setVisibility(View.GONE);
            loadLogs();
        } else {
            // Tag History Tab
            mAlarmLogControls.setVisibility(View.GONE);
            mAlarmRecyclerView.setVisibility(View.GONE);
            mTagLogContainer.setVisibility(View.VISIBLE);
            loadTagLogs();
        }
    }

    private void showTrackTagSelectionDialog() {
        TrackTagSelectionDialogFragment dialog = TrackTagSelectionDialogFragment.newInstance(mTrackedTag);
        dialog.show(getChildFragmentManager(), "TrackTagSelectionDialog");
    }

    private void setTrackedTag(@Nullable String tag) {
        mTrackedTag = tag;
        SharedPreferences.Editor editor = getDefaultSharedPreferences(requireContext()).edit();
        if (tag == null || tag.trim().isEmpty()) {
            editor.remove(PreferencesKeys.KEY_TRACKED_TAG);
        } else {
            editor.putString(PreferencesKeys.KEY_TRACKED_TAG, tag);
        }
        editor.apply();

        updateTabVisibility();
    }

    private void showClearConfirmDialog() {
        CustomDialog.create(
                requireContext(),
                null,
                null,
                getString(R.string.warning),
                getString(R.string.alarm_log_clear_confirm),
                null,
                getString(R.string.delete),
                (dialog, which) -> clearLogs(),
                getString(android.R.string.cancel),
                null,
                null,
                null,
                null,
                CustomDialog.SoftInputMode.NONE
        ).show();
    }

    private void showClearTagConfirmDialog() {
        if (mTrackedTag == null) return;
        CustomDialog.create(
                requireContext(),
                null,
                null,
                getString(R.string.warning),
                getString(R.string.clear_tag_history_confirm),
                null,
                getString(R.string.delete),
                (dialog, which) -> clearTagLogs(),
                getString(android.R.string.cancel),
                null,
                null,
                null,
                null,
                CustomDialog.SoftInputMode.NONE
        ).show();
    }

    private void clearLogs() {
        requireContext().getContentResolver().delete(AlarmLogColumns.CONTENT_URI, null, null);
        loadLogs();
    }

    private void clearTagLogs() {
        if (mTrackedTag == null || mTrackedTag.trim().isEmpty()) return;
        String selection = TagLogColumns.TAG_NAME + " = ?";
        String[] selectionArgs = {mTrackedTag.trim()};
        requireContext().getContentResolver().delete(TagLogColumns.CONTENT_URI, selection, selectionArgs);
        loadTagLogs();
    }

    private void loadLogs() {
        long cutoff = System.currentTimeMillis() - mWindowMillis;
        String selection = AlarmLogColumns.EVENT_TIME + " > ?";
        String[] selectionArgs = {String.valueOf(cutoff)};
        String sortOrder = AlarmLogColumns.EVENT_TIME + " DESC";

        List<Object> items = new ArrayList<>();
        Context context = getContext();
        if (context == null) return;

        try (Cursor cursor = context.getContentResolver().query(
                AlarmLogColumns.CONTENT_URI, null, selection, selectionArgs, sortOrder)) {
            if (cursor != null && cursor.moveToFirst()) {
                String lastDay = "";
                do {
                    long eventTime = cursor.getLong(cursor.getColumnIndexOrThrow(AlarmLogColumns.EVENT_TIME));
                    String currentDay = getDayString(eventTime);
                    if (!currentDay.equals(lastDay)) {
                        items.add(new HeaderItem(currentDay));
                        lastDay = currentDay;
                    }
                    items.add(new LogEntry(cursor, context));
                } while (cursor.moveToNext());
            }
        }
        mAlarmAdapter.setItems(items);
    }

    private void loadTagLogs() {
        if (mTrackedTag == null || mTrackedTag.trim().isEmpty()) {
            mTagAdapter.setItems(new ArrayList<>());
            mTagRecyclerView.setVisibility(View.GONE);
            mTagLogEmptyText.setVisibility(View.VISIBLE);
            return;
        }

        Context context = getContext();
        if (context == null) return;

        String selection = TagLogColumns.TAG_NAME + " = ?";
        String[] selectionArgs = {mTrackedTag.trim()};
        String sortOrder = TagLogColumns.EVENT_TIME + " DESC";

        List<TagLogEntry> entries = new ArrayList<>();

        try (Cursor cursor = context.getContentResolver().query(
                TagLogColumns.CONTENT_URI, null, selection, selectionArgs, sortOrder)) {
            if (cursor != null && cursor.moveToFirst()) {
                do {
                    long eventTime = cursor.getLong(cursor.getColumnIndexOrThrow(TagLogColumns.EVENT_TIME));
                    int eventType = cursor.getInt(cursor.getColumnIndexOrThrow(TagLogColumns.EVENT_TYPE));

                    DateFormat df = android.text.format.DateFormat.getMediumDateFormat(context);
                    DateFormat tf = android.text.format.DateFormat.getTimeFormat(context);
                    Date eventDate = new Date(eventTime);
                    String dateTimeStr = df.format(eventDate) + ", " + tf.format(eventDate);

                    String text;
                    int iconRes;
                    if (eventType == TagLogColumns.EVENT_SWITCHED_ON) {
                        text = getString(R.string.tag_switched_on, mTrackedTag.trim(), dateTimeStr);
                        iconRes = R.drawable.ic_check;
                    } else {
                        text = getString(R.string.tag_switched_off, mTrackedTag.trim(), dateTimeStr);
                        iconRes = R.drawable.ic_alarm_off;
                    }

                    entries.add(new TagLogEntry(text, iconRes));
                } while (cursor.moveToNext());
            }
        }

        mTagAdapter.setItems(entries);
        if (entries.isEmpty()) {
            mTagRecyclerView.setVisibility(View.GONE);
            mTagLogEmptyText.setVisibility(View.VISIBLE);
        } else {
            mTagRecyclerView.setVisibility(View.VISIBLE);
            mTagLogEmptyText.setVisibility(View.GONE);
        }
    }

    private String getDayString(long timeMillis) {
        if (DateUtils.isToday(timeMillis)) {
            return getString(R.string.today);
        }
        if (DateUtils.isToday(timeMillis + DateUtils.DAY_IN_MILLIS)) {
            return getString(R.string.yesterday);
        }
        return new SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(new Date(timeMillis));
    }

    private record HeaderItem(String title) {
    }

    private record TagLogEntry(String text, int iconRes) {
    }

    private static Integer getIntOrNull(Cursor cursor, String columnName) {
        int index = cursor.getColumnIndex(columnName);
        if (index != -1 && !cursor.isNull(index)) {
            return cursor.getInt(index);
        }
        return null;
    }

    private static Long getLongOrNull(Cursor cursor, String columnName) {
        int index = cursor.getColumnIndex(columnName);
        if (index != -1 && !cursor.isNull(index)) {
            return cursor.getLong(index);
        }
        return null;
    }

    private static String getStringOrNull(Cursor cursor, String columnName) {
        int index = cursor.getColumnIndex(columnName);
        if (index != -1 && !cursor.isNull(index)) {
            return cursor.getString(index);
        }
        return null;
    }

    private static class LogEntry {
        final long id;
        final String time;
        final String text;
        final int iconRes;

        final Integer alarmVolume;
        final Integer alarmVolumeMax;
        final Integer alarmVolumePercent;
        final Integer ringerMode;
        final Integer dndEnabled;
        final Integer dndAllowsAlarms;
        final Integer triggerReceived;
        final Integer playbackStarted;
        final Long playbackStoppedAt;
        final String playbackError;
        final String playbackStatus;

        final String volumeDetailStr;
        final String ringerDetailStr;
        final String dndDetailStr;
        final String playbackDetailStr;
        final boolean hasDiagnosticData;
        boolean isExpanded = false;

        LogEntry(Cursor cursor, Context context) {
            int idIndex = cursor.getColumnIndex(AlarmLogColumns._ID);
            this.id = idIndex != -1 ? cursor.getLong(idIndex) : -1;

            long eventTime = cursor.getLong(cursor.getColumnIndexOrThrow(AlarmLogColumns.EVENT_TIME));
            this.time = AlarmUtils.getSimpleFormattedTime(context, eventTime);

            String label = cursor.getString(cursor.getColumnIndexOrThrow(AlarmLogColumns.LABEL));
            long firedTime = cursor.getLong(cursor.getColumnIndexOrThrow(AlarmLogColumns.FIRED_TIME));

            int eventType = cursor.getInt(cursor.getColumnIndexOrThrow(AlarmLogColumns.EVENT_TYPE));
            int snoozes = cursor.getInt(cursor.getColumnIndexOrThrow(AlarmLogColumns.SNOOZE_COUNT));
            long extraInfo = cursor.getLong(cursor.getColumnIndexOrThrow(AlarmLogColumns.EXTRA_INFO));

            this.alarmVolume = getIntOrNull(cursor, AlarmLogColumns.ALARM_VOLUME);
            this.alarmVolumeMax = getIntOrNull(cursor, AlarmLogColumns.ALARM_VOLUME_MAX);
            this.alarmVolumePercent = getIntOrNull(cursor, AlarmLogColumns.ALARM_VOLUME_PERCENT);
            this.ringerMode = getIntOrNull(cursor, AlarmLogColumns.RINGER_MODE);
            this.dndEnabled = getIntOrNull(cursor, AlarmLogColumns.DND_ENABLED);
            this.dndAllowsAlarms = getIntOrNull(cursor, AlarmLogColumns.DND_ALLOWS_ALARMS);
            this.triggerReceived = getIntOrNull(cursor, AlarmLogColumns.TRIGGER_RECEIVED);
            this.playbackStarted = getIntOrNull(cursor, AlarmLogColumns.PLAYBACK_STARTED);
            this.playbackStoppedAt = getLongOrNull(cursor, AlarmLogColumns.PLAYBACK_STOPPED_AT);
            this.playbackError = getStringOrNull(cursor, AlarmLogColumns.PLAYBACK_ERROR);
            this.playbackStatus = getStringOrNull(cursor, AlarmLogColumns.PLAYBACK_STATUS);

            this.hasDiagnosticData = (alarmVolume != null || ringerMode != null || dndEnabled != null
                    || playbackStatus != null || playbackStarted != null);

            // Volume detail
            String volLabel = context.getString(R.string.alarm_log_details_volume);
            String vBase;
            if (alarmVolumePercent != null && alarmVolume != null && alarmVolumeMax != null) {
                vBase = volLabel + ": " + alarmVolumePercent + "% (" + alarmVolume + "/" + alarmVolumeMax + ")";
            } else if (alarmVolumePercent != null) {
                vBase = volLabel + ": " + alarmVolumePercent + "%";
            } else {
                vBase = volLabel + ": " + context.getString(R.string.alarm_log_details_unknown);
            }

            if (eventType == AlarmLogColumns.EVENT_FIRED && extraInfo > 0) {
                vBase += " [Crescendo: " + extraInfo + "s]";
            }
            this.volumeDetailStr = vBase;

            // Ringer detail
            String ringerLabel = context.getString(R.string.alarm_log_details_ringer);
            if (ringerMode != null) {
                String modeStr = switch (ringerMode) {
                    case AudioManager.RINGER_MODE_NORMAL -> context.getString(R.string.alarm_log_details_ringer_normal);
                    case AudioManager.RINGER_MODE_VIBRATE -> context.getString(R.string.alarm_log_details_ringer_vibrate);
                    case AudioManager.RINGER_MODE_SILENT -> context.getString(R.string.alarm_log_details_ringer_silent);
                    default -> context.getString(R.string.alarm_log_details_unknown);
                };
                this.ringerDetailStr = ringerLabel + ": " + modeStr;
            } else {
                this.ringerDetailStr = ringerLabel + ": " + context.getString(R.string.alarm_log_details_unknown);
            }

            // DND detail
            String dndLabel = context.getString(R.string.alarm_log_details_dnd);
            if (dndEnabled != null) {
                if (dndEnabled == 1) {
                    if (dndAllowsAlarms != null) {
                        if (dndAllowsAlarms == 1) {
                            this.dndDetailStr = dndLabel + ": " + context.getString(R.string.alarm_log_details_dnd_on_allowed);
                        } else {
                            this.dndDetailStr = dndLabel + ": " + context.getString(R.string.alarm_log_details_dnd_on_blocked);
                        }
                    } else {
                        this.dndDetailStr = dndLabel + ": " + context.getString(R.string.alarm_log_details_dnd_on);
                    }
                } else {
                    this.dndDetailStr = dndLabel + ": " + context.getString(R.string.alarm_log_details_dnd_off);
                }
            } else {
                this.dndDetailStr = dndLabel + ": " + context.getString(R.string.alarm_log_details_unknown);
            }

            // Playback detail
            String pbLabel = context.getString(R.string.alarm_log_details_playback);
            if (playbackStatus != null) {
                String pbStr = switch (playbackStatus.toUpperCase(Locale.US)) {
                    case AlarmDiagnostics.STATUS_PLAYED -> context.getString(R.string.alarm_log_details_playback_played);
                    case AlarmDiagnostics.STATUS_FAILED -> {
                        String fStr = context.getString(R.string.alarm_log_details_playback_failed);
                        if (playbackError != null && !playbackError.isEmpty()) {
                            fStr += " (" + playbackError + ")";
                        }
                        yield fStr;
                    }
                    case AlarmDiagnostics.STATUS_NOT_STARTED -> context.getString(R.string.alarm_log_details_playback_not_started);
                    default -> context.getString(R.string.alarm_log_details_playback_unknown);
                };
                this.playbackDetailStr = pbLabel + ": " + pbStr;
            } else if (playbackStarted != null) {
                this.playbackDetailStr = pbLabel + ": " + (playbackStarted == 1
                        ? context.getString(R.string.alarm_log_details_playback_played)
                        : context.getString(R.string.alarm_log_details_playback_not_started));
            } else {
                this.playbackDetailStr = pbLabel + ": " + context.getString(R.string.alarm_log_details_playback_unknown);
            }

            String eventStr;
            int icon;
            switch (eventType) {
                case AlarmLogColumns.EVENT_FIRED -> {
                    eventStr = context.getString(R.string.alarm_log_fired);
                    icon = R.drawable.ic_tab_alarm_static;
                }
                case AlarmLogColumns.EVENT_SNOOZED -> {
                    if (extraInfo > 0) {
                        String untilTime = AlarmUtils.getSimpleFormattedTime(context, extraInfo);
                        eventStr = context.getString(R.string.alarm_log_snoozed_until, untilTime);
                    } else {
                        eventStr = context.getString(R.string.alarm_log_snoozed);
                    }
                    icon = R.drawable.ic_snooze;
                }
                case AlarmLogColumns.EVENT_MISSED -> {
                    eventStr = context.getString(R.string.alarm_log_missed);
                    icon = R.drawable.ic_error;
                }
                case AlarmLogColumns.EVENT_TIMED_OUT -> {
                    eventStr = context.getString(R.string.alarm_log_timed_out);
                    icon = R.drawable.ic_hourglass_bottom;
                }
                case AlarmLogColumns.EVENT_DISMISSED -> {
                    eventStr = context.getString(R.string.alarm_log_dismissed);
                    icon = R.drawable.ic_alarm_off;
                }
                default -> {
                    eventStr = "Unknown event";
                    icon = R.drawable.ic_tab_alarm_static;
                }
            }

            if ((eventType == AlarmLogColumns.EVENT_DISMISSED || eventType == AlarmLogColumns.EVENT_MISSED || eventType == AlarmLogColumns.EVENT_TIMED_OUT) && snoozes > 0) {
                eventStr = context.getString(R.string.alarm_log_snoozed_count, snoozes) + ", " + eventStr;
            }

            String alarmName;
            if (label == null || label.isEmpty()) {
                String originalTime = AlarmUtils.getSimpleFormattedTime(context, firedTime);
                alarmName = context.getString(R.string.default_label) + " (" + originalTime + ")";
            } else {
                alarmName = context.getString(R.string.default_label) + " (" + label + ")";
            }

            if (eventStr.startsWith(context.getString(R.string.default_label))) {
                this.text = eventStr.replaceFirst(context.getString(R.string.default_label), alarmName);
            } else {
                this.text = alarmName + " - " + eventStr;
            }
            this.iconRes = icon;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;

            LogEntry logEntry = (LogEntry) o;

            if (id != logEntry.id) return false;
            if (iconRes != logEntry.iconRes) return false;
            if (!time.equals(logEntry.time)) return false;
            return text.equals(logEntry.text);
        }

        @Override
        public int hashCode() {
            int result = (int) (id ^ (id >>> 32));
            result = 31 * result + time.hashCode();
            result = 31 * result + text.hashCode();
            result = 31 * result + iconRes;
            return result;
        }
    }

    private static class LogAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_HEADER = 0;
        private static final int TYPE_ENTRY = 1;
        private final List<Object> mItems = new ArrayList<>();

        void setItems(final List<Object> items) {
            final List<Object> oldItems = new ArrayList<>(mItems);
            mItems.clear();
            mItems.addAll(items);
            DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return oldItems.size();
                }

                @Override
                public int getNewListSize() {
                    return mItems.size();
                }

                @Override
                public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    return oldItems.get(oldItemPosition).equals(mItems.get(newItemPosition));
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    return oldItems.get(oldItemPosition).equals(mItems.get(newItemPosition));
                }
            }).dispatchUpdatesTo(this);
        }

        @Override
        public int getItemViewType(int position) {
            return (mItems.get(position) instanceof HeaderItem) ? TYPE_HEADER : TYPE_ENTRY;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (viewType == TYPE_HEADER) {
                View view = inflater.inflate(android.R.layout.simple_list_item_1, parent, false);
                return new HeaderViewHolder(view);
            } else {
                View view = inflater.inflate(R.layout.item_alarm_log, parent, false);
                return new LogViewHolder(view);
            }
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Object item = mItems.get(position);
            if (holder instanceof HeaderViewHolder headerHolder) {
                headerHolder.title.setText(((HeaderItem) item).title);
                headerHolder.title.setTextSize(14);
                headerHolder.title.setPadding(0, 16, 0, 8);
                headerHolder.title.setAlpha(0.7f);
            } else if (holder instanceof LogViewHolder logHolder) {
                LogEntry entry = (LogEntry) item;
                logHolder.time.setText(entry.time);
                logHolder.text.setText(entry.text);
                logHolder.icon.setImageResource(entry.iconRes);

                if (entry.hasDiagnosticData) {
                    logHolder.detailVolume.setText(entry.volumeDetailStr);
                    logHolder.detailRinger.setText(entry.ringerDetailStr);
                    logHolder.detailDnd.setText(entry.dndDetailStr);
                    logHolder.detailPlayback.setText(entry.playbackDetailStr);
                    logHolder.detailRinger.setVisibility(View.VISIBLE);
                    logHolder.detailDnd.setVisibility(View.VISIBLE);
                    logHolder.detailPlayback.setVisibility(View.VISIBLE);
                } else {
                    logHolder.detailVolume.setText(R.string.alarm_log_details_no_diagnostics);
                    logHolder.detailRinger.setVisibility(View.GONE);
                    logHolder.detailDnd.setVisibility(View.GONE);
                    logHolder.detailPlayback.setVisibility(View.GONE);
                }

                logHolder.detailsContainer.setVisibility(entry.isExpanded ? View.VISIBLE : View.GONE);
                logHolder.expandChevron.setRotation(entry.isExpanded ? 180f : 0f);

                logHolder.itemView.setOnClickListener(v -> {
                    entry.isExpanded = !entry.isExpanded;
                    notifyItemChanged(position);
                });
            }
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }
    }

    private static class TagLogAdapter extends RecyclerView.Adapter<LogViewHolder> {
        private final List<TagLogEntry> mItems = new ArrayList<>();

        void setItems(final List<TagLogEntry> items) {
            final List<TagLogEntry> oldItems = new ArrayList<>(mItems);
            mItems.clear();
            if (items != null) {
                mItems.addAll(items);
            }
            DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return oldItems.size();
                }

                @Override
                public int getNewListSize() {
                    return mItems.size();
                }

                @Override
                public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    return oldItems.get(oldItemPosition).equals(mItems.get(newItemPosition));
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    return oldItems.get(oldItemPosition).equals(mItems.get(newItemPosition));
                }
            }).dispatchUpdatesTo(this);
        }

        @NonNull
        @Override
        public LogViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_alarm_log, parent, false);
            return new LogViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull LogViewHolder holder, int position) {
            TagLogEntry entry = mItems.get(position);
            holder.time.setVisibility(View.GONE);
            holder.text.setText(entry.text);
            holder.icon.setImageResource(entry.iconRes);
            if (holder.expandChevron != null) holder.expandChevron.setVisibility(View.GONE);
            if (holder.detailsContainer != null) holder.detailsContainer.setVisibility(View.GONE);
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }
    }

    private static class HeaderViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        HeaderViewHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(android.R.id.text1);
        }
    }

    private static class LogViewHolder extends RecyclerView.ViewHolder {
        final TextView time;
        final TextView text;
        final ImageView icon;
        final ImageView expandChevron;
        final View detailsContainer;
        final TextView detailVolume;
        final TextView detailRinger;
        final TextView detailDnd;
        final TextView detailPlayback;

        LogViewHolder(View itemView) {
            super(itemView);
            time = itemView.findViewById(R.id.log_item_time);
            text = itemView.findViewById(R.id.log_item_text);
            icon = itemView.findViewById(R.id.log_item_icon);
            expandChevron = itemView.findViewById(R.id.log_item_expand_chevron);
            detailsContainer = itemView.findViewById(R.id.log_item_details_container);
            detailVolume = itemView.findViewById(R.id.log_item_detail_volume);
            detailRinger = itemView.findViewById(R.id.log_item_detail_ringer);
            detailDnd = itemView.findViewById(R.id.log_item_detail_dnd);
            detailPlayback = itemView.findViewById(R.id.log_item_detail_playback);
        }
    }
}
