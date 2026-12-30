package com.qwibbler.salarm.salah;

import static android.Manifest.permission.ACCESS_COARSE_LOCATION;
import static android.Manifest.permission.ACCESS_FINE_LOCATION;
import static com.qwibbler.salarm.settings.PreferencesDefaultValues.DEFAULT_QIBLA_MAP_COARSE_DISMISSED;
import static com.qwibbler.salarm.settings.PreferencesKeys.KEY_QIBLA_MAP_COARSE_DISMISSED;
import static com.qwibbler.salarm.uidata.UiDataModel.Tab.QIBLA;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;

import com.batoulapps.adhan.Coordinates;
import com.batoulapps.adhan.Qibla;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.SalarmApplication;
import com.qwibbler.salarm.base.SalarmFragment;
import com.qwibbler.salarm.uicomponents.CustomDialog;
import com.qwibbler.salarm.utils.PermissionUtils;
import com.qwibbler.salarm.utils.SdkUtils;
import com.qwibbler.salarm.utils.Utils;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.Style;
import org.maplibre.android.plugins.annotation.Symbol;
import org.maplibre.android.plugins.annotation.SymbolManager;
import org.maplibre.android.plugins.annotation.SymbolOptions;
import org.maplibre.android.style.layers.RasterLayer;
import org.maplibre.android.style.sources.RasterSource;
import org.maplibre.android.style.sources.TileSet;

import java.util.Locale;

public class QiblaFragment extends SalarmFragment implements SensorEventListener {

    private static final String KEY_SHOW_PRECISE_PROMPT_DIALOG = "show_precise_prompt_dialog";
    private static final String KEY_MAP_TYPE = "qibla_map_type";
    private static final String MARKER_ICON_ID = "user-location-marker-icon";
    private ImageView mCompassBackground;
    private ImageView mQiblaNeedle;

    private MaterialCardView mMapCardFrame;
    private SalarmMapView mMapView;
    private MapLibreMap mMapLibreMap;
    private FloatingActionButton mBtnReturnLocation;
    private MaterialCardView mBtnMapType;
    private MapType mCurrentMapType = MapType.STANDARD;

    private TextView mStatusText;
    private Button mSetLocationButton;
    private MaterialButton mBtnModeSwitch;

    private View mAdvancedControlsLayout;
    private View mBtnRequestPreciseLocation;
    private Slider mOrientationSlider;
    private TextInputEditText mEtOrientationInput;

    private SensorManager mSensorManager;
    private Sensor mRotationVectorSensor;

    private double mQiblaDegree = -1;
    private boolean mIsAdvancedMode = false;
    private float mOrientationAngle = 0f;
    private boolean mIsUpdatingFromSlider = false;
    private boolean mIsUpdatingFromText = false;
    private LatLng mUserGeoPoint;
    private SymbolManager mSymbolManager;
    private Symbol mUserSymbol;
    private boolean mIsMapInitialized = false;
    private boolean mShowPreciseLocationPromptDialog = false;
    private AlertDialog mActiveDialog = null;

    public QiblaFragment() {
        super(QIBLA);
    }

