package com.spotify.protocol.client;

/** STUB */
public class Subscription<T> {
    public interface EventCallback<T> {
        void onEvent(T data);
    }

    public Subscription<T> setEventCallback(EventCallback<T> callback) { return this; }
    public Subscription<T> setErrorCallback(ErrorCallback callback) { return this; }
    public void cancel() {}
    public boolean isCanceled() { return true; }
}
