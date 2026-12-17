package com.qwibbler.salarm.salah.timesheet;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputEditText;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.base.AppExecutors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ChooseColumnsDialogFragment extends DialogFragment {

    public interface OnColumnsSavedListener {
        void onColumnsSaved();
    }

    private OnColumnsSavedListener mListener;
    private ColumnsAdapter mAdapter;
    private ItemTouchHelper mItemTouchHelper;
    private List<TimesheetColumnItem> mItems = new ArrayList<>();

    public void setOnColumnsSavedListener(OnColumnsSavedListener listener) {
        this.mListener = listener;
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
        View view = inflater.inflate(R.layout.dialog_choose_columns, container, false);

        RecyclerView recyclerView = view.findViewById(R.id.columns_recycler_view);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));

        mAdapter = new ColumnsAdapter(itemTouchHelper -> mItemTouchHelper = itemTouchHelper);
        recyclerView.setAdapter(mAdapter);

        ItemTouchHelper.Callback callback = new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                int fromPos = viewHolder.getBindingAdapterPosition();
                int toPos = target.getBindingAdapterPosition();
                if (fromPos != RecyclerView.NO_POSITION && toPos != RecyclerView.NO_POSITION) {
                    mAdapter.onItemMove(fromPos, toPos);
                    return true;
                }
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
            }

            @Override
            public boolean isItemViewSwipeEnabled() {
                return false;
            }
        };

        mItemTouchHelper = new ItemTouchHelper(callback);
        mItemTouchHelper.attachToRecyclerView(recyclerView);

        view.findViewById(R.id.button_cancel).setOnClickListener(v -> dismiss());
        view.findViewById(R.id.button_save).setOnClickListener(v -> saveAndDismiss());

        loadColumns();

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null && dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    private void loadColumns() {
        Context context = getContext();
        if (context == null) return;

        AppExecutors.getDiskIO().execute(() -> {
            List<TimesheetColumnItem> columns = TimesheetRepository.loadColumnConfiguration(context);
            AppExecutors.getMainThread().post(() -> {
                mItems = new ArrayList<>();
                for (TimesheetColumnItem item : columns) {
                    mItems.add(new TimesheetColumnItem(item));
                }
                mAdapter.setItems(mItems);
            });
        });
    }

    private void saveAndDismiss() {
        Context context = getContext();
        if (context == null) return;

        List<TimesheetColumnItem> itemsToSave = mAdapter.getItems();
        AppExecutors.getDiskIO().execute(() -> {
            TimesheetRepository.saveColumnConfiguration(context, itemsToSave);
            AppExecutors.getMainThread().post(() -> {
                if (mListener != null) {
                    mListener.onColumnsSaved();
                }
                dismiss();
            });
        });
    }

    private void showRenameDialog(TimesheetColumnItem item, int position) {
        Context context = getContext();
        if (context == null) return;

        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_rename_column, null);
        TextView origLabel = dialogView.findViewById(R.id.original_event_label);
        TextInputEditText input = dialogView.findViewById(R.id.custom_name_input);

        origLabel.setText(getString(R.string.masjid_rule_description_base, "", item.originalName).trim());
        if (item.getCustomName() != null) {
            input.setText(item.getCustomName());
            input.setSelection(item.getCustomName().length());
        }

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(dialogView)
                .create();

        dialogView.findViewById(R.id.button_clear_name).setOnClickListener(v -> {
            item.setCustomName(null);
            mAdapter.notifyItemChanged(position);
            dialog.dismiss();
        });

        dialogView.findViewById(R.id.button_cancel).setOnClickListener(v -> dialog.dismiss());

        dialogView.findViewById(R.id.button_save).setOnClickListener(v -> {
            CharSequence text = input.getText();
            String custom = text != null ? text.toString().trim() : "";
            item.setCustomName(custom.isEmpty() ? null : custom);
            mAdapter.notifyItemChanged(position);
            dialog.dismiss();
        });

        dialog.show();
    }

    private class ColumnsAdapter extends RecyclerView.Adapter<ColumnsAdapter.ViewHolder> {

        private List<TimesheetColumnItem> mList = new ArrayList<>();

        ColumnsAdapter(OnTouchHelperReady touchReady) {
        }

        void setItems(List<TimesheetColumnItem> items) {
            mList = items;
            notifyDataSetChanged();
        }

        List<TimesheetColumnItem> getItems() {
            return mList;
        }

        void onItemMove(int fromPosition, int toPosition) {
            if (fromPosition < toPosition) {
                for (int i = fromPosition; i < toPosition; i++) {
                    Collections.swap(mList, i, i + 1);
                }
            } else {
                for (int i = fromPosition; i > toPosition; i--) {
                    Collections.swap(mList, i, i - 1);
                }
            }
            notifyItemMoved(fromPosition, toPosition);
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_choose_column, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            TimesheetColumnItem item = mList.get(position);
            holder.title.setText(item.getChooseColumnsDisplayName());
            holder.checkBox.setChecked(item.isSelected());

            holder.itemView.setOnClickListener(v -> {
                item.setSelected(!item.isSelected());
                holder.checkBox.setChecked(item.isSelected());
            });

            if (holder.editButton != null) {
                holder.editButton.setOnClickListener(v -> {
                    int pos = holder.getBindingAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION) {
                        showRenameDialog(mList.get(pos), pos);
                    }
                });
            }

            holder.itemView.setOnLongClickListener(v -> {
                int pos = holder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    showRenameDialog(mList.get(pos), pos);
                    return true;
                }
                return false;
            });

            holder.dragHandle.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    if (mItemTouchHelper != null) {
                        mItemTouchHelper.startDrag(holder);
                    }
                }
                return false;
            });
        }

        @Override
        public int getItemCount() {
            return mList.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            ImageView dragHandle;
            CheckBox checkBox;
            TextView title;
            View editButton;

            ViewHolder(View itemView) {
                super(itemView);
                dragHandle = itemView.findViewById(R.id.drag_handle);
                checkBox = itemView.findViewById(R.id.column_checkbox);
                title = itemView.findViewById(R.id.column_title);
                editButton = itemView.findViewById(R.id.btn_edit_name);
            }
        }
    }

    private interface OnTouchHelperReady {
        void onReady(ItemTouchHelper touchHelper);
    }
}
