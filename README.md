# Blatt

Save English words while reading. Review them in German and English on Android 8 or later.

[Download the signed APK](https://github.com/alexanderop/blatt/releases/latest/download/Blatt.apk) · [Releases](https://github.com/alexanderop/blatt/releases)

## While reading

- Long-press the launcher icon and choose **Add word**, or use the plus button in the app.
- In a compatible reader, select a word and choose **Blatt** or share plain text to Blatt. Check the word and save it. A long selection goes into the sentence field.
- Optionally add the original sentence and book. If you already know the meaning, use **Enter my own meaning** to skip online lookup.
- Open **Words** to search, pick a meaning, correct a translation or retry a lookup. Capture works offline. Android schedules pending lookups when connectivity returns. If the dictionary API omits German translations, Blatt checks the original English Wiktionary translation tables. If neither source has a usable translation, enter one manually.

## Daily practice

Choose **Mixed directions**, **German → English** or **English → German**. Say the answer aloud, reveal it and rate yourself. No microphone is used. **Again** puts the prompt at the back of the session. Hard, Good and Easy start at one, three and seven days, then grow with past intervals up to one year. Each direction has its own schedule. Mixed practice defers the reverse prompt for 24 hours after a successful review. Use **Undo rating** to correct your last tap during a session.

## Data and credits

The library and schedule are stored in app-private storage. There is no account, cloud sync or export. Uninstalling or clearing app data removes your collection. Online lookup sends the English term and, where applicable, its dictionary form to [FreeDictionaryAPI.com](https://freedictionaryapi.com/) and, when German translations are missing, to the [Wiktionary API](https://en.wiktionary.org/w/api.php). Book and sentence fields stay local. The providers can see the request and IP address.

Dictionary entries come from [Wiktionary contributors](https://en.wiktionary.org/) via [FreeDictionaryAPI.com](https://freedictionaryapi.com/) and direct Wiktionary translation tables under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The app links to entries in word details, filters German translations, shortens and groups senses, and adds a few original glosses. Adapted dictionary content is available under the same license.

## Development

Use JDK 21, the Android SDK with platform 37.2 and build tools 37.0.0, and the included Gradle wrapper.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
./gradlew assembleRelease
```

Release builds are unsigned until signed externally. Keep private keys outside the repository.

Blatt follows [Eisen](https://github.com/alexanderop/eisen)'s Kotlin and Compose conventions. The immutable model and update function live in app/elm. Events return a new model and commands. The runtime persists the library and runs network work outside the UI thread. Replies carry a per-request token so stale results cannot restore a deleted card or replace a manual edit. Pure review logic takes an explicit clock. Tests cover model invariants, imports and real activity flows under Robolectric.
