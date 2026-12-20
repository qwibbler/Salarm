package com.qwibbler.salarm.settings;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.color.MaterialColors;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.salah.CustomMasjid;
import com.qwibbler.salarm.salah.CustomMasjidCsvParser;
import com.qwibbler.salarm.salah.CustomMasjidTimetableEntry;
import com.qwibbler.salarm.salah.MasjidEvent;
import com.qwibbler.salarm.salah.SalahAlarmSyncManager;
import com.qwibbler.salarm.salah.SalahDatabase;
import com.qwibbler.salarm.uicomponents.CustomDialog;
import com.qwibbler.salarm.uidata.UiDataModel;
import com.qwibbler.salarm.utils.LogUtils;
import com.qwibbler.salarm.utils.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CustomMasjidColumnMappingDialogFragment extends DialogFragment {

    public static final String TAG = "CustomMasjidColumnMappingDialogFragment";
    private final List<String> mColumnNames = new ArrayList<>();
    private final ActivityResultLauncher<String> mExportLogLauncher = registerForActivityResult(
        new ActivityResultContracts.CreateDocument("application/zip"),
        uri -> {
            if (uri != null && getContext() != null) {
                AppExecutors.getDiskIO().execute(() -> {
                    LogUtils.exportLogsAsZip(requireContext().getApplicationContext(), uri);
                    AppExecutors.getMainThread().post(() -> {
                        if (isAdded()) {
                            Toast.makeText(requireContext(), R.string.masjid_import_logs_exported_success, Toast.LENGTH_LONG).show();
                        }
                    });
                });
            }
        }
    );
    private List<String[]> mRows;
    private String mAutoName = "Masjid";
    private String mImportId = "IMPORT-DEFAULT";
    private EditText mNameEdit;
    private View mTableCardView;
    private TableLayout mPreviewTableLayout;
    private TextView mPreviewMoreText;
    private View mMissingHandlingContainer;
    private AutoCompleteTextView mSpinnerMissingHandling;
    private AutoCompleteTextView mDateSpinner;
    private AutoCompleteTextView mFajrSpinner;
    private AutoCompleteTextView mDhuhrSpinner;
    private AutoCompleteTextView mAsrSpinner;
    private AutoCompleteTextView mMaghribSpinner;
    private AutoCompleteTextView mIshaSpinner;
    private AutoCompleteTextView mJumaSpinner;

    public static CustomMasjidColumnMappingDialogFragment newInstance(List<String[]> rows, String autoName, String importId) {
        CustomMasjidColumnMappingDialogFragment fragment = new CustomMasjidColumnMappingDialogFragment();
        Bundle args = new Bundle();
        if (rows != null) {
            args.putSerializable("key_rows", new ArrayList<>(rows));
        }
        if (autoName != null && !autoName.trim().isEmpty()) {
            args.putString("key_auto_name", autoName.trim());
        }
        if (importId != null && !importId.trim().isEmpty()) {
            args.putString("key_import_id", importId.trim());
        }
        fragment.setArguments(args);
        fragment.mRows = rows;
        if (autoName != null && !autoName.trim().isEmpty()) {
            fragment.mAutoName = autoName.trim();
        }
        if (importId != null && !importId.trim().isEmpty()) {
            fragment.mImportId = importId.trim();
        }
        return fragment;
    }

    public static void show(FragmentManager manager, List<String[]> rows, String autoName, String importId) {
        Utils.showDialogFragment(manager, newInstance(rows, autoName, importId), TAG);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            mImportId = savedInstanceState.getString("key_import_id", mImportId);
            if (mRows == null || mRows.isEmpty()) {
                Object savedRows = savedInstanceState.getSerializable("key_rows");
                if (savedRows instanceof List<?> rows) {
                    List<String[]> validatedRows = new ArrayList<>();
                    for (Object row : rows) {
                        if (row instanceof String[]) {
                            validatedRows.add((String[]) row);
                        }
                    }
                    mRows = validatedRows;
                }
            }
            String autoName = savedInstanceState.getString("key_auto_name");
            if (autoName != null && !autoName.trim().isEmpty()) {
                mAutoName = autoName.trim();
            }
        }
        if (getArguments() != null) {
            String argImportId = getArguments().getString("key_import_id");
            if (argImportId != null && !argImportId.isEmpty()) {
                mImportId = argImportId;
            }
            if (mRows == null || mRows.isEmpty()) {
                Object savedRows = getArguments().getSerializable("key_rows");
                if (savedRows instanceof List<?> rows) {
                    List<String[]> validatedRows = new ArrayList<>();
                    for (Object row : rows) {
                        if (row instanceof String[]) {
                            validatedRows.add((String[]) row);
                        }
                    }
                    mRows = validatedRows;
                }
            }
            String autoName = getArguments().getString("key_auto_name");
            if (autoName != null && !autoName.trim().isEmpty()) {
                mAutoName = autoName.trim();
            }
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("key_import_id", mImportId);
        if (mRows != null) {
            outState.putSerializable("key_rows", new ArrayList<>(mRows));
        }
        outState.putString("key_auto_name", mAutoName);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Context context = requireContext();
        View view = getLayoutInflater().inflate(R.layout.dialog_custom_masjid_column_mapping, null);

        mNameEdit = view.findViewById(R.id.masjid_name_edit);
        mTableCardView = view.findViewById(R.id.table_card_view);
        mPreviewTableLayout = view.findViewById(R.id.preview_table_layout);
        mPreviewMoreText = view.findViewById(R.id.preview_more_text);
        mMissingHandlingContainer = view.findViewById(R.id.missing_handling_container);
        mSpinnerMissingHandling = view.findViewById(R.id.spinner_missing_handling);

        mDateSpinner = view.findViewById(R.id.spinner_date);
        mFajrSpinner = view.findViewById(R.id.spinner_fajr);
        mDhuhrSpinner = view.findViewById(R.id.spinner_dhuhr);
        mAsrSpinner = view.findViewById(R.id.spinner_asr);
        mMaghribSpinner = view.findViewById(R.id.spinner_maghrib);
        mIshaSpinner = view.findViewById(R.id.spinner_isha);
        mJumaSpinner = view.findViewById(R.id.spinner_juma);

        mNameEdit.setText("");

        View tableScrollView = view.findViewById(R.id.table_scroll_view);
        if (tableScrollView != null) {
            tableScrollView.setOnTouchListener((v, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    if (v.getParent() != null) {
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    if (v.getParent() != null) {
                        v.getParent().requestDisallowInterceptTouchEvent(false);
                    }
                    if (action == MotionEvent.ACTION_UP) {
                        v.performClick();
                    }
                }
                return false;
            });
        }

        initColumnsAndSpinners();

        return CustomDialog.create(
            context,
            R.style.RelationalAlarmDialogTheme,
            null,
            getString(R.string.masjid_import_spreadsheet_dialog_title),
            null,
            view,
            getString(R.string.masjid_import_qr_btn_import),
            (dialog, which) -> processImport(),
            getString(R.string.cancel),
            null,
            null,
            null,
            null,
            CustomDialog.SoftInputMode.NONE
        );
    }

    private void initColumnsAndSpinners() {
        if (mRows == null || mRows.isEmpty()) return;

        int headerRowIdx = CustomMasjidCsvParser.findHeaderRowIndex(mRows);
        String[] headerTokens = mRows.get(headerRowIdx);

        String extractedName = CustomMasjidCsvParser.extractMasjidNameFromComments(mRows);
        if (extractedName != null && !extractedName.isEmpty()) {
            mAutoName = extractedName;
            if (mNameEdit != null) {
                mNameEdit.setText(extractedName);
            }
        }

        mColumnNames.clear();
        for (int i = 0; i < headerTokens.length; i++) {
            String colName = headerTokens[i].trim();
            if (colName.isEmpty()) colName = getString(R.string.masjid_column_number, i + 1);
            mColumnNames.add(getString(R.string.masjid_column_name_format, i + 1, colName));
        }

        List<String> optionsWithNone = new ArrayList<>(mColumnNames);
        optionsWithNone.add(0, getString(R.string.none));

        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), R.layout.dropdown_item_relational, mColumnNames);
        ArrayAdapter<String> adapterWithNone = new ArrayAdapter<>(requireContext(), R.layout.dropdown_item_relational, optionsWithNone);

        mDateSpinner.setAdapter(adapter);
        mFajrSpinner.setAdapter(adapterWithNone);
        mDhuhrSpinner.setAdapter(adapterWithNone);
        mAsrSpinner.setAdapter(adapterWithNone);
        mMaghribSpinner.setAdapter(adapterWithNone);
        mIshaSpinner.setAdapter(adapterWithNone);
        mJumaSpinner.setAdapter(adapterWithNone);

        setupDropdownClickListeners();

        int dateIdx = findBestMatch(headerTokens, "date", "day");
        int fajrIdx = findBestMatch(headerTokens, "fajr");
        int dhuhrIdx = findBestMatch(headerTokens, "dhuhr", "zuhr", "noon");
        int asrIdx = findBestMatch(headerTokens, "asr");
        int maghribIdx = findBestMatch(headerTokens, "maghrib", "magrib");
        int ishaIdx = findBestMatch(headerTokens, "isha");
        int jumaIdx = findBestMatch(headerTokens, "juma", "jummah", "friday");

        setSpinnerSelection(mDateSpinner, dateIdx >= 0 ? dateIdx : 0);
        updatePrayerAdapters();

        setSpinnerSelectionWithNone(mFajrSpinner, fajrIdx);
        setSpinnerSelectionWithNone(mDhuhrSpinner, dhuhrIdx);
        setSpinnerSelectionWithNone(mAsrSpinner, asrIdx);
        setSpinnerSelectionWithNone(mMaghribSpinner, maghribIdx);
        setSpinnerSelectionWithNone(mIshaSpinner, ishaIdx);
        setSpinnerSelectionWithNone(mJumaSpinner, jumaIdx);

        List<String> strategies = new ArrayList<>();
        strategies.add(CustomMasjidCsvParser.STRATEGY_FILL_FORWARD);
        strategies.add(CustomMasjidCsvParser.STRATEGY_FILL_BACKWARD);
        strategies.add(CustomMasjidCsvParser.STRATEGY_INTERPOLATE);
        ArrayAdapter<String> strategyAdapter = new ArrayAdapter<>(requireContext(), R.layout.dropdown_item_relational, strategies);
        mSpinnerMissingHandling.setAdapter(strategyAdapter);
        mSpinnerMissingHandling.setText(CustomMasjidCsvParser.STRATEGY_FILL_FORWARD, false);

        // Attach listeners once to prevent recursion
        mDateSpinner.setOnItemClickListener((parent, view1, position, id) -> {
            updatePrayerAdapters();
            setupPreviewAndColumns();
        });
        mDateSpinner.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updatePrayerAdapters();
                setupPreviewAndColumns();
            }
        });

        AutoCompleteTextView[] prayerSpinners = {mFajrSpinner, mDhuhrSpinner, mAsrSpinner, mMaghribSpinner, mIshaSpinner, mJumaSpinner};
        for (AutoCompleteTextView spinner : prayerSpinners) {
            spinner.setOnItemClickListener((parent, view1, position, id) -> setupPreviewAndColumns());
            spinner.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    setupPreviewAndColumns();
                }
            });
        }

        mSpinnerMissingHandling.setOnItemClickListener((parent, view1, position, id) -> setupPreviewAndColumns());
        mSpinnerMissingHandling.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                setupPreviewAndColumns();
            }
        });

        setupPreviewAndColumns();
    }

    private void setupPreviewAndColumns() {
        if (mPreviewTableLayout == null) return;
        mPreviewTableLayout.removeAllViews();

        if (mRows == null || mRows.isEmpty()) {
            TableRow row = new TableRow(requireContext());
            TextView tv = new TextView(requireContext());
            tv.setText(R.string.masjid_import_no_rows);
            tv.setPadding(16, 10, 16, 10);
            row.addView(tv);
            mPreviewTableLayout.addView(row);
            if (mPreviewMoreText != null) mPreviewMoreText.setVisibility(View.GONE);
            return;
        }

        int dateCol = getSelectedColumnIndex(mDateSpinner);
        int fajrCol = getSelectedColumnIndex(mFajrSpinner);
        int dhuhrCol = getSelectedColumnIndex(mDhuhrSpinner);
        int asrCol = getSelectedColumnIndex(mAsrSpinner);
        int maghribCol = getSelectedColumnIndex(mMaghribSpinner);
        int ishaCol = getSelectedColumnIndex(mIshaSpinner);
        int jumaCol = getSelectedColumnIndex(mJumaSpinner);

        int headerRowIdx = CustomMasjidCsvParser.findHeaderRowIndex(mRows);
        boolean hasMissing = CustomMasjidCsvParser.hasMissingValues(mRows, headerRowIdx, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol);
        if (mMissingHandlingContainer != null) {
            mMissingHandlingContainer.setVisibility(hasMissing ? View.VISIBLE : View.GONE);
        }

        String selectedStrategy = mSpinnerMissingHandling != null && mSpinnerMissingHandling.getText() != null
            ? mSpinnerMissingHandling.getText().toString().trim()
            : null;

        Context context = requireContext();
        List<CustomMasjidCsvParser.PreviewRow> previewRows = CustomMasjidCsvParser.generatePreviewRows(
            mRows, headerRowIdx, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol, selectedStrategy);

        if (mTableCardView != null) {
            ViewGroup.LayoutParams params = mTableCardView.getLayoutParams();
            if (previewRows.size() <= 6) {
                params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            } else {
                params.height = (int) TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP, 220, getResources().getDisplayMetrics());
            }
            mTableCardView.setLayoutParams(params);
        }

        for (CustomMasjidCsvParser.PreviewRow pRow : previewRows) {
            TableRow tableRow = new TableRow(context);
            tableRow.setLayoutParams(new TableLayout.LayoutParams(
                TableLayout.LayoutParams.WRAP_CONTENT,
                TableLayout.LayoutParams.WRAP_CONTENT));

            if (pRow.isEllipsis()) {
                TextView cell = new TextView(context);
                cell.setText(R.string.masjid_ellipsis);
                cell.setPadding(16, 10, 16, 10);
                cell.setTextSize(12);
                cell.setTypeface(null, Typeface.ITALIC);
                cell.setTextColor(MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.GRAY));
                tableRow.addView(cell);
            } else if (pRow.isIndicator()) {
                TextView cell = new TextView(context);
                cell.setText(getString(R.string.masjid_missing_rows_indicator, pRow.missingCount()));
                cell.setPadding(16, 10, 16, 10);
                cell.setTextSize(12);
                cell.setTypeface(null, Typeface.BOLD_ITALIC);
                cell.setTextColor(Color.parseColor("#856404"));
                cell.setBackgroundColor(Color.parseColor("#FFF3CD"));
                tableRow.addView(cell);
            } else {
                for (int c = 0; c < pRow.tokens().length; c++) {
                    String token = pRow.tokens()[c];
                    TextView cell = new TextView(context);
                    cell.setText(token != null ? token : "");
                    cell.setPadding(16, 10, 16, 10);
                    cell.setTextSize(12);

                    if (pRow.isHeader()) {
                        cell.setTypeface(null, Typeface.BOLD);
                        cell.setTextColor(MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.BLACK));
                    } else {
                        boolean isCellMissing = pRow.isMissing() && c < pRow.missingCells().length && pRow.missingCells()[c];
                        if (isCellMissing) {
                            cell.setBackgroundColor(Color.parseColor("#FFF3CD")); // Soft amber highlight for missing/predicted values
                            cell.setTextColor(Color.parseColor("#856404")); // Dark amber text for contrast
                            cell.setTypeface(null, Typeface.BOLD);
                        } else {
                            cell.setTextColor(MaterialColors.getColor(context, android.R.attr.textColorPrimary, Color.BLACK));
                        }
                    }
                    tableRow.addView(cell);
                }
            }
            mPreviewTableLayout.addView(tableRow);
        }

        if (mPreviewMoreText != null) {
            mPreviewMoreText.setVisibility(View.GONE);
        }
    }

    private void setupDropdownClickListeners() {
        mDateSpinner.setOnClickListener(v -> mDateSpinner.showDropDown());
        mFajrSpinner.setOnClickListener(v -> mFajrSpinner.showDropDown());
        mDhuhrSpinner.setOnClickListener(v -> mDhuhrSpinner.showDropDown());
        mAsrSpinner.setOnClickListener(v -> mAsrSpinner.showDropDown());
        mMaghribSpinner.setOnClickListener(v -> mMaghribSpinner.showDropDown());
        mIshaSpinner.setOnClickListener(v -> mIshaSpinner.showDropDown());
        mJumaSpinner.setOnClickListener(v -> mJumaSpinner.showDropDown());
        if (mSpinnerMissingHandling != null) {
            mSpinnerMissingHandling.setOnClickListener(v -> mSpinnerMissingHandling.showDropDown());
        }
    }

    private int findBestMatch(String[] tokens, String... keywords) {
        for (int i = 0; i < tokens.length; i++) {
            String t = tokens[i].trim().toLowerCase(Locale.US);
            for (String kw : keywords) {
                if (t.contains(kw)) return i;
            }
        }
        return -1;
    }

    private void setSpinnerSelection(AutoCompleteTextView spinner, int index) {
        if (index >= 0 && index < mColumnNames.size()) {
            spinner.setText(mColumnNames.get(index), false);
        }
    }

    private void setSpinnerSelectionWithNone(AutoCompleteTextView spinner, int rawColIndex) {
        if (rawColIndex >= 0 && rawColIndex < mColumnNames.size()) {
            spinner.setText(mColumnNames.get(rawColIndex), false);
        } else {
            spinner.setText(getString(R.string.none), false);
        }
    }

    private int getSelectedColumnIndex(AutoCompleteTextView spinner) {
        String text = spinner.getText().toString();
        if (text.equals(getString(R.string.none)) || text.isEmpty()) return -1;
        for (int i = 0; i < mColumnNames.size(); i++) {
            if (mColumnNames.get(i).equals(text)) return i;
        }
        return -1;
    }

    private void updatePrayerAdapters() {
        int dateColIndex = getSelectedColumnIndex(mDateSpinner);
        List<String> availableColumns = new ArrayList<>();
        for (int i = 0; i < mColumnNames.size(); i++) {
            if (i != dateColIndex) {
                availableColumns.add(mColumnNames.get(i));
            }
        }

        List<String> optionsWithNone = new ArrayList<>(availableColumns);
        optionsWithNone.add(0, getString(R.string.none));

        ArrayAdapter<String> adapterWithNone = new ArrayAdapter<>(requireContext(), R.layout.dropdown_item_relational, optionsWithNone);

        mFajrSpinner.setAdapter(adapterWithNone);
        mDhuhrSpinner.setAdapter(adapterWithNone);
        mAsrSpinner.setAdapter(adapterWithNone);
        mMaghribSpinner.setAdapter(adapterWithNone);
        mIshaSpinner.setAdapter(adapterWithNone);
        mJumaSpinner.setAdapter(adapterWithNone);

        checkAndResetSpinner(mFajrSpinner, dateColIndex);
        checkAndResetSpinner(mDhuhrSpinner, dateColIndex);
        checkAndResetSpinner(mAsrSpinner, dateColIndex);
        checkAndResetSpinner(mMaghribSpinner, dateColIndex);
        checkAndResetSpinner(mIshaSpinner, dateColIndex);
        checkAndResetSpinner(mJumaSpinner, dateColIndex);
    }

    private void checkAndResetSpinner(AutoCompleteTextView spinner, int excludedColIndex) {
        int selIdx = getSelectedColumnIndex(spinner);
        if (selIdx == excludedColIndex) {
            spinner.setText(getString(R.string.none), false);
        }
    }

    private void processImport() {
        if (getContext() == null || mRows == null || mRows.isEmpty()) return;
        final Context appContext = getContext().getApplicationContext();
        final FragmentManager fm = getParentFragmentManager();
        final FragmentManager actFm = getActivity() != null ? getActivity().getSupportFragmentManager() : null;

        int dateCol = getSelectedColumnIndex(mDateSpinner);
        int fajrCol = getSelectedColumnIndex(mFajrSpinner);
        int dhuhrCol = getSelectedColumnIndex(mDhuhrSpinner);
        int asrCol = getSelectedColumnIndex(mAsrSpinner);
        int maghribCol = getSelectedColumnIndex(mMaghribSpinner);
        int ishaCol = getSelectedColumnIndex(mIshaSpinner);
        int jumaCol = getSelectedColumnIndex(mJumaSpinner);

        String name = mNameEdit.getText() != null ? mNameEdit.getText().toString().trim() : "";
        if (name.isEmpty()) name = mAutoName;

        String missingStrategy = mSpinnerMissingHandling != null && mSpinnerMissingHandling.getText() != null
            ? mSpinnerMissingHandling.getText().toString().trim()
            : CustomMasjidCsvParser.STRATEGY_FILL_FORWARD;
        if (missingStrategy.isEmpty()) {
            missingStrategy = CustomMasjidCsvParser.STRATEGY_FILL_FORWARD;
        }

        final String finalName = name;
        final String finalStrategy = missingStrategy;
        final int headerRowIdx = CustomMasjidCsvParser.findHeaderRowIndex(mRows);

        LogUtils.i("STAGE 4 [%s]: Column mapping configured (dateCol=%d, fajrCol=%d, dhuhrCol=%d, asrCol=%d, maghribCol=%d, ishaCol=%d, jumaCol=%d, name=%s, strategy=%s)",
            mImportId, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol, finalName, finalStrategy);

        AppExecutors.getDiskIO().execute(() -> {
            try {
                LogUtils.i("STAGE 5 [%s]: Starting parseWithColumnMapping (rows=%d, headerIdx=%d)",
                    mImportId, mRows.size(), headerRowIdx);

                CustomMasjidCsvParser.ParsedResult result = CustomMasjidCsvParser.parseWithColumnMapping(
                    mRows, headerRowIdx, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol, finalName, finalStrategy);
                LogUtils.i("STAGE 5 SUCCESS [%s]: Parsed %d entries for masjid '%s'", mImportId, result.entries().size(), result.masjidName());

                SalahDatabase db = SalahDatabase.getDatabase(appContext);
                CustomMasjid customMasjid = new CustomMasjid();
                customMasjid.name = result.masjidName();

                long customMasjidId = db.customMasjidDao().insert(customMasjid);
                LogUtils.i("STAGE 6 [%s]: Inserted CustomMasjid into DB with ID: %d", mImportId, customMasjidId);

                for (CustomMasjidTimetableEntry entry : result.entries()) {
                    entry.customMasjidId = customMasjidId;
                }
                db.customMasjidTimetableEntryDao().insertAll(result.entries());
                LogUtils.i("STAGE 6 [%s]: Inserted %d timetable entries into DB", mImportId, result.entries().size());

                boolean hasFajr = false, hasDhuhr = false, hasAsr = false, hasMaghrib = false, hasIsha = false, hasJuma = false;
                for (CustomMasjidTimetableEntry entry : result.entries()) {
                    if (entry.fajr != null && !entry.fajr.isEmpty()) hasFajr = true;
                    if (entry.dhuhr != null && !entry.dhuhr.isEmpty()) hasDhuhr = true;
                    if (entry.asr != null && !entry.asr.isEmpty()) hasAsr = true;
                    if (entry.maghrib != null && !entry.maghrib.isEmpty()) hasMaghrib = true;
                    if (entry.isha != null && !entry.isha.isEmpty()) hasIsha = true;
                    if (entry.juma != null && !entry.juma.isEmpty()) hasJuma = true;
                }

                String[] types = {"FAJR", "DHUHR", "JUMA", "ASR", "MAGHRIB", "ISHA"};
                boolean[] hasTypes = {hasFajr, hasDhuhr, hasJuma, hasAsr, hasMaghrib, hasIsha};
                for (int i = 0; i < types.length; i++) {
                    if (hasTypes[i]) {
                        MasjidEvent event = new MasjidEvent();
                        event.customMasjidId = customMasjidId;
                        event.masjidId = 0;
                        event.salahType = types[i];
                        event.isSelected = true;
                        event.isManuallyDeselected = false;
                        db.masjidEventDao().insert(event);
                    }
                }
                LogUtils.i("STAGE 6 [%s]: Created MasjidEvents for configured prayer types", mImportId);

                SalahAlarmSyncManager.syncSelectedRulesToAlarms(appContext);
                SalahAlarmSyncManager.scheduleAllMasjidDnd(appContext);
                LogUtils.i("STAGE 6 SUCCESS [%s]: Alarm rules and DND scheduled", mImportId);

                AppExecutors.getMainThread().post(() -> {
                    LogUtils.i("STAGE 7 [%s]: Dispatching fragment result for masjid import", mImportId);
                    Bundle res = new Bundle();
                    res.putLong("selected_masjid_id", customMasjidId);
                    res.putBoolean("selected_is_custom", true);
                    fm.setFragmentResult("masjid_updated", res);
                    if (actFm != null && actFm != fm) {
                        actFm.setFragmentResult("masjid_updated", res);
                    }
                    UiDataModel.getUiDataModel().setSelectedTab(UiDataModel.Tab.MASJID);
                    if (isAdded()) {
                        Toast.makeText(requireContext(), getString(R.string.masjid_import_success_format, result.entries().size(), result.masjidName()), Toast.LENGTH_LONG).show();
                        dismiss();
                    }
                });
            } catch (CustomMasjidCsvParser.ValidationException ve) {
                LogUtils.e("STAGE 5/6 VALIDATION ERROR [%s] during spreadsheet import", mImportId, ve);
                AppExecutors.getMainThread().post(() -> {
                    if (isAdded()) {
                        new AlertDialog.Builder(requireContext())
                            .setTitle(R.string.masjid_column_mapping_error)
                            .setMessage(getString(R.string.masjid_import_error_message_format, ve.getMessage(), mImportId))
                            .setPositiveButton(android.R.string.ok, null)
                            .setNeutralButton(R.string.masjid_export_logs, (d, w) -> {
                                try {
                                    mExportLogLauncher.launch("Salarm_Logs_" + mImportId + ".zip");
                                } catch (Exception ignored) {
                                }
                            })
                            .show();
                    }
                });
            } catch (Throwable e) {
                LogUtils.e("STAGE 5/6 FATAL ERROR [%s]: Failed to import spreadsheet with custom mapping", mImportId, e);
                AppExecutors.getMainThread().post(() -> {
                    if (isAdded()) {
                        new AlertDialog.Builder(requireContext())
                            .setTitle(R.string.masjid_import_error)
                            .setMessage(getString(R.string.masjid_import_error_message_format, getString(R.string.masjid_import_failed_format, e.getMessage()), mImportId))
                            .setPositiveButton(android.R.string.ok, null)
                            .setNeutralButton(R.string.masjid_export_logs, (d, w) -> {
                                try {
                                    mExportLogLauncher.launch("Salarm_Logs_" + mImportId + ".zip");
                                } catch (Exception ignored) {
                                }
                            })
                            .show();
                    }
                });
            }
        });
    }
}
