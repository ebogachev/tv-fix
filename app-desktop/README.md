# TV-Flix Desktop

Compose Multiplatform desktop application for Linux and Windows/JVM 11. The window
defaults to 1920×1080 and uses the D-pad/arrow-key navigation implemented by
`ui-common`.

## Runtime dependencies

Playback uses an external VLC or mpv process. On Linux the application tries native
VLC, Flatpak VLC (`org.videolan.VLC`), then mpv. On Windows it searches `PATH` and
the standard VLC installation directories. VLC/mpv is not included in the Windows
installer.

Windows logs are stored in `%LOCALAPPDATA%\TV-Flix\Logs`. Settings and playback
history are stored in `%APPDATA%\TV-Flix`; JCEF and TorrServer data are stored in
`%LOCALAPPDATA%\TV-Flix\Cache`. Linux keeps its existing data in
`~/.cache/tv-flix`.

On Windows the application includes TorrServer MatriX.145. Gradle downloads the
official amd64 binary and verifies its SHA-256 before adding it to the application
resources. At first startup the binary is extracted into the cache directory.
The `TVFLIX_TORRSERVER_BINARY` environment variable or `tvflix.torrserver.binary`
JVM property can override the bundled executable.

On Linux the real engine still requires a TorrServe Server executable configured
through that environment variable or JVM property. If no usable executable is
available, startup continues with mock catalog and engine repositories and logs a
warning.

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

On Windows:

```bat
gradlew.bat :app-desktop:build
gradlew.bat :app-desktop:run
gradlew.bat :app-desktop:createDistributable
gradlew.bat :app-desktop:packageExe
```

The installer is written to
`app-desktop/build/compose/binaries/main/exe/tv-flix-1.0.0.exe`. It includes the
Java runtime and TorrServer, so the user does not need to install Java. The
portable application directory is written to
`app-desktop/build/compose/binaries/main/app/tv-flix`.