    private static float getShortestAngleDelta(float currentRotation, float targetAngle) {
        float diff = (targetAngle - currentRotation) % 360f;
        if (diff > 180f) {
            diff -= 360f;
        } else if (diff < -180f) {
            diff += 360f;
        }
        return diff;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        MapLibre.getInstance(requireContext());

        View view = inflater.inflate(R.layout.qibla_fragment, container, false);

        mCompassBackground = view.findViewById(R.id.compass_background);
        mQiblaNeedle = view.findViewById(R.id.qibla_needle);

        mMapCardFrame = view.findViewById(R.id.map_card_frame);
        mMapView = view.findViewById(R.id.qibla_map_view);
        mMapView.onCreate(savedInstanceState);
        mBtnReturnLocation = view.findViewById(R.id.btn_return_location);
        mBtnMapType = view.findViewById(R.id.btn_map_type);

        Context context = getContext();
        if (context != null) {
            SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
            mCurrentMapType = MapType.fromId(prefs.getInt(KEY_MAP_TYPE, 0));
        }

        updateMapTypeButtonUI();

        if (mBtnMapType != null) {
            mBtnMapType.setOnClickListener(v -> {
                mCurrentMapType = mCurrentMapType.next();
                saveMapType();
                updateMapTypeButtonUI();
                applyMapType(mCurrentMapType);
            });

            mBtnMapType.setOnLongClickListener(v -> {
                showMapTypeDialog();
                return true;
            });
        }

        mStatusText = view.findViewById(R.id.qibla_status);
        mSetLocationButton = view.findViewById(R.id.btn_set_location);
        mBtnModeSwitch = view.findViewById(R.id.btn_mode_switch);

        mAdvancedControlsLayout = view.findViewById(R.id.qibla_advanced_controls);
        mBtnRequestPreciseLocation = view.findViewById(R.id.btn_request_precise_location);
        mOrientationSlider = view.findViewById(R.id.slider_orientation);
        mEtOrientationInput = view.findViewById(R.id.et_orientation_input);

        if (savedInstanceState != null) {
            mIsAdvancedMode = savedInstanceState.getBoolean("is_advanced_mode", false);
            mOrientationAngle = savedInstanceState.getFloat("orientation_angle", 0f);
            mShowPreciseLocationPromptDialog = savedInstanceState.getBoolean(KEY_SHOW_PRECISE_PROMPT_DIALOG, false);
        }

        mSetLocationButton.setOnClickListener(v -> Utils.showDialogFragment(getParentFragmentManager(), new SalahSettingsDialog(), "salah_settings"));

        mBtnModeSwitch.setOnClickListener(v -> toggleMode());

        mBtnReturnLocation.setOnClickListener(v -> returnToUserLocation());

        mSensorManager = (SensorManager) requireContext().getSystemService(Context.SENSOR_SERVICE);
        mRotationVectorSensor = mSensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);

        setupMapView();
        setupAdvancedControls(view);
        updateModeVisibility();

