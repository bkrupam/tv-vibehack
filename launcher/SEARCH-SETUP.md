# Movie and show search — extension by Rupam Banik

This feature extends [Gathin’s Clean Your TV launcher](https://github.com/Gathin23/cleanyourtv). It is not part of the original project snapshot.

1. Create an account at https://www.themoviedb.org/signup.
2. Request API access under https://www.themoviedb.org/settings/api.
3. Copy **API Read Access Token** (not the shorter API key).
4. Paste it after `tmdb.token=` in `launcher/search.properties`, without quotes or a `Bearer ` prefix.
5. Rebuild and install the APK. The token is embedded in this personal TV build; keep the file and APK private.

The search screen contains one search field and a five-column poster grid. Results update after a short typing pause or when the keyboard search action is pressed. Platform names load directly below each poster using India availability from JustWatch via TMDB. There are no headings, app shortcuts, title-details screen, or credits footer.

## Voice input

Select the microphone beside the search field, or hold OK on the Home search bar. Android SpeechRecognizer collects a title, then fills the search field and runs the query. Cancel preserves the current query. Typing remains available. The launcher requests microphone permission for the direct speech API and delegates recognition to the configured Google speech service. Recognition is created only on activation and destroyed after results, error, cancellation, leaving the screen, or a 15-second listening timeout. No background listener or new app service is installed. The Google VoiceInputActivity dialog was replaced after it failed its microphone-permission check on this TV despite Google having permission.

The remote’s dedicated Assistant/voice-assist key is handled by Android and cannot be intercepted as an ordinary app key. It has not been remapped. The in-app microphone is the launcher’s entry point for voice input.

During testing on a Sony TV, Google TV speech (`com.google.android.katniss`) and Sony’s voice integration (`com.sony.dtv.assistantadapter`) have been re-enabled, and `voice_recognition_service` restored. Global `assistant` and `voice_interaction_service` bindings remain empty. Spoken requests may be processed by Google online. The pre-change voice settings and performance baseline were retained locally (not included in the public repository). No casting components are required by this feature.

Selecting a card opens the first installed app listed for that title, in this stable order: Netflix, Prime Video, JioHotstar, SonyLIV, MX Player, FanCode. It opens the app home screen; direct links to the title are deferred. Unknown availability is shown as unknown and never guessed. Rental and purchase listings retain their labels. JioCinema maps to JioHotstar. FanCode is matched when present in the movie/TV catalog; live sports are outside this catalog.

The look follows the launcher: black background, Outfit type, rounded artwork, and the existing GlassView focus treatment. Required TMDB/JustWatch attribution has moved to **About Home**, opened by holding the launcher’s Settings button. A normal click still opens TV settings.

On Home, Search sits below the clock and top controls, separate from the focused app heading. It uses 28 dp horizontal and 16 dp vertical inner padding, with 28 dp above and 12 dp below the bar. Up from a dock app focuses Search; Down returns to that app. It stays visible while browsing lower app rows.

The debug build, Android lint, and three catalog unit tests pass. The pre-search launcher APK was retained locally for rollback (not included in the public repository).

API docs:
- Official TMDB logo (paths and gradient preserved in `res/drawable/tmdb_logo.xml`): https://www.themoviedb.org/assets/v4/logos/v2/blue_short-8e7b30f73a4020692ccca9c88bafe5dcb6f8a62a4c6bc55cd9ba82bb2cd95f6c.svg
- https://developer.themoviedb.org/reference/search-multi
- https://developer.themoviedb.org/reference/movie-watch-providers
- https://developer.themoviedb.org/docs/authentication-application

Build without changing the default launcher or disabling any packages:

```sh
cd launcher
JAVA_HOME=$(/usr/libexec/java_home -v 17) ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew assembleDebug
~/Library/Android/sdk/platform-tools/adb -s TV_IP:5555 install -r app/build/outputs/apk/debug/app-debug.apk
```

Verified on November 8, 2026: the user confirmed the remote microphone indicator and spoken-title search results, including with global Assistant bindings empty. Idle sampling found no active recorder or voice service and 0.0% CPU for launcher/voice processes in two short samples; Google cached processes used about 112 MiB PSS, with about 543 MiB system memory available. Full measurements and pre-change configuration were retained locally.
