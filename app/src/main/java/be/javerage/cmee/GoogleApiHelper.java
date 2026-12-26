package be.javerage.cmee;

import android.content.Context;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.games.GamesSignInClient;
import com.google.android.gms.games.PlayGames;
import com.google.android.gms.games.PlayGamesSdk;

public class GoogleApiHelper {
    private static final String TAG = "CmeeGoogleAPIHelper";

    private final GamesSignInClient mGamesSignInClient;

    private static boolean sIsPlayGamesInitialized = false;

    /**
     * Encapsulated initialization to ensure it happens exactly once.
     */
    public static synchronized void initializePlayGames(Context context) {
        if (!sIsPlayGamesInitialized) {
            PlayGamesSdk.initialize(context);
            sIsPlayGamesInitialized = true;
        }
    }

    public GoogleApiHelper(AppCompatActivity activity) {
        initializePlayGames(activity.getApplicationContext());
        mGamesSignInClient = PlayGames.getGamesSignInClient(activity);
    }

    public void startSignin() {
        mGamesSignInClient.signIn().addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult().isAuthenticated()) {
                Log.d(TAG, "signIn(): success");
            } else {
                Log.d(TAG, "signIn(): failure");
            }
        });
    }

    /**
     * Try to sign in without displaying dialogs to the user.
     */
    public void signInSilently() {
        Log.d(TAG, "signInSilently()");
        mGamesSignInClient.isAuthenticated().addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult().isAuthenticated()) {
                Log.d(TAG, "signInSilently(): success");
            } else {
                Log.d(TAG, "signInSilently(): failure");
            }
        });
    }

    public void signOut() {
        Log.d(TAG, "signOut(): Not supported in PGS v2. Users manage sign-out via Play Games app.");
    }
}


