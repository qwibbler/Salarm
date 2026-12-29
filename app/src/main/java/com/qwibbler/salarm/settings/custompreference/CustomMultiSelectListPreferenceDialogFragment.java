// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.MultiSelectListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.uicomponents.CustomDialog;
import com.qwibbler.salarm.utils.Utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A dialog fragment that displays the selectable entries of a {@link MultiSelectListPreference} using a custom Material-styled layout with drag-and-drop reordering.
 */
public class CustomMultiSelectListPreferenceDialogFragment extends DialogFragment {

    private static final String TAG = "custom_multi_list_pref_dialog";

    private static final String ARG_PREF_KEY = "arg_pref_key";
    private static final String ARG_TITLE = "title";
    private static final String ARG_ENTRIES = "entries";
    private static final String ARG_ENTRY_VALUES = "entry_values";
    private static final String ARG_CURRENT_VALUES = "current_values";
    private static final String SAVE_STATE_VALUES = "save_state_values";
    private static final String SAVE_STATE_ORDER = "save_state_order";

    private MultiSelectListPreference preference;

    private List<TabItem> mItems = new ArrayList<>();
    private ItemTouchHelper mItemTouchHelper;
    private TabAdapter mAdapter;

    public static class TabItem {
        CharSequence entry;
        String value;
        boolean checked;

        TabItem(CharSequence entry, String value, boolean checked) {
            this.entry = entry;
            this.value = value;
            this.checked = checked;
        }
    }

    /**
     * Creates a new instance of {@link CustomMultiSelectListPreferenceDialogFragment} for use
     * in the settings screen, allowing the user to select a value from a list of options.
     *
     * <p>This method extracts all necessary information from the provided
     * {@link MultiSelectListPreference}, including its key, title, entries, entry values,
     * and currently selected value. These details are then passed to the dialog so it
     * can display the correct options and highlight the active selection.</p>
     *
     * @param pref The {@link MultiSelectListPreference} associated with this dialog.
     *             Its configuration and current value will be used to initialize the dialog.
     * @return A fully configured instance of {@link CustomListPreferenceDialogFragment} ready to be displayed.
     */
    public static CustomMultiSelectListPreferenceDialogFragment newInstance(MultiSelectListPreference pref) {
        Bundle args = new Bundle();
        args.putString(ARG_PREF_KEY, pref.getKey());
        args.putCharSequence(ARG_TITLE, pref.getTitle());
        args.putCharSequenceArray(ARG_ENTRIES, pref.getEntries());
        args.putCharSequenceArray(ARG_ENTRY_VALUES, pref.getEntryValues());
        args.putStringArray(ARG_CURRENT_VALUES, pref.getValues().toArray(new String[0]));

        CustomMultiSelectListPreferenceDialogFragment frag = new CustomMultiSelectListPreferenceDialogFragment();
        frag.setArguments(args);
        return frag;
    }

