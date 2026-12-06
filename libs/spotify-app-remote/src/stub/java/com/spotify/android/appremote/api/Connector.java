package com.spotify.android.appremote.api;

/** STUB */
public interface Connector {
    interface ConnectionListener {
        void onConnected(SpotifyAppRemote spotifyAppRemote);
        void onFailure(Throwable error);
    }
}
