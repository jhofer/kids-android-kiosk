Minimal-Stubs der Spotify App Remote API (nur die Teile, die KidsPlayer nutzt).
Werden **nur** kompiliert, wenn kein `spotify-app-remote-*.aar` im Modulordner liegt.
Zur Laufzeit schlägt `SpotifyAppRemote.connect` dann immer fehl.
Signaturen nachempfunden der App Remote SDK 0.8.x – TODO: bei SDK-Update gegen echtes AAR prüfen.
