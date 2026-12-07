package com.spotify.android.appremote.api;

import com.spotify.protocol.client.CallResult;
import com.spotify.protocol.client.Subscription;
import com.spotify.protocol.types.Empty;
import com.spotify.protocol.types.PlayerState;

/** STUB */
public interface PlayerApi {
    CallResult<Empty> play(String uri);
    CallResult<Empty> pause();
    CallResult<Empty> resume();
    CallResult<Empty> skipNext();
    CallResult<Empty> skipPrevious();
    CallResult<Empty> seekTo(long positionMs);
    CallResult<Empty> setRepeat(int repeatMode);
    Subscription<PlayerState> subscribeToPlayerState();
}