        return view;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("is_advanced_mode", mIsAdvancedMode);
        outState.putFloat("orientation_angle", mOrientationAngle);
        outState.putBoolean(KEY_SHOW_PRECISE_PROMPT_DIALOG, mShowPreciseLocationPromptDialog);
        if (mMapView != null) {
            mMapView.onSaveInstanceState(outState);
        }
    }

    private void saveMapType() {
        Context context = getContext();
        if (context == null) return;
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
        prefs.edit().putInt(KEY_MAP_TYPE, mCurrentMapType.id).apply();
    }

    private void updateMapTypeButtonUI() {
        View view = getView();
        if (mBtnMapType != null) {
            ImageView iconView = mBtnMapType.findViewById(R.id.iv_map_type_icon);
            if (iconView == null && view != null) {
                iconView = view.findViewById(R.id.iv_map_type_icon);
            }
            if (iconView != null) {
                iconView.setImageResource(mCurrentMapType.iconResId);
            }
        }
    }    private final ActivityResultLauncher<String[]> mLocationPermissionLauncher = registerForActivityResult(
        new ActivityResultContracts.RequestMultiplePermissions(), result -> {
            Boolean fineGranted = result.get(ACCESS_FINE_LOCATION);
            Boolean coarseGranted = result.get(ACCESS_COARSE_LOCATION);
            boolean fine = fineGranted != null && fineGranted;
            boolean coarse = coarseGranted != null && coarseGranted;
            if (fine || coarse) {
                SalahLocationManager.requestGpsUpdate(requireContext());
                if (mIsAdvancedMode) {
                    if (coarse && !fine) {
                        checkPreciseLocationForAdvancedMap(false);
                    } else {
                        initOrUpdateMap();
                    }
                }
            }
        });

    private void applyMapType(MapType mapType) {
        if (mMapLibreMap == null) return;
        updateMapTypeButtonUI();
        if (mSymbolManager != null) {
            mSymbolManager.onDestroy();
            mSymbolManager = null;
        }
        mUserSymbol = null;

        TileSet[] tileSets = null;
        Style.Builder builder;

        switch (mapType) {
            case DARK -> builder = new Style.Builder().fromUri("https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json");
            case SATELLITE -> {
                TileSet satelliteTileSet = new TileSet("2.1.0", "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}");
                satelliteTileSet.setMaxZoom((float) mapType.getProviderMaxZoom());
                tileSets = new TileSet[]{satelliteTileSet};
                builder = new Style.Builder()
                    .withSource(new RasterSource(MapZoomManager.PROVIDER_ESRI_SATELLITE, satelliteTileSet, 256))
                    .withLayer(new RasterLayer("esri-satellite-layer", MapZoomManager.PROVIDER_ESRI_SATELLITE));
            }
            case HYBRID -> {
                TileSet satelliteTileSet = new TileSet("2.1.0", "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}");
                satelliteTileSet.setMaxZoom((float) mapType.getProviderMaxZoom());

                TileSet referenceTileSet = new TileSet("2.1.0", "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}");
                referenceTileSet.setMaxZoom((float) mapType.getProviderMaxZoom());

                tileSets = new TileSet[]{satelliteTileSet, referenceTileSet};
                builder = new Style.Builder()
                    .withSource(new RasterSource(MapZoomManager.PROVIDER_ESRI_SATELLITE, satelliteTileSet, 256))
                    .withSource(new RasterSource("esri-reference", referenceTileSet, 256))
                    .withLayer(new RasterLayer("esri-satellite-layer", MapZoomManager.PROVIDER_ESRI_SATELLITE))
                    .withLayer(new RasterLayer("esri-reference-layer", "esri-reference"));
            }
            case TOPOGRAPHICAL -> {
                TileSet topoTileSet = new TileSet("2.1.0", "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/{z}/{y}/{x}");
                topoTileSet.setMaxZoom((float) mapType.getProviderMaxZoom());
                tileSets = new TileSet[]{topoTileSet};
                builder = new Style.Builder()
                    .withSource(new RasterSource(MapZoomManager.PROVIDER_ESRI_TOPO, topoTileSet, 256))
                    .withLayer(new RasterLayer("esri-topo-layer", MapZoomManager.PROVIDER_ESRI_TOPO));
            }
            default -> builder = new Style.Builder().fromUri("https://basemaps.cartocdn.com/gl/voyager-gl-style/style.json");
        }

        final TileSet[] activeTileSets = tileSets;
        mMapLibreMap.setStyle(builder, style -> {
            updateUserMarker();
            applyZoomLimits(mapType, style, activeTileSets);
        });
    }

    private void applyZoomLimits(MapType mapType, Style style, TileSet[] activeTileSets) {
        if (mMapLibreMap == null) return;
        double targetMaxZoom = MapZoomManager.getEffectiveMaxZoom(mapType, style, activeTileSets);
        mMapLibreMap.setMaxZoomPreference(targetMaxZoom);

        CameraPosition cameraPosition = mMapLibreMap.getCameraPosition();
        if (cameraPosition.zoom > targetMaxZoom) {
            mMapLibreMap.moveCamera(CameraUpdateFactory.zoomTo(targetMaxZoom));
        }
    }

    private void showMapTypeDialog() {
        Context context = getContext();
        if (context == null) return;
        MapType[] types = MapType.values();
        CharSequence[] items = new CharSequence[types.length];
        for (int i = 0; i < types.length; i++) {
            items[i] = getString(types[i].titleResId);
        }
        new AlertDialog.Builder(context)
            .setTitle(R.string.qibla_map_type)
            .setSingleChoiceItems(items, mCurrentMapType.id, (dialog, which) -> {
                mCurrentMapType = MapType.fromId(which);
                saveMapType();
                updateMapTypeButtonUI();
                applyMapType(mCurrentMapType);
                dialog.dismiss();
            })
            .show();
    }

    private void setupAdvancedControls(View view) {
        if (mBtnRequestPreciseLocation != null) {
            mBtnRequestPreciseLocation.setOnClickListener(v -> checkPreciseLocationForAdvancedMap(true));
        }

        if (mOrientationSlider != null) {
            mOrientationSlider.setLabelFormatter(value -> String.format(Locale.US, "%.0f°", value));
            mOrientationSlider.setValue(mOrientationAngle);
            mOrientationSlider.addOnChangeListener((slider, value, fromUser) -> {
                if (mIsUpdatingFromText) return;
                mIsUpdatingFromSlider = true;
                mOrientationAngle = value;
                applyOrientation(mOrientationAngle);
                if (mEtOrientationInput != null) {
                    mEtOrientationInput.setText(String.format(Locale.US, "%.0f", value));
                }
                mIsUpdatingFromSlider = false;
            });
        }

        if (mEtOrientationInput != null) {
            mEtOrientationInput.setText(String.format(Locale.US, "%.0f", mOrientationAngle));
            mEtOrientationInput.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    if (mIsUpdatingFromSlider) return;
                    if (TextUtils.isEmpty(s)) return;
                    try {
                        float rawAngle = Float.parseFloat(s.toString().trim());
                        float angle = Math.max(-180f, Math.min(180f, rawAngle));

                        mIsUpdatingFromText = true;
                        mOrientationAngle = angle;
                        if (mOrientationSlider != null && Math.abs(mOrientationSlider.getValue() - angle) > 0.01f) {
                            mOrientationSlider.setValue(angle);
                        }
                        applyOrientation(mOrientationAngle);
                        mIsUpdatingFromText = false;
                    } catch (NumberFormatException ignored) {
                    }
                }
            });
        }

        View btnMinus = view.findViewById(R.id.btn_orientation_minus);
        if (btnMinus != null) {
            btnMinus.setOnClickListener(v -> setOrientationAngle(Math.max(-180f, Math.round(mOrientationAngle) - 1f)));
        }

        View btnPlus = view.findViewById(R.id.btn_orientation_plus);
        if (btnPlus != null) {
            btnPlus.setOnClickListener(v -> setOrientationAngle(Math.min(180f, Math.round(mOrientationAngle) + 1f)));
        }

        View btnZoomOut = view.findViewById(R.id.btn_zoom_out);
        if (btnZoomOut != null) {
            btnZoomOut.setOnClickListener(v -> {
                if (mMapLibreMap != null) {
                    mMapLibreMap.animateCamera(CameraUpdateFactory.zoomOut());
                }
            });
        }

        View btnZoomIn = view.findViewById(R.id.btn_zoom_in);
        if (btnZoomIn != null) {
            btnZoomIn.setOnClickListener(v -> {
                if (mMapLibreMap != null) {
                    mMapLibreMap.animateCamera(CameraUpdateFactory.zoomIn());
                }
            });
        }

        setupMarkerClick(view, R.id.marker_n180, -180f);
        setupMarkerClick(view, R.id.marker_n135, -135f);
        setupMarkerClick(view, R.id.marker_n90, -90f);
        setupMarkerClick(view, R.id.marker_n45, -45f);
        setupMarkerClick(view, R.id.marker_0, 0f);
        setupMarkerClick(view, R.id.marker_p45, 45f);
        setupMarkerClick(view, R.id.marker_p90, 90f);
        setupMarkerClick(view, R.id.marker_p135, 135f);
        setupMarkerClick(view, R.id.marker_p180, 180f);
    }

    private void setupMarkerClick(View parent, int resId, float targetAngle) {
        View marker = parent.findViewById(resId);
        if (marker != null) {
            marker.setOnClickListener(v -> setOrientationAngle(targetAngle));
        }
    }

    private void setOrientationAngle(float targetAngle) {
        mOrientationAngle = targetAngle;
        if (mOrientationSlider != null) {
            mOrientationSlider.setValue(targetAngle);
        }
        if (mEtOrientationInput != null) {
            mEtOrientationInput.setText(String.format(Locale.US, "%.0f", targetAngle));
        }
        applyOrientation(mOrientationAngle);
    }    private final ActivityResultLauncher<String> mPreciseLocationLauncher = registerForActivityResult(
        new ActivityResultContracts.RequestPermission(), isGranted -> {
            if (isGranted) {
                SalahLocationManager.requestGpsUpdate(requireContext());
            }
            if (mIsAdvancedMode) {
                updateModeVisibility();
            }
        });

    private void applyOrientation(float orientationAngle) {
        if (!mIsAdvancedMode) return;
        if (mCompassBackground != null) {
            mCompassBackground.animate().cancel();
            mCompassBackground.setRotation(orientationAngle);
        }
        if (mMapLibreMap != null) {
            mMapLibreMap.moveCamera(CameraUpdateFactory.newCameraPosition(new CameraPosition.Builder().bearing(orientationAngle).build()));
        }
        updateNeedleRotation();
    }

    private void setupMapView() {
        if (mMapView == null) return;

        mMapView.getMapAsync(map -> {
            mMapLibreMap = map;
            mMapLibreMap.getUiSettings().setCompassEnabled(false);
            mMapLibreMap.getUiSettings().setLogoEnabled(false);
            mMapLibreMap.getUiSettings().setAttributionEnabled(false);
            mMapLibreMap.getUiSettings().setRotateGesturesEnabled(false);
            mMapLibreMap.getUiSettings().setTiltGesturesEnabled(false);

            applyMapType(mCurrentMapType);

            mMapLibreMap.addOnCameraMoveListener(this::updateQiblaFromMapCenter);
            mMapLibreMap.addOnCameraIdleListener(this::updateQiblaFromMapCenter);

            initOrUpdateMap();
        });
    }

    private void toggleMode() {
        mIsAdvancedMode = !mIsAdvancedMode;
        updateModeVisibility();
    }

    private void updateModeVisibility() {
        updatePreciseLocationButtonVisibility();
        if (mIsAdvancedMode) {
            checkPreciseLocationForAdvancedMap(false);

            mMapCardFrame.setVisibility(View.VISIBLE);
            mStatusText.setVisibility(View.GONE);
            if (mAdvancedControlsLayout != null) {
                mAdvancedControlsLayout.setVisibility(View.VISIBLE);
            }
            if (mBtnMapType != null) {
                mBtnMapType.setVisibility(View.VISIBLE);
            }
            mBtnModeSwitch.setText(R.string.qibla_mode_standard);

            if (mRotationVectorSensor != null) {
                mSensorManager.unregisterListener(this);
            }

            initOrUpdateMap();
            rotateCompassToNorth();
        } else {
            if (mCompassBackground != null) {
                mCompassBackground.animate().cancel();
                mCompassBackground.animate().setUpdateListener(null);
            }
            mMapCardFrame.setVisibility(View.GONE);
            if (mAdvancedControlsLayout != null) {
                mAdvancedControlsLayout.setVisibility(View.GONE);
            }
            mStatusText.setVisibility(View.VISIBLE);
            mBtnReturnLocation.setVisibility(View.GONE);
            if (mBtnMapType != null) {
                mBtnMapType.setVisibility(View.GONE);
            }
            mBtnModeSwitch.setText(R.string.qibla_mode_advanced);

            if (mMapLibreMap != null) {
                mMapLibreMap.moveCamera(CameraUpdateFactory.newCameraPosition(new CameraPosition.Builder().bearing(0).build()));
            }

            if (mRotationVectorSensor != null && isResumed()) {
                mSensorManager.registerListener(this, mRotationVectorSensor, SensorManager.SENSOR_DELAY_UI);
            }

            updateQiblaDirection();
        }
    }

    private void updatePreciseLocationButtonVisibility() {
        if (mBtnRequestPreciseLocation != null) {
            Context context = getContext();
            if (context != null && mIsAdvancedMode
                && PermissionUtils.getLocationPermissionState(context) == PermissionUtils.LocationPermissionState.COARSE_ONLY) {
                mBtnRequestPreciseLocation.setVisibility(View.VISIBLE);
            } else {
                mBtnRequestPreciseLocation.setVisibility(View.GONE);
            }
        }
    }

    private void checkPreciseLocationForAdvancedMap(boolean force) {
        Context context = getContext();
        if (context == null) return;

        PermissionUtils.LocationPermissionState state = PermissionUtils.getLocationPermissionState(context);
        if (state == PermissionUtils.LocationPermissionState.FINE) {
            return;
        }

        if (state == PermissionUtils.LocationPermissionState.COARSE_ONLY) {
            if (!force && isCoarseChoiceRemembered()) {
                return;
            }
            if (SdkUtils.isAtLeastAndroid17() && force) {
                setCoarseChoiceRemembered();
                mPreciseLocationLauncher.launch(ACCESS_FINE_LOCATION);
            } else {
                showPreciseLocationPromptDialog();
            }
        } else if (state == PermissionUtils.LocationPermissionState.NONE) {
            mLocationPermissionLauncher.launch(new String[]{
                ACCESS_FINE_LOCATION,
                ACCESS_COARSE_LOCATION
            });
        }
    }

    private void showPreciseLocationPromptDialog() {
        Context context = getContext();
        if (context == null) return;

        mShowPreciseLocationPromptDialog = true;

        mActiveDialog = CustomDialog.create(
            context,
            null,
            AppCompatResources.getDrawable(context, R.drawable.ic_search),
            getString(R.string.qibla_precise_location_dialog_title),
            getString(R.string.qibla_precise_location_dialog_text),
            null,
            getString(R.string.qibla_precise_location_action_enable),
            (d, w) -> {
                setCoarseChoiceRemembered();
                mPreciseLocationLauncher.launch(ACCESS_FINE_LOCATION);
            },
            getString(R.string.qibla_precise_location_action_continue),
            (d, w) -> {
                setCoarseChoiceRemembered();
                updatePreciseLocationButtonVisibility();
                if (mIsAdvancedMode) {
                    initOrUpdateMap();
                }
            },
            null,
            null,
            (alertDialog -> alertDialog.setOnDismissListener(d -> mShowPreciseLocationPromptDialog = false)),
            CustomDialog.SoftInputMode.NONE
        );

        mActiveDialog.show();
    }

    private boolean isCoarseChoiceRemembered() {
        Context context = getContext();
        if (context == null) return false;
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
        return prefs.getBoolean(KEY_QIBLA_MAP_COARSE_DISMISSED, DEFAULT_QIBLA_MAP_COARSE_DISMISSED);
    }

    private void setCoarseChoiceRemembered() {
        Context context = getContext();
        if (context == null) return;
        SharedPreferences prefs = SalarmApplication.getDefaultSharedPreferences(context);
        prefs.edit().putBoolean(KEY_QIBLA_MAP_COARSE_DISMISSED, true).apply();
    }

    private void rotateCompassToNorth() {
        if (mCompassBackground == null) return;

        float currentRotation = mCompassBackground.getRotation();
        float delta = getShortestAngleDelta(currentRotation, mOrientationAngle);

        float targetCompassRotation = currentRotation + delta;
        mCompassBackground.animate()
            .rotation(targetCompassRotation)
            .setDuration(300)
            .setUpdateListener(animation -> {
                float currentAnimRotation = mCompassBackground.getRotation();
                if (mMapLibreMap != null) {
                    mMapLibreMap.moveCamera(CameraUpdateFactory.newCameraPosition(new CameraPosition.Builder().bearing(currentAnimRotation).build()));
                }
                updateNeedleRotation();
            })
            .withEndAction(() -> {
                if (mCompassBackground != null) {
                    mCompassBackground.animate().setUpdateListener(null);
                }
            })
            .start();
    }

    private void updateUserMarker() {
        if (mMapLibreMap == null || mUserGeoPoint == null) return;
        Style style = mMapLibreMap.getStyle();
        if (style == null || !style.isFullyLoaded()) return;

        Context context = getContext();
        if (context == null) return;

        if (mSymbolManager == null) {
            mSymbolManager = new SymbolManager(mMapView, mMapLibreMap, style);
            mSymbolManager.setIconAllowOverlap(true);
            mSymbolManager.setIconIgnorePlacement(true);

            Drawable drawable = ContextCompat.getDrawable(context, R.drawable.ic_map_user_location);
            if (drawable != null) {
                int width = drawable.getIntrinsicWidth() > 0 ? drawable.getIntrinsicWidth() : 64;
                int height = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : 64;
                Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
                drawable.draw(canvas);
                style.addImage(MARKER_ICON_ID, bitmap);
            }
        }

        if (mUserSymbol != null) {
            mUserSymbol.setLatLng(mUserGeoPoint);
            mSymbolManager.update(mUserSymbol);
        } else {
            SymbolOptions symbolOptions = new SymbolOptions()
                .withLatLng(mUserGeoPoint)
                .withIconImage(MARKER_ICON_ID);
            mUserSymbol = mSymbolManager.create(symbolOptions);
        }
    }

    private void initOrUpdateMap() {
        Context context = getContext();
        if (context == null || mMapLibreMap == null) return;

        double[] coords = SalahUtils.getCoordinates(context);
        boolean isLocationSet = SalahLocationManager.isLocationSet(context);

        if (isLocationSet) {
            mUserGeoPoint = new LatLng(coords[0], coords[1]);
        } else {
            mUserGeoPoint = new LatLng(21.422487, 39.826206);
        }

        updateUserMarker();

        if (!mIsMapInitialized) {
            mMapLibreMap.moveCamera(CameraUpdateFactory.newLatLngZoom(mUserGeoPoint, 18.5));
            mIsMapInitialized = true;
        }

        updateQiblaFromMapCenter();

        if (isLocationSet) {
            mStatusText.setText(R.string.qibla_map_tip);
            mSetLocationButton.setVisibility(View.GONE);
        } else {
            mStatusText.setText(R.string.qibla_location_not_set);
            mSetLocationButton.setVisibility(View.VISIBLE);
        }
    }

    private void updateQiblaFromMapCenter() {
        if (mMapLibreMap == null || !mIsAdvancedMode) return;

        CameraPosition cameraPosition = mMapLibreMap.getCameraPosition();
        if (cameraPosition.target == null) return;

        LatLng center = cameraPosition.target;
        double centerLat = center.getLatitude();
        double centerLon = center.getLongitude();

        Coordinates centerCoords = new Coordinates(centerLat, centerLon);
        mQiblaDegree = new Qibla(centerCoords).direction;
        updateNeedleRotation();

        if (mUserGeoPoint != null) {
            double distance = SalahUtils.calculateDistance(centerLat, centerLon, mUserGeoPoint.getLatitude(), mUserGeoPoint.getLongitude());
            if (distance > 100) {
                mBtnReturnLocation.setVisibility(View.VISIBLE);
            } else {
                mBtnReturnLocation.setVisibility(View.GONE);
            }
        }
    }

    private void returnToUserLocation() {
        if (mMapLibreMap == null || mUserGeoPoint == null) return;
        mMapLibreMap.animateCamera(CameraUpdateFactory.newLatLng(mUserGeoPoint));
        mBtnReturnLocation.setVisibility(View.GONE);
    }

    @Override
    public void onStart() {
        super.onStart();
        if (mMapView != null) {
            mMapView.onStart();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mShowPreciseLocationPromptDialog && (mActiveDialog == null || !mActiveDialog.isShowing())) {
            showPreciseLocationPromptDialog();
        }
        updatePreciseLocationButtonVisibility();

        if (mMapView != null && mIsAdvancedMode) {
            mMapView.onResume();
        }
        if (mRotationVectorSensor != null) {
            if (mIsAdvancedMode) {
                mSensorManager.unregisterListener(this);
            } else {
                mSensorManager.registerListener(this, mRotationVectorSensor, SensorManager.SENSOR_DELAY_UI);
            }
        }
        if (mIsAdvancedMode) {
            initOrUpdateMap();
            rotateCompassToNorth();
        } else {
            updateQiblaDirection();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mActiveDialog != null && mActiveDialog.isShowing()) {
            mActiveDialog.dismiss();
            mActiveDialog = null;
        }
        if (mMapView != null) {
            mMapView.onPause();
        }
        if (mRotationVectorSensor != null) {
            mSensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        if (mMapView != null) {
            mMapView.onStop();
        }
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (mMapView != null) {
            mMapView.onLowMemory();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (mSymbolManager != null) {
            mSymbolManager.onDestroy();
            mSymbolManager = null;
        }
        mUserSymbol = null;
        if (mMapView != null) {
            mMapView.onDestroy();
        }
    }

    private void updateQiblaDirection() {
        Context context = getContext();
        if (context == null) return;
        double[] coords = SalahUtils.getCoordinates(context);
        if (SalahLocationManager.isLocationSet(context)) {
            Coordinates coordinates = new Coordinates(coords[0], coords[1]);
            mQiblaDegree = new Qibla(coordinates).direction;
            if (!mIsAdvancedMode) {
                mStatusText.setText(R.string.qibla_calibration_tip);
                mSetLocationButton.setVisibility(View.GONE);
            }
            mCompassBackground.setAlpha(1.0f);
        } else {
            mQiblaDegree = -1;
            if (!mIsAdvancedMode) {
                mStatusText.setText(R.string.qibla_location_not_set);
                mSetLocationButton.setVisibility(View.VISIBLE);
            }
            mCompassBackground.setAlpha(0.3f);
        }
        updateNeedleRotation();
    }

    private void updateNeedleRotation() {
        if (mQiblaDegree != -1 && mQiblaNeedle != null) {
            mQiblaNeedle.setVisibility(View.VISIBLE);
            float degree = mCompassBackground.getRotation();
            float needleTarget = (float) (degree + mQiblaDegree);
            if (mIsAdvancedMode) {
                mQiblaNeedle.animate().cancel();
                mQiblaNeedle.setRotation(needleTarget);
            } else {
                float currentNeedleRotation = mQiblaNeedle.getRotation();
                float needleDelta = getShortestAngleDelta(currentNeedleRotation, needleTarget);
                mQiblaNeedle.animate().rotation(currentNeedleRotation + needleDelta).setDuration(150).start();
            }
        } else if (mQiblaNeedle != null) {
            mQiblaNeedle.setVisibility(View.INVISIBLE);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!mIsAdvancedMode && event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
            float[] rotationMatrix = new float[9];
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);

            float[] adjustedRotationMatrix = new float[9];
            int worldAxisX = SensorManager.AXIS_X;
            int worldAxisY = SensorManager.AXIS_Y;

            int rotation = getRotation();

            switch (rotation) {
                case Surface.ROTATION_90:
                    worldAxisX = SensorManager.AXIS_Y;
                    worldAxisY = SensorManager.AXIS_MINUS_X;
                    break;
                case Surface.ROTATION_270:
                    worldAxisX = SensorManager.AXIS_MINUS_Y;
                    worldAxisY = SensorManager.AXIS_X;
                    break;
                case Surface.ROTATION_180:
                    worldAxisX = SensorManager.AXIS_MINUS_X;
                    worldAxisY = SensorManager.AXIS_MINUS_Y;
                    break;
                case Surface.ROTATION_0:
                default:
                    break;
            }

            SensorManager.remapCoordinateSystem(rotationMatrix, worldAxisX, worldAxisY, adjustedRotationMatrix);

            float[] orientation = new float[3];
            SensorManager.getOrientation(adjustedRotationMatrix, orientation);

            float azimuth = (float) Math.toDegrees(orientation[0]);
            rotateCompass(azimuth);
        }
    }

    @SuppressWarnings("deprecation")
    private int getRotation() {
        int rotation = Surface.ROTATION_0;
        Context context = getContext();
        if (context != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.getDisplay();
                rotation = context.getDisplay().getRotation();
            } else {
                WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null && wm.getDefaultDisplay() != null) {
                    rotation = wm.getDefaultDisplay().getRotation();
                }
            }
        }
        return rotation;
    }

    private void rotateCompass(float azimuth) {
        float degree = -azimuth;

        if (mCompassBackground != null) {
            mCompassBackground.animate().setUpdateListener(null);
            float currentRotation = mCompassBackground.getRotation();
            float delta = getShortestAngleDelta(currentRotation, degree);
            mCompassBackground.animate().rotation(currentRotation + delta).setDuration(150).start();
        }

        if (mQiblaDegree != -1 && mQiblaNeedle != null) {
            mQiblaNeedle.setVisibility(View.VISIBLE);
            float needleTarget = (float) (degree + mQiblaDegree);
            float currentNeedleRotation = mQiblaNeedle.getRotation();
            float needleDelta = getShortestAngleDelta(currentNeedleRotation, needleTarget);
            mQiblaNeedle.animate().rotation(currentNeedleRotation + needleDelta).setDuration(150).start();
        } else if (mQiblaNeedle != null) {
            mQiblaNeedle.setVisibility(View.INVISIBLE);
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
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

    public enum MapType {
        STANDARD(0, R.string.qibla_map_type_standard, R.drawable.ic_map_type_standard, true, MapZoomManager.PROVIDER_CARTO_VECTOR),
        DARK(1, R.string.qibla_map_type_dark, R.drawable.ic_map_type_dark, true, MapZoomManager.PROVIDER_CARTO_VECTOR),
        SATELLITE(2, R.string.qibla_map_type_satellite, R.drawable.ic_map_type_satellite, false, MapZoomManager.PROVIDER_ESRI_SATELLITE),
        HYBRID(3, R.string.qibla_map_type_hybrid, R.drawable.ic_map_type_hybrid, false, MapZoomManager.PROVIDER_ESRI_SATELLITE),
        TOPOGRAPHICAL(4, R.string.qibla_map_type_topographical, R.drawable.ic_map_type_topographical, false, MapZoomManager.PROVIDER_ESRI_TOPO);

        private final int id;
        private final int titleResId;
        private final int iconResId;
        private final boolean isVector;
        private final String providerId;

        MapType(int id, int titleResId, int iconResId, boolean isVector, String providerId) {
            this.id = id;
            this.titleResId = titleResId;
            this.iconResId = iconResId;
            this.isVector = isVector;
            this.providerId = providerId;
        }

        public static MapType fromId(int id) {
            for (MapType type : values()) {
                if (type.id == id) return type;
            }
            return STANDARD;
        }

        public boolean isVector() {
            return isVector;
        }

        public String getProviderId() {
            return providerId;
        }

        public double getProviderMaxZoom() {
            return MapZoomManager.getProviderMaxZoom(providerId);
        }

        public MapType next() {
            int nextId = (id + 1) % values().length;
            return fromId(nextId);
        }
    }






}
