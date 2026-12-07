Minimal stubs of the Spotify App Remote API (only the parts KidsPlayer uses).
They are compiled **only** if there is no `spotify-app-remote-*.aar` in the module folder.
At runtime `SpotifyAppRemote.connect` then always fails.
Signatures modelled on App Remote SDK 0.8.x – TODO: check against the real AAR when updating the SDK.
