package com.spotify.android.appremote.api;

/** STUB */
public class ConnectionParams {
    private ConnectionParams() {}

    public static class Builder {
        public Builder(String clientId) {}
        public Builder setRedirectUri(String redirectUri) { return this; }
        public Builder showAuthView(boolean show) { return this; }
        public ConnectionParams build() { return new ConnectionParams(); }
    }
}
