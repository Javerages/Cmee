package be.javerage.cmee;

import android.content.SharedPreferences;
import android.os.Bundle;

import com.google.android.gms.maps.model.LatLng;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

/**
 * Persists and restores {@link GameState} in SharedPreferences and Android {@link Bundle}s.
 */
public final class GameStateStorage {

    private static final String KEY_ONGOING = "ongoing_game";
    private static final String KEY_RADIUS = "ongoing_game_radius";
    private static final String KEY_NR_OF_POINTS = "ongoing_game_nr_of_points";
    private static final String KEY_DELETED_POINT = "ongoing_game_deleted_point";
    private static final String KEY_POINTS = "ongoing_game_points";

    private static final String BUNDLE_PLAYING = "playing";
    private static final String BUNDLE_DELETED_POINT = "deletedpoint";
    private static final String BUNDLE_RADIUS = "radius";
    private static final String BUNDLE_POINTS = "points";
    private static final String BUNDLE_CAPTURES = "Captures";

    private GameStateStorage() {
    }

    public static boolean hasOngoingGame(SharedPreferences storage) {
        return storage != null && storage.getBoolean(KEY_ONGOING, false);
    }

    /**
     * Persists an ongoing {@link GameState} to SharedPreferences, or clears storage if all points are captured.
     */
    public static void saveOngoingGame(SharedPreferences storage, GameState state) {
        if (storage == null || state == null) {
            return;
        }
        List<Capturepoint> capturepoints = state.getCapturepoints();
        if (capturepoints.isEmpty()) {
            return;
        }

        boolean hasUncaptured = false;
        JSONArray pointsArray = new JSONArray();
        for (Capturepoint point : capturepoints) {
            if (!point.Captured()) {
                hasUncaptured = true;
            }
            try {
                JSONObject obj = new JSONObject();
                obj.put("index", point.GetIndex());
                obj.put("x", point.GetX());
                obj.put("y", point.GetY());
                obj.put("captured", point.Captured());
                obj.put("skipped", point.Skipped());
                pointsArray.put(obj);
            } catch (JSONException ignored) {
                return;
            }
        }

        if (!hasUncaptured) {
            clearOngoingGame(storage);
            return;
        }

        storage.edit()
                .putBoolean(KEY_ONGOING, true)
                .putInt(KEY_RADIUS, state.getRadius())
                .putInt(KEY_NR_OF_POINTS, state.getNrOfPoints())
                .putBoolean(KEY_DELETED_POINT, state.isDeletedPoint())
                .putString(KEY_POINTS, pointsArray.toString())
                .apply();
    }

    /**
     * Loads a previously saved ongoing {@link GameState} from SharedPreferences, or returns null.
     */
    public static GameState loadOngoingGame(SharedPreferences storage) {
        if (!hasOngoingGame(storage)) {
            return null;
        }

        String pointsJson = storage.getString(KEY_POINTS, null);
        if (pointsJson == null) {
            return null;
        }

        try {
            JSONArray pointsArray = new JSONArray(pointsJson);
            Vector<Capturepoint> points = new Vector<>();
            for (int i = 0; i < pointsArray.length(); i++) {
                JSONObject obj = pointsArray.getJSONObject(i);
                int index = obj.getInt("index");
                double x = obj.getDouble("x");
                double y = obj.getDouble("y");
                boolean captured = obj.optBoolean("captured", false);
                boolean skipped = obj.optBoolean("skipped", false);

                Capturepoint point = new Capturepoint(index, x, y);
                if (skipped) {
                    point.Skip();
                } else if (captured) {
                    point.Capture();
                }
                points.add(point);
            }

            if (points.isEmpty()) {
                return null;
            }

            int radius = storage.getInt(KEY_RADIUS, 10);
            int nrOfPoints = storage.getInt(KEY_NR_OF_POINTS, points.size());
            boolean deletedPoint = storage.getBoolean(KEY_DELETED_POINT, false);
            return new GameState(radius, nrOfPoints, true, deletedPoint, points);
        } catch (JSONException e) {
            return null;
        }
    }

    public static void clearOngoingGame(SharedPreferences storage) {
        if (storage == null) {
            return;
        }
        storage.edit()
                .remove(KEY_ONGOING)
                .remove(KEY_RADIUS)
                .remove(KEY_NR_OF_POINTS)
                .remove(KEY_DELETED_POINT)
                .remove(KEY_POINTS)
                .apply();
    }

    /**
     * Saves an active {@link GameState} into a {@link Bundle} for configuration changes.
     */
    public static void saveToBundle(Bundle outState, GameState state) {
        if (outState == null || state == null || !state.isPlaying()) {
            return;
        }
        List<Capturepoint> capturepoints = state.getCapturepoints();
        ArrayList<LatLng> pointList = new ArrayList<>();
        boolean[] capList = new boolean[capturepoints.size()];
        for (int j = 0; j < capturepoints.size(); j++) {
            Capturepoint point = capturepoints.get(j);
            pointList.add(new LatLng(point.GetY(), point.GetX()));
            capList[j] = point.Captured();
        }

        outState.putBoolean(BUNDLE_PLAYING, true);
        outState.putBoolean(BUNDLE_DELETED_POINT, state.isDeletedPoint());
        outState.putInt(BUNDLE_RADIUS, state.getRadius());
        outState.putParcelableArrayList(BUNDLE_POINTS, pointList);
        outState.putBooleanArray(BUNDLE_CAPTURES, capList);
    }

    /**
     * Restores a {@link GameState} from a {@link Bundle}, or returns null if no state was saved.
     */
    public static GameState loadFromBundle(Bundle savedInstanceState, int fallbackRadius) {
        if (savedInstanceState == null) {
            return null;
        }
        ArrayList<LatLng> pointList = savedInstanceState.getParcelableArrayList(BUNDLE_POINTS);
        boolean[] capList = savedInstanceState.getBooleanArray(BUNDLE_CAPTURES);
        if (pointList == null || capList == null) {
            return null;
        }

        List<Capturepoint> restoredPoints = new ArrayList<>();
        for (int index = 0; index < pointList.size(); index++) {
            LatLng tmp = pointList.get(index);
            Capturepoint point = new Capturepoint(index, tmp.longitude, tmp.latitude);
            if (index < capList.length && capList[index]) {
                point.Capture();
            }
            restoredPoints.add(point);
        }

        boolean wasPlaying = savedInstanceState.getBoolean(BUNDLE_PLAYING, false);
        boolean deletedPoint = savedInstanceState.getBoolean(BUNDLE_DELETED_POINT, false);
        int savedRadius = savedInstanceState.getInt(BUNDLE_RADIUS, fallbackRadius);
        return new GameState(savedRadius, pointList.size(), wasPlaying, deletedPoint, restoredPoints);
    }
}
