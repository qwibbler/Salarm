package com.qwibbler.salarm.salah.timesheet;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.base.AppExecutors;

import java.util.ArrayList;
import java.util.List;

public class SalahTimesheetDialogFragment extends DialogFragment {

    private HorizontalScrollView mHeaderScroll;
    private HorizontalScrollView mContentScroll;
    private RecyclerView mDateRecyclerView;
    private RecyclerView mDataRecyclerView;

    private View mLoadingState;
    private View mEmptyState;
    private View mTableContainer;

    private LinearLayout mEventHeadersContainer;

    private List<TimesheetColumnItem> mSelectedColumns = new ArrayList<>();
    private List<TimesheetRow> mRows = new ArrayList<>();

    private DateAdapter mDateAdapter;
    private DataAdapter mDataAdapter;

    private boolean mIsLeftScrolling = false;
    private boolean mIsRightScrolling = false;
    private boolean mIsExporting = false;

    private final ActivityResultLauncher<String> mCsvLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
        if (uri != null) {
            performExport(uri, true);
        }
    });

    private final ActivityResultLauncher<String> mXlsxLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), uri -> {
        if (uri != null) {
            performExport(uri, false);
        }
    });

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setStyle(DialogFragment.STYLE_NORMAL, R.style.Theme_Salarm);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Dialog dialog = super.onCreateDialog(savedInstanceState);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        return dialog;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.dialog_salah_timesheet, container, false);

        mHeaderScroll = view.findViewById(R.id.header_horizontal_scroll);
        mContentScroll = view.findViewById(R.id.content_horizontal_scroll);
        mEventHeadersContainer = view.findViewById(R.id.event_headers_container);

        mDateRecyclerView = view.findViewById(R.id.date_recycler_view);
        mDataRecyclerView = view.findViewById(R.id.data_recycler_view);

        mLoadingState = view.findViewById(R.id.loading_state_container);
        mEmptyState = view.findViewById(R.id.empty_state_container);
        mTableContainer = view.findViewById(R.id.table_content_container);

        mDateRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        mDataRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));

        mDateAdapter = new DateAdapter();
        mDataAdapter = new DataAdapter();

        mDateRecyclerView.setAdapter(mDateAdapter);
        mDataRecyclerView.setAdapter(mDataAdapter);

        setupScrollSynchronization();

        view.findViewById(R.id.button_close).setOnClickListener(v -> {
            if (!mIsExporting) {
                dismiss();
            }
        });

        View dateHeaderCell = view.findViewById(R.id.date_header_cell);
        if (dateHeaderCell != null) {
            dateHeaderCell.setOnLongClickListener(v -> {
                showDateFormatDialog();
                return true;
            });
        }

        mEmptyState.setOnClickListener(v -> showChooseColumnsDialog());

        view.findViewById(R.id.button_export_csv).setOnClickListener(v -> {
            if (!mSelectedColumns.isEmpty() && !mRows.isEmpty()) {
                mCsvLauncher.launch("Salah_Timesheet.csv");
            }
        });

        view.findViewById(R.id.button_export_xlsx).setOnClickListener(v -> {
            if (!mSelectedColumns.isEmpty() && !mRows.isEmpty()) {
                mXlsxLauncher.launch("Salah_Timesheet.xlsx");
            }
        });

        loadData();

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null && dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    private void setupScrollSynchronization() {
        // Synchronize Horizontal Scroll between Header and Content
        mContentScroll.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
            if (mHeaderScroll.getScrollX() != scrollX) {
                mHeaderScroll.scrollTo(scrollX, 0);
            }
        });

        mHeaderScroll.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
            if (mContentScroll.getScrollX() != scrollX) {
                mContentScroll.scrollTo(scrollX, 0);
            }
        });

        // Synchronize Vertical Scroll between Date RecyclerView and Data RecyclerView
        mDateRecyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (!mIsRightScrolling) {
                    mIsLeftScrolling = true;
                    mDataRecyclerView.scrollBy(0, dy);
                    mIsLeftScrolling = false;
                }
            }
        });

        mDataRecyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (!mIsLeftScrolling) {
                    mIsRightScrolling = true;
                    mDateRecyclerView.scrollBy(0, dy);
                    mIsRightScrolling = false;
                }
            }
        });
    }

    private void showChooseColumnsDialog() {
        ChooseColumnsDialogFragment dialog = new ChooseColumnsDialogFragment();
        dialog.setOnColumnsSavedListener(this::loadData);
        dialog.show(getParentFragmentManager(), "CHOOSE_COLUMNS_DIALOG");
    }

    private void showDateFormatDialog() {
        DateFormatDialogFragment dialog = new DateFormatDialogFragment();
        dialog.setOnDateFormatSavedListener(this::loadData);
        dialog.show(getParentFragmentManager(), "DATE_FORMAT_DIALOG");
    }

    private void loadData() {
        Context context = getContext();
        if (context == null) return;

        if (mRows.isEmpty()) {
            mLoadingState.setVisibility(View.VISIBLE);
            mEmptyState.setVisibility(View.GONE);
        }

        AppExecutors.getDiskIO().execute(() -> {
            List<TimesheetColumnItem> allColumns = TimesheetRepository.loadColumnConfiguration(context);
            List<TimesheetColumnItem> selected = new ArrayList<>();
            for (TimesheetColumnItem col : allColumns) {
                if (col.isSelected()) {
                    selected.add(col);
                }
            }

            String dateFormatPattern = TimesheetRepository.loadDateFormat(context);
            List<TimesheetRow> rows = TimesheetRepository.generateTimesheetRows(context, selected, dateFormatPattern);

            AppExecutors.getMainThread().post(() -> {
                if (!isAdded() || getContext() == null) return;
                mSelectedColumns = selected;
                mRows = rows;
                mLoadingState.setVisibility(View.GONE);

                if (selected.isEmpty()) {
                    mEmptyState.setVisibility(View.VISIBLE);
                    mTableContainer.setVisibility(View.GONE);
                } else {
                    mEmptyState.setVisibility(View.GONE);
                    mTableContainer.setVisibility(View.VISIBLE);

                    setupHeaders();
                    mDateAdapter.setRows(rows);
                    mDataAdapter.setData(selected, rows);
                }
            });
        });
    }

    private void setupHeaders() {
        Context context = getContext();
        if (context == null) return;

        mEventHeadersContainer.removeAllViews();
        int columnWidth = (int) (110 * context.getResources().getDisplayMetrics().density);

        @ColorInt int onSurfaceColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, Color.BLACK);

        TypedValue outValue = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
        int selectableRes = outValue.resourceId;

        for (int i = 0; i < mSelectedColumns.size(); i++) {
            TimesheetColumnItem col = mSelectedColumns.get(i);
            TextView headerText = new TextView(context);
            headerText.setLayoutParams(new LinearLayout.LayoutParams(columnWidth, ViewGroup.LayoutParams.MATCH_PARENT));
            headerText.setGravity(Gravity.CENTER);
            headerText.setPadding(8, 0, 8, 0);
            headerText.setText(col.getTableHeaderName());
            headerText.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelLarge);
            headerText.setTypeface(null, Typeface.BOLD);
            headerText.setTextColor(onSurfaceColor);
            headerText.setClickable(true);
            headerText.setFocusable(true);
            headerText.setBackgroundResource(selectableRes);

            headerText.setOnLongClickListener(v -> {
                showChooseColumnsDialog();
                return true;
            });

            mEventHeadersContainer.addView(headerText);

            if (i < mSelectedColumns.size() - 1) {
                View divider = new View(context);
                divider.setLayoutParams(new LinearLayout.LayoutParams(1, ViewGroup.LayoutParams.MATCH_PARENT));
                divider.setBackgroundColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOutlineVariant, Color.LTGRAY));
                mEventHeadersContainer.addView(divider);
            }
        }
    }

    private void performExport(Uri uri, boolean isCsv) {
        Context context = getContext();
        if (context == null) return;

        mIsExporting = true;
        setCancelable(false);
        Toast.makeText(context, "Exporting timesheet...", Toast.LENGTH_SHORT).show();

        AppExecutors.getDiskIO().execute(() -> {
            boolean success;
            if (isCsv) {
                success = TimesheetExporter.exportToCsv(context, uri, mSelectedColumns, mRows);
            } else {
                success = TimesheetExporter.exportToXlsx(context, uri, mSelectedColumns, mRows);
            }

            AppExecutors.getMainThread().post(() -> {
                if (!isAdded() || getContext() == null) return;
                mIsExporting = false;
                setCancelable(true);
                if (success) {
                    Toast.makeText(context, R.string.salah_timesheet_export_success, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(context, R.string.salah_timesheet_export_failed, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private static class DateAdapter extends RecyclerView.Adapter<DateAdapter.ViewHolder> {
        private List<TimesheetRow> mList = new ArrayList<>();

        void setRows(List<TimesheetRow> list) {
            mList = list;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_timesheet_date_cell, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Context context = holder.itemView.getContext();
            TimesheetRow row = mList.get(position);
            holder.text.setText(row.formattedDate);

            @ColorInt int onSurfaceColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, Color.BLACK);
            holder.text.setTextColor(onSurfaceColor);

            if (position % 2 == 1) {
                @ColorInt int altColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.LTGRAY);
                holder.itemView.setBackgroundColor(altColor);
            } else {
                @ColorInt int baseColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurface, Color.WHITE);
                holder.itemView.setBackgroundColor(baseColor);
            }
        }

        @Override
        public int getItemCount() {
            return mList.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView text;

            ViewHolder(View itemView) {
                super(itemView);
                text = itemView.findViewById(R.id.date_cell_text);
            }
        }
    }

    private static class DataAdapter extends RecyclerView.Adapter<DataAdapter.ViewHolder> {
        private List<TimesheetColumnItem> mCols = new ArrayList<>();
        private List<TimesheetRow> mList = new ArrayList<>();

        void setData(List<TimesheetColumnItem> cols, List<TimesheetRow> rows) {
            mCols = cols;
            mList = rows;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_timesheet_data_row, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Context context = holder.itemView.getContext();
            TimesheetRow row = mList.get(position);
            holder.container.removeAllViews();

            int columnWidth = (int) (110 * context.getResources().getDisplayMetrics().density);

            @ColorInt int onSurfaceColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, Color.BLACK);

            if (position % 2 == 1) {
                @ColorInt int altColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.LTGRAY);
                holder.itemView.setBackgroundColor(altColor);
            } else {
                @ColorInt int baseColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurface, Color.WHITE);
                holder.itemView.setBackgroundColor(baseColor);
            }

            for (int i = 0; i < mCols.size(); i++) {
                String val = (i < row.cellValues.size()) ? row.cellValues.get(i) : "";

                TextView cellText = new TextView(context);
                cellText.setLayoutParams(new LinearLayout.LayoutParams(columnWidth, ViewGroup.LayoutParams.MATCH_PARENT));
                cellText.setGravity(Gravity.CENTER);
                cellText.setPadding(8, 0, 8, 0);
                cellText.setText(val);
                cellText.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
                cellText.setTextColor(onSurfaceColor);

                holder.container.addView(cellText);

                if (i < mCols.size() - 1) {
                    View divider = new View(context);
                    divider.setLayoutParams(new LinearLayout.LayoutParams(1, ViewGroup.LayoutParams.MATCH_PARENT));
                    divider.setBackgroundColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOutlineVariant, Color.LTGRAY));
                    holder.container.addView(divider);
                }
            }
        }

        @Override
        public int getItemCount() {
            return mList.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            LinearLayout container;

            ViewHolder(View itemView) {
                super(itemView);
                container = itemView.findViewById(R.id.row_cells_container);
            }
        }
    }
}
