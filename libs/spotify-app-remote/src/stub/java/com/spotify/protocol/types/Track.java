package com.spotify.protocol.types;

/** STUB */
public class Track {
    public final Artist artist;
    public final Album album;
    public final long duration;
    public final String name;
    public final String uri;
    public final ImageUri imageUri;

    public Track(Artist artist, Album album, long duration, String name, String uri, ImageUri imageUri) {
        this.artist = artist; this.album = album; this.duration = duration;
        this.name = name; this.uri = uri; this.imageUri = imageUri;
    }
}
