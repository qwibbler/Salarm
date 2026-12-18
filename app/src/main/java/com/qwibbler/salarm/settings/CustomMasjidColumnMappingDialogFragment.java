package com.qwibbler.salarm.settings;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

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
    private List<String[]> mRows;
    private String mAutoName = "Masjid";
    private EditText mNameEdit;
    private TableLayout mPreviewTableLayout;
    private TextView mPreviewMoreText;
    private AutoCompleteTextView mDateSpinner;
    private AutoCompleteTextView mFajrSpinner;
    private AutoCompleteTextView mDhuhrSpinner;
    private AutoCompleteTextView mAsrSpinner;
    private AutoCompleteTextView mMaghribSpinner;
    private AutoCompleteTextView mIshaSpinner;
    private AutoCompleteTextView mJumaSpinner;

    public static CustomMasjidColumnMappingDialogFragment newInstance(List<String[]> rows, String autoName) {
        CustomMasjidColumnMappingDialogFragment fragment = new CustomMasjidColumnMappingDialogFragment();
        fragment.mRows = rows;
        if (autoName != null && !autoName.trim().isEmpty()) {
            fragment.mAutoName = autoName.trim();
        }
        return fragment;
    }

    public static void show(FragmentManager manager, List<String[]> rows, String autoName) {
        Utils.showDialogFragment(manager, newInstance(rows, autoName), TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Context context = requireContext();
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_custom_masjid_column_mapping, null);

        mNameEdit = view.findViewById(R.id.masjid_name_edit);
        mPreviewTableLayout = view.findViewById(R.id.preview_table_layout);
        mPreviewMoreText = view.findViewById(R.id.preview_more_text);

        mDateSpinner = view.findViewById(R.id.spinner_date);
        mFajrSpinner = view.findViewById(R.id.spinner_fajr);
        mDhuhrSpinner = view.findViewById(R.id.spinner_dhuhr);
        mAsrSpinner = view.findViewById(R.id.spinner_asr);
        mMaghribSpinner = view.findViewById(R.id.spinner_maghrib);
        mIshaSpinner = view.findViewById(R.id.spinner_isha);
        mJumaSpinner = view.findViewById(R.id.spinner_juma);

        mNameEdit.setText("");

        setupPreviewAndColumns();

        return CustomDialog.create(
            context,
            R.style.RelationalAlarmDialogTheme,
            null,
            getString(R.string.masjid_import_spreadsheet_dialog_title),
            null,
            view,
            "Import",
            (dialog, which) -> processImport(),
            getString(android.R.string.cancel),
            null,
            null,
            null,
            null,
            CustomDialog.SoftInputMode.NONE
        );
    }

    private void setupPreviewAndColumns() {
        if (mPreviewTableLayout == null) return;
        mPreviewTableLayout.removeAllViews();

        if (mRows == null || mRows.isEmpty()) {
            TableRow row = new TableRow(requireContext());
            TextView tv = new TextView(requireContext());
            tv.setText("No rows found in spreadsheet.");
            tv.setPadding(16, 10, 16, 10);
            row.addView(tv);
            mPreviewTableLayout.addView(row);
            if (mPreviewMoreText != null) mPreviewMoreText.setVisibility(View.GONE);
            return;
        }

        // Determine header row and column names
        String[] headerTokens = mRows.get(0);

        mColumnNames.clear();
        for (int i = 0; i < headerTokens.length; i++) {
            String colName = headerTokens[i].trim();
            if (colName.isEmpty()) colName = "Column " + (i + 1);
            mColumnNames.add("Col " + (i + 1) + ": " + colName);
        }

        List<String> optionsWithNone = new ArrayList<>(mColumnNames);
        optionsWithNone.add(0, "None");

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

        // Auto-detect best column indices based on header tokens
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

        mDateSpinner.setOnItemClickListener((parent, view1, position, id) -> updatePrayerAdapters());
        mDateSpinner.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updatePrayerAdapters();
            }
        });

        // Build preview table showing header + first 3-5 rows
        Context context = requireContext();
        int previewLines = Math.min(6, mRows.size());
        for (int r = 0; r < previewLines; r++) {
            String[] tokens = mRows.get(r);
            TableRow tableRow = new TableRow(context);
            tableRow.setLayoutParams(new TableLayout.LayoutParams(
                TableLayout.LayoutParams.WRAP_CONTENT,
                TableLayout.LayoutParams.WRAP_CONTENT));

            for (String token : tokens) {
                TextView cell = new TextView(context);
                cell.setText(token != null ? token : "");
                cell.setPadding(16, 10, 16, 10);
                cell.setTextSize(12);
                if (r == 0) {
                    cell.setTypeface(null, Typeface.BOLD);
                    cell.setTextColor(MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.BLACK));
                } else {
                    cell.setTextColor(MaterialColors.getColor(context, android.R.attr.textColorPrimary, Color.BLACK));
                }
                tableRow.addView(cell);
            }
            mPreviewTableLayout.addView(tableRow);
        }

        if (mRows.size() > previewLines) {
            if (mPreviewMoreText != null) {
                mPreviewMoreText.setVisibility(View.VISIBLE);
                mPreviewMoreText.setText("... (" + (mRows.size() - previewLines) + " more rows)");
            }
        } else {
            if (mPreviewMoreText != null) {
                mPreviewMoreText.setVisibility(View.GONE);
            }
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
        int index = rawColIndex + 1; // "None" is at position 0
        if (index >= 0 && index < mColumnNames.size() + 1) {
            List<String> options = new ArrayList<>(mColumnNames);
            options.add(0, "None");
            spinner.setText(options.get(index), false);
        }
    }

    private int getSelectedColumnIndex(AutoCompleteTextView spinner) {
        String text = spinner.getText().toString();
        if (text.equals("None") || text.isEmpty()) return -1;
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
        optionsWithNone.add(0, "None");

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
            spinner.setText("None", false);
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

        final String finalName = name;

        AppExecutors.getDiskIO().execute(() -> {
            try {
                CustomMasjidCsvParser.ParsedResult result = CustomMasjidCsvParser.parseWithColumnMapping(
                    mRows, 0, dateCol, fajrCol, dhuhrCol, asrCol, maghribCol, ishaCol, jumaCol, finalName);

                SalahDatabase db = SalahDatabase.getDatabase(appContext);
                CustomMasjid customMasjid = new CustomMasjid();
                customMasjid.name = result.masjidName();

                long customMasjidId = db.customMasjidDao().insert(customMasjid);

                for (CustomMasjidTimetableEntry entry : result.entries()) {
                    entry.customMasjidId = customMasjidId;
                }
                db.customMasjidTimetableEntryDao().insertAll(result.entries());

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

                SalahAlarmSyncManager.syncSelectedRulesToAlarms(appContext);
                SalahAlarmSyncManager.scheduleAllMasjidDnd(appContext);

                AppExecutors.getMainThread().post(() -> {
                    Bundle res = new Bundle();
                    res.putLong("selected_masjid_id", customMasjidId);
                    res.putBoolean("selected_is_custom", true);
                    fm.setFragmentResult("masjid_updated", res);
                    fm.setFragmentResult("masjid_imported", res);
                    if (actFm != null && actFm != fm) {
                        actFm.setFragmentResult("masjid_updated", res);
                        actFm.setFragmentResult("masjid_imported", res);
                    }
                    UiDataModel.getUiDataModel().setSelectedTab(UiDataModel.Tab.MASJID);
                    if (isAdded()) {
                        Toast.makeText(requireContext(), "Imported " + result.entries().size() + " entries for " + result.masjidName(), Toast.LENGTH_LONG).show();
                        dismiss();
                    }
                });
            } catch (CustomMasjidCsvParser.ValidationException ve) {
                AppExecutors.getMainThread().post(() -> {
                    if (isAdded()) {
                        new AlertDialog.Builder(requireContext())
                            .setTitle("Column Mapping Error")
                            .setMessage(ve.getMessage())
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                    }
                });
            } catch (Exception e) {
                LogUtils.e("Failed to import spreadsheet with custom mapping", e);
                AppExecutors.getMainThread().post(() -> {
                    if (isAdded()) {
                        new AlertDialog.Builder(requireContext())
                            .setTitle("Import Error")
                            .setMessage("Failed to import spreadsheet: " + e.getMessage())
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                    }
                });
            }
        });
    }
}
