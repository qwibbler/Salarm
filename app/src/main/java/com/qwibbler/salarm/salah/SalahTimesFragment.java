package com.qwibbler.salarm.salah;

import static com.qwibbler.salarm.uidata.UiDataModel.Tab.SALAH;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.batoulapps.adhan.CalculationMethod;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.SalarmApplication;
import com.qwibbler.salarm.base.SalarmFragment;
import com.qwibbler.salarm.salah.timesheet.SalahTimesheetDialogFragment;
import com.qwibbler.salarm.settings.PreferencesDefaultValues;
import com.qwibbler.salarm.settings.PreferencesKeys;
import com.qwibbler.salarm.utils.ThemeUtils;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public class SalahTimesFragment extends SalarmFragment {

    private final Calendar mSelectedDate = Calendar.getInstance();
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private TextView mCountdownText;
    private TextView mLocalTimeText;
    private SalahAdapter mSalahAdapter;
    private TextView mSelectedDateText;
    private TextView mLocationInfoText;
    private TextView mTimezoneInfoText;
    private TextView mTimezoneWarningText;
    private final SharedPreferences.OnSharedPreferenceChangeListener mPreferenceListener = (prefs, key) -> {
        if (PreferencesKeys.KEY_SALAH_CITY_NAME.equals(key) || PreferencesKeys.KEY_SALAH_LATITUDE.equals(key)) {
            updateUI();
        }
    };
    private final Runnable mUpdateRunnable = new Runnable() {
        @Override
        public void run() {
            updateUI();
            mHandler.postDelayed(this, 60000);
        }
    };
    public SalahTimesFragment() {
        super(SALAH);
    }

    private static boolean isSameDay(Calendar cal1, Calendar cal2) {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }

    private void updateTimezone() {
        Context context = getContext();
        if (context == null) return;
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
        String tzId = prefs.getString(PreferencesKeys.KEY_SALAH_DISPLAY_TIMEZONE, TimeZone.getDefault().getID());
        TimeZone tz = TimeZone.getTimeZone(tzId);
        mSelectedDate.setTimeZone(tz);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.salah_times_fragment, container, false);
        mCountdownText = view.findViewById(R.id.salah_countdown);
        mLocalTimeText = view.findViewById(R.id.salah_local_time);
        RecyclerView recyclerView = view.findViewById(R.id.salah_list);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        mSalahAdapter = new SalahAdapter();
        recyclerView.setAdapter(mSalahAdapter);

        mSelectedDateText = view.findViewById(R.id.selected_date_text);
        mLocationInfoText = view.findViewById(R.id.location_info_text);
        mTimezoneInfoText = view.findViewById(R.id.timezone_info_text);
        mTimezoneWarningText = view.findViewById(R.id.salah_timezone_warning);

        view.findViewById(R.id.prev_date_button).setOnClickListener(v -> changeDate(-1));
        view.findViewById(R.id.next_date_button).setOnClickListener(v -> changeDate(1));
        view.findViewById(R.id.date_picker_trigger).setOnClickListener(v -> showDatePicker());
        view.findViewById(R.id.salah_settings_button).setOnClickListener(v -> showSettingsDialog());

        setupHeaderSwipe(view.findViewById(R.id.date_navigation_header));

        return view;
    }

    private void setupHeaderSwipe(View header) {
        GestureDetector gestureDetector = new GestureDetector(getContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(@Nullable MotionEvent e1, @NonNull MotionEvent e2, float velocityX, float velocityY) {
                if (Math.abs(velocityX) > Math.abs(velocityY)) {
                    if (velocityX > 0) {
                        changeDate(-1);
                    } else {
                        changeDate(1);
                    }
                    return true;
                }
                return false;
            }
        });
        header.setOnTouchListener((v, event) -> {
            if (gestureDetector.onTouchEvent(event)) {
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_UP) {
                v.performClick();
            }
            return true;
        });
    }

    private void changeDate(int days) {
        mSelectedDate.add(Calendar.DAY_OF_YEAR, days);
        updateUI();
    }

    private void showDatePicker() {
        MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.date_picker_dialog_title)
            .setSelection(mSelectedDate.getTimeInMillis())
            .build();
        datePicker.addOnPositiveButtonClickListener(selection -> {
            mSelectedDate.setTimeInMillis(selection);
            updateUI();
        });
        datePicker.show(getParentFragmentManager(), "SALAH_DATE_PICKER");
    }

    private void showSettingsDialog() {
        SalahSettingsDialog dialog = new SalahSettingsDialog();
        dialog.setOnSettingsChangedListener(this::updateUI);
        dialog.show(getParentFragmentManager(), "SALAH_SETTINGS_DIALOG");
    }

    private void showTimesheetDialog() {
        SalahTimesheetDialogFragment dialog = new SalahTimesheetDialogFragment();
        dialog.show(getParentFragmentManager(), "SALAH_TIMESHEET_DIALOG");
    }

    @Override
    public void setMenuVisibility(boolean menuVisible) {
        super.setMenuVisibility(menuVisible);
        if (menuVisible) {
            updateUI();
        } else if (isAdded()) {
            revertToDefaultState();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(requireContext());
        prefs.registerOnSharedPreferenceChangeListener(mPreferenceListener);
        updateUI();
        mHandler.post(mUpdateRunnable);
    }

    @Override
    public void onPause() {
        super.onPause();
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(requireContext());
        prefs.unregisterOnSharedPreferenceChangeListener(mPreferenceListener);

        revertToDefaultState();

        mHandler.removeCallbacks(mUpdateRunnable);
    }

    private void revertToDefaultState() {
        Context context = getContext();
        if (context == null) return;

        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
        // Revert temporary view overrides when leaving the page
        prefs.edit()
            .remove(PreferencesKeys.KEY_SALAH_VIEW_LATITUDE)
            .remove(PreferencesKeys.KEY_SALAH_VIEW_LONGITUDE)
            .remove(PreferencesKeys.KEY_SALAH_VIEW_CITY_NAME)
            .remove(PreferencesKeys.KEY_SALAH_DISPLAY_TIMEZONE)
            .apply();
        mSelectedDate.setTimeInMillis(System.currentTimeMillis());
    }

    private void updateUI() {
        Context context = getContext();
        if (context == null) return;

        updateTimezone();
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);

        // Use local VIEW overrides if present, otherwise fall back to global settings
        String latStr = prefs.getString(PreferencesKeys.KEY_SALAH_VIEW_LATITUDE,
            prefs.getString(PreferencesKeys.KEY_SALAH_LATITUDE, "0.0"));
        String lonStr = prefs.getString(PreferencesKeys.KEY_SALAH_VIEW_LONGITUDE,
            prefs.getString(PreferencesKeys.KEY_SALAH_LONGITUDE, "0.0"));

        double lat, lon;
        try {
            lat = Double.parseDouble(latStr);
            lon = Double.parseDouble(lonStr);
        } catch (NumberFormatException e) {
            lat = 0.0;
            lon = 0.0;
        }

        String methodStr = prefs.getString(PreferencesKeys.KEY_SALAH_CALC_METHOD, CalculationMethod.MUSLIM_WORLD_LEAGUE.name());
        CalculationMethod method;
        try {
            method = CalculationMethod.valueOf(methodStr);
        } catch (IllegalArgumentException e) {
            method = CalculationMethod.MUSLIM_WORLD_LEAGUE;
        }

        SalahCalculator.SalahTimes salahTimes = SalahCalculator.calculateAllSalahTimes(context, mSelectedDate.getTime(), lat, lon, method);

        boolean showBothAsr = prefs.getBoolean(PreferencesKeys.KEY_SALAH_SHOW_BOTH_ASR, PreferencesDefaultValues.DEFAULT_SALAH_SHOW_BOTH_ASR)
            && prefs.getBoolean(PreferencesKeys.KEY_SALAH_SHOW_BOTH_ASR_IN_SALAH_TIMES, PreferencesDefaultValues.DEFAULT_SALAH_SHOW_BOTH_ASR_IN_SALAH_TIMES);
        boolean showTahajjud = prefs.getBoolean(PreferencesKeys.KEY_SALAH_SEE_TAHAJJUD_EVENT, PreferencesDefaultValues.DEFAULT_SALAH_SEE_TAHAJJUD_EVENT);
        String madhab = prefs.getString(PreferencesKeys.KEY_SALAH_MADHAB, "HANAFI");

        List<PrayerItem> items = new ArrayList<>();
        if (showTahajjud && salahTimes.tahajjud != null) {
            items.add(new PrayerItem(context.getString(R.string.tahajjud_label), salahTimes.tahajjud));
        }
        items.add(new PrayerItem(context.getString(R.string.fajr_label), salahTimes.fajr));
        items.add(new PrayerItem(context.getString(R.string.sunrise_label), salahTimes.sunrise));
        items.add(new PrayerItem(context.getString(R.string.dhuhr_label), salahTimes.dhuhr));

        if (showBothAsr) {
            items.add(new PrayerItem(context.getString(R.string.asr_shafii_label), salahTimes.asrShafi));
            items.add(new PrayerItem(context.getString(R.string.asr_hanafi_label), salahTimes.asrHanafi));
        } else {
            Date asrTime = "HANAFI".equals(madhab) ? salahTimes.asrHanafi : salahTimes.asrShafi;
            items.add(new PrayerItem(context.getString(R.string.asr_label), asrTime));
        }

        items.add(new PrayerItem(context.getString(R.string.maghrib_label), salahTimes.maghrib));
        items.add(new PrayerItem(context.getString(R.string.isha_label), salahTimes.isha));

        Collections.sort(items, (o1, o2) -> o1.time.compareTo(o2.time));

        mSalahAdapter.setItems(items);

        // Countdown always uses TODAY and GLOBAL settings
        updateCountdown();
        updateDateHeader();
        updateFooter();
    }

    private void updateDateHeader() {
        Context context = getContext();
        if (context == null) return;
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
        String tzId = prefs.getString(PreferencesKeys.KEY_SALAH_DISPLAY_TIMEZONE, TimeZone.getDefault().getID());
        TimeZone tz = TimeZone.getTimeZone(tzId);

        Calendar today = Calendar.getInstance(tz);
        String label;
        if (isSameDay(mSelectedDate, today)) {
            label = getString(R.string.salarm_today_prefix) + " " + formatDateLabel(mSelectedDate);
        } else {
            Calendar yesterday = Calendar.getInstance(tz);
            yesterday.add(Calendar.DAY_OF_YEAR, -1);
            if (isSameDay(mSelectedDate, yesterday)) {
                label = getString(R.string.salarm_yesterday_prefix) + " " + formatDateLabel(mSelectedDate);
            } else {
                Calendar tomorrow = Calendar.getInstance(tz);
                tomorrow.add(Calendar.DAY_OF_YEAR, 1);
                if (isSameDay(mSelectedDate, tomorrow)) {
                    label = getString(R.string.salarm_tomorrow_prefix) + " " + formatDateLabel(mSelectedDate);
                } else {
                    SimpleDateFormat sdf = new SimpleDateFormat(getString(R.string.salarm_full_date_format), Locale.getDefault());
                    sdf.setTimeZone(tz);
                    label = sdf.format(mSelectedDate.getTime());
                }
            }
        }
        mSelectedDateText.setText(label);
    }

    private String formatDateLabel(Calendar date) {
        return new SimpleDateFormat(getString(R.string.salarm_short_date_format), Locale.getDefault()).format(date.getTime());
    }

    private void updateFooter() {
        Context context = getContext();
        if (context == null) return;
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);

        String cityName = prefs.getString(PreferencesKeys.KEY_SALAH_VIEW_CITY_NAME,
            prefs.getString(PreferencesKeys.KEY_SALAH_CITY_NAME, context.getString(R.string.salarm_unknown_location)));

        SalahLocationManager.LocationMode mode = SalahLocationManager.getLocationMode(context);
        boolean isOverride = prefs.contains(PreferencesKeys.KEY_SALAH_VIEW_CITY_NAME);

        String tzId = prefs.getString(PreferencesKeys.KEY_SALAH_DISPLAY_TIMEZONE, TimeZone.getDefault().getID());
        TimeZone tz = TimeZone.getTimeZone(tzId);
        String tzName = tz.getDisplayName(false, TimeZone.SHORT);

        mLocationInfoText.setText(String.format("%s (%s%s)", cityName, mode.name(), isOverride ? "/View" : ""));
        mTimezoneInfoText.setText(String.format("%s • %s", tzId, tzName));

        // Timezone Warning Logic
        // Compare current viewing timezone with the phone's system timezone.
        // We show a warning if they differ, as times shown won't match the phone's clock.
        String systemTzId = TimeZone.getDefault().getID();
        boolean showWarning = !Objects.equals(tzId, systemTzId);

        if (showWarning) {
            mTimezoneWarningText.setText(getString(R.string.salah_timezone_warning, tzId, systemTzId));
            mTimezoneWarningText.setVisibility(View.VISIBLE);
        } else {
            mTimezoneWarningText.setVisibility(View.GONE);
        }
    }

    private void updateCountdown() {
        Context context = getContext();
        if (context == null) return;
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);

        String tzId = prefs.getString(PreferencesKeys.KEY_SALAH_DISPLAY_TIMEZONE, TimeZone.getDefault().getID());
        TimeZone tz = TimeZone.getTimeZone(tzId);

        // Countdown uses the location currently being viewed (preview or global)
        String latStr = prefs.getString(PreferencesKeys.KEY_SALAH_VIEW_LATITUDE,
            prefs.getString(PreferencesKeys.KEY_SALAH_LATITUDE, "0.0"));
        String lonStr = prefs.getString(PreferencesKeys.KEY_SALAH_VIEW_LONGITUDE,
            prefs.getString(PreferencesKeys.KEY_SALAH_LONGITUDE, "0.0"));

        double lat, lon;
        try {
            lat = Double.parseDouble(latStr);
            lon = Double.parseDouble(lonStr);
        } catch (NumberFormatException e) {
            lat = 0.0;
            lon = 0.0;
        }

        String methodStr = prefs.getString(PreferencesKeys.KEY_SALAH_CALC_METHOD, CalculationMethod.MUSLIM_WORLD_LEAGUE.name());
        CalculationMethod method = CalculationMethod.valueOf(methodStr);

        Calendar todayCal = Calendar.getInstance(tz);
        SalahCalculator.SalahTimes todaySalahTimes = SalahCalculator.calculateAllSalahTimes(context, todayCal.getTime(), lat, lon, method);

        Date now = new Date();
        PrayerItem nextPrayer;

        boolean isViewingToday = isSameDay(mSelectedDate, todayCal);
        mCountdownText.setAlpha(isViewingToday ? 1.0f : 0.5f);

        String madhabStr = prefs.getString(PreferencesKeys.KEY_SALAH_MADHAB, "HANAFI");
        boolean isShafi = "SHAFI".equals(madhabStr);
        boolean showTahajjud = prefs.getBoolean(PreferencesKeys.KEY_SALAH_SEE_TAHAJJUD_EVENT, PreferencesDefaultValues.DEFAULT_SALAH_SEE_TAHAJJUD_EVENT);
        Date asrTime = isShafi ? todaySalahTimes.asrShafi : todaySalahTimes.asrHanafi;

        if (showTahajjud && todaySalahTimes.tahajjud != null && now.before(todaySalahTimes.tahajjud))
            nextPrayer = new PrayerItem(context.getString(R.string.tahajjud_label), todaySalahTimes.tahajjud);
        else if (now.before(todaySalahTimes.fajr)) nextPrayer = new PrayerItem(context.getString(R.string.fajr_label), todaySalahTimes.fajr);
        else if (now.before(todaySalahTimes.sunrise))
            nextPrayer = new PrayerItem(context.getString(R.string.sunrise_label), todaySalahTimes.sunrise);
        else if (now.before(todaySalahTimes.dhuhr))
            nextPrayer = new PrayerItem(context.getString(R.string.dhuhr_label), todaySalahTimes.dhuhr);
        else if (now.before(asrTime)) nextPrayer = new PrayerItem(context.getString(R.string.asr_label), asrTime);
        else if (now.before(todaySalahTimes.maghrib))
            nextPrayer = new PrayerItem(context.getString(R.string.maghrib_label), todaySalahTimes.maghrib);
        else if (now.before(todaySalahTimes.isha))
            nextPrayer = new PrayerItem(context.getString(R.string.isha_label), todaySalahTimes.isha);
        else {
            // Next day
            Calendar tomorrow = Calendar.getInstance(tz);
            tomorrow.add(Calendar.DAY_OF_YEAR, 1);
            SalahCalculator.SalahTimes tomorrowSalahTimes = SalahCalculator.calculateAllSalahTimes(context, tomorrow.getTime(), lat, lon, method);
            if (showTahajjud && tomorrowSalahTimes.tahajjud != null && now.before(tomorrowSalahTimes.tahajjud)) {
                nextPrayer = new PrayerItem(context.getString(R.string.tahajjud_label), tomorrowSalahTimes.tahajjud);
            } else {
                nextPrayer = new PrayerItem(context.getString(R.string.fajr_label), tomorrowSalahTimes.fajr);
            }
        }

        long diff = nextPrayer.time.getTime() - now.getTime();
        long hours = diff / (3600 * 1000);
        long minutes = (diff / (60 * 1000)) % 60;
        String countdown = getString(R.string.salarm_salah_countdown_format, hours, minutes, nextPrayer.name);
        mCountdownText.setText(countdown);

        // Local time in preview timezone
        if (mLocalTimeText != null) {
            String systemTzId = TimeZone.getDefault().getID();
            if (!Objects.equals(tzId, systemTzId)) {
                DateFormat localFormat = android.text.format.DateFormat.getTimeFormat(context);
                localFormat.setTimeZone(tz);
                String localTime = localFormat.format(now);
                mLocalTimeText.setText(String.format("(%s in %s)", localTime, tzId));
                mLocalTimeText.setVisibility(View.VISIBLE);
            } else {
                mLocalTimeText.setVisibility(View.GONE);
            }
        }
    }

    @Override
    public void onUpdateFab(@NonNull ImageView fab) {
        fab.setVisibility(View.GONE);
    }

    @Override
    public void onUpdateFabButtons(@NonNull ImageView left, @NonNull ImageView right) {
        left.setVisibility(View.GONE);
        right.setVisibility(View.GONE);
    }

    @Override
    public void onFabClick() {
    }

    private static class PrayerItem {
        String name;
        Date time;

        PrayerItem(String name, Date time) {
            this.name = name;
            this.time = time;
        }
    }

    private class SalahAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int VIEW_TYPE_PRAYER = 0;
        private static final int VIEW_TYPE_TIMESHEET = 1;

        private List<PrayerItem> mItems = new ArrayList<>();

        void setItems(final List<PrayerItem> items) {
            final List<PrayerItem> oldItems = mItems;
            mItems = items;
            DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return oldItems.size() + (oldItems.isEmpty() ? 0 : 1);
                }

                @Override
                public int getNewListSize() {
                    return mItems.size() + (mItems.isEmpty() ? 0 : 1);
                }

                @Override
                public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    boolean oldIsTimesheet = oldItemPosition >= oldItems.size();
                    boolean newIsTimesheet = newItemPosition >= mItems.size();
                    if (oldIsTimesheet && newIsTimesheet) return true;
                    if (oldIsTimesheet || newIsTimesheet) return false;
                    return oldItems.get(oldItemPosition).name.equals(mItems.get(newItemPosition).name);
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    boolean oldIsTimesheet = oldItemPosition >= oldItems.size();
                    boolean newIsTimesheet = newItemPosition >= mItems.size();
                    if (oldIsTimesheet && newIsTimesheet) return true;
                    if (oldIsTimesheet || newIsTimesheet) return false;
                    PrayerItem oldItem = oldItems.get(oldItemPosition);
                    PrayerItem newItem = mItems.get(newItemPosition);
                    return oldItem.name.equals(newItem.name) && oldItem.time.equals(newItem.time);
                }
            }).dispatchUpdatesTo(this);
        }

        @Override
        public int getItemViewType(int position) {
            if (position < mItems.size()) {
                return VIEW_TYPE_PRAYER;
            }
            return VIEW_TYPE_TIMESHEET;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == VIEW_TYPE_TIMESHEET) {
                View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.masjid_timesheet_button_item, parent, false);
                return new TimesheetViewHolder(view);
            }
            return new PrayerViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.prayer_time_item, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (getItemViewType(position) == VIEW_TYPE_TIMESHEET) {
                TimesheetViewHolder timesheetHolder = (TimesheetViewHolder) holder;
                timesheetHolder.button.setOnClickListener(v -> showTimesheetDialog());
                return;
            }

            PrayerViewHolder prayerHolder = (PrayerViewHolder) holder;
            PrayerItem item = mItems.get(position);
            prayerHolder.name.setText(item.name);
            prayerHolder.itemView.setOnClickListener(v -> { /* Just to trigger ripple */ });

            prayerHolder.itemView.setOnLongClickListener(v -> {
                int currentPos = prayerHolder.getBindingAdapterPosition();
                if (currentPos != RecyclerView.NO_POSITION && currentPos < mItems.size()) {
                    PrayerItem itemToEdit = mItems.get(currentPos);
                    SalahAlarmDialogFragment.showForEvent(getParentFragmentManager(), itemToEdit.name);
                    return true;
                }
                return false;
            });

            Context context = getContext();
            if (context == null) return;

            SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
            String tzId = prefs.getString(PreferencesKeys.KEY_SALAH_DISPLAY_TIMEZONE, TimeZone.getDefault().getID());
            TimeZone tz = TimeZone.getTimeZone(tzId);
            DateFormat format = android.text.format.DateFormat.getTimeFormat(context);
            format.setTimeZone(tz);
            prayerHolder.time.setText(format.format(item.time));

            // Highlight current prayer
            Date now = new Date();
            boolean isCurrent;
            if (position < mItems.size() - 1) {
                isCurrent = now.after(item.time) && now.before(mItems.get(position + 1).time);
            } else {
                // Cyclical highlight for the last chronological event of the day/night
                isCurrent = now.after(item.time) || now.before(mItems.get(0).time);
            }

            // Only highlight if it's today in the preview timezone
            Calendar previewNow = Calendar.getInstance(tz);
            boolean isToday = isSameDay(mSelectedDate, previewNow);

            if (isToday && isCurrent) {
                @ColorInt int highlightColor = MaterialColors.getColor(context,
                    com.google.android.material.R.attr.colorPrimaryContainer, Color.BLUE);
                @ColorInt int onHighlightColor = MaterialColors.getColor(context,
                    com.google.android.material.R.attr.colorOnPrimaryContainer, Color.WHITE);
                prayerHolder.itemView.setBackground(ThemeUtils.rippleDrawable(context, new ColorDrawable(highlightColor)));
                prayerHolder.name.setTextColor(onHighlightColor);
                prayerHolder.time.setTextColor(onHighlightColor);
            } else {
                TypedValue outValue = new TypedValue();
                context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
                prayerHolder.itemView.setBackgroundResource(outValue.resourceId);

                @ColorInt int defaultTextColor = MaterialColors.getColor(context,
                    android.R.attr.textColorPrimary, Color.BLACK);
                prayerHolder.name.setTextColor(defaultTextColor);
                prayerHolder.time.setTextColor(defaultTextColor);
            }
        }

        @Override
        public int getItemCount() {
            return mItems.size() + (mItems.isEmpty() ? 0 : 1);
        }

        static class TimesheetViewHolder extends RecyclerView.ViewHolder {
            View button;

            TimesheetViewHolder(View view) {
                super(view);
                button = view.findViewById(R.id.view_timesheet_button);
            }
        }

        static class PrayerViewHolder extends RecyclerView.ViewHolder {
            TextView name;
            TextView time;

            PrayerViewHolder(View view) {
                super(view);
                name = view.findViewById(R.id.prayer_name);
                time = view.findViewById(R.id.prayer_time);
            }
        }
    }
}
