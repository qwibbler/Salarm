package com.qwibbler.salarm.salah;

import static com.qwibbler.salarm.settings.PreferencesDefaultValues.SPINNER_TIME_PICKER_STYLE;
import static com.qwibbler.salarm.uidata.UiDataModel.Tab.MASJID;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.fragment.app.FragmentResultListener;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.batoulapps.adhan.CalculationMethod;
import com.google.android.material.color.MaterialColors;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.SalarmApplication;
import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.base.SalarmFragment;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.dialogfragment.MaterialTimePickerDialogFragment;
import com.qwibbler.salarm.dialogfragment.SpinnerTimePickerDialogFragment;
import com.qwibbler.salarm.salah.ui.MasjidCardEditorActivity;
import com.qwibbler.salarm.settings.CustomMasjidColumnMappingDialogFragment;
import com.qwibbler.salarm.settings.CustomMasjidEditDialogFragment;
import com.qwibbler.salarm.settings.MasjidDndDialogFragment;
import com.qwibbler.salarm.settings.MasjidEditDialogFragment;
import com.qwibbler.salarm.settings.SalahMasjidAlarmDialogFragment;
import com.qwibbler.salarm.uicomponents.CustomTooltip;
import com.qwibbler.salarm.uidata.TabListener;
import com.qwibbler.salarm.uidata.UiDataModel;
import com.qwibbler.salarm.utils.LogUtils;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class MasjidFragment extends SalarmFragment {

    private static final String KEY_SIDE_BUTTONS_VISIBLE = "key_side_buttons_visible";
    private static final String PREF_SELECTED_MASJID_ID = "selected_masjid_id";
    private static final String PREF_SELECTED_MASJID_IS_CUSTOM = "selected_masjid_is_custom";
    private View mEmptyStateLayout;
    private View mContentLayout;
    private View mPrevMasjidButton;
    private View mNextMasjidButton;
    private View mMasjidTitleClickableArea;
    private TextView mMasjidTitleText;
    private MasjidPrayerAdapter mAdapter;
    private List<DisplayableMasjid> mMasjidItems = new ArrayList<>();
    private long mSelectedMasjidId = -1;
    private boolean mSelectedIsCustom = false;
    private boolean mShowCheckboxes = false;
    private boolean mSideButtonsVisible = false;
    private OnBackPressedCallback mBackPressedCallback;
    private final TabListener mTabListener = newSelectedTab -> {
        if (newSelectedTab != MASJID) {
            exitCheckboxMode();
            hideSideButtonsOnlyAnimated();
        }
    };
    private ActivityResultLauncher<String> mPickCsvLauncher;
    private ActivityResultLauncher<String> mExportTemplateLauncher;
    public MasjidFragment() {
        super(MASJID);
    }

    private void saveSelectedMasjidToPrefs(long id, boolean isCustom) {
        Context context = getContext();
        if (context == null) return;
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
        prefs.edit()
            .putLong(PREF_SELECTED_MASJID_ID, id)
            .putBoolean(PREF_SELECTED_MASJID_IS_CUSTOM, isCustom)
            .apply();
    }

    private void loadSelectedMasjidFromPrefs() {
        Context context = getContext();
        if (context == null) return;
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
        if (prefs.contains(PREF_SELECTED_MASJID_ID)) {
            mSelectedMasjidId = prefs.getLong(PREF_SELECTED_MASJID_ID, -1);
            mSelectedIsCustom = prefs.getBoolean(PREF_SELECTED_MASJID_IS_CUSTOM, false);
        }
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mPickCsvLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) {
                processImportedCsv(uri);
            }
        });
        mExportTemplateLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
            if (uri != null && isAdded()) {
                exportSampleTemplate(uri);
            }
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.masjid_fragment, container, false);
        mEmptyStateLayout = view.findViewById(R.id.masjid_empty_state_layout);
        mContentLayout = view.findViewById(R.id.masjid_content_layout);
        mPrevMasjidButton = view.findViewById(R.id.prev_masjid_button);
        mNextMasjidButton = view.findViewById(R.id.next_masjid_button);
        mMasjidTitleClickableArea = view.findViewById(R.id.masjid_title_clickable_area);
        mMasjidTitleText = view.findViewById(R.id.masjid_title_text);
        RecyclerView mRecyclerView = view.findViewById(R.id.masjid_prayer_list);

        mBackPressedCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                if (mShowCheckboxes) {
                    exitCheckboxMode();
                }
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), mBackPressedCallback);

        if (mEmptyStateLayout != null) {
            mEmptyStateLayout.setOnClickListener(v -> {
                if (mShowCheckboxes) {
                    exitCheckboxMode();
                    return;
                }
                if (mSideButtonsVisible) {
                    hideSideButtonsWithFabAnimation();
                } else {
                    showAddOrImportDialog();
                }
            });
        }

        mRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new MasjidPrayerAdapter();
        mRecyclerView.setAdapter(mAdapter);

        mPrevMasjidButton.setOnClickListener(v -> {
            if (mShowCheckboxes) {
                exitCheckboxMode();
                return;
            }
            hideSideButtonsWithFabAnimation();
            shiftMasjid(-1);
        });
        mPrevMasjidButton.setOnLongClickListener(v -> {
            showMasjidPickerDialog();
            return true;
        });

        mNextMasjidButton.setOnClickListener(v -> {
            if (mShowCheckboxes) {
                exitCheckboxMode();
                return;
            }
            hideSideButtonsWithFabAnimation();
            shiftMasjid(1);
        });
        mNextMasjidButton.setOnLongClickListener(v -> {
            showMasjidPickerDialog();
            return true;
        });

        View timesheetBtnLand = view.findViewById(R.id.view_masjid_timesheet_button);
        if (timesheetBtnLand != null) {
            timesheetBtnLand.setOnClickListener(v -> {
                if (mShowCheckboxes) {
                    exitCheckboxMode();
                    return;
                }
                hideSideButtonsWithFabAnimation();
                if (mSelectedMasjidId != -1) {
                    Intent intent = new Intent(requireContext(), MasjidCardEditorActivity.class);
                    intent.putExtra("masjid_id", mSelectedMasjidId);
                    startActivity(intent);
                }
            });
        }

        view.setOnClickListener(v -> {
            exitCheckboxMode();
            hideSideButtonsWithFabAnimation();
        });
        mContentLayout.setOnClickListener(v -> {
            exitCheckboxMode();
            hideSideButtonsWithFabAnimation();
        });

        mRecyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    hideSideButtonsWithFabAnimation();
                }
            }
        });

        mRecyclerView.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            private float mDownX, mDownY;

            @Override
            public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    mDownX = e.getX();
                    mDownY = e.getY();
                    if (mSideButtonsVisible) {
                        hideSideButtonsWithFabAnimation();
                    }
                } else if (e.getAction() == MotionEvent.ACTION_UP) {
                    float dx = Math.abs(e.getX() - mDownX);
                    float dy = Math.abs(e.getY() - mDownY);
                    int touchSlop = ViewConfiguration.get(rv.getContext()).getScaledTouchSlop();
                    if (dx < touchSlop && dy < touchSlop) {
                        if (mShowCheckboxes) {
                            View child = rv.findChildViewUnder(e.getX(), e.getY());
                            if (child == null) {
                                exitCheckboxMode();
                                return true;
                            } else {
                                int pos = rv.getChildAdapterPosition(child);
                                if (pos != RecyclerView.NO_POSITION && mAdapter != null) {
                                    PrayerItem item = mAdapter.getItem(pos);
                                    if (item == null || !item.isConfigured || item.event == null) {
                                        exitCheckboxMode();
                                        return true;
                                    }
                                }
                            }
                        }
                    }
                }
                return false;
            }
        });

        if (savedInstanceState != null) {
            mSelectedMasjidId = savedInstanceState.getLong("selected_masjid_id", -1);
            mSelectedIsCustom = savedInstanceState.getBoolean("selected_is_custom", false);
            mSideButtonsVisible = savedInstanceState.getBoolean(KEY_SIDE_BUTTONS_VISIBLE, false);
            if (savedInstanceState.getBoolean("key_show_checkboxes", false)) {
                enterCheckboxMode();
            }
        } else {
            loadSelectedMasjidFromPrefs();
        }

        UiDataModel.getUiDataModel().addTabListener(mTabListener);

        FragmentResultListener updateListener = (requestKey, result) -> {
            long selectedId = result.getLong("selected_masjid_id", -1);
            boolean isCustom = result.getBoolean("selected_is_custom", false);
            if (selectedId != -1) {
                mSelectedMasjidId = selectedId;
                mSelectedIsCustom = isCustom;
                saveSelectedMasjidToPrefs(mSelectedMasjidId, mSelectedIsCustom);
            }
            loadMasjids();
        };

        getParentFragmentManager().setFragmentResultListener("masjid_updated", getViewLifecycleOwner(), updateListener);
        getParentFragmentManager().setFragmentResultListener("masjid_imported", getViewLifecycleOwner(), updateListener);

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        exitCheckboxMode();
        loadMasjids();
    }

    @Override
    public void onPause() {
        super.onPause();
        exitCheckboxMode();
        resetFabAndButtonsState();
    }

    @Override
    public void onDestroyView() {
        UiDataModel.getUiDataModel().removeTabListener(mTabListener);
        super.onDestroyView();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong("selected_masjid_id", mSelectedMasjidId);
        outState.putBoolean("selected_is_custom", mSelectedIsCustom);
        outState.putBoolean(KEY_SIDE_BUTTONS_VISIBLE, mSideButtonsVisible);
        outState.putBoolean("key_show_checkboxes", mShowCheckboxes);
    }

    @Override
    public void setMenuVisibility(boolean menuVisible) {
        super.setMenuVisibility(menuVisible);
        if (!menuVisible) {
            exitCheckboxMode();
            hideSideButtonsOnlyAnimated();
        }
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (hidden) {
            exitCheckboxMode();
            hideSideButtonsOnlyAnimated();
        }
    }

    private void loadMasjids() {
        Context context = getContext();
        if (context == null) return;
        if (mSelectedMasjidId == -1) {
            loadSelectedMasjidFromPrefs();
        }
        final Context appContext = context.getApplicationContext();
        AppExecutors.getDiskIO().execute(() -> {
            SalahDatabase db = SalahDatabase.getDatabase(appContext);
            List<Masjid> masjids = db.masjidDao().getAll();
            List<CustomMasjid> customMasjids = db.customMasjidDao().getAll();

            List<DisplayableMasjid> items = new ArrayList<>();
            for (Masjid m : masjids) {
                items.add(new DisplayableMasjid(m));
            }
            for (CustomMasjid cm : customMasjids) {
                items.add(new DisplayableMasjid(cm));
            }

            AppExecutors.getMainThread().post(() -> {
                if (isAdded()) {
                    mMasjidItems = items;
                    updateUI();
                }
            });
        });
    }

    private void updateUI() {
        Context context = getContext();
        if (context == null) return;

        if (mMasjidItems.isEmpty()) {
            mEmptyStateLayout.setVisibility(View.VISIBLE);
            mContentLayout.setVisibility(View.GONE);
            return;
        }

        mEmptyStateLayout.setVisibility(View.GONE);
        mContentLayout.setVisibility(View.VISIBLE);

        if (mSelectedMasjidId == -1) {
            loadSelectedMasjidFromPrefs();
        }

        boolean found = false;
        for (DisplayableMasjid item : mMasjidItems) {
            if (item.getId() == mSelectedMasjidId && item.isCustom() == mSelectedIsCustom) {
                found = true;
                break;
            }
        }
        if (!found) {
            DisplayableMasjid first = mMasjidItems.get(0);
            mSelectedMasjidId = first.getId();
            mSelectedIsCustom = first.isCustom();
            saveSelectedMasjidToPrefs(mSelectedMasjidId, mSelectedIsCustom);
            Log.i("CUSTOM_MASJID_REFRESH", "E. Selected masjid not found in list, defaulted to first item: id=" + mSelectedMasjidId + ", isCustom=" + mSelectedIsCustom);
        }

        DisplayableMasjid current = null;
        for (DisplayableMasjid item : mMasjidItems) {
            if (item.getId() == mSelectedMasjidId && item.isCustom() == mSelectedIsCustom) {
                current = item;
                break;
            }
        }
        if (current == null) {
            current = mMasjidItems.get(0);
            mSelectedMasjidId = current.getId();
            mSelectedIsCustom = current.isCustom();
        }

        final DisplayableMasjid displayable = current;
        final Context appContext = context.getApplicationContext();

        if (!displayable.isCustom()) {
            Masjid normal = displayable.getNormalMasjid();
            boolean filled = normal.fillMissingValuesWithDefaults(appContext);
            if (filled) {
                Toast.makeText(requireContext(), R.string.masjid_missing_values_defaults_toast, Toast.LENGTH_LONG).show();
                AppExecutors.getDiskIO().execute(() -> SalahDatabase.getDatabase(appContext).masjidDao().update(normal));
            }
        }

        mMasjidTitleText.setText(displayable.getName());

        View rootView = getView();
        if (rootView != null) {
            View timesheetBtnLand = rootView.findViewById(R.id.view_masjid_timesheet_button);
            if (timesheetBtnLand != null) {
                timesheetBtnLand.setVisibility(displayable.isCustom() ? View.GONE : View.VISIBLE);
            }
            ImageView masjidTitleIcon = rootView.findViewById(R.id.masjid_title_icon);
            if (masjidTitleIcon != null) {
                if (displayable.isCustom()) {
                    masjidTitleIcon.setVisibility(View.GONE);
                } else {
                    masjidTitleIcon.setVisibility(View.VISIBLE);
                    String iconUri = displayable.getIconUri();
                    if (iconUri != null && !iconUri.isEmpty()) {
                        try {
                            masjidTitleIcon.setImageURI(Uri.parse(iconUri));
                            masjidTitleIcon.setImageTintList(null);
                        } catch (Exception e) {
                            LogUtils.e("Failed to load masjid icon URI", e);
                            masjidTitleIcon.setImageResource(R.drawable.ic_masjid_timings);
                            masjidTitleIcon.setImageTintList(ColorStateList.valueOf(
                                MaterialColors.getColor(masjidTitleIcon, androidx.appcompat.R.attr.colorPrimary)));
                        }
                    } else {
                        masjidTitleIcon.setImageResource(R.drawable.ic_masjid_timings);
                        masjidTitleIcon.setImageTintList(ColorStateList.valueOf(
                            MaterialColors.getColor(masjidTitleIcon, androidx.appcompat.R.attr.colorPrimary)));
                    }
                }
            }
        }

        mMasjidTitleClickableArea.setOnClickListener(v -> {
            if (mShowCheckboxes) {
                exitCheckboxMode();
                return;
            }
            hideSideButtonsWithFabAnimation();
            if (displayable.isCustom()) {
                CustomMasjidEditDialogFragment.show(getParentFragmentManager(), displayable.getId());
            } else {
                MasjidEditDialogFragment.show(getParentFragmentManager(), displayable.getId());
            }
        });

        updateFab(FAB_AND_BUTTONS_IMMEDIATE);

        if (mMasjidItems.size() > 1) {
            mPrevMasjidButton.setVisibility(View.VISIBLE);
            mNextMasjidButton.setVisibility(View.VISIBLE);
        } else {
            mPrevMasjidButton.setVisibility(View.GONE);
            mNextMasjidButton.setVisibility(View.GONE);
        }

        AppExecutors.getDiskIO().execute(() -> {
            SalahDatabase db = SalahDatabase.getDatabase(appContext);
            List<PrayerItem> items = new ArrayList<>();
            String[] types = {"FAJR", "DHUHR", "JUMA", "ASR", "MAGHRIB", "ISHA"};

            if (displayable.isCustom()) {
                Date today = new Date();
                Calendar cal = Calendar.getInstance();
                cal.setTime(today);
                String fullDate = String.format(Locale.US, "%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
                String shortDate = String.format(Locale.US, "%s-%02d", CustomMasjidCsvParser.getMonthAbbreviation(cal.get(Calendar.MONTH) + 1), cal.get(Calendar.DAY_OF_MONTH));
                String numericShortDate = String.format(Locale.US, "%02d-%02d", cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));

                CustomMasjidTimetableEntry entry = db.customMasjidTimetableEntryDao().getEntryForDate(displayable.getId(), fullDate, shortDate, numericShortDate);

                for (String type : types) {
                    MasjidEvent event = db.masjidEventDao().getCustomMasjidEvent(displayable.getId(), type);
                    long timeMillis = 0;
                    String summary = "";
                    boolean isConfigured = false;

                    if (entry != null) {
                        String timeStr = entry.getTimeForSalahType(type);
                        if (timeStr != null && !timeStr.trim().isEmpty() && CustomMasjidCsvParser.normalizeTime(timeStr) != null) {
                            timeMillis = SalahCalculator.parseTimeToMillis(today, timeStr.trim());
                            if (timeMillis > 0) {
                                isConfigured = true;
                            }
                        }
                    }

                    items.add(new PrayerItem(type, SalahUtils.getLocalizedSalahName(appContext, type), timeMillis, summary, isConfigured, displayable, event));
                }
            } else {
                Masjid masjid = displayable.getNormalMasjid();
                double lat = masjid.latitude;
                double lon = masjid.longitude;
                CalculationMethod method = masjid.getCalculationMethod(appContext);

                SalahCalculator.SalahTimes st = SalahCalculator.calculateAllSalahTimes(appContext, new Date(), lat, lon, method);

                for (String type : types) {
                    MasjidEvent event = db.masjidEventDao().getMasjidEvent(masjid.id, type);
                    long timeMillis = 0;
                    String summary = "";
                    boolean isConfigured = false;

                    if (event != null && event.definition != null) {
                        try {
                            timeMillis = SalahCalculator.evaluateMasjidEvent(appContext, event, st, new Date(), true);
                            if (timeMillis > 0) {
                                isConfigured = true;
                                if (event.definition.isFixedTime) {
                                    summary = event.definition.getSummary(appContext, null, true);
                                } else if (event.definition.anchor != null) {
                                    String anchorName = RelationalRule.getAnchorDescription(appContext, event.definition.anchor);
                                    summary = event.definition.getSummary(appContext, anchorName, true);
                                }
                                String dndStr = RelationalDefinition.getDndSummary(appContext, event.dndEnabled, event.dndBeforeMinutes, event.dndAfterMinutes);
                                if (!dndStr.isEmpty()) {
                                    summary = summary.isEmpty() ? dndStr : summary + "\n" + dndStr;
                                }
                            }
                        } catch (Exception ignored) {
                            timeMillis = 0;
                            isConfigured = false;
                        }
                    }

                    items.add(new PrayerItem(type, SalahUtils.getLocalizedSalahName(appContext, type), timeMillis, summary, isConfigured, displayable, event));
                }
            }

            AppExecutors.getMainThread().post(() -> {
                if (isAdded()) {
                    mAdapter.setItems(items, displayable.isCustom());
                }
            });
        });
    }

    private void enterCheckboxMode() {
        mShowCheckboxes = true;
        if (mBackPressedCallback != null) {
            mBackPressedCallback.setEnabled(true);
        }
        if (mAdapter != null) {
            mAdapter.notifyItemRangeChanged(0, mAdapter.getItemCount());
        }
    }

    private void exitCheckboxMode() {
        if (mShowCheckboxes) {
            mShowCheckboxes = false;
            if (mBackPressedCallback != null) {
                mBackPressedCallback.setEnabled(false);
            }
            if (mAdapter != null) {
                mAdapter.notifyItemRangeChanged(0, mAdapter.getItemCount());
            }
        }
    }

    private void shiftMasjid(int delta) {
        exitCheckboxMode();
        if (mMasjidItems.isEmpty()) return;
        int currentIndex = 0;
        for (int i = 0; i < mMasjidItems.size(); i++) {
            DisplayableMasjid item = mMasjidItems.get(i);
            if (item.getId() == mSelectedMasjidId && item.isCustom() == mSelectedIsCustom) {
                currentIndex = i;
                break;
            }
        }
        int newIndex = (currentIndex + delta + mMasjidItems.size()) % mMasjidItems.size();
        DisplayableMasjid target = mMasjidItems.get(newIndex);
        mSelectedMasjidId = target.getId();
        mSelectedIsCustom = target.isCustom();
        saveSelectedMasjidToPrefs(mSelectedMasjidId, mSelectedIsCustom);
        updateUI();
    }

    private void showMasjidPickerDialog() {
        exitCheckboxMode();
        Context context = getContext();
        if (context == null || mMasjidItems.isEmpty()) return;
        CharSequence[] names = new CharSequence[mMasjidItems.size()];
        for (int i = 0; i < mMasjidItems.size(); i++) {
            names[i] = mMasjidItems.get(i).getName();
        }

        int checkedItem = 0;
        for (int i = 0; i < mMasjidItems.size(); i++) {
            DisplayableMasjid item = mMasjidItems.get(i);
            if (item.getId() == mSelectedMasjidId && item.isCustom() == mSelectedIsCustom) {
                checkedItem = i;
                break;
            }
        }

        new AlertDialog.Builder(context)
            .setTitle(R.string.masjids_category_title)
            .setSingleChoiceItems(names, checkedItem, (dialog, which) -> {
                DisplayableMasjid selected = mMasjidItems.get(which);
                mSelectedMasjidId = selected.getId();
                mSelectedIsCustom = selected.isCustom();
                saveSelectedMasjidToPrefs(mSelectedMasjidId, mSelectedIsCustom);
                updateUI();
                dialog.dismiss();
            })
            .show();
    }

    private void hideSideButtonsWithFabAnimation() {
        if (mSideButtonsVisible) {
            mSideButtonsVisible = false;
            updateFab(FAB_AND_BUTTONS_SHRINK_AND_EXPAND);
        }
    }

    public void hideSideButtonsOnlyAnimated() {
        if (mSideButtonsVisible) {
            mSideButtonsVisible = false;
            updateFab(BUTTONS_SHRINK_AND_EXPAND);
        }
    }

    public void resetFabAndButtonsState() {
        if (mSideButtonsVisible) {
            mSideButtonsVisible = false;
            updateFab(FAB_AND_BUTTONS_IMMEDIATE);
        }
    }

    private void showAddOrImportDialog() {
        exitCheckboxMode();
        Context context = getContext();
        if (context == null) return;
        CharSequence[] options = new CharSequence[]{
            getString(R.string.salarm_add_new_masjid),
            getString(R.string.masjid_import_qr_title),
            getString(R.string.masjid_import_spreadsheet_title)
        };
        new AlertDialog.Builder(context)
            .setTitle(R.string.masjids_category_title)
            .setItems(options, (dialog, which) -> {
                if (which == 0) {
                    MasjidEditDialogFragment.show(getParentFragmentManager(), 0);
                } else if (which == 1) {
                    MasjidQrImportDialogFragment.show(getParentFragmentManager());
                } else if (which == 2) {
                    showSpreadsheetDialog();
                }
            })
            .show();
    }

    private void showSpreadsheetDialog() {
        CharSequence[] options = new CharSequence[]{
            "Import Spreadsheet",
            "Export Template"
        };
        new AlertDialog.Builder(requireContext())
            .setTitle(R.string.masjid_import_spreadsheet_dialog_title)
            .setItems(options, (dialog, which) -> {
                if (which == 0) {
                    mPickCsvLauncher.launch("*/*");
                } else if (which == 1) {
                    mExportTemplateLauncher.launch("masjid_timetable_template.csv");
                }
            })
            .show();
    }

    private void exportSampleTemplate(Uri uri) {
        if (getContext() == null) return;
        final Context appContext = getContext().getApplicationContext();

        String sampleCsv = """
            # Name: Sample Masjid Name
            Date,Fajr,Dhuhr,Asr,Maghrib,Isha,Juma
            JAN-01,05:30,12:15,15:30,17:45,19:15,12:30
            JAN-02,05:30,12:15,15:31,17:46,19:16,12:30
            JAN-03,05:29,12:16,15:32,17:47,19:17,12:30
            """;

        AppExecutors.getDiskIO().execute(() -> {
            try (OutputStream out = appContext.getContentResolver().openOutputStream(uri)) {
                if (out != null) {
                    out.write(sampleCsv.getBytes(StandardCharsets.UTF_8));
                    AppExecutors.getMainThread().post(() -> {
                        if (isAdded()) {
                            Toast.makeText(requireContext(), "Template exported successfully", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            } catch (Exception e) {
                LogUtils.e("Failed to export sample template", e);
                AppExecutors.getMainThread().post(() -> {
                    if (isAdded()) {
                        Toast.makeText(requireContext(), "Failed to export template", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void processImportedCsv(Uri uri) {
        if (getContext() == null) return;
        final Context appContext = getContext().getApplicationContext();
        final String importId = "IMPORT-" + UUID.randomUUID().toString().substring(0, 8);
        LogUtils.i("STAGE 1 [%s]: Starting CSV file import from URI: %s", importId, uri);

        AppExecutors.getDiskIO().execute(() -> {
            try (InputStream is = appContext.getContentResolver().openInputStream(uri)) {
                if (is == null) {
                    LogUtils.e("STAGE 1 ERROR [%s]: openInputStream returned null for URI: %s", importId, uri);
                    AppExecutors.getMainThread().post(() -> {
                        if (isAdded()) Toast.makeText(requireContext(), "Unable to open CSV file", Toast.LENGTH_SHORT).show();
                    });
                    return;
                }

                List<String[]> rows = CustomMasjidCsvParser.parseRawRows(is);
                LogUtils.i("STAGE 2 SUCCESS [%s]: Parsed %d raw rows from CSV", importId, rows.size());
                if (rows.isEmpty()) {
                    LogUtils.w("STAGE 2 WARNING [%s]: CSV file contains no data rows", importId);
                    AppExecutors.getMainThread().post(() -> {
                        if (isAdded()) Toast.makeText(requireContext(), "CSV file contains no data rows", Toast.LENGTH_SHORT).show();
                    });
                    return;
                }

                final String autoName = getString(R.string.masjid_default_name);
                AppExecutors.getMainThread().post(() -> {
                    if (isAdded()) {
                        LogUtils.i("STAGE 3 [%s]: Opening CustomMasjidColumnMappingDialogFragment", importId);
                        CustomMasjidColumnMappingDialogFragment.show(getParentFragmentManager(), rows, autoName, importId);
                    }
                });
            } catch (Throwable e) {
                LogUtils.e("STAGE 1/2 FATAL ERROR [%s]: Failed to read CSV file for column mapping", importId, e);
                AppExecutors.getMainThread().post(() -> {
                    if (isAdded()) {
                        Toast.makeText(requireContext(), "Failed to read CSV file: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    @Override
    public void onUpdateFab(@NonNull ImageView fab) {
        fab.setContentDescription(getString(R.string.salarm_add_new_masjid));
        if (mSideButtonsVisible) {
            fab.setVisibility(View.VISIBLE);
            fab.setImageResource(R.drawable.ic_qr_code);
            fab.setOnClickListener(v -> {
                hideSideButtonsWithFabAnimation();
                MasjidQrImportDialogFragment.show(getParentFragmentManager());
            });
            fab.setOnLongClickListener(v -> {
                CustomTooltip.showAbove(v, getString(R.string.masjid_import_qr_title), true);
                return true;
            });
        } else {
            fab.setImageResource(R.drawable.ic_add);
            fab.setVisibility(View.VISIBLE);
            fab.setOnClickListener(v -> onFabClick());
            fab.setOnLongClickListener(v -> {
                CustomTooltip.showAbove(v, fab.getContentDescription().toString(), true);
                return true;
            });
        }
    }

    @Override
    public void onUpdateFabButtons(@NonNull ImageView left, @NonNull ImageView right) {
        Context context = getContext();
        if (context == null) {
            left.setVisibility(View.INVISIBLE);
            right.setVisibility(View.INVISIBLE);
            return;
        }
        if (mSideButtonsVisible) {
            left.setVisibility(View.VISIBLE);
            right.setVisibility(View.VISIBLE);

            left.setClickable(true);
            left.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_add_masjid));
            left.setContentDescription(getString(R.string.salarm_add_new_masjid));
            left.setOnClickListener(v -> {
                hideSideButtonsWithFabAnimation();
                MasjidEditDialogFragment.show(getParentFragmentManager(), 0);
            });
            left.setOnLongClickListener(v -> {
                CustomTooltip.showAbove(v, getString(R.string.salarm_add_new_masjid), true);
                return true;
            });

            right.setClickable(true);
            right.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_masjid_table));
            right.setContentDescription(getString(R.string.masjid_import_qr_title));
            right.setOnClickListener(v -> {
                hideSideButtonsWithFabAnimation();
                showSpreadsheetDialog();
            });
            right.setOnLongClickListener(v -> {
                CustomTooltip.showAbove(v, getString(R.string.masjid_import_spreadsheet_title), true);
                return true;
            });
        } else {
            left.setVisibility(View.INVISIBLE);
            right.setVisibility(View.INVISIBLE);
        }
    }

    @Override
    public void onFabClick() {
        exitCheckboxMode();
        if (mSideButtonsVisible) {
            hideSideButtonsWithFabAnimation();
        } else {
            mSideButtonsVisible = true;
            updateFab(FAB_AND_BUTTONS_SHRINK_AND_EXPAND);
        }
    }

    private void showFixedTimePicker(Masjid masjid, String type, int hour, int minute) {
        Context context = getContext();
        if (context == null) return;
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
        if (SPINNER_TIME_PICKER_STYLE.equals(SettingsDAO.getMaterialTimePickerStyle(prefs))) {
            final SpinnerTimePickerDialogFragment fragment = SpinnerTimePickerDialogFragment.newInstance(hour, minute);
            getChildFragmentManager().setFragmentResultListener(SpinnerTimePickerDialogFragment.REQUEST_KEY, this, (requestKey, bundle) -> {
                int h = bundle.getInt(SpinnerTimePickerDialogFragment.BUNDLE_KEY_HOURS);
                int m = bundle.getInt(SpinnerTimePickerDialogFragment.BUNDLE_KEY_MINUTES);
                MasjidDndDialogFragment.show(getParentFragmentManager(), masjid.id, type, h, m);
            });
            SpinnerTimePickerDialogFragment.show(getChildFragmentManager(), fragment);
        } else {
            getChildFragmentManager().setFragmentResultListener(MaterialTimePickerDialogFragment.REQUEST_KEY, this, (requestKey, bundle) -> {
                int h = bundle.getInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_HOURS);
                int m = bundle.getInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_MINUTES);
                MasjidDndDialogFragment.show(getParentFragmentManager(), masjid.id, type, h, m);
            });
            MaterialTimePickerDialogFragment.show(context, getChildFragmentManager(), "fixed_time_picker", hour, minute, prefs);
        }
    }

    private void showCustomMasjidJumaTimePicker(long customMasjidId, int hour, int minute) {
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(requireContext());
        if (SPINNER_TIME_PICKER_STYLE.equals(SettingsDAO.getMaterialTimePickerStyle(prefs))) {
            final SpinnerTimePickerDialogFragment fragment = SpinnerTimePickerDialogFragment.newInstance(hour, minute);
            getChildFragmentManager().setFragmentResultListener(SpinnerTimePickerDialogFragment.REQUEST_KEY, this, (requestKey, bundle) -> {
                int h = bundle.getInt(SpinnerTimePickerDialogFragment.BUNDLE_KEY_HOURS);
                int m = bundle.getInt(SpinnerTimePickerDialogFragment.BUNDLE_KEY_MINUTES);
                updateCustomMasjidJuma(customMasjidId, h, m);
            });
            SpinnerTimePickerDialogFragment.show(getChildFragmentManager(), fragment);
        } else {
            getChildFragmentManager().setFragmentResultListener(MaterialTimePickerDialogFragment.REQUEST_KEY, this, (requestKey, bundle) -> {
                int h = bundle.getInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_HOURS);
                int m = bundle.getInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_MINUTES);
                updateCustomMasjidJuma(customMasjidId, h, m);
            });
            MaterialTimePickerDialogFragment.show(requireContext(), getChildFragmentManager(), "custom_juma_picker", hour, minute, prefs);
        }
    }

    private void updateCustomMasjidJuma(long customMasjidId, int hour, int minute) {
        String timeStr = String.format(Locale.US, "%02d:%02d", hour, minute);
        final Context appContext = requireContext().getApplicationContext();
        AppExecutors.getDiskIO().execute(() -> {
            SalahDatabase db = SalahDatabase.getDatabase(appContext);
            List<CustomMasjidTimetableEntry> entries = db.customMasjidTimetableEntryDao().getByCustomMasjidId(customMasjidId);
            for (CustomMasjidTimetableEntry entry : entries) {
                entry.juma = timeStr;
            }
            db.customMasjidTimetableEntryDao().insertAll(entries);

            MasjidEvent jumaEvent = db.masjidEventDao().getCustomMasjidEvent(customMasjidId, "JUMA");
            if (jumaEvent == null) {
                jumaEvent = new MasjidEvent();
                jumaEvent.customMasjidId = customMasjidId;
                jumaEvent.masjidId = 0;
                jumaEvent.salahType = "JUMA";
                jumaEvent.isSelected = true;
                jumaEvent.isManuallyDeselected = false;
                db.masjidEventDao().insert(jumaEvent);
            }

            SalahAlarmSyncManager.syncSelectedRulesToAlarms(appContext);

            AppExecutors.getMainThread().post(() -> {
                if (isAdded()) {
                    Toast.makeText(requireContext(), "Updated Juma time for entire year", Toast.LENGTH_SHORT).show();
                    loadMasjids();
                }
            });
        });
    }

    private static class PrayerItem {
        String type;
        String name;
        long timeMillis;
        String summary;
        boolean isConfigured;
        DisplayableMasjid displayableMasjid;
        MasjidEvent event;

        PrayerItem(String type, String name, long timeMillis, String summary, boolean isConfigured, DisplayableMasjid displayableMasjid, MasjidEvent event) {
            this.type = type;
            this.name = name;
            this.timeMillis = timeMillis;
            this.summary = summary;
            this.isConfigured = isConfigured;
            this.displayableMasjid = displayableMasjid;
            this.event = event;
        }
    }

    private class MasjidPrayerAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int VIEW_TYPE_PRAYER = 0;
        private static final int VIEW_TYPE_TIMESHEET = 1;

        private List<PrayerItem> mItems = new ArrayList<>();
        private boolean mIsCustom = false;

        private boolean showTimesheetInList() {
            View view = getView();
            return (view == null || view.findViewById(R.id.view_masjid_timesheet_button) == null) && !mIsCustom;
        }

        void setItems(final List<PrayerItem> items, boolean isCustom) {
            final List<PrayerItem> oldItems = mItems;
            final boolean oldShowInList = showTimesheetInList();
            mItems = items;
            mIsCustom = isCustom;
            final boolean newShowInList = showTimesheetInList();
            DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return oldItems.size() + (oldShowInList && !oldItems.isEmpty() ? 1 : 0);
                }

                @Override
                public int getNewListSize() {
                    return mItems.size() + (newShowInList && !mItems.isEmpty() ? 1 : 0);
                }

                @Override
                public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    boolean oldIsTimesheet = oldItemPosition >= oldItems.size();
                    boolean newIsTimesheet = newItemPosition >= mItems.size();
                    if (oldIsTimesheet && newIsTimesheet) return true;
                    if (oldIsTimesheet || newIsTimesheet) return false;
                    return oldItems.get(oldItemPosition).type.equals(mItems.get(newItemPosition).type);
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    boolean oldIsTimesheet = oldItemPosition >= oldItems.size();
                    boolean newIsTimesheet = newItemPosition >= mItems.size();
                    if (oldIsTimesheet && newIsTimesheet) return true;
                    if (oldIsTimesheet || newIsTimesheet) return false;
                    PrayerItem oldItem = oldItems.get(oldItemPosition);
                    PrayerItem newItem = mItems.get(newItemPosition);
                    boolean eventSelectedSame = (oldItem.event == null && newItem.event == null) ||
                        (oldItem.event != null && newItem.event != null && oldItem.event.isSelected == newItem.event.isSelected);
                    return oldItem.type.equals(newItem.type) &&
                        oldItem.timeMillis == newItem.timeMillis &&
                        Objects.equals(oldItem.summary, newItem.summary) &&
                        oldItem.isConfigured == newItem.isConfigured &&
                        eventSelectedSame;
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
            return new PrayerViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.masjid_prayer_item, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (holder instanceof TimesheetViewHolder timesheetHolder) {
                timesheetHolder.button.setOnClickListener(v -> {
                    if (mShowCheckboxes) {
                        exitCheckboxMode();
                        return;
                    }
                    hideSideButtonsWithFabAnimation();
                    if (mSelectedMasjidId != -1 && !mSelectedIsCustom) {
                        Intent intent = new Intent(requireContext(), MasjidCardEditorActivity.class);
                        intent.putExtra("masjid_id", mSelectedMasjidId);
                        startActivity(intent);
                    }
                });
                return;
            }

            if (!(holder instanceof PrayerViewHolder prayerHolder)) return;
            if (position < 0 || position >= mItems.size()) return;

            PrayerItem item = mItems.get(position);
            prayerHolder.name.setText(item.name);

            if (mShowCheckboxes && item.isConfigured && item.event != null) {
                prayerHolder.checkBox.setVisibility(View.VISIBLE);
                prayerHolder.checkBox.setChecked(item.event.isSelected);
            } else {
                prayerHolder.checkBox.setVisibility(View.GONE);
            }

            if (item.isConfigured && item.summary != null && !item.summary.isEmpty()) {
                prayerHolder.summary.setText(item.summary);
                prayerHolder.summary.setVisibility(View.VISIBLE);
                prayerHolder.time.setTextColor(MaterialColors.getColor(prayerHolder.itemView, android.R.attr.textColorPrimary));
            } else {
                prayerHolder.summary.setVisibility(View.GONE);
                int secondaryColor = MaterialColors.getColor(prayerHolder.itemView, android.R.attr.textColorSecondary, Color.GRAY);
                prayerHolder.time.setTextColor(secondaryColor);
            }

            if (item.timeMillis > 0 && getContext() != null) {
                Date date = new Date(item.timeMillis);
                DateFormat timeFormat = android.text.format.DateFormat.getTimeFormat(getContext());
                if (timeFormat != null) {
                    prayerHolder.time.setText(timeFormat.format(date));
                } else {
                    prayerHolder.time.setText("--:--");
                }
            } else {
                prayerHolder.time.setText("--:--");
            }

            prayerHolder.itemView.setOnClickListener(v -> {
                if (mShowCheckboxes) {
                    if (item.isConfigured && item.event != null) {
                        toggleEventSelection(prayerHolder.getBindingAdapterPosition());
                    } else {
                        exitCheckboxMode();
                    }
                } else {
                    hideSideButtonsWithFabAnimation();
                    if (item.displayableMasjid == null) return;
                    if (item.displayableMasjid.isCustom()) {
                        if ("JUMA".equals(item.type)) {
                            int defaultHour = 13;
                            int defaultMinute = 0;
                            if (item.timeMillis > 0) {
                                Calendar cal = Calendar.getInstance();
                                cal.setTimeInMillis(item.timeMillis);
                                defaultHour = cal.get(Calendar.HOUR_OF_DAY);
                                defaultMinute = cal.get(Calendar.MINUTE);
                            }
                            showCustomMasjidJumaTimePicker(item.displayableMasjid.getId(), defaultHour, defaultMinute);
                        } else {
                            SalahMasjidAlarmDialogFragment.showForCustomMasjid(getParentFragmentManager(), item.displayableMasjid.getId(), item.type);
                        }
                    } else {
                        Masjid masjid = item.displayableMasjid.getNormalMasjid();
                        if (masjid != null) {
                            if ("DHUHR".equals(item.type) || "JUMA".equals(item.type)) {
                                int defaultHour = 12;
                                int defaultMinute = 30;
                                if (item.event != null && item.event.definition != null && item.event.definition.isFixedTime) {
                                    defaultHour = item.event.definition.fixedHour;
                                    defaultMinute = item.event.definition.fixedMinute;
                                } else if (item.timeMillis > 0) {
                                    Calendar cal = Calendar.getInstance();
                                    cal.setTimeInMillis(item.timeMillis);
                                    defaultHour = cal.get(Calendar.HOUR_OF_DAY);
                                    defaultMinute = cal.get(Calendar.MINUTE);
                                }
                                showFixedTimePicker(masjid, item.type, defaultHour, defaultMinute);
                            } else {
                                SalahMasjidAlarmDialogFragment.show(getParentFragmentManager(), masjid.id, item.type);
                            }
                        }
                    }
                }
            });

            prayerHolder.itemView.setOnLongClickListener(v -> {
                if (item.isConfigured && item.event != null) {
                    enterCheckboxMode();
                    return true;
                }
                return false;
            });
        }

        private void toggleEventSelection(int position) {
            if (position < 0 || position >= mItems.size()) return;
            PrayerItem item = mItems.get(position);
            if (item == null || item.event == null) return;
            Context context = getContext();
            if (context == null) return;
            final Context appContext = context.getApplicationContext();

            item.event.isSelected = !item.event.isSelected;
            item.event.isManuallyDeselected = !item.event.isSelected;

            notifyItemChanged(position);

            final MasjidEvent eventToUpdate = item.event;
            AppExecutors.getDiskIO().execute(() -> {
                SalahDatabase.getDatabase(appContext).masjidEventDao().update(eventToUpdate);
                SalahAlarmSyncManager.syncSelectedRulesToAlarms(appContext);
            });
        }

        PrayerItem getItem(int position) {
            if (position >= 0 && position < mItems.size()) {
                return mItems.get(position);
            }
            return null;
        }

        @Override
        public int getItemCount() {
            return mItems.size() + (showTimesheetInList() && !mItems.isEmpty() ? 1 : 0);
        }

        static class TimesheetViewHolder extends RecyclerView.ViewHolder {
            View button;

            TimesheetViewHolder(View view) {
                super(view);
                button = view.findViewById(R.id.view_timesheet_button);
            }
        }

        static class PrayerViewHolder extends RecyclerView.ViewHolder {
            CheckBox checkBox;
            TextView name;
            TextView summary;
            TextView time;

            PrayerViewHolder(View view) {
                super(view);
                checkBox = view.findViewById(R.id.prayer_checkbox);
                name = view.findViewById(R.id.prayer_name);
                summary = view.findViewById(R.id.prayer_calc_summary);
                time = view.findViewById(R.id.prayer_time);
            }
        }
    }
}
