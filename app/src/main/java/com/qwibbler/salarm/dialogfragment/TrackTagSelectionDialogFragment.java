/*
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.qwibbler.salarm.dialogfragment;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.provider.Alarm;
import com.qwibbler.salarm.uicomponents.CustomDialog;

import java.util.ArrayList;
import java.util.List;

public class TrackTagSelectionDialogFragment extends DialogFragment {

    public static final String REQUEST_KEY = "track_tag_selection_request";
    public static final String RESULT_SELECTED_TAG = "result_selected_tag";
    private static final String ARG_CURRENT_TAG = "arg_current_tag";

    private String mSelectedTag;

    public static TrackTagSelectionDialogFragment newInstance(@Nullable String currentTag) {
        Bundle args = new Bundle();
        if (currentTag != null) {
            args.putString(ARG_CURRENT_TAG, currentTag);
        }
        TrackTagSelectionDialogFragment fragment = new TrackTagSelectionDialogFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        if (getArguments() != null) {
            mSelectedTag = getArguments().getString(ARG_CURRENT_TAG);
        }

        List<String> existingTags = Alarm.getTagsByUsage(requireContext().getContentResolver());

        View customView = getLayoutInflater().inflate(R.layout.dialog_track_tag_selection, null);
        ListView listView = customView.findViewById(R.id.tag_list_view);

        List<String> displayItems = new ArrayList<>();
        displayItems.add(getString(R.string.none));
        displayItems.addAll(existingTags);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
            requireContext(),
            android.R.layout.simple_list_item_single_choice,
            displayItems
        );

        listView.setAdapter(adapter);
        listView.setChoiceMode(ListView.CHOICE_MODE_SINGLE);

        if (mSelectedTag != null && existingTags.contains(mSelectedTag)) {
            int pos = existingTags.indexOf(mSelectedTag) + 1;
            listView.setItemChecked(pos, true);
            listView.setSelection(pos);
        } else {
            listView.setItemChecked(0, true);
        }

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position == 0) {
                mSelectedTag = null;
            } else {
                mSelectedTag = existingTags.get(position - 1);
            }
        });

        return CustomDialog.create(
            requireContext(),
            null,
            null,
            getString(R.string.select_tag_to_track),
            null,
            customView,
            getString(android.R.string.ok),
            (d, w) -> {
                int checkedPos = listView.getCheckedItemPosition();
                if (checkedPos == 0) {
                    mSelectedTag = null;
                } else if (checkedPos != ListView.INVALID_POSITION && checkedPos - 1 < existingTags.size()) {
                    mSelectedTag = existingTags.get(checkedPos - 1);
                }
                notifyTagSelected(mSelectedTag);
            },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            null,
            CustomDialog.SoftInputMode.NONE
        );
    }

    private void notifyTagSelected(@Nullable String tag) {
        Bundle result = new Bundle();
        result.putString(RESULT_SELECTED_TAG, tag);
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
    }
}