    /**
     * Displays {@link CustomMultiSelectListPreferenceDialogFragment}.
     */
    public static void show(FragmentManager manager, CustomMultiSelectListPreferenceDialogFragment fragment) {
        Utils.showDialogFragment(manager, fragment, TAG);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        ArrayList<String> values = new ArrayList<>();
        ArrayList<String> order = new ArrayList<>();
        for (TabItem item : mItems) {
            if (item.checked) {
                values.add(item.value);
            }
            order.add(item.value);
        }
        outState.putStringArrayList(SAVE_STATE_VALUES, values);
        outState.putStringArrayList(SAVE_STATE_ORDER, order);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Context context = requireContext();
        resolvePreferenceIfNeeded();

        Bundle args = requireArguments();
        CharSequence title = args.getCharSequence(ARG_TITLE);
        CharSequence[] entries = args.getCharSequenceArray(ARG_ENTRIES);
        CharSequence[] entryValues = args.getCharSequenceArray(ARG_ENTRY_VALUES);

        if (entries == null || entryValues == null) {
            entries = new CharSequence[0];
            entryValues = new CharSequence[0];
        }

        Set<String> currentValues = new HashSet<>();
        if (savedInstanceState != null && savedInstanceState.containsKey(SAVE_STATE_VALUES)) {
            // Restoring after screen rotation
            ArrayList<String> savedValues = savedInstanceState.getStringArrayList(SAVE_STATE_VALUES);

            if (savedValues != null) {
                currentValues.addAll(savedValues);
            }
        } else {
            // First opening: take the preference values
            String[] currentValuesArray = args.getStringArray(ARG_CURRENT_VALUES);

            if (currentValuesArray != null) {
                currentValues.addAll(Arrays.asList(currentValuesArray));
            }
        }

        SharedPreferences prefs = getDefaultSharedPreferences(context);
        List<String> orderedKeys = SettingsDAO.getOrderedVisibleTabs(prefs);

        mItems.clear();
        List<CharSequence> entriesList = new ArrayList<>(Arrays.asList(entries));
        List<String> valuesList = new ArrayList<>();
        for (CharSequence ev : entryValues) {
            valuesList.add(ev.toString());
        }

        for (String key : orderedKeys) {
            int idx = valuesList.indexOf(key);
            if (idx >= 0) {
                mItems.add(new TabItem(entriesList.get(idx), valuesList.get(idx), currentValues.contains(valuesList.get(idx))));
                entriesList.remove(idx);
                valuesList.remove(idx);
            }
        }
        for (int i = 0; i < valuesList.size(); i++) {
            mItems.add(new TabItem(entriesList.get(i), valuesList.get(i), currentValues.contains(valuesList.get(i))));
        }

        if (savedInstanceState != null && savedInstanceState.containsKey(SAVE_STATE_ORDER)) {
            ArrayList<String> savedOrder = savedInstanceState.getStringArrayList(SAVE_STATE_ORDER);
            if (savedOrder != null) {
                List<TabItem> reordered = new ArrayList<>();
                for (String val : savedOrder) {
                    for (TabItem item : mItems) {
                        if (item.value.equals(val)) {
                            reordered.add(item);
                            break;
                        }
                    }
                }
                for (TabItem item : mItems) {
                    if (!reordered.contains(item)) {
                        reordered.add(item);
                    }
                }
                mItems = reordered;
            }
        }

        View view = getLayoutInflater().inflate(R.layout.dialog_multi_list_preference_custom, null, false);
        RecyclerView recyclerView = view.findViewById(R.id.multi_selection_recycler_view);
        recyclerView.setLayoutManager(new LinearLayoutManager(context));

        mAdapter = new TabAdapter();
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

        return CustomDialog.create(
            context,
            null,
            null,
            title,
            null,
            view,
            getString(android.R.string.ok),
            (d, w) -> {
                Set<String> newValues = new HashSet<>();
                List<String> newOrder = new ArrayList<>();
                for (TabItem item : mItems) {
                    if (item.checked) {
                        newValues.add(item.value);
                    }
                    newOrder.add(item.value);
                }
                if (!newValues.isEmpty() && preference != null) {
                    SettingsDAO.setOrderedVisibleTabs(prefs, newOrder);
                    if (preference.callChangeListener(newValues)) {
                        preference.setValues(newValues);
                    }
                }
            },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            null,
            CustomDialog.SoftInputMode.NONE
        );
    }

    @Override
    public void onDestroy() {
        preference = null;
        super.onDestroy();
    }

    private void resolvePreferenceIfNeeded() {
        if (preference != null) {
            return;
        }

        String key = requireArguments().getString(ARG_PREF_KEY);
        Fragment parent = getParentFragment();
        if (!(parent instanceof PreferenceFragmentCompat preferenceFragmentCompat) || key == null) {
            return;
        }

        Preference pref = preferenceFragmentCompat.findPreference(key);
        if (pref instanceof MultiSelectListPreference multiSelectListPreference) {
            preference = multiSelectListPreference;
        }
    }

    private class TabAdapter extends RecyclerView.Adapter<TabAdapter.ViewHolder> {

        void onItemMove(int fromPosition, int toPosition) {
            if (fromPosition < toPosition) {
                for (int i = fromPosition; i < toPosition; i++) {
                    Collections.swap(mItems, i, i + 1);
                }
            } else {
                for (int i = fromPosition; i > toPosition; i--) {
                    Collections.swap(mItems, i, i - 1);
                }
            }
            notifyItemMoved(fromPosition, toPosition);
        }

        long countChecked() {
            long count = 0;
            for (TabItem item : mItems) {
                if (item.checked) count++;
            }
            return count;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_visible_tab, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            TabItem item = mItems.get(position);
            holder.title.setText(item.entry);
            holder.checkBox.setChecked(item.checked);

            long checkedCount = countChecked();
            holder.checkBox.setEnabled(checkedCount > 1 || !item.checked);

            holder.itemView.setOnClickListener(v -> {
                long currentChecked = countChecked();
                if (item.checked && currentChecked <= 1) {
                    return; // Cannot uncheck the last remaining tab
                }
                item.checked = !item.checked;
                notifyItemChanged(holder.getBindingAdapterPosition());
            });

            holder.dragHandle.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    if (mItemTouchHelper != null) {
                        mItemTouchHelper.startDrag(holder);
                    }
                } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    v.performClick();
                }
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView dragHandle;
            MaterialCheckBox checkBox;
            TextView title;

            ViewHolder(View itemView) {
                super(itemView);
                dragHandle = itemView.findViewById(R.id.drag_handle);
                checkBox = itemView.findViewById(R.id.tab_checkbox);
                title = itemView.findViewById(R.id.tab_title);
            }
        }
    }
}
