# Rewrite

Rewrite adds **Rewrite** to Android's text-selection menu. Select text in any app, tap Rewrite, and the AI model you
choose rewrites it with the personality you pick. In a text field, Rewrite replaces your selection. Anywhere else, you
get the result to copy or share.

You install it from GitHub Releases. It has no ads, no tracking and no analytics.

| | The sheet | Compare | Home | Personalities | Settings |
| --- | --- | --- | --- | --- | --- |
| **Light** | <img src="docs/screenshots/sheet-result-light.png" width="160" alt="Rewrite sheet with a result, light theme"> | <img src="docs/screenshots/sheet-compare-light.png" width="160" alt="Compare view of removed and added words, light theme"> | <img src="docs/screenshots/home-light.png" width="160" alt="Home screen, light theme"> | <img src="docs/screenshots/personalities-light.png" width="160" alt="Personalities list, light theme"> | <img src="docs/screenshots/settings-light.png" width="160" alt="Settings with the Gemini provider open, light theme"> |
| **Dark** | <img src="docs/screenshots/sheet-result-dark.png" width="160" alt="Rewrite sheet with a result, dark theme"> | <img src="docs/screenshots/sheet-compare-dark.png" width="160" alt="Compare view of removed and added words, dark theme"> | <img src="docs/screenshots/home-dark.png" width="160" alt="Home screen, dark theme"> | <img src="docs/screenshots/personalities-dark.png" width="160" alt="Personalities list, dark theme"> | <img src="docs/screenshots/settings-dark.png" width="160" alt="Settings with the Gemini provider open, dark theme"> |

## Features

