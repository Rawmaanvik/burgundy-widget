# Burgundy Now Playing (Android widget, 2x2)

A burgundy home-screen widget that shows the **last song you heard on Spotify or Apple Music**:
album art, title, artist, which app it came from, and play/pause + next buttons.
Tap the widget to open the app the song came from.

## How it works

Android lets an app read what other music apps are playing, as long as you give it
"Notification access". The app uses that to watch Spotify and Apple Music, remembers the
last song (even after you pause or close the player), and draws it on the widget.
No Spotify or Apple developer accounts, no API keys, no login.

## Build without Android Studio (GitHub, free, only a browser needed)

1. Make a free account at github.com and create a **new repository** (Public or Private).
2. Click **uploading an existing file**, drag in the **contents** of this folder
   (including the hidden `.github` folder), and click **Commit changes**.
   Tip: if the `.github` folder won't upload by drag and drop, use **Add file > Create new file**,
   type `.github/workflows/build.yml` as the name and paste in that file's text.
3. Open the **Actions** tab. A "Build APK" run starts by itself (takes about 3-5 minutes).
4. Open the finished run, scroll to **Artifacts**, and download **BurgundyNowPlaying-apk**.
5. Unzip it, send `app-debug.apk` to your phone, and tap it to install
   (allow "Install unknown apps" if asked).
6. Then follow steps 5-7 below.
   Because you installed the APK from a file, also do the "Allow restricted settings" step
   under "Good to know" if the notification access switch is greyed out.

## Build and install with Android Studio

1. Install **Android Studio** (free) on a computer.
2. Unzip this folder and choose **File > Open** in Android Studio, then pick `BurgundyNowPlaying`.
   Wait for the Gradle sync to finish (first time it downloads things; needs internet).
3. On your phone: **Settings > About phone**, tap **Build number** 7 times, then turn on
   **Developer options > USB debugging**.
4. Plug the phone into the computer, accept the prompt on the phone, and press the green
   **Run** button in Android Studio.
5. The app opens on your phone. Tap **Open notification access settings** and switch on
   **Burgundy Now Playing**.
6. Long-press an empty spot on your home screen > **Widgets** > **Burgundy Now Playing**
   and drag the 2x2 widget out.
7. Play a song in Spotify or Apple Music. The widget updates by itself.

## Good to know

- **Installed the APK by sharing it** (WhatsApp, Drive etc.) instead of Run from Android Studio?
  On Android 13+ the notification access switch may be greyed out. Go to
  **Settings > Apps > Burgundy Now Playing > top-right menu (three dots) > Allow restricted settings**,
  then try again.
- **Widget stops updating after a while?** Some phones (Xiaomi, Realme, Oppo, Vivo, OnePlus, Samsung)
  kill background apps. Set this app's battery usage to **Unrestricted** and allow **Autostart**.
- Spotify ads are ignored, so the widget keeps showing your last real song.
- Tapping play/pause or next controls the app only while it has an active player.
  If nothing is active the widget shows a short message.
- The widget is fixed at 2x2.

## Change the colour

Edit `app/src/main/res/values/colors.xml`:
`burgundy_start` and `burgundy_end` make the gradient. Set both to the same value for a flat colour.

## Files

- `MediaListenerService.kt` watches Spotify and Apple Music
- `TrackStore.kt` remembers the last song and its album art
- `MusicWidgetProvider.kt` draws the widget and handles the buttons
- `MainActivity.kt` setup screen
- `res/layout/widget_music.xml` the widget design
