package be.javerage.cmee;

import java.util.Collections;
import java.util.List;
import java.util.Vector;

/**
 * Encapsulates the mutable state of an active or saved game session.
 */
public class GameState {

    private boolean playing;
    private boolean deletedPoint;
    private int radius;
    private int nrOfPoints;
    private double pointSize;

    private final Vector<Player> players = new Vector<>();
    private final Vector<Capturepoint> capturepoints = new Vector<>();

    public GameState(int radius, int nrOfPoints) {
        this(radius, nrOfPoints, false, false, null);
    }

    public GameState(
            int radius,
            int nrOfPoints,
            boolean playing,
            boolean deletedPoint,
            List<Capturepoint> capturepoints
    ) {
        this.radius = radius;
        this.nrOfPoints = nrOfPoints;
        this.playing = playing;
        this.deletedPoint = deletedPoint;
        this.pointSize = calculatePointSize(radius);
        if (capturepoints != null) {
            this.capturepoints.addAll(capturepoints);
        }
    }

    public static double calculatePointSize(int radius) {
        return Math.pow(radius, 0.8f) * 3;
    }

    public boolean isPlaying() {
        return playing;
    }

    public void setPlaying(boolean playing) {
        this.playing = playing;
    }

    public boolean isDeletedPoint() {
        return deletedPoint;
    }

    public void setDeletedPoint(boolean deletedPoint) {
        this.deletedPoint = deletedPoint;
    }

    public int getRadius() {
        return radius;
    }

    public int getNrOfPoints() {
        return nrOfPoints;
    }

    public double getPointSize() {
        return pointSize;
    }

    public List<Player> getPlayers() {
        return Collections.unmodifiableList(players);
    }

    public List<Capturepoint> getCapturepoints() {
        return Collections.unmodifiableList(capturepoints);
    }

    Player ensureLocalPlayer() {
        if (players.isEmpty()) {
            players.add(new Player(Player.Teams.None, null, true));
        }
        return players.elementAt(0);
    }

    Player getLocalPlayer() {
        return players.isEmpty() ? null : players.elementAt(0);
    }

    void replaceCapturepoints(List<Capturepoint> points) {
        capturepoints.clear();
        if (points != null) {
            capturepoints.addAll(points);
        }
    }

    void addCapturepoint(Capturepoint point) {
        capturepoints.add(point);
    }

    /**
     * Copies game configuration, progress flags, and capture points from another {@link GameState}
     * while preserving any already-attached players.
     */
    public void copyFrom(GameState other) {
        if (other == null) {
            return;
        }
        this.radius = other.radius;
        this.nrOfPoints = other.nrOfPoints;
        this.deletedPoint = other.deletedPoint;
        this.pointSize = calculatePointSize(other.radius);
        replaceCapturepoints(other.capturepoints);
        this.playing = other.playing && !this.capturepoints.isEmpty();
    }
}
