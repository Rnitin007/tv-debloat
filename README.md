# Debloating a Sony BRAVIA 2 II (Google TV) and replacing its home screen

Removes ads, tracking and preloaded apps over ADB, and replaces the Google TV launcher with a small
Apple TV style home screen. Done on a BRAVIA 2 II, Android 12. Nothing is uninstalled and no root is needed.

![Home screen](docs/home.png)

![Inputs menu](docs/inputs.png)

(The Wi-Fi network name is painted over in these screenshots.)

## Results

| Check | Result |
|---|---|
| Packages disabled | 25, listed in `backup/disabled-by-us.txt` |
| New launcher opens on the Home key | Yes, checked on the TV |
| D-pad navigation, dock, app grid | Checked with injected key presses and screenshots |
| Inputs menu (HDMI 1-4, Live TV) | Opens the TV app; live video can't be screenshotted |
| Remote Settings button | Works, confirmed on the real remote |
| Other remote app buttons | Not tested |
| RAM saved | Not measured (no reading was taken before debloating) |

Sony firmware turns `logdump`, `logdumpservice` and `airplayapp` back on at every reboot.

## What was disabled

- **Tracking and ads:** Samba TV, Sony promos and Sony Select, Google feedback and partner setup, log dumpers
- **Sony extras:** eco dashboard, demo modes, AirPlay
- **Preloaded apps:** SonyLIV, Jio, Crunchyroll, Spotify, Sony Pictures Core, Play Games, Google TV movies,
  YouTube Music, a game, a TV browser, TalkBack (accessibility screen reader: keep it if anyone needs it)
- **Replaced:** Google TV launcher and the setup wizard (which otherwise takes over the Home key)

Kept: Netflix, YouTube, Prime Video, Hotstar, VLC, MX Player, Play Store, Google Assistant, Chromecast,
firmware updates.

## Launcher

Java, `minSdk 26`, in `launcher/`. A four-app dock, a 4-column grid of everything else, one spring-animated
glass highlight, a clock, and buttons for Inputs, Wi-Fi and Settings. `KeyService` is an accessibility service
that only maps the remote's Settings button (key code 83), which the TV does not pass to ordinary apps.

## Use it on your own TV

Scripts are for Windows PowerShell. **The package list is for this model. Check it before running it on another TV.**

1. Put Google's [platform-tools](https://developer.android.com/tools/releases/platform-tools) in `platform-tools\`.
2. To build, put a JDK 17 in `toolchain\jdk`, Gradle 8.7 in `toolchain\gradle`, and the Android SDK
   (`platforms;android-34`, `build-tools;34.0.0`) in `toolchain\sdk`.
3. On the TV, turn on Developer options, USB debugging and Network/ADB debugging.
4. Build and install (use your TV's IP address):

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1
powershell -ExecutionPolicy Bypass -File .\install.ps1 192.168.1.50:5555
```

`install.ps1` installs the launcher and enables the key service. It does not disable any package.
To disable them, run one command per line of `backup/disabled-by-us.txt`, the launcher and setup wizard last:

```powershell
.\platform-tools\adb.exe shell pm disable-user --user 0 <package>
```

Before disabling `com.google.android.tungsten.setupwraith`, run `adb shell dumpsys wifi` and check the
`cname=` of your saved network. If the setup wizard created it, disabling the wizard deletes the network.

To change the dock, edit `launcher/app/src/main/res/values/config.xml`, then build and install again.

## Undo everything

```powershell
powershell -ExecutionPolicy Bypass -File .\restore.ps1 192.168.1.50:5555
.\platform-tools\adb.exe shell pm uninstall com.debloat.tvlauncher
.\platform-tools\adb.exe shell settings delete secure enabled_accessibility_services
```

## When you are done

Network ADB (port 5555) is not encrypted. Turn USB debugging and Network/ADB debugging off on the TV,
and revoke USB debugging authorisations.

## Credits

Font: [Outfit](https://github.com/google/fonts/tree/main/ofl/outfit), SIL Open Font License
(`launcher/app/src/main/assets/OFL.txt`).
