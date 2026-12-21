# Movie & TV search for Clean Your TV

An independent extension of [Gathin's Clean Your TV (formerly tv-vibehack)](https://github.com/Gathin23/cleanyourtv), adding movie and TV show discovery to its lightweight Android TV launcher.

> **Original project:** [Gathin (@Gathin23)](https://github.com/Gathin23) created the launcher, debloating tools, design, and original documentation. **My contribution:** Rupam Banik (@bkrupam) added the movie and TV show search experience. This is a modified copy of the original project, not its official repository.

## What I added

Finding something to watch often means opening multiple streaming apps and searching for the same title in each. I wanted to do that directly from the TV home screen, without changing the original launcher's clean, remote-friendly experience.

- **Search for movies and TV shows** directly from the home screen.
- **Voice search** using the on-screen microphone, alongside keyboard input.
- **A five-column poster grid** that updates as you type.
- **Where to watch in India** — streaming availability and rental/purchase labels, powered by TMDB and JustWatch.
- **Open an installed streaming app** from a search result when a supported provider is available.
- **D-pad navigation** integrated into the original launcher, using its existing black background, rounded artwork, typography and glass focus treatment.

### How it works

1. Select **Search** on the launcher, or hold OK on the Search bar for voice input.
2. Type or speak a movie or show title.
3. Browse results and see the available streaming platforms beneath each poster.
4. Select a result to open the first supported, installed app that carries the title.

Supported provider matching includes Netflix, Prime Video, JioHotstar, SonyLIV, MX Player and FanCode where catalog information is available.

### Current limitations

- Availability is specific to **India**, depends on TMDB/JustWatch coverage, and may change.
- Selecting a title opens the provider's app home screen, not a title-specific playback page.
- Search and posters require an internet connection and your own TMDB API read access token.
- Voice input depends on a compatible Android speech recognition service; the dedicated Assistant key on the remote is not remapped.
- Live sports search is outside the movie and TV catalog.

## Try the search extension

You will need an Android TV or Google TV running Android 8.0 (API 26) or later, a computer with JDK 17 and the Android SDK (platform 34 and build-tools 34.0.0), and ADB access to your TV.

### 1. Get a TMDB token

Create an account at [TMDB](https://www.themoviedb.org/signup), request API access in [API settings](https://www.themoviedb.org/settings/api), and copy your **API Read Access Token** (not the shorter API key).

Create the file `launcher/search.properties` with:

```properties
tmdb.token=YOUR_TMDB_READ_ACCESS_TOKEN
```

Do not publish the token or an APK built with it: the token is embedded in the app. The local configuration file is excluded from version control.

### 2. Build and install

```bash
cd launcher
./gradlew assembleDebug
adb connect TV_IP:5555
adb -s TV_IP:5555 install -r app/build/outputs/apk/debug/app-debug.apk
```

Replace `TV_IP` with your TV's IP address. Enable debugging on the TV and authorize your computer when prompted. This installs the app without automatically disabling the stock launcher or changing the default home screen. If you have an existing installation signed with a different key, Android may reject the update.

The search extension has been tested on a Sony Android TV. See the [movie and show search setup guide](launcher/SEARCH-SETUP.md) for voice input, platform matching, configuration and implementation details.

## About the original launcher

The foundation of this extension is **Gathin's Clean Your TV**. The original project replaces the ad-heavy Android TV / Google TV home screen with a lightweight native launcher and provides reversible debloating tools.

![Original project by Gathin: stock Google TV home compared with the clean launcher](docs/stock-vs-new-side.jpg)

*Screenshot of the original launcher, not the movie search extension.*

Everything below comes from the upstream project:

- Minimal home screen with app dock, app grid and remote navigation.
- Ambient app artwork glow, clock, input selector, Wi-Fi and settings controls.
- Reversible ADB-based debloating and restore tools.
- Community-maintained TV-specific package lists and an optional clock screensaver.

For the original project, setup walkthrough, supported TVs and latest updates, visit [Gathin23/cleanyourtv](https://github.com/Gathin23/cleanyourtv) or [cleanyour.tv](https://cleanyour.tv). Changes made upstream are not automatically synchronized into this copy.

The original setup materials are also retained here for convenience: [setup prompt](PROMPT.md), [debloat examples](examples/), [ADB tools](tools/) and [launcher configuration](launcher/app/src/main/res/values/config.xml). Review any debloating changes for your specific TV before applying them.

## Credits and license

- **Original launcher, design, debloating tools and documentation:** [Gathin (@Gathin23)](https://github.com/Gathin23/cleanyourtv) and the original project's contributors. Please support and credit the upstream project.
- **Movie and TV show search extension:** [Rupam Banik (@bkrupam)](https://github.com/bkrupam).
- **Movie, show and streaming availability data:** [TMDB](https://www.themoviedb.org/) and [JustWatch](https://www.justwatch.com/).

The original snapshot is distributed under the MIT license; its copyright notice is retained in [LICENSE](LICENSE). This extension is also MIT-licensed. The Outfit typeface is distributed under the [SIL Open Font License](launcher/FONT-LICENSE-OFL.txt).
