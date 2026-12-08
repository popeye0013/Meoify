# Changelog

## 3.7.6
- **Full playlist imports & cover artwork**: Updated Spotify, YouTube Music, Apple Music, Deezer, Tidal, Amazon Music, and File/Text (CSV, TSV, M3U, M3U8, JSON) importers to load all tracks beyond 100 songs, import original playlist cover photos, and show an accurate redesigned Analyze preview card in Library.
- **Offline Home modal**: Added a Material 3 Expressive offline popup over the preloaded Home screen featuring an animated cable-chewing cat illustration, **Play Offline Songs**, and **Retry Connection**.
- **Download queue fix**: Fixed queued downloads getting stuck on "Queued" so transfers start immediately and resume automatically across restarts.
- **Now Playing polish**: Added horizontal swipe-to-skip/previous on the album cover and refined the Now Playing lyrics preview so full lyric lines remain visible.
- **Dynamic 3-dot menus & playlist sync**: Switched Now Playing and track 3-dot menus to pure Material 3 dynamic colors, added concise descriptions to playlist song menu actions, and made YouTube Music playlist song removals refresh silently without manual reloading.
- **Stats & Home improvements**: Persisted the selected Listening Stats time period across restarts, added card backgrounds to Top artists 2–5, kept the Home collage always enabled, removed "Listen again" and "Song mixes" from Home, placed "Quick picks" right after "Recently played" with all Home section titles visible, and limited Recent updates to the last 5 releases.
- **Android 18 support**: Updated `targetSdk` to 38 for Android 18 compatibility.

## 3.7.5
- **MeoJam (BETA)**: Renamed Listen Together to MeoJam with a floating chat bubble, auto-scrolling chat, MeoJam settings dialog, animated sync button, and host Accept/Reject/Ignore join approvals.
- **Material 3 Expressive loaders**: Replaced standard spinners and pull-to-refresh indicators with Material 3 Expressive loading indicators.
- **Full playlist import & analysis**: Fixed large playlist imports on YouTube Music and added a pre-import Analyze view with visibility, track count, and total play time.
- **Instant next-song artwork**: Preloads adjacent queue artwork and keeps cached thumbnail placeholders visible when skipping tracks.
- **Preferences sheet & dynamic menus**: Redesigned Preferences as a bottom sheet, added descriptions to playlist 3-dot actions, and added dynamic color icon badges to Now Playing and Settings.
- **Library upgrades**: Added long-press playlist multi-select and delete, downloaded playlist badges, TrackCard styling in Songs, and original album artwork in Albums.
- **Search Explore & history**: Added YouTube Music-style Browse cards (New releases, Charts, Moods & genres, Podcasts) and focus-only recent searches with individual remove buttons.
- **Stats & Equalizer**: Shows total days in Time listened after 24 hours, aligns Stats card backgrounds with playlists, and fixes the Parametric Equalizer dB readout.
- **UI polish**: Unified pill filter chips across Home, Stats, Library, and Search, fixed the playlist status bar gradient seam, and refined Home and Stats subheading sizes.

## 3.7.4
- **Music / Video switch**: Switch between Music and Video without losing your place.
- **Audio engine**: Improved sound processing with better bass, clarity, and loudness.
- **Equalizer screen**: New presets, AI auto-tune, and 10 or 31-band EQ.
- **Spatial and room effects**: Surround, vocal clarity, and room acoustics controls.
- **Volume leveling**: Keeps loudness consistent and prevents clipping.
- **Less buffering**: A 128 MB stream cache reduces playback stalls.
- **Instagram Story sharing**: Share tracks and listening stats as vertical cards.
- **Listen Together reactions and chat**: Send emojis and chat with everyone in the room.
- **Host playback lock**: Only the host can control playback when enabled.
- **Better Listen Together sync**: Keeps devices in step with less drift.
- **Preferences menu**: A new Home menu with Listen Together, Equalizer, Offline mode, and Settings.
- **Offline mode**: Blocks streaming and limits Library to Downloads.
- **Stats upgrades**: Adds a listening rhythm chart and recent activity.
- **Smoother transitions**: Sub-pages slide and fade in without layout jumps.
- **Four new widgets**: Pixel, Expressive, Compact Dark, and Responsive Grid styles.
- **Widget polish**: Notification badges, live previews, and a red placeholder for missing artwork.
