package com.qwibbler.salarm.salah;

import static com.qwibbler.salarm.uidata.UiDataModel.Tab.QIBLA;

import android.annotation.SuppressLint;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.batoulapps.adhan.Coordinates;
import com.batoulapps.adhan.Qibla;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.qwibbler.salarm.R;
import com.qwibbler.salarm.base.SalarmFragment;
import com.qwibbler.salarm.utils.Utils;

import org.osmdroid.api.IGeoPoint;
import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

public class QiblaFragment extends SalarmFragment implements SensorEventListener {

    private ImageView mCompassBackground;
    private ImageView mQiblaNeedle;

    private MaterialCardView mMapCardFrame;
    private MapView mMapView;
    private FloatingActionButton mBtnReturnLocation;

    private TextView mStatusText;
    private Button mSetLocationButton;
    private MaterialButton mBtnModeSwitch;

    private SensorManager mSensorManager;
    private Sensor mRotationVectorSensor;

    private double mQiblaDegree = -1;
    private boolean mIsAdvancedMode = false;
    private GeoPoint mUserGeoPoint;
    private Marker mUserMarker;
    private boolean mIsMapInitialized = false;

    public QiblaFragment() {
        super(QIBLA);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Configuration.getInstance().setUserAgentValue(requireContext().getPackageName());

        View view = inflater.inflate(R.layout.qibla_fragment, container, false);

        mCompassBackground = view.findViewById(R.id.compass_background);
        mQiblaNeedle = view.findViewById(R.id.qibla_needle);

        mMapCardFrame = view.findViewById(R.id.map_card_frame);
        mMapView = view.findViewById(R.id.qibla_map_view);
        mBtnReturnLocation = view.findViewById(R.id.btn_return_location);

        mStatusText = view.findViewById(R.id.qibla_status);
        mSetLocationButton = view.findViewById(R.id.btn_set_location);
        mBtnModeSwitch = view.findViewById(R.id.btn_mode_switch);

        if (savedInstanceState != null) {
            mIsAdvancedMode = savedInstanceState.getBoolean("is_advanced_mode", false);
        }

        mSetLocationButton.setOnClickListener(v -> Utils.showDialogFragment(getParentFragmentManager(), new SalahSettingsDialog(), "salah_settings"));

        mBtnModeSwitch.setOnClickListener(v -> toggleMode());

        mBtnReturnLocation.setOnClickListener(v -> returnToUserLocation());

        mSensorManager = (SensorManager) requireContext().getSystemService(Context.SENSOR_SERVICE);
        mRotationVectorSensor = mSensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);

        setupMapView();
        updateModeVisibility();