- **Rewrite** appears in four places:
  - the selection menu of other apps (Android's `PROCESS_TEXT`);
  - the **share sheet**;
  - a **Rewrite clipboard** app shortcut (long-press the app icon);
  - a **Quick Settings tile**.
- **Three providers**, each with its own key: **Gemini**, **OpenAI** and **Anthropic**. Rewrite loads each provider's
  model list live, using your key.
- **Personalities**: each has a name, an icon and a prompt.
  - The built-in one is **Plain English (STE)**, which follows ASD-STE100 Simplified Technical English.
  - Four starters: Professional, Friendly / casual, Shorter, and Fix grammar only.
  - You can create, edit, duplicate, delete and drag to reorder them.
  - A personality can use its own provider and model.
- **The sheet**: the result streams into a bottom sheet over the app you are in. **Compare** shows the words that were
  removed and added.
- **History** keeps your last 20 rewrites, on the device only. You can turn it off.
- **Look**: light and dark themes, a square design built on traditional Japanese colours, and optional wallpaper colours
  (Android 12+).

## Install

1. On your phone, open the [latest release](https://github.com/sanjeevnode/droid-rewrite/releases/latest) and download
   `rewrite-1.0.<n>.apk`.
2. Open the file. If Android asks, allow your browser or file manager to **install unknown apps** (Settings → Apps →
   Special app access → Install unknown apps).
3. Tap **Install**. To update, install a newer APK the same way, over the old one. Your settings stay.

Rewrite needs Android 8.0 (API 26) or newer. Its only permission is Internet access.

## Get an API key

Rewrite sends your text directly to the provider, using your own key. To add a key, open Settings → Providers (or use
step 2 of onboarding), paste the key and tap **Test key**.

| Provider | Where to get a key | Notes |
| --- | --- | --- |
| Gemini | [Google AI Studio → API keys](https://aistudio.google.com/apikey) | Has a free tier. |
| OpenAI | [OpenAI Platform → API keys](https://platform.openai.com/api-keys) | Pay as you go. |
| Anthropic | [Anthropic Console → API keys](https://console.anthropic.com/settings/keys) | Pay as you go. |

Once the key works, choose a model from the live list. Rewrite never chooses one for you. It marks one model as
**Suggested**: the cheapest current one (Gemini Flash-Lite, OpenAI's small model, Claude Haiku), which is fast and
good enough for rewriting. You can choose any model in the list. A personality can use its own model.

## Use it

1. Select text in any app: long-press a word, then drag the handles.
2. Tap **Rewrite** in the menu. On many phones, some menu items are hidden behind **⋮**.
3. A sheet slides up over the app, and the result streams in.
   - If you selected text in a field you can edit, tap **Replace**. This works in a message you are typing (WhatsApp,
     Gmail, Keep, Telegram) or a form in Chrome.
   - In text you cannot edit (a web page, a received message), tap **Copy** or **Share**.
4. To cancel, swipe the sheet down or press back.

**Auto-replace** (Settings) replaces the text as soon as it is ready, without a preview. It works only in apps where
you have tapped Replace at least once. This stops another app from using your key to rewrite text without your
knowledge.

**Received WhatsApp messages, and other places with no menu:** copy the text first. Then do one of these:

- long-press the Rewrite icon and choose **Rewrite clipboard**;
- use the **Rewrite clipboard** Quick Settings tile;
- in apps that can share text, send it to Rewrite from the share sheet.

## Personalities

Rewrite sends a personality's prompt as the system prompt and your selected text as the user message. Each provider
names the system prompt differently: Gemini `systemInstruction`, OpenAI `system` message, Anthropic `system`.

To choose a personality before each rewrite, turn on **Ask each time** in Settings. To try a prompt before you save it,
use **Test on sample** in the editor.

## Privacy and security

- Your text goes only to the provider you chose, directly from your phone. Rewrite has no server.
- These are stored encrypted on the device: API keys, settings, personalities and history. The encryption is
  AES-256-GCM, with a key that lives in the Android Keystore and cannot be exported.
- App data is excluded from cloud backups and device-to-device transfer.
- Rewrite never logs your keys or your text. It has no ads, no tracking and no analytics.
- Rewrite resets saved data by itself only when a saved file can no longer be decrypted or read, for example
  because it is damaged. It resets only that file, to its defaults, and tells you.
- If Android's key store stops answering, Rewrite shows **Can't open your data**. Your data is kept, but you cannot
  save changes until the key store answers again. Rewrite keeps trying by itself; restarting the phone often helps.
  The rewrite sheet shows the same message, with **Open Rewrite**.
- As a last resort, **Reset app data** on that screen deletes the encryption key and all saved data: API keys,
  personalities, history and settings. It asks you first. Rewrite then starts again with onboarding.

## Known limits

- Some apps do not show other apps' items in their selection menu. Examples: some banking apps, some games, some apps
  with their own text editor. In these apps, use the share sheet or **Rewrite clipboard**.
- **Replace** works only in fields you can edit. For other text, you get Copy and Share.
- You cannot select part of a received WhatsApp message, so the menu does not appear there. Use **Rewrite
  clipboard**.
- Android and each app decide where Rewrite appears in the menu, and whether it is hidden behind ⋮. Rewrite cannot
  change this.
- One rewrite takes up to 20,000 characters.
- Sometimes the model stops at its output limit before the rewrite is finished. Rewrite then shows an error, not a
  shortened result.
- Your launcher decides the outer shape of the app icon (for example, a circle on Pixel phones).

## Build from source

You need JDK 17 or newer and the Android SDK (platform `android-37.2`, build-tools 37.0.0).

```bash
./gradlew lintDebug testDebugUnitTest assembleDebug
```

The debug APK is in `app/build/outputs/apk/debug/`.

The screenshots above come from the app's own UI code, rendered on the JVM with Robolectric:

```bash
./gradlew :app:testDebugUnitTest --rerun --tests '*Readme*' -PscreenshotsDir=docs/screenshots
```

Keep `--rerun`: the images are not task outputs Gradle knows about, so without it Gradle can skip the tests as up to
date (or take them from its build cache) and write nothing.

## Releases

GitHub Actions (`.github/workflows/android.yml`) runs lint and unit tests, and builds the app, on every push and pull
request.

A push to the **`release/prod`** branch also does two more things:

- it builds the APK, signed with the release key;
- it publishes a GitHub release named `Rewrite 1.0.<run number>` (tag `v1.0.<run number>`), with the APK and its
  SHA-256 checksum attached.

Every release is signed with the same certificate. Its SHA-256 fingerprint is:

```
0A:88:50:20:33:47:8B:70:49:F2:6B:15:9B:75:13:4E:96:AC:56:F5:C8:3D:D0:0E:9F:2B:5F:49:A4:DF:0D:47
```

To check a downloaded APK, run `apksigner verify --print-certs rewrite-1.0.<n>.apk` (from the Android SDK
build-tools) and compare the `SHA-256 digest` line.

### Where the signing values come from

The release signing configuration (`app/build.gradle.kts`) needs four values. For each one it reads
`local.properties` first, then the environment variable with the same name:

| Name | Value |
| --- | --- |
| `RELEASE_KEYSTORE_PATH` | Path to the keystore. A relative path starts at the repository root. |
| `KEYSTORE_PASSWORD` | The keystore password. |
| `KEY_ALIAS` | `rewrite` |
| `KEY_PASSWORD` | The same password as `KEYSTORE_PASSWORD`. |

- **On your computer:** the values are in `local.properties`, which `.gitignore` already excludes. Every local
  `assembleRelease` is then signed with the release key.
- **In CI:** the release job decodes the keystore from the repository secrets and passes the values as environment
  variables. CI has no `local.properties`.
- **Without any values:** `assembleRelease` builds an unsigned APK (`app-release-unsigned.apk`), as the check job does
  on every push.

Gradle needs JDK 17 or newer. If `java -version` in your terminal shows an older JDK, point `JAVA_HOME` at a newer one
first. On Windows (PowerShell), for example:

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
```

### Set up signing (once)

The release key already exists, so only do this for a new project. Never make a new key for Rewrite: every update must
be signed with the same key, or phones cannot install it over the old version.

You need a JDK's `keytool` (Android Studio includes one) and the [GitHub CLI](https://cli.github.com/), signed in
with `gh auth login`.

1. In the repository root, create a `.signing/` folder and ignore it on this computer only. `.git/info/exclude` is
   never committed, so `.gitignore` stays unchanged:

   ```bash
   mkdir .signing
   ```

   ```bash
   echo .signing/ >> .git/info/exclude
   ```

2. Create the keystore. keytool asks for one password. It makes a PKCS12 keystore (the default since JDK 9), which
   uses the same password for the store and the key:

   ```bash
   keytool -genkeypair -v -keystore .signing/rewrite-release.jks -alias rewrite -keyalg RSA -keysize 4096 -validity 10000
   ```

   On Windows, if `keytool` is not found, use `"C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"` instead.

3. Add the four values to `local.properties`, below `sdk.dir`:

   ```properties
   RELEASE_KEYSTORE_PATH=.signing/rewrite-release.jks
   KEYSTORE_PASSWORD=<the keytool password>
   KEY_ALIAS=rewrite
   KEY_PASSWORD=<the same password>
   ```

4. Add the four repository secrets for CI. They must be **secrets**, not variables. Upload the keystore on Windows
   (PowerShell):

   ```powershell
   gh secret set KEYSTORE_BASE64 --repo sanjeevnode/droid-rewrite --body ([Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\.signing\rewrite-release.jks")))
   ```

   Or on macOS or Linux:

   ```bash
   base64 < .signing/rewrite-release.jks | tr -d '\n' | gh secret set KEYSTORE_BASE64 --repo sanjeevnode/droid-rewrite
   ```

   Then add the password twice and the alias. `gh secret set` asks for each password; for both, enter the keytool
   password:

   ```bash
   gh secret set KEYSTORE_PASSWORD --repo sanjeevnode/droid-rewrite
   ```

   ```bash
   gh secret set KEY_PASSWORD --repo sanjeevnode/droid-rewrite
   ```

   ```bash
   gh secret set KEY_ALIAS --repo sanjeevnode/droid-rewrite --body rewrite
   ```

5. Check that all four secrets are there:

   ```bash
   gh secret list --repo sanjeevnode/droid-rewrite
   ```

6. Back up `.signing/rewrite-release.jks` and its password outside the repository, for example in a password manager.
   The `.signing/` folder exists only on this computer: deleting or re-cloning the repository loses it.

If a release run started before the secrets existed, its release job stops at "Decode the signing keystore". Add the
secrets, then open that run in the Actions tab and choose **Re-run failed jobs**.

GitHub hides secret values in logs, so the release job's log shows `***` wherever the alias `rewrite` appears. File
names and the release itself are not affected.

### Publish a release

```bash
git push origin main:release/prod
```

## Architecture

The code follows clean architecture in one Gradle module, with MVVM (`ViewModel` + `StateFlow`) in the UI:

```
app/src/main/java/com/sanjeevnode/droid_rewrite
├── domain/         pure Kotlin: models, repository interfaces, use cases, text rules (output cleanup, word diff)
├── data/           remote (Gemini, OpenAI, Anthropic clients over HttpURLConnection + one SSE reader),
│                   local (Keystore AES-GCM, encrypted DataStore), repository implementations
├── presentation/   Jetpack Compose UI and ViewModels: theme, components, screens, the rewrite sheet, the tile
└── di/             a small manual dependency container
```

`ArchitectureTest` fails the build if the domain layer imports Android or another layer, or if the UI imports the data
layer directly.

## Dependencies

| Dependency | Why |
| --- | --- |
| AndroidX Core KTX | Kotlin helpers for Android APIs. |
| Activity Compose | Hosts Compose in the activities; edge-to-edge and predictive back. |
| Compose BOM: UI, Foundation, Animation, Material 3 | The whole UI, with Material 3 (Expressive). |
| Lifecycle ViewModel / Runtime Compose | ViewModels and lifecycle-aware `StateFlow` collection. |
| Navigation Compose | Navigation between the main screens. |
| DataStore | Stores settings, personalities, history and keys, through an encrypting serializer. |
| Kotlin Coroutines | Asynchronous work and streaming. |
| Reorderable (`sh.calvin.reorderable`) | Drag-to-reorder for the personality list. |
| Test only: JUnit 4, Robolectric, Compose UI Test, AndroidX Test, Coroutines Test | Unit and UI tests on the JVM. |

For networking, Rewrite uses the platform's `HttpURLConnection` and `org.json`. It has no HTTP or JSON library.

## Credits and licences

- Code: [MIT](LICENSE).
- Manrope font: SIL Open Font License 1.1.
- Icons: Material Symbols (Apache License 2.0).
- Colours: the traditional Japanese colour list 日本の伝統色.

Made by [sanjeevnode](https://sanjeevnode.in) · [GitHub](https://github.com/sanjeevnode) ·
[LinkedIn](https://www.linkedin.com/in/sanjeevnode/) · [Source code](https://github.com/sanjeevnode/droid-rewrite)
