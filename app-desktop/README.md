# TV-Flix Desktop

Compose Multiplatform desktop application for Linux/JVM 11. The window defaults to
1920×1080 and uses the D-pad/arrow-key navigation implemented by `ui-common`.

## Runtime dependencies

Playback uses an external process: native VLC, Flatpak VLC (`org.videolan.VLC`),
then mpv. Install VLC through Discover or make `vlc`/`mpv` available on `PATH`;
no libvlc/vlcj installation is required. Player output is appended to
`/tmp/tvflix-player.log`.

The real engine requires a TorrServe Server executable configured with the
`TVFLIX_TORRSERVER_BINARY` environment variable or the `tvflix.torrserver.binary`
JVM property. If it is absent, not a file, or not executable, startup continues
with mock catalog and engine repositories and logs a warning. The real catalog
uses `https://rutor.org.in`, so network access is required in real mode.

## Build and package

```sh
./gradlew :app-desktop:build
./gradlew :app-desktop:packageDeb
./gradlew :app-desktop:packageSteamDeck
./gradlew :app-desktop:run
```

For Steam Deck installation, see [STEAM-DECK.md](STEAM-DECK.md). The portable
archive includes Java and TorrServer and does not require `sudo` or a system JDK.

DEB packaging requires JDK packaging tools (`jpackage`) and the native tools it
invokes on Linux, including `fakeroot` and `dpkg-deb`.
