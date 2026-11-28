// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static androidx.core.util.TypedValueCompat.dpToPx;
import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.batoulapps.adhan.CalculationMethod;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.data.SettingsDAO;
import com.qwibbler.salarm.dialogfragment.SalahCustomCalcMethodDialogFragment;
import com.qwibbler.salarm.salah.SalahUtils;
import com.qwibbler.salarm.settings.PreferencesKeys;
import com.qwibbler.salarm.uicomponents.CustomDialog;
import com.qwibbler.salarm.utils.ThemeUtils;
import com.qwibbler.salarm.utils.Utils;

import java.util.Objects;

/**
 * A dialog fragment that displays the selectable entries of a
 * {@link ListPreference} using a custom Material-styled layout.
 *
 * <p>The dialog highlights the currently selected value and updates the
 * associated preference when the user selects a new option. The change
 * listener of the preference is invoked before applying the new value.</p>
 */
public class CustomListPreferenceDialogFragment extends DialogFragment {

    private static final String TAG = "custom_list_pref_dialog";

    private static final String ARG_PREF_KEY = "arg_pref_key";
    private static final String ARG_TITLE = "title";
    private static final String ARG_ENTRIES = "entries";
    private static final String ARG_ENTRY_VALUES = "entry_values";
    private static final String ARG_CURRENT_VALUE = "current_value";

    private ListPreference preference;

    /**
     * Creates a new instance of {@link CustomListPreferenceDialogFragment} for use
     * in the settings screen, allowing the user to select a value from a list of options.
     *
     * <p>This method extracts all necessary information from the provided
     * {@link ListPreference}, including its key, title, entries, entry values,
     * and currently selected value. These details are then passed to the dialog so it
     * can display the correct options and highlight the active selection.</p>
     *
     * @param pref The {@link ListPreference} associated with this dialog.
     *             Its configuration and current value will be used to initialize
     *             the dialog.
     * @return A fully configured instance of {@link CustomListPreferenceDialogFragment}
     * ready to be displayed.
     */
    public static CustomListPreferenceDialogFragment newInstance(ListPreference pref) {
        Bundle args = new Bundle();
        args.putString(ARG_PREF_KEY, pref.getKey());
        args.putCharSequence(ARG_TITLE, pref.getTitle());
        args.putCharSequenceArray(ARG_ENTRIES, pref.getEntries());
        args.putCharSequenceArray(ARG_ENTRY_VALUES, pref.getEntryValues());
        args.putString(ARG_CURRENT_VALUE, pref.getValue());

        CustomListPreferenceDialogFragment frag = new CustomListPreferenceDialogFragment();
        frag.setArguments(args);
        return frag;
    }

    /**
     * Displays {@link CustomListPreferenceDialogFragment}.
     */
    public static void show(FragmentManager manager, CustomListPreferenceDialogFragment fragment) {
        Utils.showDialogFragment(manager, fragment, TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        Context context = requireContext();

        resolvePreferenceIfNeeded();

        Bundle args = requireArguments();
        String prefKey = args.getString(ARG_PREF_KEY);
        CharSequence title = args.getCharSequence(ARG_TITLE);
        CharSequence[] entries = args.getCharSequenceArray(ARG_ENTRIES);
        CharSequence[] entryValues = args.getCharSequenceArray(ARG_ENTRY_VALUES);
        String currentValue = args.getString(ARG_CURRENT_VALUE);

        SharedPreferences prefs = getDefaultSharedPreferences(context);
        Typeface typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs));

        @SuppressLint("InflateParams")
        View listView = getLayoutInflater().inflate(R.layout.dialog_list_preference_custom, null);

        RadioGroup radioGroup = listView.findViewById(R.id.list_options);

        int currentIndex = -1;
        for (int i = 0; i < Objects.requireNonNull(entryValues).length; i++) {
            if (entryValues[i].equals(currentValue)) {
                currentIndex = i;
                break;
            }
        }

        boolean isCalcMethodPref = PreferencesKeys.KEY_SALAH_CALC_METHOD.equals(prefKey);
        boolean isHighLatRulePref = PreferencesKeys.KEY_SALAH_HIGH_LATITUDE_RULE.equals(prefKey);
        String[] highLatDescriptions = null;
        if (isHighLatRulePref) {
            highLatDescriptions = getResources().getStringArray(R.array.salah_high_lat_rule_descriptions);
        }

        for (int i = 0; i < Objects.requireNonNull(entries).length; i++) {
            final String val = entryValues[i].toString();

            if (isCalcMethodPref || isHighLatRulePref) {
                View itemView = getLayoutInflater().inflate(R.layout.item_list_preference_with_subtitle, radioGroup, false);
                MaterialRadioButton radioButton = itemView.findViewById(R.id.radio_button);
                TextView titleView = itemView.findViewById(R.id.item_title);
                TextView subtitleView = itemView.findViewById(R.id.item_subtitle);
                ImageView editButton = itemView.findViewById(R.id.item_edit_button);

                titleView.setText(entries[i]);
                titleView.setTypeface(typeface);
                subtitleView.setTypeface(typeface);

                if (isCalcMethodPref) {
                    try {
                        CalculationMethod m = CalculationMethod.valueOf(val);
                        subtitleView.setText(SalahUtils.getAngleSummary(context, m));
                    } catch (Exception e) {
                        subtitleView.setVisibility(View.GONE);
                    }

                    if ("OTHER".equals(val)) {
                        editButton.setVisibility(View.VISIBLE);
                        editButton.setOnClickListener(v -> {
                            SalahCustomCalcMethodDialogFragment dialog = SalahCustomCalcMethodDialogFragment.newInstance();
                            dialog.setOnCustomAnglesSavedListener((fajrAngle, ishaAngle, ishaInterval, encodedCustomStr) -> {
                                if (preference != null && preference.callChangeListener("OTHER")) {
                                    preference.setValue("OTHER");
                                }
                                dismiss();
                            });
                            SalahCustomCalcMethodDialogFragment.show(getParentFragmentManager(), dialog);
                        });
                    } else {
                        editButton.setVisibility(View.GONE);
                    }
                } else {
                    editButton.setVisibility(View.GONE);
                    if (highLatDescriptions != null && i < highLatDescriptions.length) {
                        subtitleView.setText(highLatDescriptions[i]);
                    } else {
                        subtitleView.setVisibility(View.GONE);
                    }
                }

                if (i == currentIndex) {
                    radioButton.setChecked(true);
                }

                itemView.setOnClickListener(v -> {
                    if (preference != null && preference.callChangeListener(val)) {
                        preference.setValue(val);
                    }
                    dismiss();
                });

                radioGroup.addView(itemView);
            } else {
                MaterialRadioButton radioButton = new MaterialRadioButton(context);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                radioButton.setLayoutParams(params);
                radioButton.setText(entries[i]);
                radioButton.setTag(i);
                radioButton.setPadding((int) dpToPx(20, getResources().getDisplayMetrics()), 0, 0, 0);
                radioButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                radioButton.setTypeface(typeface);

                if (i == currentIndex) {
                    radioButton.setChecked(true);
                }

                radioButton.setOnClickListener(v -> {
                    int index = (int) v.getTag();
                    String newValue = entryValues[index].toString();

                    if (preference != null && preference.callChangeListener(newValue)) {
                        preference.setValue(newValue);
                    }

                    dismiss();
                });

                radioGroup.addView(radioButton);
            }
        }

        return CustomDialog.create(
            context,
            null,
            null,
            title,
            null,
            listView,
            null,
            null,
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
        if (pref instanceof ListPreference ListPreference) {
            preference = ListPreference;
        }
    }

}
