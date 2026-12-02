# Changelog

## Recent Features & Improvements

### Now Playing & Video Mode
- **Music / Video Mode Switcher**: Added a `Music` | `Video` pill switcher in the Now Playing screen (`NowPlayingModeSwitcher`, `NowPlayingVideoSurface`) that preserves playback position and play/pause state without duplicate audio, with keyboard navigation and accessibility support.
- **2-Tier Official Music Video Resolution**: Updated `StreamResolver.resolveVideo` to query YouTube Music's `/youtubei/v1/next` counterpart OMV endpoint first, then fall back to a scored YouTube video search so Art Tracks (`- Topic` / static artwork) resolve to the real music video.
- **Video Playback Reliability**: Added adaptive + muxed MP4 stream support (`MergingMediaSource` with automatic muxed fallback), `SurfaceView` rendering with dynamic `VideoSize` aspect ratio, and paused keyframe flushing.
- **Video Quality Settings**: Added `VideoQuality` (`Auto`, `360p`, `480p`, `720p`, `1080p`) in Settings (`VideoQualitySheet`) and redesigned `AudioQualitySheet` to match.

### Equalizer, Spatial Audio & Loudness Engine
- **Dolby-Inspired DSP Engine (`AudioEngineController`)**: Attached `DynamicsProcessing` (API 28+), `Equalizer`, `LoudnessEnhancer`, `BassBoost`, `Virtualizer`, and `PresetReverb` to the active ExoPlayer audio session.
- **Material 3 Expressive Equalizer (`EqualizerScreen`)**:
  - Instant **A/B Bypass** toggle and Reset controls.
  - **AI Auto-Tune** hero card with real-time stem bars and **Output Device Profile** selector (`Over-Ear`, `TWS Earbuds`, `Phone Speaker`, `Car Audio`, `BT Speaker`).
  - **Sound Modes**: `Dynamic AI`, `Music`, `Cinema`, `Voice`, `Gaming`, `Bass Boost`, and `Custom`.
  - Switchable **10-Band** and **31-Band** (`20 Hz – 20 kHz`) EQ with Pre-Amp, Q-Factor, and an interactive Bezier frequency response curve overlaid on a live reactive spectrum visualizer.
  - **Spatial & Acoustic Engine**: Interactive rotary dials for **Surround Virtualizer**, **Sub-Bass**, **Vocal Clarity**, and **Air / Brilliance**, plus **Room Acoustics** (`Off`, `Studio`, `Concert Hall`, `Arena`).
  - **Smart Loudness & Dynamics**: **Adaptive Volume Leveler (AVL)** (`Off`, `Night`, `Medium`, `Max`), **True-Peak Limiter (-0.1 dBFS)**, and **LUFS** target normalization.

### Playback & Buffering
- **Disk Stream Caching**: Backed `PlaybackService` with a 128 MB `SimpleCache` (`CacheDataSource.Factory`), `DefaultLoadErrorHandlingPolicy(5)` retries, and tuned `DefaultLoadControl` buffers to reduce playback buffering stalls.

### Instagram Story & Social Sharing
- **Share Track to Instagram Story & Messages (`ShareStorySheet`)**: Renders a 9:16 vertical share card (`1080x1920`) with adaptive gradient colors extracted from high-res album artwork and shares directly via `com.instagram.share.ADD_TO_STORY` or the native share sheet.
- **Share Statistics to Instagram Story (`ShareStatsStorySheet`)**: Added a Share button in Statistics to export a 9:16 Material 3 Expressive stats card (total listening time, plays/artists/tracks bento pills, Top Artist & Top Track cards with artwork) matching the live theme colors.

### Listen Together
- **Upgraded Listen Together (`ListenTogetherManager`, `ListenTogetherSheet`)**:
  - Added live emoji reactions (`SyncAction.REACTION`), room chat feed (`SyncAction.CHAT`), host-only playback control lock (`SyncAction.PERMISSIONS`), multi-peer tracking (`SessionPeer`), live sync pulse, and latency-compensated drift sync.
  - Redesigned the Listen Together sheet with **Host a Room** / **Join a Room** tabs, room code generator/paste, live Now Playing mini-card, quick vibes, and room feed.
  - Removed Listen Together from the Now Playing 3-dot menu (moved into the Home header Preferences modal).

### Home, Library, Stats & Navigation
- **Dynamic-Theme Preferences Modal**: Replaced the Home header dropdown with a centered **Preferences** modal dialog adapting to the active Material 3 dynamic theme, featuring a profile card, **Listen together**, **Equalizer**, **Offline mode** toggle, and **Settings**.
- **Offline Mode**: Persisted `offlineMode` in `SettingsStore`, enforced it for network stream resolution, and locked Library to **Downloads** when Offline mode is active.
- **Statistics Upgrades**: Renamed to **Statistics: Your listening at a glance.**, removed Scrobbling from Settings/Stats/Home, added bento highlights, time-of-day **Listening Rhythm**, and **Recent listening activity** (including Now Playing) when YouTube Music is connected.
- **Library Cleanup**: Removed the **Recently played** section from the Library playlists tab.
- **Smooth Sub-Page Transitions**: Updated `MeoifyScaffold` with constant `WindowInsets` and `SizeTransform(clip = false)` to eliminate layout jumps, using 250ms `EaseOutCubic` open and 200ms `EaseInCubic` close slide-and-fade animations.

### Home Screen Widgets
- **4 New Widgets**:
  1. **Classic Pixel Squircle & Pill** (`PixelSquircleWidgetProvider`) with dynamic Monet pastel colors (`values-v31` / `values-night-v31`).
  2. **Material 3 Expressive & Scalloped Shapes** (`ExpressiveScallopedWidgetProvider`) with scalloped flower artwork and progress bar.
  3. **Compact Dark Mode** (`CompactDarkWidgetProvider`) with `#141414` background and bottom-edge progress bar.
  4. **Responsive Multi-Size Grid** (`ResponsiveGridWidgetProvider`) adapting across `2x2`, `3x2`, and `4x1` sizes.
- **Widget Polish**: Removed the legacy 4x2 `MusicWidgetProvider`, added Meoify `ic_notification` badges, added live widget previews (`res/xml-v31/*_info.xml`), and configured red `#D62828` `ic_missing_artwork` (`widget_missing_art_red.xml`) when no track is playing or while switching tracks.
