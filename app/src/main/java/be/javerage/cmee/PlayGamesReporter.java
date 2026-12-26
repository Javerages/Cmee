package be.javerage.cmee;

import android.app.Activity;
import android.content.Context;

import com.google.android.gms.games.AchievementsClient;
import com.google.android.gms.games.LeaderboardsClient;
import com.google.android.gms.games.PlayGames;

/**
 * Reports achievements and leaderboard scores to Google Play Games Services.
 */
public class PlayGamesReporter {

    private final Context context;
    private final AchievementsClient achievementsClient;
    private final LeaderboardsClient leaderboardsClient;

    public PlayGamesReporter(Activity activity) {
        this.context = activity.getApplicationContext();
        this.achievementsClient = PlayGames.getAchievementsClient(activity);
        this.leaderboardsClient = PlayGames.getLeaderboardsClient(activity);
    }

    /**
     * Increments the "I started it" achievement on each location update during a session.
     */
    public void onLocationUpdate() {
        achievementsClient.increment(context.getString(R.string.achievement_i_started_it), 1);
    }

    /**
     * Increments the "Generation I" achievement when a capture point is legitimately captured.
     */
    public void onPointCaptured() {
        achievementsClient.increment(context.getString(R.string.achievement_generation_i), 1);
    }

    /**
     * Unlocks the "Going worldwide" achievement when playing with a radius larger than 10,000.
     */
    public void onWorldwideRadius() {
        achievementsClient.unlock(context.getString(R.string.achievement_going_worldwide));
    }

    /**
     * Unlocks the "Until the end" achievement and submits daily, weekly, and all-time scores
     * to Play Games leaderboards when all capture points are completed.
     */
    public void onGameCompleted(User user) {
        achievementsClient.unlock(context.getString(R.string.achievement_until_the_end));
        if (user != null) {
            leaderboardsClient.submitScore(context.getString(R.string.leaderboard_daily_highscores), user.GetScoreDay());
            leaderboardsClient.submitScore(context.getString(R.string.leaderboard_weekly_highscores), user.GetScoreWeek());
            leaderboardsClient.submitScore(context.getString(R.string.leaderboard_all_time_highscores), user.GetScore());
        }
    }
}
