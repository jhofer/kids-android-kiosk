package com.spotify.protocol.types;

/** STUB */
public class PlayerState {
    public final Track track;
    public final boolean isPaused;
    public final float playbackSpeed;
    public final long playbackPosition;
    public final PlayerOptions playbackOptions;

    public PlayerState(Track track, boolean isPaused, float playbackSpeed, long playbackPosition, PlayerOptions playbackOptions) {
        this.track = track; this.isPaused = isPaused;
        this.playbackSpeed = playbackSpeed; this.playbackPosition = playbackPosition;
        this.playbackOptions = playbackOptions;
    }
}
