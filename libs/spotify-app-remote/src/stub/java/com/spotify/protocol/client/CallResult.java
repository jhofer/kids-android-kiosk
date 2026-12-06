package com.spotify.protocol.client;

/** STUB */
public class CallResult<T> {
    public interface ResultCallback<T> {
        void onResult(T data);
    }

    public CallResult<T> setResultCallback(ResultCallback<T> callback) { return this; }
    public CallResult<T> setErrorCallback(ErrorCallback callback) { return this; }
    public void cancel() {}
}
