package ch.kidsplayer.player

import android.app.Activity
import android.content.Intent
import com.spotify.sdk.android.auth.AuthorizationClient
import com.spotify.sdk.android.auth.AuthorizationRequest
import com.spotify.sdk.android.auth.AuthorizationResponse

/**
 * Einmalige Autorisierung (Scope "app-remote-control") über die Spotify Auth Library.
 * Ist die Spotify-App installiert, läuft der Login über die App, sonst über den Browser.
 * Danach kann sich [SpotifyConnector] ohne Dialog verbinden.
 */
object SpotifyAuth {
    const val SCOPE = "app-remote-control"

    sealed interface Outcome {
        data object Success : Outcome
        data object Cancelled : Outcome
        data class Failed(val reason: String) : Outcome
    }

    fun createIntent(activity: Activity, clientId: String, redirectUri: String): Intent {
        val request = AuthorizationRequest.Builder(clientId, AuthorizationResponse.Type.TOKEN, redirectUri)
            .setScopes(arrayOf(SCOPE))
            .setShowDialog(false)
            .build()
        return AuthorizationClient.createLoginActivityIntent(activity, request)
    }

    fun parseResult(resultCode: Int, data: Intent?): Outcome {
        val response = AuthorizationClient.getResponse(resultCode, data)
        return when (response.type) {
            AuthorizationResponse.Type.TOKEN, AuthorizationResponse.Type.CODE -> Outcome.Success
            AuthorizationResponse.Type.CANCELLED, AuthorizationResponse.Type.EMPTY -> Outcome.Cancelled
            else -> Outcome.Failed(response.error ?: response.type.toString())
        }
    }
}
