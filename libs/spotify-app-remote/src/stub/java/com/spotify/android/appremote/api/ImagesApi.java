package com.spotify.android.appremote.api;

import android.graphics.Bitmap;
import com.spotify.protocol.client.CallResult;
import com.spotify.protocol.types.Image;
import com.spotify.protocol.types.ImageUri;

/** STUB */
public interface ImagesApi {
    CallResult<Bitmap> getImage(ImageUri imageUri, Image.Dimension dimension);
}
