package be.javerage.cmee;

import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import be.javerage.cmee.Maps.MapsHelper;

public class Game extends AppCompatActivity implements
        GoogleMap.OnMapClickListener,
        OnMapReadyCallback,
        GoogleMap.OnCameraMoveListener {

    public static final String EXTRA_CONTINUE_GAME = "be.javerage.cmee.CONTINUE_GAME";

    private GameController gameController;
    private MapsHelper mapsHelper;
    private PlayGamesReporter playGamesReporter;
    private GestureDetector gestureDetector;

    private boolean hasCenteredCamera = false;
    private float previousZoom = -1f;

    private final Handler hideHandler = new Handler(Looper.getMainLooper());
    private final Runnable hideActionBarRunnable = () -> {
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
    };

    private void showActionBarTemporarily() {
        if (getSupportActionBar() != null) {
            getSupportActionBar().show();
            hideHandler.removeCallbacks(hideActionBarRunnable);
            hideHandler.postDelayed(hideActionBarRunnable, 3000);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        GoogleApiHelper.initializePlayGames(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        gestureDetector = new GestureDetector(this, new GameGestureListener());
        mapsHelper = new MapsHelper(this);
        playGamesReporter = new PlayGamesReporter(this);

        SharedPreferences preferences = ((App) getApplicationContext()).storage;
        int radius = Integer.parseInt(preferences.getString("radius", "10"));
        int nrOfPoints = Integer.parseInt(preferences.getString("NrOfPoints", "5"));
        gameController = new GameController(radius, nrOfPoints);

        App globalVariable = (App) getApplicationContext();
        if (globalVariable.MainUser().GetScore() < 2) {
            new AlertDialog.Builder(this)
                    .setTitle("How to play")
                    .setMessage("Walk to every circle on the map to win.")
                    .show();
        }

        if (!MapsHelper.isGpsEnabled(this)) {
            Toast.makeText(this, "Pls enable gps", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        }

        restoreState(savedInstanceState, preferences);
    }

    private void restoreState(Bundle savedInstanceState, SharedPreferences preferences) {
        if (savedInstanceState != null) {
            GameState restored = GameStateStorage.loadFromBundle(savedInstanceState, gameController.getRadius());
            if (restored != null) {
                gameController.restoreState(restored);
            }
        } else if (getIntent().getBooleanExtra(EXTRA_CONTINUE_GAME, false)) {
            GameState savedGame = GameStateStorage.loadOngoingGame(preferences);
            if (savedGame != null) {
                gameController.restoreState(savedGame);
            }
        } else {
            GameStateStorage.clearOngoingGame(preferences);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        GameStateStorage.saveToBundle(outState, gameController.getState());
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        setUpMapIfNeeded();
    }

    @Override
    protected void onPause() {
        App globalVariable = (App) getApplicationContext();
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        globalVariable.storage.edit()
                .putInt("Score", globalVariable.MainUser().GetScore())
                .putInt("ScoreDay", globalVariable.MainUser().GetScoreDay())
                .putInt("ScoreWeek", globalVariable.MainUser().GetScoreWeek())
                .putString("lastPlayDate", date)
                .apply();

        if (gameController.isPlaying()) {
            GameStateStorage.saveOngoingGame(globalVariable.storage, gameController.getState());
        } else {
            GameStateStorage.clearOngoingGame(globalVariable.storage);
        }

        super.onPause();
    }

    @Override
    protected void onStart() {
        super.onStart();
        setUpMapIfNeeded();
        mapsHelper.startLocationUpdates(this::onLocationUpdated);
    }

    @Override
    protected void onStop() {
        mapsHelper.stopLocationUpdates();
        super.onStop();
    }

    private void setUpMapIfNeeded() {
        if (!mapsHelper.hasMap()) {
            SupportMapFragment mapFrag = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
            if (mapFrag != null) {
                mapFrag.getMapAsync(this);
            }
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mapsHelper.attachMap(googleMap, this, this);
        gameController.ensureLocalPlayer();
        refreshMap();
    }

    @Override
    public void onCameraMove() {
        float currentZoom = mapsHelper.getCameraZoom();
        if (currentZoom != -1f && previousZoom != -1f && currentZoom < previousZoom) {
            showActionBarTemporarily();
        }
        if (currentZoom != -1f) {
            previousZoom = currentZoom;
        }
    }

    private void onLocationUpdated(Location location) {
        // Track Play Games "I started it" progress on every location update
        playGamesReporter.onLocationUpdate();

        // Update local player position and center the camera on the first fix
        Player localPlayer = gameController.ensureLocalPlayer();
        localPlayer.SetLocation(location);
        if (!hasCenteredCamera) {
            mapsHelper.centerOnPlayer(localPlayer, gameController.getRadius());
            hasCenteredCamera = true;
        }

        // Generate points if starting a new game, then check captures and redraw the map
        gameController.initializeNewGameIfNeeded(localPlayer.GetX(), localPlayer.GetY());
        evaluateHits(location.getAccuracy());
        refreshMap();

        if (!gameController.isPlaying()) {
            hideHandler.postDelayed(hideActionBarRunnable, 2000);
        }
        gameController.setPlaying(true);

        // Unlock "Going worldwide" achievement when playing with a radius > 10 km
        if (gameController.getRadius() > 10000) {
            playGamesReporter.onWorldwideRadius();
        }
    }

    private void refreshMap() {
        mapsHelper.refresh(gameController.getState());
    }

    private void evaluateHits(double accuracy) {
        App globalVariable = (App) getApplicationContext();
        gameController.evaluateHits(accuracy, BuildConfig.DEBUG, globalVariable.MainUser(), new GameController.HitListener() {
            @Override
            public void onPointCaptured(Capturepoint point, boolean scoreCounted) {
                mapsHelper.centerOnLatLng(point.GetY(), point.GetX(), gameController.getRadius());
                Toast.makeText(Game.this, "Point " + point.GetIndex() + " Captured", Toast.LENGTH_LONG).show();
                Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                if (v != null) {
                    v.vibrate(500);
                }
                if (scoreCounted) {
                    // Increment "Generation I" achievement only for non-cheated captures
                    playGamesReporter.onPointCaptured();
                }
            }

            @Override
            public void onInaccurateGps() {
                Toast.makeText(Game.this, "GPS not accurate enough to capture", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onGameCompleted() {
                // Unlock "Until the end" achievement, submit leaderboards, and clear saved game
                playGamesReporter.onGameCompleted(globalVariable.MainUser());
                GameStateStorage.clearOngoingGame(globalVariable.storage);
                finish();
            }
        });
    }

    @Override
    public void onMapClick(@NonNull LatLng tappos) {
        // Check if the user tapped near an uncaptured point to offer skipping/deleting it
        Capturepoint target = gameController.findUncapturedPointNear(tappos.latitude, tappos.longitude);
        if (target != null) {
            new AlertDialog.Builder(this)
                    .setTitle("Delete point")
                    .setMessage("Are you sure you want to delete point " + target.GetIndex() + "? You will lose any bonus points for finishing")
                    .setPositiveButton(android.R.string.yes, (dialog, which) -> {
                        // Skip the point (forfeits completion bonus) and redraw the map
                        gameController.skipPoint(target);
                        refreshMap();
                    })
                    .setNegativeButton(android.R.string.no, null)
                    .setIcon(android.R.drawable.ic_delete)
                    .show();
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN && ev.getY() < 150) {
            showActionBarTemporarily();
        }
        super.dispatchTouchEvent(ev);
        gestureDetector.onTouchEvent(ev);
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        gestureDetector.onTouchEvent(event);
        return super.onTouchEvent(event);
    }

    private class GameGestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onDoubleTapEvent(@NonNull MotionEvent e) {
            evaluateHits(0);
            mapsHelper.centerOnPlayer(gameController.getLocalPlayer(), gameController.getRadius());
            refreshMap();
            return false;
        }

        @Override
        public void onLongPress(@NonNull MotionEvent e) {
            mapsHelper.centerOnPlayer(gameController.getLocalPlayer(), gameController.getRadius());
        }

        @Override
        public boolean onFling(MotionEvent e1, @NonNull MotionEvent e2, float velocityX, float velocityY) {
            if (velocityX / velocityY > 1 && velocityX / velocityY < 100 && velocityX > 1000) {
                if (BuildConfig.DEBUG) {
                    Toast.makeText(Game.this, "Cheat", Toast.LENGTH_SHORT).show();
                    gameController.captureAllDebug();
                    evaluateHits(0);
                }
            }
            return false;
        }
    }
}