        return view;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("is_advanced_mode", mIsAdvancedMode);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupMapView() {
        if (mMapView == null) return;

        mMapView.setTileSource(TileSourceFactory.MAPNIK);
        mMapView.setMultiTouchControls(true);
        mMapView.setMapOrientation(0, false);

        mMapView.setOnTouchListener((v, event) -> {
            if (v.getParent() != null) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE ->
                            v.getParent().requestDisallowInterceptTouchEvent(true);
                    case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                }
            }
            return false;
        });

        mMapView.addMapListener(new MapListener() {
            @Override
            public boolean onScroll(ScrollEvent event) {
                updateQiblaFromMapCenter();
                return false;
            }

            @Override
            public boolean onZoom(ZoomEvent event) {
                updateQiblaFromMapCenter();
                return false;
            }
        });
    }

    private void toggleMode() {
        mIsAdvancedMode = !mIsAdvancedMode;
        updateModeVisibility();
    }

    private void updateModeVisibility() {
        if (mIsAdvancedMode) {
            mMapCardFrame.setVisibility(View.VISIBLE);
            mBtnModeSwitch.setText(R.string.qibla_mode_standard);

            if (mRotationVectorSensor != null) {
                mSensorManager.unregisterListener(this);
            }

            initOrUpdateMap();
            rotateCompassToNorth();
        } else {
            mMapCardFrame.setVisibility(View.GONE);
            mBtnReturnLocation.setVisibility(View.GONE);
            mBtnModeSwitch.setText(R.string.qibla_mode_advanced);

            if (mRotationVectorSensor != null && isResumed()) {
                mSensorManager.registerListener(this, mRotationVectorSensor, SensorManager.SENSOR_DELAY_UI);
            }

            updateQiblaDirection();
        }
    }

    private void rotateCompassToNorth() {
        if (mCompassBackground == null) return;

        float currentRotation = mCompassBackground.getRotation();
        float delta = 0f - (currentRotation % 360);
        if (delta > 180) delta -= 360;
        else if (delta < -180) delta += 360;

        float targetCompassRotation = currentRotation + delta;
        mCompassBackground.animate().rotation(targetCompassRotation).setDuration(300).start();

        updateNeedleRotation();
    }

    private void initOrUpdateMap() {
        Context context = getContext();
        if (context == null || mMapView == null) return;

        double[] coords = SalahUtils.getCoordinates(context);
        boolean isLocationSet = SalahLocationManager.isLocationSet(context);

        if (isLocationSet) {
            mUserGeoPoint = new GeoPoint(coords[0], coords[1]);
        } else {
            mUserGeoPoint = new GeoPoint(21.422487, 39.826206);
        }

        if (mUserMarker == null) {
            mUserMarker = new Marker(mMapView);
            mUserMarker.setIcon(ContextCompat.getDrawable(context, R.drawable.ic_map_user_location));
            mUserMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            mUserMarker.setTitle(getString(R.string.menu_qibla));
            mMapView.getOverlays().add(mUserMarker);
        }
        mUserMarker.setPosition(mUserGeoPoint);

        if (!mIsMapInitialized) {
            mMapView.getController().setZoom(15.0);
            mMapView.getController().setCenter(mUserGeoPoint);
            mIsMapInitialized = true;
        }

        updateQiblaFromMapCenter();

        mMapView.post(() -> {
            if (isAdded() && mMapView != null) {
                mMapView.invalidate();
                updateQiblaFromMapCenter();
            }
        });

        if (isLocationSet) {
            mStatusText.setText(R.string.qibla_map_tip);
            mSetLocationButton.setVisibility(View.GONE);
        } else {
            mStatusText.setText(R.string.qibla_location_not_set);
            mSetLocationButton.setVisibility(View.VISIBLE);
        }
    }

    private void updateQiblaFromMapCenter() {
        if (mMapView == null || !mIsAdvancedMode) return;

        IGeoPoint center = mMapView.getMapCenter();
        if (center == null) return;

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
        if (mMapView == null || mUserGeoPoint == null) return;
        mMapView.getController().animateTo(mUserGeoPoint);
        mBtnReturnLocation.setVisibility(View.GONE);
    }

    @Override
    public void onResume() {
        super.onResume();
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
        if (mMapView != null) {
            mMapView.onPause();
        }
        if (mRotationVectorSensor != null) {
            mSensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (mMapView != null) {
            mMapView.onDetach();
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
            float degree = mIsAdvancedMode ? 0f : mCompassBackground.getRotation();
            float needleTarget = (float) (degree + mQiblaDegree);
            float currentNeedleRotation = mQiblaNeedle.getRotation();
            float needleDelta = needleTarget - (currentNeedleRotation % 360);
            if (needleDelta > 180) needleDelta -= 360;
            else if (needleDelta < -180) needleDelta += 360;
            mQiblaNeedle.animate().rotation(currentNeedleRotation + needleDelta).setDuration(150).start();
        } else if (mQiblaNeedle != null) {
            mQiblaNeedle.setVisibility(View.INVISIBLE);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!mIsAdvancedMode && event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
            float[] rotationMatrix = new float[9];
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
            float[] orientation = new float[3];
            SensorManager.getOrientation(rotationMatrix, orientation);

            float azimuth = (float) Math.toDegrees(orientation[0]);
            rotateCompass(azimuth);
        }
    }

    private void rotateCompass(float azimuth) {
        float degree = -azimuth;

        float currentRotation = mCompassBackground.getRotation();
        float delta = degree - (currentRotation % 360);
        if (delta > 180) delta -= 360;
        else if (delta < -180) delta += 360;
        mCompassBackground.animate().rotation(currentRotation + delta).setDuration(150).start();

        if (mQiblaDegree != -1) {
            mQiblaNeedle.setVisibility(View.VISIBLE);
            float needleTarget = (float) (degree + mQiblaDegree);
            float currentNeedleRotation = mQiblaNeedle.getRotation();
            float needleDelta = needleTarget - (currentNeedleRotation % 360);
            if (needleDelta > 180) needleDelta -= 360;
            else if (needleDelta < -180) needleDelta += 360;
            mQiblaNeedle.animate().rotation(currentNeedleRotation + needleDelta).setDuration(150).start();
        } else {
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
}
