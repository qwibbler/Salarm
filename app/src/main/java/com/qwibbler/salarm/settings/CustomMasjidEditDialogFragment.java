package com.qwibbler.salarm.settings;

import static androidx.core.util.TypedValueCompat.dpToPx;
import static com.qwibbler.salarm.SalarmApplication.getDefaultSharedPreferences;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_INTERNET_ACCESS_ALLOWED;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_INTERNET_ACCESS_ALLOWED;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.location.Address;
import android.location.Geocoder;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.textfield.TextInputEditText;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.salah.AndroidLocationProvider;
import com.qwibbler.salarm.salah.CitySearchDialogFragment;
import com.qwibbler.salarm.salah.CustomMasjid;
import com.qwibbler.salarm.salah.CustomMasjidCsvExporter;
import com.qwibbler.salarm.salah.CustomMasjidTimetableEntry;
import com.qwibbler.salarm.salah.MapPickerDialogFragment;
import com.qwibbler.salarm.salah.MasjidEvent;
import com.qwibbler.salarm.salah.NominatimClient;
import com.qwibbler.salarm.salah.SalahAlarmSyncManager;
import com.qwibbler.salarm.salah.SalahDatabase;
import com.qwibbler.salarm.salah.SalahTimezoneUtils;
import com.qwibbler.salarm.salah.SalahUtils;
import com.qwibbler.salarm.utils.InsetsUtils;
import com.qwibbler.salarm.utils.LogUtils;
import com.qwibbler.salarm.utils.ThemeUtils;
import com.qwibbler.salarm.utils.Utils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class CustomMasjidEditDialogFragment extends BottomSheetDialogFragment {

    private static final String ARG_CUSTOM_MASJID_ID = "arg_custom_masjid_id";
    private long mCustomMasjidId;
    private CustomMasjid mCustomMasjid;

    private ImageView mIconPreview;
    private View mBtnRemoveIcon;
    private TextView mNameText;
    private View mNameLayout;
    private TextInputEditText mNameEdit;

    private TextView mCoordinatesText;
    private TextView mTimezoneText;
    private TextInputEditText mAddressEdit;
    private TextInputEditText mCityEdit;
    private TextInputEditText mCountryEdit;
    private boolean mHasLocation = false;

    private ActivityResultLauncher<String> mPickIconLauncher;
    private ActivityResultLauncher<String> mExportCsvLauncher;

    public static void show(FragmentManager manager, long customMasjidId) {
        CustomMasjidEditDialogFragment fragment = new CustomMasjidEditDialogFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_CUSTOM_MASJID_ID, customMasjidId);
        fragment.setArguments(args);
        Utils.showDialogFragment(manager, fragment, "CustomMasjidEditDialogFragment");
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mPickIconLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) {
                processSelectedIcon(uri);
            }
        });

        mExportCsvLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
            if (uri != null && mCustomMasjid != null && isAdded()) {
                final Context appContext = requireContext().getApplicationContext();
                AppExecutors.getDiskIO().execute(() -> {
                    SalahDatabase db = SalahDatabase.getDatabase(appContext);
                    List<CustomMasjidTimetableEntry> entries = db.customMasjidTimetableEntryDao().getByCustomMasjidId(mCustomMasjid.id);
                    CustomMasjidCsvExporter.exportCsv(appContext, mCustomMasjid, entries, uri);
                });
            }
        });

        getChildFragmentManager().setFragmentResultListener("city_location_picked", this, (requestKey, result) -> {
            double lat = result.getDouble("latitude", 0.0);
            double lon = result.getDouble("longitude", 0.0);
            boolean hasLoc = result.getBoolean("has_location", true);
            String cityName = result.getString("city", null);
            String country = result.getString("country", null);
            String tzId = result.getString("timezone_id", null);

            if (mCustomMasjid != null && hasLoc && MapPickerDialogFragment.isValidCoordinates(lat, lon)) {
                mCustomMasjid.latitude = lat;
                mCustomMasjid.longitude = lon;
                mHasLocation = true;

                if (cityName != null && !cityName.trim().isEmpty() && mCityEdit != null) {
                    String[] parts = cityName.split(",");
                    mCityEdit.setText(parts[0].trim());
                }
                if (country != null && !country.trim().isEmpty() && mCountryEdit != null) {
                    mCountryEdit.setText(country.trim());
                }

                if (tzId != null && !tzId.trim().isEmpty()) {
                    mCustomMasjid.timezoneId = tzId;
                } else {
                    resolveLocationDetails(lat, lon);
                }

                updateLocationUI();
            }
        });

        getChildFragmentManager().setFragmentResultListener("map_location_picked", this, (requestKey, result) -> {
            double lat = result.getDouble("latitude", 0.0);
            double lon = result.getDouble("longitude", 0.0);
            boolean hasLoc = result.getBoolean("has_location", true);
            String address = result.getString("address", "");
            String cityName = result.getString("city", null);
            String country = result.getString("country", null);

            if (mCustomMasjid != null && hasLoc && MapPickerDialogFragment.isValidCoordinates(lat, lon)) {
                mCustomMasjid.latitude = lat;
                mCustomMasjid.longitude = lon;
                mHasLocation = true;

                if (address != null && mAddressEdit != null) {
                    mAddressEdit.setText(address.trim());
                }
                if (cityName != null && !cityName.trim().isEmpty() && mCityEdit != null) {
                    String[] parts = cityName.split(",");
                    mCityEdit.setText(parts[0].trim());
                }
                if (country != null && !country.trim().isEmpty() && mCountryEdit != null) {
                    mCountryEdit.setText(country.trim());
                }

                resolveLocationDetails(lat, lon);
                updateLocationUI();
            }
        });
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(savedInstanceState);

        Window window = dialog.getWindow();
        if (window != null) {
            ThemeUtils.allowDisplayCutout(window);
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
            Utils.setupTapToDismissKeyboard(window);
        }

        ViewGroup container = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        View view = getLayoutInflater().inflate(R.layout.dialog_edit_masjid, container, false);
        dialog.setContentView(view);

        BottomSheetBehavior<?> behavior = dialog.getBehavior();
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        behavior.setSkipCollapsed(true);

        int screenHeight = Resources.getSystem().getDisplayMetrics().heightPixels;
        int visualPadding = (int) dpToPx(8, getResources().getDisplayMetrics());

        InsetsUtils.doOnApplyWindowInsets(view, (v, insets) -> {
            int topInset = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top;
            behavior.setMaxHeight(screenHeight - topInset - visualPadding);
        });

        mNameText = view.findViewById(R.id.masjid_name_text);
        mNameLayout = view.findViewById(R.id.masjid_name_layout);
        mNameEdit = view.findViewById(R.id.masjid_name_edit);
        mIconPreview = view.findViewById(R.id.masjid_icon_preview);
        mBtnRemoveIcon = view.findViewById(R.id.btn_remove_masjid_icon);

        View mSelectLocationBtn = view.findViewById(R.id.btn_select_location);
        View mTimezoneRow = view.findViewById(R.id.masjid_timezone_row);
        TextView mLocationLabel = view.findViewById(R.id.masjid_location_label);

        mCoordinatesText = view.findViewById(R.id.masjid_coordinates_text);
        mTimezoneText = view.findViewById(R.id.masjid_timezone_text);
        mAddressEdit = view.findViewById(R.id.masjid_address_edit);
        mCityEdit = view.findViewById(R.id.masjid_city_edit);
        mCountryEdit = view.findViewById(R.id.masjid_country_edit);

        if (mLocationLabel != null) {
            mLocationLabel.setText(R.string.masjid_select_location_optional);
        }

        if (mSelectLocationBtn != null) {
            mSelectLocationBtn.setOnClickListener(v -> showLocationOptionsDialog());
        }

        if (mTimezoneRow != null) {
            mTimezoneRow.setOnClickListener(v -> showTimezonePicker());
        }

        // Hide normal calculation rows
        View calcRow = view.findViewById(R.id.masjid_calc_method_row);
        View highLatRow = view.findViewById(R.id.masjid_high_lat_rule_row);
        View madhabRow = view.findViewById(R.id.masjid_madhab_row);
        View intervalSec = view.findViewById(R.id.interval_section_container);
        View previewBtn = view.findViewById(R.id.preview_button);

        if (calcRow != null) calcRow.setVisibility(View.GONE);
        if (highLatRow != null) highLatRow.setVisibility(View.GONE);
        if (madhabRow != null) madhabRow.setVisibility(View.GONE);
        if (intervalSec != null) intervalSec.setVisibility(View.GONE);
        if (previewBtn != null) previewBtn.setVisibility(View.GONE);

        View mExportCsvRow = view.findViewById(R.id.masjid_export_xml_row);
        if (mExportCsvRow != null) {
            mExportCsvRow.setVisibility(View.VISIBLE);
            TextView title = mExportCsvRow.findViewById(android.R.id.text1);
            if (title == null) {
                for (int i = 0; i < ((ViewGroup) mExportCsvRow).getChildCount(); i++) {
                    View child = ((ViewGroup) mExportCsvRow).getChildAt(i);
                    if (child instanceof TextView) {
                        ((TextView) child).setText("Export Timetable CSV");
                    }
                }
            }
            mExportCsvRow.setOnClickListener(v -> {
                String fileName = (mCustomMasjid != null && mCustomMasjid.name != null && !mCustomMasjid.name.trim().isEmpty())
                    ? mCustomMasjid.name.trim().replaceAll("[^a-zA-Z0-9_-]", "_") + "_timetable.csv"
                    : "custom_masjid_timetable.csv";
                mExportCsvLauncher.launch(fileName);
            });
        }

        View deleteBtn = view.findViewById(R.id.delete_button);
        View mSaveBtn = view.findViewById(R.id.save_button);

        SharedPreferences prefs = getDefaultSharedPreferences(requireContext());
        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            prefs,
            mExportCsvRow,
            mSelectLocationBtn,
            mTimezoneRow
        );

        setupNameEditToggle();

        mCustomMasjidId = getArguments() != null ? getArguments().getLong(ARG_CUSTOM_MASJID_ID) : 0;

        if (mCustomMasjidId > 0) {
            if (deleteBtn != null) deleteBtn.setVisibility(View.VISIBLE);
            AppExecutors.getDiskIO().execute(() -> {
                mCustomMasjid = SalahDatabase.getDatabase(requireContext()).customMasjidDao().getById(mCustomMasjidId);
                AppExecutors.getMainThread().post(() -> {
                    if (isAdded() && mCustomMasjid != null) {
                        mHasLocation = MapPickerDialogFragment.isValidCoordinates(mCustomMasjid.latitude, mCustomMasjid.longitude)
                            && (mCustomMasjid.latitude != 0.0 || mCustomMasjid.longitude != 0.0);
                        mNameText.setText(mCustomMasjid.name);
                        mNameEdit.setText(mCustomMasjid.name);
                        if (mCustomMasjid.address != null && mAddressEdit != null) mAddressEdit.setText(mCustomMasjid.address);
                        if (mCustomMasjid.cityName != null && mCityEdit != null) mCityEdit.setText(mCustomMasjid.cityName);
                        if (mCustomMasjid.countryName != null && mCountryEdit != null) mCountryEdit.setText(mCustomMasjid.countryName);
                        updateIconUI();
                        updateLocationUI();
                    }
                });
            });
        } else {
            mCustomMasjid = new CustomMasjid();
            if (deleteBtn != null) deleteBtn.setVisibility(View.GONE);
        }

        View iconContainer = view.findViewById(R.id.masjid_icon_container);
        if (iconContainer != null) {
            iconContainer.setVisibility(View.GONE);
        }
        if (mIconPreview != null) {
            mIconPreview.setOnClickListener(v -> mPickIconLauncher.launch("image/*"));
        }
        if (mBtnRemoveIcon != null) {
            mBtnRemoveIcon.setOnClickListener(v -> {
                if (mCustomMasjid != null) {
                    mCustomMasjid.iconUri = null;
                    updateIconUI();
                }
            });
        }

        if (deleteBtn != null) deleteBtn.setOnClickListener(v -> deleteCustomMasjid());
        if (mSaveBtn != null) mSaveBtn.setOnClickListener(v -> saveCustomMasjid());

        return dialog;
    }

    private void setupNameEditToggle() {
        if (mNameText == null || mNameLayout == null || mNameEdit == null) return;

        mNameText.setOnClickListener(v -> showNameEdit());

        mNameEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateNameFromEdit();
            }
        });

        mNameEdit.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_NEXT) {
                hideNameEdit();
                return true;
            }
            return false;
        });
    }

    private void showNameEdit() {
        if (mNameText == null || mNameLayout == null) return;
        mNameText.setVisibility(View.GONE);
        mNameLayout.setVisibility(View.VISIBLE);
        if (mNameEdit != null) {
            mNameEdit.requestFocus();
            if (mNameEdit.getText() != null) {
                mNameEdit.setSelection(mNameEdit.getText().length());
            }
        }
    }

    private void hideNameEdit() {
        if (mNameText == null || mNameLayout == null) return;
        updateNameFromEdit();
        mNameLayout.setVisibility(View.GONE);
        mNameText.setVisibility(View.VISIBLE);
    }

    private void updateNameFromEdit() {
        if (mNameEdit == null || mNameText == null) return;
        String newName = mNameEdit.getText() != null ? mNameEdit.getText().toString().trim() : "";
        if (newName.isEmpty()) {
            newName = getString(R.string.masjid_default_name);
        }
        mNameText.setText(newName);
        if (mCustomMasjid != null) {
            mCustomMasjid.name = newName;
        }
    }

    private void updateLocationUI() {
        if (mCustomMasjid != null) {
            boolean validLoc = mHasLocation && MapPickerDialogFragment.isValidCoordinates(mCustomMasjid.latitude, mCustomMasjid.longitude);
            if (validLoc && mCoordinatesText != null) {
                mCoordinatesText.setText(String.format(Locale.getDefault(), getString(R.string.masjid_location_coordinates_format), mCustomMasjid.latitude, mCustomMasjid.longitude));
            } else if (mCoordinatesText != null) {
                mCoordinatesText.setText("");
            }

            if (mTimezoneText != null) {
                if (mCustomMasjid.timezoneId != null && !mCustomMasjid.timezoneId.isEmpty()) {
                    mTimezoneText.setText(mCustomMasjid.timezoneId);
                } else {
                    mTimezoneText.setText(SalahTimezoneUtils.getPhoneTimeZoneId());
                }
            }
        }
    }

    private void showLocationOptionsDialog() {
        CharSequence[] options = new CharSequence[]{
            getString(R.string.masjid_location_use_current),
            getString(R.string.masjid_location_search_city),
            getString(R.string.masjid_location_search_map),
            getString(R.string.masjid_location_enter_manual)
        };

        new AlertDialog.Builder(requireContext())
            .setTitle(R.string.masjid_select_location_dialog_title)
            .setItems(options, (dialog, which) -> {
                switch (which) {
                    case 0 -> useCurrentLocation();
                    case 1 -> searchCity();
                    case 2 -> searchLocationOnMap();
                    case 3 -> enterManualCoordinates();
                }
            })
            .show();
    }

    private void useCurrentLocation() {
        Context context = requireContext();
        AndroidLocationProvider.requestSingleUpdate(context, 15000, location -> {
            if (location != null && mCustomMasjid != null) {
                double lat = location.getLatitude();
                double lon = location.getLongitude();
                if (MapPickerDialogFragment.isValidCoordinates(lat, lon)) {
                    mCustomMasjid.latitude = lat;
                    mCustomMasjid.longitude = lon;
                    mHasLocation = true;
                    resolveLocationDetails(lat, lon);
                    updateLocationUI();
                }
            } else {
                Toast.makeText(context, R.string.salarm_detecting_location, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void searchCity() {
        CitySearchDialogFragment dialog = new CitySearchDialogFragment();
        dialog.setPickerMode(true);
        dialog.show(getChildFragmentManager(), "CitySearchDialogFragment");
    }

    private void searchLocationOnMap() {
        double initLat = (mCustomMasjid != null && mHasLocation) ? mCustomMasjid.latitude : 0.0;
        double initLon = (mCustomMasjid != null && mHasLocation) ? mCustomMasjid.longitude : 0.0;
        MapPickerDialogFragment dialog = MapPickerDialogFragment.newInstance(initLat, initLon, mHasLocation);
        dialog.show(getChildFragmentManager(), "MapPickerDialogFragment");
    }

    private void enterManualCoordinates() {
        Context context = requireContext();
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(32, 16, 32, 16);

        final EditText latInput = new EditText(context);
        latInput.setHint(R.string.masjid_latitude);
        latInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        if (mCustomMasjid != null && mHasLocation) {
            latInput.setText(String.valueOf(mCustomMasjid.latitude));
        }
        layout.addView(latInput);

        final EditText lonInput = new EditText(context);
        lonInput.setHint(R.string.masjid_longitude);
        lonInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        if (mCustomMasjid != null && mHasLocation) {
            lonInput.setText(String.valueOf(mCustomMasjid.longitude));
        }
        layout.addView(lonInput);

        new AlertDialog.Builder(context)
            .setTitle(R.string.masjid_manual_coords_dialog_title)
            .setView(layout)
            .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                try {
                    double lat = Double.parseDouble(latInput.getText().toString().trim());
                    double lon = Double.parseDouble(lonInput.getText().toString().trim());
                    if (!MapPickerDialogFragment.isValidCoordinates(lat, lon)) {
                        Toast.makeText(context, R.string.masjid_invalid_coords, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (mCustomMasjid != null) {
                        mCustomMasjid.latitude = lat;
                        mCustomMasjid.longitude = lon;
                        mHasLocation = true;
                        resolveLocationDetails(lat, lon);
                        updateLocationUI();
                    }
                } catch (NumberFormatException e) {
                    Toast.makeText(context, R.string.masjid_invalid_coords, Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    private void resolveLocationDetails(double lat, double lon) {
        Context context = requireContext();
        final Context appContext = context.getApplicationContext();

        AppExecutors.getNetworkIO().execute(() -> {
            String city = null;
            String country = null;
            String tz = null;

            SalahUtils.OfflineCity match = SalahUtils.findNearestOfflineCity(appContext, lat, lon);
            if (match != null) {
                city = match.name;
                tz = match.timezoneId;
            }

            if (Geocoder.isPresent()) {
                try {
                    Geocoder geocoder = new Geocoder(appContext, Locale.getDefault());
                    List<Address> addresses = geocoder.getFromLocation(lat, lon, 1);
                    if (addresses != null && !addresses.isEmpty()) {
                        Address addr = addresses.get(0);
                        if (addr.getLocality() != null) city = addr.getLocality();
                        else if (addr.getSubAdminArea() != null) city = addr.getSubAdminArea();
                        if (addr.getCountryName() != null) country = addr.getCountryName();
                    }
                } catch (Exception ignored) {
                }
            }

            if ((city == null || country == null) && getDefaultSharedPreferences(appContext).getBoolean(KEY_INTERNET_ACCESS_ALLOWED, DEFAULT_INTERNET_ACCESS_ALLOWED)) {
                NominatimClient.SearchResult res = NominatimClient.reverseGeocodeFull(lat, lon);
                if (res != null) {
                    if (city == null && res.name != null) city = res.name;
                    if (country == null && res.country != null) country = res.country;
                }
            }

            if (tz == null) {
                tz = SalahTimezoneUtils.fetchTimeZoneId(appContext, lat, lon);
            }
            if (tz == null) {
                tz = SalahTimezoneUtils.getPhoneTimeZoneId();
            }

            final String finalCity = city;
            final String finalCountry = country;
            final String finalTz = tz;

            AppExecutors.getMainThread().post(() -> {
                if (isAdded()) {
                    if (finalCity != null && mCityEdit != null) {
                        mCityEdit.setText(finalCity);
                    }
                    if (finalCountry != null && mCountryEdit != null) {
                        mCountryEdit.setText(finalCountry);
                    }
                    if (finalTz != null) {
                        if (mCustomMasjid != null) mCustomMasjid.timezoneId = finalTz;
                        if (mTimezoneText != null) mTimezoneText.setText(finalTz);
                    }
                }
            });
        });
    }

    private void showTimezonePicker() {
        String[] availableIds = TimeZone.getAvailableIDs();
        Arrays.sort(availableIds);

        new AlertDialog.Builder(requireContext())
            .setTitle(R.string.masjid_select_timezone_title)
            .setItems(availableIds, (dialog, which) -> {
                String selectedTz = availableIds[which];
                if (mCustomMasjid != null) {
                    mCustomMasjid.timezoneId = selectedTz;
                    if (mTimezoneText != null) mTimezoneText.setText(selectedTz);
                }
            })
            .show();
    }

    private void updateIconUI() {
        if (mIconPreview == null || mCustomMasjid == null) return;
        if (mCustomMasjid.iconUri != null && !mCustomMasjid.iconUri.isEmpty()) {
            try {
                mIconPreview.setImageURI(Uri.parse(mCustomMasjid.iconUri));
                mIconPreview.setImageTintList(null);
                if (mBtnRemoveIcon != null) mBtnRemoveIcon.setVisibility(View.VISIBLE);
            } catch (Exception e) {
                mIconPreview.setImageResource(R.drawable.ic_masjid_timings);
                if (mBtnRemoveIcon != null) mBtnRemoveIcon.setVisibility(View.GONE);
            }
        } else {
            mIconPreview.setImageResource(R.drawable.ic_masjid_timings);
            if (mBtnRemoveIcon != null) mBtnRemoveIcon.setVisibility(View.GONE);
        }
    }

    private void processSelectedIcon(Uri uri) {
        if (uri == null || getContext() == null) return;
        Context context = getContext().getApplicationContext();

        AppExecutors.getDiskIO().execute(() -> {
            try {
                File dir = new File(context.getFilesDir(), "masjid_icons");
                if (!dir.exists() && !dir.mkdirs()) {
                    LogUtils.e("Export", "Failed to create directory: " + dir.getAbsolutePath());
                }

                File destFile = new File(dir, "custom_masjid_icon_" + System.currentTimeMillis() + ".png");
                try (InputStream in = context.getContentResolver().openInputStream(uri);
                     OutputStream out = new FileOutputStream(destFile)) {
                    if (in == null) {
                        throw new IOException("Unable to open input stream for URI: " + uri);
                    }
                    byte[] buffer = new byte[8192];
                    int read;

                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                    }
                }

                String newUriStr = Uri.fromFile(destFile).toString();
                AppExecutors.getMainThread().post(() -> {
                    if (isAdded() && mCustomMasjid != null) {
                        mCustomMasjid.iconUri = newUriStr;
                        updateIconUI();
                    }
                });
            } catch (Exception e) {
                LogUtils.e("Failed to copy icon", e);
            }
        });
    }

    private void deleteCustomMasjid() {
        if (mCustomMasjid == null || getContext() == null) return;
        final Context appContext = getContext().getApplicationContext();

        AppExecutors.getDiskIO().execute(() -> {
            SalahDatabase db = SalahDatabase.getDatabase(appContext);
            db.customMasjidTimetableEntryDao().deleteByCustomMasjidId(mCustomMasjid.id);
            db.customMasjidDao().delete(mCustomMasjid);

            List<MasjidEvent> events = db.masjidEventDao().getByCustomMasjidId(mCustomMasjid.id);
            for (MasjidEvent e : events) {
                db.masjidEventDao().delete(e);
            }

            SalahAlarmSyncManager.syncSelectedRulesToAlarms(appContext);

            AppExecutors.getMainThread().post(() -> {
                if (isAdded()) {
                    Bundle result = new Bundle();
                    result.putLong("selected_masjid_id", -1);
                    getParentFragmentManager().setFragmentResult("masjid_updated", result);
                    dismiss();
                }
            });
        });
    }

    private void saveCustomMasjid() {
        if (mCustomMasjid == null || getContext() == null) return;
        updateNameFromEdit();
        if (mAddressEdit != null && mAddressEdit.getText() != null) {
            mCustomMasjid.address = mAddressEdit.getText().toString().trim();
        }
        if (mCityEdit != null && mCityEdit.getText() != null) {
            mCustomMasjid.cityName = mCityEdit.getText().toString().trim();
        }
        if (mCountryEdit != null && mCountryEdit.getText() != null) {
            mCustomMasjid.countryName = mCountryEdit.getText().toString().trim();
        }

        final Context appContext = getContext().getApplicationContext();

        AppExecutors.getDiskIO().execute(() -> {
            SalahDatabase db = SalahDatabase.getDatabase(appContext);
            if (mCustomMasjid.id == 0) {
                mCustomMasjid.id = db.customMasjidDao().insert(mCustomMasjid);
            } else {
                db.customMasjidDao().update(mCustomMasjid);
            }

            SalahAlarmSyncManager.syncSelectedRulesToAlarms(appContext);

            AppExecutors.getMainThread().post(() -> {
                if (isAdded()) {
                    Bundle result = new Bundle();
                    result.putLong("selected_masjid_id", mCustomMasjid.id);
                    result.putBoolean("selected_is_custom", true);
                    getParentFragmentManager().setFragmentResult("masjid_updated", result);
                    dismiss();
                }
            });
        });
    }
}
