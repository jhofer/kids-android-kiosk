package com.spotify.android.appremote.api;

import android.content.Context;

/** STUB – siehe libs/spotify-app-remote/build.gradle.kts */
public class SpotifyAppRemote {
    private SpotifyAppRemote() {}

    public static void connect(Context context, ConnectionParams params, Connector.ConnectionListener listener) {
        listener.onFailure(new UnsupportedOperationException(
                "Spotify App Remote SDK fehlt (Stub-Build). AAR in libs/spotify-app-remote ablegen."));
    }

    public static void disconnect(SpotifyAppRemote remote) {}

    public static boolean isSpotifyInstalled(Context context) {
        try {
            context.getPackageManager().getPackageInfo("com.spotify.music", 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isConnected() { return false; }

    public PlayerApi getPlayerApi() { throw new UnsupportedOperationException(); }

    public ImagesApi getImagesApi() { throw new UnsupportedOperationException(); }
}
