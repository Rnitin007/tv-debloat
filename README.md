# Your TV, without the noise

**Turn on your Sony BRAVIA and see your apps. Nothing else.**

No sponsored banners. No endless recommendation rows. No Samba TV watching what you watch.
Just a clean black home screen with your favourites one click away.

- **It looks better:** a calm, Apple TV style screen with a clock, a dock and your apps.
- **It respects your privacy:** the viewing tracker and promo services are switched off.
- **It carries less baggage:** apps you never use stop running in the background.
- **It's risk-free to try:** no root, nothing deleted, and one script brings it all back.

![Home screen](docs/home.png)

![Inputs menu](docs/inputs.png)

Built and used on a BRAVIA 2 II with Android 12. Love Google TV's recommendations and watchlist?
Keep your current home screen, because this replaces it.

## What you get

- A black home screen with a four-app dock, a grid of all your apps, a large clock and date
- Quick buttons for Inputs (HDMI, Live TV), Wi-Fi and Settings
- Your remote's Home and Settings buttons keep working
- No ads, no recommendation rows, no Samba TV tracking

## You need

- A Windows PC on the same Wi-Fi as the TV
- Google's [platform-tools](https://developer.android.com/tools/releases/platform-tools), unzipped to `platform-tools\`
- To build the launcher:
  - JDK 17 in `toolchain\jdk`
  - Gradle 8.7 in `toolchain\gradle`
  - Android SDK (`platforms;android-34` and `build-tools;34.0.0`) in `toolchain\sdk`

## Steps

### 1. Prepare the TV

1. Go to **Settings > System > About** and press **Android TV OS build** 7 times.
2. Open **Developer options** and turn on **USB debugging** and **Network debugging**.
3. Note the TV's IP address from the network settings.

### 2. Download and build

```powershell
git clone https://github.com/Rnitin007/tv-debloat.git
cd tv-debloat
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

### 3. Install the launcher

Use your TV's IP address. Accept the prompt on the TV when it appears.

```powershell
powershell -ExecutionPolicy Bypass -File .\install.ps1 192.168.1.50:5555
```

### 4. Remove the bloat

First open [`backup/disabled-by-us.txt`](backup/disabled-by-us.txt) and delete any app you want to keep.

> **Check your Wi-Fi first.** The list includes the setup wizard. Run
> `.\platform-tools\adb.exe shell dumpsys wifi` and look at `cname=` for your network. If it names
> `setupwraith`, forget the network on the TV and join it again before continuing.

```powershell
Get-Content backup\disabled-by-us.txt | Where-Object { $_ -notmatch '^#' } | ForEach-Object { .\platform-tools\adb.exe shell pm disable-user --user 0 $_ }
```

Press **Home** on your remote to see the new screen.

### 5. Lock it up

Turn **USB debugging** and **Network debugging** off again, and revoke debugging authorisations.

## Customise the dock

Edit `launcher/app/src/main/res/values/config.xml`, then repeat steps 2 and 3.

## Undo

Turn debugging back on, then run:

```powershell
powershell -ExecutionPolicy Bypass -File .\restore.ps1 192.168.1.50:5555
.\platform-tools\adb.exe shell pm uninstall com.debloat.tvlauncher
.\platform-tools\adb.exe shell settings delete secure enabled_accessibility_services
```

## What gets disabled

| Group | Apps |
|---|---|
| Tracking and ads | Samba TV, Sony promos, Sony Select, Google feedback and partner setup, log collectors |
| Sony extras | Eco dashboard, demo modes, AirPlay |
| Preloaded apps | SonyLIV, Jio, Crunchyroll, Spotify, Sony Pictures Core, Play Games, Google TV movies, YouTube Music, a game, a TV browser |
| Accessibility | TalkBack screen reader (keep it if anyone in your home uses it) |
| Home screen | Google TV launcher and setup wizard, replaced by the new launcher |

## Credits

Font: [Outfit](https://github.com/google/fonts/tree/main/ofl/outfit), SIL Open Font License.
