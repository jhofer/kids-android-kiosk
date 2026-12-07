package ch.kidsplayer.player

import android.app.Activity
import android.content.Intent
import com.spotify.sdk.android.auth.AuthorizationClient
import com.spotify.sdk.android.auth.AuthorizationRequest
import com.spotify.sdk.android.auth.AuthorizationResponse

/**
 * One-time authorization via the Spotify Auth Library (since 5.0 internally PKCE + token exchange).
 * If the Spotify app is installed, login runs through the app, otherwise through the browser.
 * Afterwards [SpotifyConnector] can connect without a dialog, and [SpotifyWebApi] uses the
 * access/refresh token to read the albums of the playlists from the config.
 */
object SpotifyAuth {
    val SCOPES = arrayOf(
        "app-remote-control",
        // For "playlistAlbums": read own/collaborative playlists.
        "playlist-read-private",
        "playlist-read-collaborative",
    )

    sealed interface Outcome {
        /** [accessToken] is null if the lib (old Spotify app) only returned the code. */
        data class Success(val accessToken: String?, val expiresInSec: Int, val refreshToken: String?) : Outcome
        data object Cancelled : Outcome
        data class Failed(val reason: String) : Outcome
    }

    fun createIntent(activity: Activity, clientId: String, redirectUri: String): Intent {
        val request = AuthorizationRequest.Builder(clientId, AuthorizationResponse.Type.TOKEN, redirectUri)
            .setScopes(SCOPES)
            .setShowDialog(false)
            .build()
        return AuthorizationClient.createLoginActivityIntent(activity, request)
    }

    fun parseResult(resultCode: Int, data: Intent?): Outcome {
        val response = AuthorizationClient.getResponse(resultCode, data)
        return when (response.type) {
            AuthorizationResponse.Type.TOKEN, AuthorizationResponse.Type.CODE ->
                Outcome.Success(response.accessToken, response.expiresIn, response.refreshToken)
            AuthorizationResponse.Type.CANCELLED, AuthorizationResponse.Type.EMPTY -> Outcome.Cancelled
            else -> Outcome.Failed(response.error ?: response.type.toString())
        }
    }
}
