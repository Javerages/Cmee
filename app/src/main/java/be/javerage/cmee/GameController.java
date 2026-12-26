package be.javerage.cmee;

import android.location.Location;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Manages core game rules, capture point generation, hit evaluation, and scoring on top of {@link GameState}.
 */
public class GameController {

    public interface DistanceCalculator {
        float distanceBetween(double startLat, double startLon, double endLat, double endLon);
    }

    public interface HitListener {
        void onPointCaptured(Capturepoint point, boolean scoreCounted);

        void onInaccurateGps();

        void onGameCompleted();
    }

    public static final float MAX_CAPTURE_ACCURACY_METERS = 60f;

    private final DistanceCalculator distanceCalculator;
    private final Random random;
    private final GameState state;

    public GameController(int radius, int nrOfPoints) {
        this(radius, nrOfPoints, defaultDistanceCalculator(), new Random());
    }

    public GameController(
            int radius,
            int nrOfPoints,
            DistanceCalculator distanceCalculator,
            Random random
    ) {
        this.state = new GameState(radius, nrOfPoints);
        this.distanceCalculator = distanceCalculator;
        this.random = random;
    }

    private static DistanceCalculator defaultDistanceCalculator() {
        return (startLat, startLon, endLat, endLon) -> {
            float[] dist = new float[4];
            Location.distanceBetween(startLat, startLon, endLat, endLon, dist);
            return dist[0];
        };
    }

    public GameState getState() {
        return state;
    }

    public boolean isPlaying() {
        return state.isPlaying();
    }

    public void setPlaying(boolean playing) {
        state.setPlaying(playing);
    }

    public boolean isDeletedPoint() {
        return state.isDeletedPoint();
    }

    public int getNrOfPoints() {
        return state.getNrOfPoints();
    }

    public int getRadius() {
        return state.getRadius();
    }

    public double getPointSize() {
        return state.getPointSize();
    }

    public List<Player> getPlayers() {
        return state.getPlayers();
    }

    public List<Capturepoint> getCapturepoints() {
        return state.getCapturepoints();
    }

    /**
     * Ensures the local player exists in the player list and returns it.
     */
    public Player ensureLocalPlayer() {
        return state.ensureLocalPlayer();
    }

    public Player getLocalPlayer() {
        return state.getLocalPlayer();
    }

    /**
     * Restores a previously saved or configuration-retained {@link GameState}.
     */
    public void restoreState(GameState restoredState) {
        state.copyFrom(restoredState);
    }

    /**
     * Generates random capture points around the given center coordinates when starting a fresh game.
     */
    public void initializeNewGameIfNeeded(double centerLon, double centerLat) {
        if (!state.getCapturepoints().isEmpty() || state.isPlaying()) {
            return;
        }
        int radius = state.getRadius();
        int nrOfPoints = state.getNrOfPoints();
        for (int i = 1; i <= nrOfPoints; i++) {
            double tmpX = random.nextDouble() < 0.5
                    ? centerLon - ((random.nextDouble() / 10000.0) * radius)
                    : centerLon + ((random.nextDouble() / 10000.0) * radius);

            while (tmpX > 180 || tmpX < -180) {
                if (tmpX > 180) {
                    tmpX = -180 + (tmpX - 180);
                }
                if (tmpX < -180) {
                    tmpX = 180 - (tmpX + 180);
                }
            }

            double tmpY = random.nextDouble() < 0.5
                    ? centerLat + ((random.nextDouble() / 10000.0) * radius)
                    : centerLat - ((random.nextDouble() / 10000.0) * radius);

            while (tmpY > 90 || tmpY < -90) {
                if (tmpY < -90) {
                    tmpY = 90 - (tmpY + 90);
                }
                if (tmpY > 90) {
                    tmpY = -90 + (tmpY - 90);
                }
            }

            state.addCapturepoint(new Capturepoint(i, tmpX, tmpY));
        }
    }

    /**
     * Checks whether any player is within capture range of uncaptured points, awards points,
     * and triggers completion when all points are captured or skipped.
     */
    public void evaluateHits(
            double accuracy,
            boolean allowMockScore,
            User user,
            HitListener listener
    ) {
        int radius = state.getRadius();
        int nrOfPoints = state.getNrOfPoints();
        double pointSize = state.getPointSize();

        for (Player player : new ArrayList<>(state.getPlayers())) {
            if (player.GetLocation() == null) {
                continue;
            }
            int nrCaptured = 0;
            for (Capturepoint point : state.getCapturepoints()) {
                if (!point.Captured()) {
                    float dist = distanceCalculator.distanceBetween(
                            point.GetY(), point.GetX(),
                            player.GetY(), player.GetX()
                    );
                    if (dist < pointSize) {
                        if (accuracy < MAX_CAPTURE_ACCURACY_METERS) {
                            point.Capture();
                            nrCaptured += 1;
                            if (player.GetIsMe()) {
                                boolean isMock = player.GetLocation() != null && player.GetLocation().isFromMockProvider();
                                boolean scoreCounted = !isMock || allowMockScore;
                                if (scoreCounted && user != null) {
                                    if (radius <= 100) {
                                        user.AddScore(radius / 10);
                                    } else {
                                        user.AddScore(50);
                                    }
                                }
                                if (listener != null) {
                                    listener.onPointCaptured(point, scoreCounted);
                                }
                            }
                        } else if (listener != null) {
                            listener.onInaccurateGps();
                        }
                    }
                } else {
                    nrCaptured += 1;
                }
            }

            if (nrCaptured >= nrOfPoints) {
                if (!state.isDeletedPoint() && user != null) {
                    if (radius <= 1000) {
                        user.AddScore((radius / 10) * nrOfPoints / 2);
                    } else {
                        user.AddScore((radius / 100) * nrOfPoints / 2);
                    }
                }
                state.setPlaying(false);
                if (listener != null) {
                    listener.onGameCompleted();
                }
            }
        }
    }

    /**
     * Returns the first uncaptured point within capture radius of the tapped coordinates, or null.
     */
    public Capturepoint findUncapturedPointNear(double lat, double lon) {
        double pointSize = state.getPointSize();
        for (Capturepoint point : state.getCapturepoints()) {
            if (!point.Captured()) {
                float dist = distanceCalculator.distanceBetween(point.GetY(), point.GetX(), lat, lon);
                if (dist < pointSize) {
                    return point;
                }
            }
        }
        return null;
    }

    /**
     * Marks a point as skipped and forfeits the end-of-game completion bonus.
     */
    public void skipPoint(Capturepoint point) {
        if (point != null && !point.Captured()) {
            point.Skip();
            state.setDeletedPoint(true);
        }
    }

    /**
     * Debug-only helper that marks every capture point as captured.
     */
    public void captureAllDebug() {
        for (Capturepoint point : state.getCapturepoints()) {
            point.Capture();
        }
    }
}
