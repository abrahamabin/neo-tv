# NeoTV

An IPTV player for Indian language channels. Written from scratch with Kotlin, Jetpack Compose and Media3.

## Features

- **First open**
  - The app asks for a language once after installation: Malayalam, Tamil, Telugu, Hindi, Bengali, Kannada, Marathi, Gujarati, Punjabi, Assamese, Bhojpuri or Urdu.
  - It sets the playlist link for that language and loads the channels. You can change the language later in Settings → Playlists.

- **Playlists**
  - Main language playlist from iptv-org (for example `https://iptv-org.github.io/iptv/languages/mal.m3u` for Malayalam).
  - Add your own M3U/M3U8 links, Xtream Codes logins or `.m3u` files on the device, and remove them at any time.
  - Each playlist keeps an offline copy. A failed link keeps the last saved copy.
  - Reads the per-channel User-Agent, Referer and other request headers from the playlist.
  - Each playlist shows its link, channel count and last update time.
  - Update playlists now, or on a timer (when the app starts, every day, every week or every month).
  - Edit a playlist link, and rename channels in the Names editor.
- **Channel list**
  - Group chips, search, favorites and a Recent list.
  - Channel logos from the playlist, with a fallback icon.
  - Remote-friendly focus highlight for Android TV, TV boxes and phones.
  - Hide channels, hide dead channels automatically, rearrange channels, sort by name or group, and number groups and favorites.
  - Remote-friendly channel options: press and hold OK on a channel (or press Menu) to play, add to or remove from favorites, or hide it. The star and eye buttons stay as a second way.
  - Tidier channel names: styled letters become plain and rows that only separate the list are hidden.
- **Player**
  - Fullscreen landscape player with buffering indicator and error retry.
  - Phones and tablets play in a small player above the list; TVs open full screen. Tap the picture or the full-screen button for full screen.
  - Play/pause, previous and next channel that cycle through the channel list, favorite, and channel info. The Menu key or a long press of OK opens More options, with favorite and hide.
  - Remote options (Settings → Remote control): Up goes to the next channel and Down opens the options, or both change channel. OK can open the channel list or show the info bar. On/off options for Left / Right channel change, looping lists, media buttons, and your own action for the remote's extra buttons. Option cards can be shown, hidden and reordered.
  - Aspect ratio (Fit, Fill, Zoom) for one channel or all channels, audio track, subtitles, quality, sleep timer (15 min to 2 hours) and picture in picture.
  - On each open, the app measures the network speed. A good network gets the Full HD 1080p links. A slow network gets a lower version of each channel and a 720p picture cap. The first open also picks a buffer size for the measured speed.
  - Touch devices: swipe up or down on the left half of the picture for brightness, and on the right half for volume.
  - Default User-Agent, and a UDP proxy for `udp://` and `rtp://` channels.
  - Controls hide by themselves after the chosen time (3 to 8 seconds). Tap the picture to show them again.
  - Playback options: black screen while switching, restart a stuck channel after 10, 20 or 30 seconds, match the TV refresh rate, prefer surround sound, try another playlist when a channel fails, picture-in-picture on Home, turn with the device, audio language, subtitles on for all channels or only for English channels, display mode and zoom.
  - Info bar options: video details, group name, stay time and clock.
- **Settings**
  - General: language choice, start options (open the last channel on start, full screen on start, start the app when the TV turns on), Back options and connection options.
  - Playlists: update, edit, Names editor, add playlists, channel options, favorites options and the update timer.
  - Channels: hidden channels and rearrange channels.
  - Appearance: accent colour, background, font size, panel transparency, solid black info bar, loading spinner, bigger logos, logo style, two-line channel names, channel numbers, clear picture cache, group buttons, channel counts, Favorites only, small video window, search options and info bar options.
  - Playback, remote control and parental control PIN.
  - Sync between devices: same Wi-Fi, no account. Open Settings → Sync on both devices, pick the other device and type the 4-digit code it shows. Settings, playlists, favorites, groups and channel lists stay the same on both. When both devices changed since the last sync, the device you sync from wins.
  - Other: recent channels and backup. Export all settings, playlists, favorites and channel lists to a JSON file. Import the file on another device to restore them.
  - Updates: the app checks GitHub Releases on each open and in Settings → About. Update now downloads the APK inside the app and opens the system installer. The first time, Android asks you to allow NeoTV to install apps.
  - Recording, Profiles and API keys are placeholders in this version.
  - Options from the original app that need the TV guide, archive, films and series, multi-view or recording are not in this app yet.

## Build

```bash
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
Install it with `adb install -r app-debug.apk`.

## Signing

Release builds are signed with a private key. Put `keystore.properties` next to `settings.gradle.kts` with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. Do not commit it. Keep the key safe: every future update must use the same key.

## License

GNU General Public License v3.0. See `LICENSE`.
