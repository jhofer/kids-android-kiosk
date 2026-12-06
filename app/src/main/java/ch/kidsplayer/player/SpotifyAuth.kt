package ch.kidsplayer.player

import android.app.Activity
import android.content.Intent
import com.spotify.sdk.android.auth.AuthorizationClient
import com.spotify.sdk.android.auth.AuthorizationRequest
import com.spotify.sdk.android.auth.AuthorizationResponse

/**
 * Einmalige Autorisierung über die Spotify Auth Library (ab 5.0 intern PKCE + Token-Austausch).
 * Ist die Spotify-App installiert, läuft der Login über die App, sonst über den Browser.
 * Danach kann sich [SpotifyConnector] ohne Dialog verbinden, und [SpotifyWebApi] nutzt das
 * Access-/Refresh-Token, um die Alben der Playlists aus der Config zu lesen.
 */
object SpotifyAuth {
    val SCOPES = arrayOf(
        "app-remote-control",
        // Für "playlistAlbums": eigene/kollaborative Playlists lesen.
        "playlist-read-private",
        "playlist-read-collaborative",
    )

    sealed interface Outcome {
        /** [accessToken] ist null, falls die Lib (alte Spotify-App) nur den Code geliefert hat. */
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
