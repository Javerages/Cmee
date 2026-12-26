package be.javerage.cmee.Maps;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.location.LocationManager;

import androidx.core.content.res.ResourcesCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;

import java.util.List;

import be.javerage.cmee.Capturepoint;
import be.javerage.cmee.GameState;
import be.javerage.cmee.Player;
import be.javerage.cmee.R;

/**
 * Encapsulates GoogleMap configuration/rendering and FusedLocationProviderClient tracking.
 */
public class MapsHelper {

    public interface LocationListener {
        void onLocationUpdated(Location location);
    }

    private static final int UPDATE_INTERVAL_IN_SECONDS = 10;
    private static final int FASTEST_INTERVAL_IN_SECONDS = 1;
    private static final long MILLISECONDS_PER_SECOND = 1000L;

    private final Context context;
    private final FusedLocationProviderClient fusedLocationClient;
    private final LocationRequest locationRequest;

    private GoogleMap map;
    private LocationListener locationListener;

    private final LocationCallback locationCallback = new LocationCallback() {
        @Override
        public void onLocationResult(LocationResult locationResult) {
            if (locationResult == null || locationListener == null) {
                return;
            }
            for (Location location : locationResult.getLocations()) {
                locationListener.onLocationUpdated(location);
            }
        }
    };

    public MapsHelper(Context context) {
        this.context = context.getApplicationContext();
        this.fusedLocationClient = LocationServices.getFusedLocationProviderClient(context);
        this.locationRequest = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                MILLISECONDS_PER_SECOND * UPDATE_INTERVAL_IN_SECONDS
        )
                .setMinUpdateIntervalMillis(MILLISECONDS_PER_SECOND * FASTEST_INTERVAL_IN_SECONDS)
                .build();
    }

    public static boolean isGpsEnabled(Context context) {
        LocationManager locManager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        return locManager != null && locManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
    }

    public boolean hasMap() {
        return map != null;
    }

    public float getCameraZoom() {
        return map != null ? map.getCameraPosition().zoom : -1f;
    }

    public void attachMap(
            GoogleMap googleMap,
            GoogleMap.OnMapClickListener clickListener,
            GoogleMap.OnCameraMoveListener moveListener
    ) {
        this.map = googleMap;
        if (this.map != null) {
            this.map.setOnMapClickListener(clickListener);
            this.map.setOnCameraMoveListener(moveListener);
            this.map.getUiSettings().setMapToolbarEnabled(false);
            this.map.getUiSettings().setMyLocationButtonEnabled(true);
            this.map.getUiSettings().setCompassEnabled(true);
            this.map.getUiSettings().setZoomControlsEnabled(true);
        }
    }

    public void startLocationUpdates(LocationListener listener) {
        this.locationListener = listener;
        try {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, null);
        } catch (SecurityException ignored) {
            // Permission is requested by MainMenu before launching Game.
        }
    }

    public void stopLocationUpdates() {
        fusedLocationClient.removeLocationUpdates(locationCallback);
        this.locationListener = null;
    }

    public void centerOnPlayer(Player player, int radius) {
        if (player != null && player.GetLocation() != null) {
            centerOnLatLng(player.GetY(), player.GetX(), radius);
        }
    }

    public void centerOnLatLng(double lat, double lon, int radius) {
        if (map == null) {
            return;
        }
        float zoom = (float) (17f / Math.pow(radius / 10.0, 0.15));
        map.animateCamera(CameraUpdateFactory.newCameraPosition(
                CameraPosition.fromLatLngZoom(new LatLng(lat, lon), zoom)
        ));
    }

    public void refresh(GameState state) {
        if (state != null) {
            refresh(state.getPlayers(), state.getCapturepoints(), state.getPointSize());
        }
    }

    public void refresh(List<Player> players, List<Capturepoint> capturepoints, double pointSize) {
        if (map == null) {
            return;
        }
        map.clear();
        float center = 0.5f;

        Drawable drawable = ResourcesCompat.getDrawable(context.getResources(), R.drawable.ic_launcher, null);
        Bitmap baseBitmap = (drawable instanceof BitmapDrawable) ? ((BitmapDrawable) drawable).getBitmap() : null;

        for (Player player : players) {
            if (player.GetLocation() != null && baseBitmap != null) {
                int renderWidth = 100 - 2 * (int) map.getCameraPosition().zoom;
                int renderHeight = 100 - 2 * (int) map.getCameraPosition().zoom;
                if (renderWidth <= 0 || renderHeight <= 0) {
                    renderWidth = 100;
                    renderHeight = 100;
                }
                Bitmap scaled = Bitmap.createScaledBitmap(baseBitmap, renderWidth, renderHeight, false);
                map.addMarker(new MarkerOptions()
                        .icon(BitmapDescriptorFactory.fromBitmap(scaled))
                        .anchor(center, center)
                        .position(new LatLng(player.GetY(), player.GetX())));
            }
        }

        for (Capturepoint point : capturepoints) {
            if (!point.Captured()) {
                map.addCircle(new CircleOptions()
                        .center(new LatLng(point.GetY(), point.GetX()))
                        .radius(pointSize)
                        .strokeColor(android.R.color.holo_orange_dark)
                        .strokeWidth(1)
                        .fillColor(Color.argb(200, 255, 193, 77)));
            }
        }
    }
}
