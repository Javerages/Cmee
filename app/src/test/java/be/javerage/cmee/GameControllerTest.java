package be.javerage.cmee;

import android.location.Location;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class GameControllerTest {

    private static Location createLocation(double lat, double lon) {
        return new Location("test") {
            @Override
            public double getLatitude() {
                return lat;
            }

            @Override
            public double getLongitude() {
                return lon;
            }

            @Override
            public boolean isFromMockProvider() {
                return false;
            }
        };
    }

    @Test
    public void initializeNewGame_generatesExpectedPointsWithinBounds() {
        GameController controller = new GameController(
                50,
                5,
                (lat1, lon1, lat2, lon2) -> 100f,
                new Random(42L)
        );
        controller.initializeNewGameIfNeeded(4.5, 50.8);

        assertEquals(5, controller.getCapturepoints().size());
        for (int i = 0; i < 5; i++) {
            Capturepoint point = controller.getCapturepoints().get(i);
            assertEquals(i + 1, point.GetIndex());
            assertFalse(point.Captured());
            assertTrue(point.GetX() >= -180 && point.GetX() <= 180);
            assertTrue(point.GetY() >= -90 && point.GetY() <= 90);
        }
    }

    @Test
    public void evaluateHits_capturesWithinRangeAndValidAccuracy() {
        GameController controller = new GameController(
                20,
                2,
                (lat1, lon1, lat2, lon2) -> (lat1 == 50.0) ? 5f : 500f,
                new Random(1L)
        );
        List<Capturepoint> points = new ArrayList<>();
        points.add(new Capturepoint(1, 4.0, 50.0));
        points.add(new Capturepoint(2, 4.1, 51.0));
        controller.restoreState(new GameState(20, 2, true, false, points));

        Player player = controller.ensureLocalPlayer();
        player.SetLocation(createLocation(50.0, 4.0));
        User user = new User();

        AtomicInteger capturedCount = new AtomicInteger(0);
        AtomicBoolean completed = new AtomicBoolean(false);
        controller.evaluateHits(10f, true, user, new GameController.HitListener() {
            @Override
            public void onPointCaptured(Capturepoint point, boolean scoreCounted) {
                capturedCount.incrementAndGet();
                assertTrue(scoreCounted);
            }

            @Override
            public void onInaccurateGps() {
                throw new AssertionError("Should not report inaccurate GPS");
            }

            @Override
            public void onGameCompleted() {
                completed.set(true);
            }
        });

        assertEquals(1, capturedCount.get());
        assertTrue(controller.getCapturepoints().get(0).Captured());
        assertFalse(controller.getCapturepoints().get(1).Captured());
        assertFalse(completed.get());
        assertTrue(controller.isPlaying());
        assertEquals(2, user.GetScore());
    }

    @Test
    public void evaluateHits_rejectsCaptureWhenAccuracyTooLow() {
        GameController controller = new GameController(
                20,
                1,
                (lat1, lon1, lat2, lon2) -> 1f,
                new Random(1L)
        );
        List<Capturepoint> points = new ArrayList<>();
        points.add(new Capturepoint(1, 4.0, 50.0));
        controller.restoreState(new GameState(20, 1, true, false, points));

        Player player = controller.ensureLocalPlayer();
        player.SetLocation(createLocation(50.0, 4.0));
        User user = new User();

        AtomicBoolean inaccurate = new AtomicBoolean(false);
        controller.evaluateHits(60f, true, user, new GameController.HitListener() {
            @Override
            public void onPointCaptured(Capturepoint point, boolean scoreCounted) {
                throw new AssertionError("Should not capture with accuracy >= 60");
            }

            @Override
            public void onInaccurateGps() {
                inaccurate.set(true);
            }

            @Override
            public void onGameCompleted() {
                throw new AssertionError("Should not complete game");
            }
        });

        assertTrue(inaccurate.get());
        assertFalse(controller.getCapturepoints().get(0).Captured());
        assertEquals(0, user.GetScore());
    }

    @Test
    public void skipPoint_setsDeletedFlagAndForfeitsCompletionBonus() {
        GameController controller = new GameController(
                20,
                2,
                (lat1, lon1, lat2, lon2) -> 1f,
                new Random(1L)
        );
        List<Capturepoint> points = new ArrayList<>();
        points.add(new Capturepoint(1, 4.0, 50.0));
        points.add(new Capturepoint(2, 4.0, 50.0));
        controller.restoreState(new GameState(20, 2, true, false, points));

        Capturepoint target = controller.findUncapturedPointNear(50.0, 4.0);
        assertNotNull(target);
        controller.skipPoint(target);

        assertTrue(target.Captured());
        assertTrue(target.Skipped());
        assertTrue(controller.isDeletedPoint());

        Player player = controller.ensureLocalPlayer();
        player.SetLocation(createLocation(50.0, 4.0));
        User user = new User();

        AtomicBoolean completed = new AtomicBoolean(false);
        controller.evaluateHits(10f, true, user, new GameController.HitListener() {
            @Override
            public void onPointCaptured(Capturepoint point, boolean scoreCounted) {
            }

            @Override
            public void onInaccurateGps() {
            }

            @Override
            public void onGameCompleted() {
                completed.set(true);
            }
        });

        assertTrue(completed.get());
        assertFalse(controller.isPlaying());
        // Only point #2 score (20 / 10 = 2), no completion bonus because point #1 was skipped
        assertEquals(2, user.GetScore());
        assertNull(controller.findUncapturedPointNear(50.0, 4.0));
    }
}
