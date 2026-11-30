# ArshX: private offline AI assistant for Android (v1.3.0)

**This project is uncompiled. Build it in Termux and share any errors for correction.**

ArshX runs your own GGUF model (1B to 2.5B is best for phones) on the phone through llama.cpp. No account, no cloud AI, no ads, no analytics,
and one optional internet use: the model downloader you start yourself. Your model file is never bundled in the APK or copied; you pick it once.

## New in 2.5.2
- Light theme is the default for new installs (Auto and Dark still available). Launch background is light to avoid a dark flash.
- Source fixes: `KeyVault.moveAsideUnreadable` call, and the two `collectAsStateWithLifecycle()` calls hoisted out of `LazyColumn` in HomeChat.kt.

## New in 2.5.1
- Chat list refreshes from the database after every saved message (safety net for answers that only appeared after leaving the chat).

## New in 2.5.0
- Audit fixes: Summary / Key points no longer jump to an empty chat while reading; file focus is cleared when chats are deleted; clear message when busy; 16 KB flags apply to every native target; privacy pages no longer mention an update request.

## New in 2.4.2
- Rename chat removed again (it made chat unstable). Theme default back to System as in 2.2.0.

## New in 2.4.1
- Rate and Check for Updates open the Google Play page (Actions.PLAY_URL). versionCode 17.

## New in 2.4.0
- Theme: System, Dark or Light (Settings or Appearance), saved. Default is System as in 2.2.0.
- My files / PDF: Ask, Summary and Key points buttons on every file. "Ask" keeps the chat focused on that file (chip above the chat). Long files are read part by part (up to 8 parts spread across the file). PDF reader keeps up to 1.2 million characters.
- Model system audit: download will not restart a model that is already on the phone; exact size check after download; a finished download no longer unloads the model you are using; imports reject files that are not GGUF.
- Google Play Console: R8 shrinking and obfuscation on (keep rules in app/proguard-rules.pro), native debug symbols, 16 KB linker flags (max and common page size), SQLCipher 4.14.1, cutout mode for edge-to-edge.
- versionCode 16.

## New in 2.2.0: long-press message menu and official logo

- Chat is clean: no buttons under messages. Press and hold a message to open a menu (Copy, Select text, Edit and resend, Regenerate, Remember, version switch, Report). Tap outside to close. Long-press is ignored while an answer is being written.
- The official ARSHX logo (res/drawable-nodpi/arshx_logo.webp, scaled from the supplied 1254 px PNG, never redrawn) is the launcher icon (adaptive, black background) and appears in the drawer, Home top bar, chat avatar and lock screen. It is only scaled and clipped.
- New default theme "Ronin": black, crimson and white. Stored under a new key (palette_v3) so everyone starts on Ronin once.
- Text selection inside answers now happens through "Select text" in the menu (long-press would otherwise clash with it).

## New in 2.1.0: new Home and Aqua theme

- Home redesigned: top bar, model card (name, state, speed, context, Load button, progress), four equal shortcuts, recent chats with an empty state. Greeting and suggestion cards removed.
- Translator removed completely (screen, voice translating, Translator personality, /translate command).
- New default theme "Aqua" (graphite and teal at night, soft white-teal by day). The palette setting is stored under a new key, so everyone starts on Aqua once and can switch in Appearance.
- Drawer: Chats, Models, Personalities, Appearance, Settings with matching icons.

## New in 2.0.0: sharing with friends

- Check for Updates now really checks. Host a small file at the URL in `core/Actions.kt` (UPDATE_URL, default https://cartoniq.runs-at.dev/ArshX_version.json):
  `{"version": "2.0.1", "url": "https://yoursite/ArshX-2.0.1.apk", "notes": "What changed"}`
  It runs only when the user taps it, and not in Strict Offline Mode. Until you publish the file, users see "could not get update information".
- Crash note: if the app closes unexpectedly, Home shows a card with a short error note (no chats) that the user can email to you. Crashes inside the native engine cannot be caught this way.
- Code blocks have simple syntax colours; answer text is selectable.
- Home has a one-tap "Download recommended model" button.
- Deliberately not done: splitting AppViewModel into smaller classes. It is a big refactor and I cannot compile here, so I will not risk it without a build I can check.

## New in 1.5.0: daily-use release

- Model-aware prompt formats: ChatML (Qwen), Llama 3, Gemma, Mistral, Phi-3, chosen from the model's architecture and file name. Not tested on a real phone with each family: please try and report.
- Downloader adds Qwen2.5 Coder 1.5B (Apache 2.0) and Llama 3.2 3B (Llama 3.2 Community License). Names and sizes were read from the Hugging Face pages when written.
- Calculator, percentages and unit conversion answered by code (engine/Calc.kt).
- Edit and resend your last message.
- New adaptive launcher icon (vector, with themed-icon layer).

## New in 1.4.0: Privacy, safety and reliability

- Database key: if the encrypted database exists but its key is missing, ArshX no longer makes a new key. It shows a recovery card, keeps the old file (renamed) and starts fresh only when you ask. The key is saved with commit().
- Learn from me now asks before saving, and never picks up health, religion, politics, money or contact details.
- Resume files (not encrypted) are now off by default.
- Report on every answer: opens your email app with reason and optional reply text. There is no reporting server, so this is not a replacement for a hosted endpoint if you publish on Google Play.
- Strict Offline Mode: no downloads, on-device speech recognition only.
- Restore: file size is limited while reading, everything is checked first, saved in one transaction, backup v2 keeps pinned, folder, tags, context and threads.
- Downloads show the SHA-256 start after the check. A pinned expected hash is supported in code (DlItem.sha256) but empty: I could not verify the real hashes here.
- Prompt boundaries: file excerpts and memories are marked as reference, not instructions; more control tokens are stripped.
- Text size setting, Jump to latest, model-not-loaded card on Home, Delete My Data wording, privacy pages reconciled.
- Not done: model-specific chat templates, resume-file encryption, Argon2 backups, tests, signed release workflow, GPU.

## New in 1.3.1: Home fix and full About & Legal

- Home: fixed the "Still up?." greeting, smaller greeting, quick cards in one scrolling row, chats appear sooner, "How to use" chip.
- Settings, About now opens a hub: How to use, FAQ, Troubleshooting, Security explained, Permissions explained, What's new, AI Disclaimer, Acknowledgments. Terms (full Terms and Conditions), Privacy Policy (detailed), Licenses (with model licences) and Data collection info were rewritten.
- The 11 Settings items are unchanged and in the same order; the new pages live inside About, Terms and Licenses.
- Old "Signal" palette removed (it clashed with the rounded look). A saved Signal choice falls back to Calm.
- Check before publishing: model licences are described as they were when written (Qwen2.5 1.5B and Qwen3 1.7B Apache 2.0, Qwen2.5 3B Qwen Research License). Re-read them on Hugging Face.

## New in 1.3.0: the "Calm" redesign

- New look everywhere: rounded cards, pill buttons, bubbles and a pill message bar. Light = warm white + Parrot Green. Dark = Midnight navy + soft indigo. Palettes: Calm (default), Parrot Green, Midnight, Dawn, Orange Red, and the old Signal look.
- Home: greeting with your name (from Memory Bank), 4 quick cards, tool chips, search, recent chats, message bar at the bottom.
- Chat: user bubbles, plain assistant text with avatar, pinned Stop pill, pill message bar.
- Swipe-from-left menu restyled: New chat, Chat History, Options, Model Loader, Settings, Personalities.
- Settings: model card, quick switches, assistant pages grouped (AI, Personalization, Memory and files, Look and sound, Privacy and storage), then the 11 About & support items in the same order.
- Memory: when Android reports low memory and ArshX is in the background, an idle model is unloaded; with Auto-load on it loads again when you return. Never during a reply.
- Code: Theme.kt (Pal/mk/palette, glass, slab, MetalButton, SquareSwitch, Orb) drives the whole look. Screens that were not rewritten (Model, Voice, Files, Library, Storage, Vault, info pages) inherit it through these helpers.
- Not changed: engine.cpp, the dup(fd) loader, the encrypted database, the downloader.

## New in 1.2.2: encrypted database, downloader, palettes, drawer

- Encrypted chat database (SQLCipher). The key is random and locked in the Android Keystore. A 1.2.1 database is copied in, checked, then overwritten with zeros and deleted.
- Settings, Vault & privacy: "Block screenshots and hide in recent apps" (works without the fingerprint lock). The fingerprint lock from 1.2.0 is unchanged.
- In-app model downloader (Model screen): 3 fixed Hugging Face files, Wi-Fi only switch, progress, Cancel, GGUF check, deleted if the check fails. This is the only network use; INTERNET permission added for it.
- 4 new palettes (Parrot Green, Midnight, Dawn, Orange Red) in Appearance, each with dark and light versions.
- Swipe-from-left-edge drawer: Chat History, Options, Model Loader, Settings, Personalities.
- STOP button pinned above the input while a reply is written (cancels the C++ decode at once).
- Memory Bank: also learns tech stack and what you are building; a new name or city replaces the old one.
- Model warning text: "Models >4B will crash Android due to RAM limits."
- core/Actions.kt: founder, support/bug email, website and privacy URL filled in.
- engine.cpp and the dup(fd) model loader are untouched. Downloaded models are opened as file:// from ArshX's own storage.

## New in 1.2.1: "Signal" look, crash guard, personalities, Learn from me
**Uncompiled and untested on a phone. Build it in Termux (`bash termux-build.sh`) and send me any error.**

**Build fixes you reported (now in the source, so it builds out of the box)**
- `Theme.kt`: `Shapes()` now gets `RoundedCornerShape(0.dp)` (it needs corner-based shapes).
- `termux-build.sh` writes `cmake.dir` (Termux's own ARM64 CMake) into `local.properties` every run. The zip never contains `local.properties`.

**Runtime fixes**
- *Big models crashed the app.* The memory check counted all of the phone's RAM, so a 6.6 GB model showed "comfortable".
  It now counts about 55% (what Android really lets one app keep), and models are classed by size: up to 2.7 GB
  recommended, up to 4.5 GB "slower, needs more RAM", above that "NOT RECOMMENDED FOR PHONES" with a red box, a
  forced short context, and a confirmation dialog before loading. A model that big is never auto-loaded.
  Android can still close ArshX when memory is low. Choosing a 1B to 2.5B model is the real fix.
- *Auto-load last model on startup* (Settings, Quick tiles, on by default).
- *Quick answers froze small models.* The empty thinking block is now only sent to models that understand it
  (names containing qwen3, qwq or deepseek-r1). Qwen2.5 1.5B never gets it. Swift = never thinks, Balanced = follows the
  Quick answers switch, Deep = thinking on (thinking models only).
- *Hindi spelled in English letters-in-Devanagari.* Every prompt now says: use natural Hindi words (साम्राज्य, not इम्पायर).
  A 1.5B model may still slip; this makes it much less likely but cannot guarantee it.

**Features**
- **10 personalities**: Universal (default), Teacher, Friend, Brother, Coder, Poet, Philosopher, Translator, Comedian,
  Motivator. Pick them on the home screen or in Settings, Personality. Your own custom personalities still work.
- **Profiles that really work** (Swift / Balanced / Deep): reply length 200 / 512 / 1024 tokens, creativity, memory window
  2048 / 4096 / 8192 (next model load), thinking behaviour, and a one-line length instruction in the prompt.
- **Learn from me** (on by default, can be turned off): rule-based, on-device. Catches things like "my name is…",
  "mera naam … hai", "my brand is called…", "I work as…", "I live in…", "I like…". Saved quietly as notes in Personal
  memory where you can see and delete each one, and added to the instructions. It does not guess; it only reads what you state.
- **Model screen**: size warning, "Get a model" links (open your browser; ArshX still has no internet permission, so it
  cannot download inside the app), big-model confirmation.
- **Chats**: swipe left or press and hold a chat to delete (always asks first); auto-delete chats older than 30 days
  (Settings tile, pinned chats kept); a half-typed message is restored after the app closes; export one chat as Markdown or PDF
  (the dots button in a chat).
- **Read replies aloud** (Settings tile, off by default): speaks sentence by sentence while the reply is written.
- **Prompt hardening**: strict ChatML, and ChatML control tags are stripped from your text and memories.
- **Sliding window**: before each reply the oldest turns are dropped to fit the context (the old retry on CONTEXT_FULL stays as a backup).

**Already in 1.2.0, so not re-done**: hard Stop (the engine checks the cancel flag between tokens and during prompt
processing), chats are written to the database once per reply (never per token), delete chat, Copy on code blocks,
resume cache for chats (the KV "prompt caching"), Markdown export of all chats.

**Not added, and why**
- *Vulkan GPU toggle*: needs llama.cpp built with Vulkan and the Vulkan SDK for ARM64 Termux; I cannot test it, and a half-working GPU path can crash the app. The Model screen says "CPU only".
- *In-app model downloader*: would need the INTERNET permission, which would break the "nothing leaves this phone" promise and the Privacy Policy. Links to open in the browser instead.
- *Saving the KV cache across process death for every chat*: only the 2 newest chats are kept (disk size).

**New look "Signal" (Swiss International x Modern Brutalist, per the CartoniQ master prompt)**
Ink, Paper and Signal cobalt only. One grotesque family (Inter Tight), hard square corners, 1.5dp rules, solid slabs with a
hard offset shadow, a faint 4-column grid, numbered lists, a geometric Signal mark instead of the old liquid orb, a type-led
home hero. Light (Paper) and dark (Ink) modes. New launcher icon. Settings keep the same layout and your 11 items in order.
Astryx (meta/astryx) was inspected: it is React 19 + StyleX, so no code was used. Ideas borrowed: semantic colour tokens,
one consistent component set, accessible 48dp touch targets and labelled controls. It is MIT licensed.

## New in 1.2.0: "Midnight Atelier" and a faster chat
**This version is uncompiled and untested on a phone. Please build it and send me any errors.**
- **New look** (the preview you approved): Night, Bone, Gold and Dusk plum only. Instrument Serif and Inter Tight fonts
  (bundled, SIL Open Font License). A home hero with a floating arch and a liquid gold orb, hard bone buttons with a gold
  offset shadow, numbered hairline lists, replies set like pages (number in the margin, no bubbles), film grain.
  Dark is the main theme; "Bone" is the light mode. New launcher icon.
- **Settings rebuilt**: model and performance card at the top (speed meter, Swift / Balanced / Deep, Quick answers,
  Fast cores only, Auto-tune), quick tiles (Theme, Reduce effects, Haptics, Voice), pages A to J, then your 11 items in the
  exact order. Delete My Data now also clears the app's cache folder.
- **Speed (the 13-14 second problem).** Three changes, none of them measured on your phone yet:
  1. *Quick answers* (on by default): Qwen3.5 normally "thinks" for hundreds of tokens before it answers. ArshX now puts an
     empty thinking block before the reply (the Qwen3 non-thinking format) so it answers straight away. Turn it off in
     Settings to get the old thinking behaviour. If your model ignores it you will still see a Reasoning fold.
  2. *Prompt checkpoint*: Qwen3.5 is a hybrid model, so the engine could not reuse the earlier chat and re-read the whole
     conversation on every message. `engine.cpp` now saves a snapshot of the model state just before the last prompt token
     and restores it on the next message (extra RAM while a chat is open: roughly the size of the model's chat memory,
     up to 700 MB, then freed when the model unloads). The history is also written the same way each time so the snapshot matches.
  3. *Fast cores only* (on by default): uses only the fast CPU cores (read from the system; falls back to 3/4 of all cores).
     Auto-tune now also tests that number.
  The loading code from 1.1.1 (`dup(fd)` and `llama_model_load_from_file_ptr`) is untouched.
- Known limit: the first message after switching Quick answers on or off, after loading the model, or after opening a chat
  from the resume cache still re-reads the chat once.
- Not added: ads. ArshX has no internet permission, so AdMob cannot work in it. Say so if you want a different plan.
- Not in this version: the big drop-cap letter and the live speed meter inside a reply from the preview. The header shows the speed instead.

## What is inside
- Chat: streaming replies, Markdown and code blocks, Copy, Stop, Regenerate that keeps every version (swipe between them),
  chat history, search, delete.
- Model screen: import via the Storage Access Framework, file checks, memory-aware context limit, threads, profiles
  (Swift, Balanced, Deep), progress, load and unload, auto-tune, phone temperature.
- Personalities (Everyday, Ronin, Sensei, Scribe, Shogun), haiku mode, your own instructions, creativity setting.
- Memory you approve (Remember button or `/remember ...`), shown with seal stamps; review and delete.
- Voice: tap to talk, spoken replies sentence by sentence, auto-listen, tap to interrupt, can be turned off.
- Confirmed actions: alarm, timer, calendar event (English phrases). Nothing runs until you confirm.
- Phone protection: slows down when warm, stops when hot, warns or stops on low battery.
- Instant chat resume: saves the model's working memory for your 2 newest chats (optional).
- Share to Assistant: select text in any app and choose ArshX (or use the share sheet) to summarize, rewrite,
  translate or explain it.
- Settings: your 11 items in exact order (About, Privacy Policy, Terms, Licenses, Data collection info, Delete My Data,
  Contact Support, Rate, Share, Check for Updates, Report a Bug), after the assistant pages A to G.
- Dark, light and system themes, Reduce effects, export chats, JSON backup and restore, Delete My Data.
- Edit brand details in `app/src/main/java/com/arshx/assistant/core/Actions.kt` (support email, store link, bug email).
  Privacy Policy and Terms are plain templates, not legal advice: have them reviewed before publishing.

## New in 1.1.0 (nine of your ten picks)
- **Chat with your files** (My files): add text, Markdown, CSV, JSON, HTML or simple PDFs. ArshX searches them on the phone
  and gives the best passages to the model; the reply ends with the passages used. Scanned PDFs and PDFs with special fonts
  cannot be read, and the PDF reader is basic.
- **Home-screen widget and quick-settings tile**: one tap opens ArshX on the voice screen. Add the widget from your launcher.
- **Daily briefing**: say or type "brief me" for your next alarm, today's calendar events (only if you allow calendar
  access) and a few memories. It is built on the phone without the model.
- **Private vault**: Settings, Vault & privacy. Fingerprint or screen-lock unlock, a 30-second grace period, hides the
  recent-apps preview and blocks screenshots. **Encrypted backups**: choose a passphrase when you back up (AES-256-GCM).
  If you forget the passphrase the backup cannot be opened.
- **Offline translator**: speak or type, choose the languages, hear the translation (home screen, Translator chip).
- **Prompt library and slash commands**: `/summarize`, `/rewrite`, `/explain`, `/translate`, `/proofread`, `/ideas`, `/plan`,
  plus your own prompts and your own personalities (Settings, Prompts & personalities).
- **Chat folders, pins and tags**: the "..." button on a chat in the list.
- **Smart clipboard**: the Clipboard chip on the home screen sends what you last copied to summarize, rewrite, translate or explain.
- **Many models**: add several GGUF files and switch with one tap (Model screen or the chips on the home screen).
- **Not included**: the "Hey Arsh" wake phrase. Android limits background microphone use, and reliable offline wake-word
  detection needs a dedicated engine; the widget, tile and voice screen are the fast ways in instead.

## What was verified here, and what was not
- Verified: llama.cpp release **b12387** (commit a956a85) contains the `qwen35` architecture. The native C++ type-checks
  against that exact `llama.h`. All 10 JNI functions match their Kotlin declarations in name and types. The manifest is
  well-formed, every resource it references exists, and it requests no internet permission. Every Kotlin file parses with
  kotlinc 2.3.0. Calls between the view model, screens, engine, voice, database and settings classes were cross-checked
  for missing members. The command parser was compiled with stand-in Android classes and run on 14 test phrases.
- NOT verified: full Kotlin/Compose/Room compilation, the Gradle and NDK build, installing on a device, loading your GGUF
  file, real speed, voice, alarms and calendar, the resume cache, auto-tune. Expect some first-build errors.
- Qwen3.5's chat template is unverified. ArshX uses plain ChatML and folds any `<think>...</think>` text into a collapsed
  "Reasoning" section that is never spoken.
- If Gradle reports a Kotlin "metadata version" error for Compose or Room, lower `compose-bom` or the Room version in
  `app/build.gradle.kts` and send me the error.

## Versions
Gradle 8.14.3 (the included wrapper downloads it; nothing to install), Android Gradle Plugin 8.13.2, Kotlin 2.3.0 with
KSP 2.3.4, Compose BOM 2026.01.01, Room 2.8.5, DataStore 1.2.0, JDK 21, compile and target SDK 36, min SDK 26, arm64-v8a only.

## Build in Termux (one command)
Your setup (from your guide): Android 16 ARM64, JDK 21, SDK at `$HOME/qrapp/android-sdk`, aapt2 override, `--no-daemon`.
This app needs two extra things your older apps did not: **Gradle 8.14.3** (AGP 8.13.2 needs Gradle 8.13 or newer, so
Gradle 8.9 is too old) and an **Android NDK + CMake** for the native llama.cpp engine. The helper script does the rest.

1. Unzip into Termux home (not `/sdcard`): `cd ~ && unzip /sdcard/Download/ArshX-Offline-AI-v1.2.0.zip -d ArshX && cd ArshX`
   (run `termux-setup-storage` once if `/sdcard` is not visible).
2. Run: `bash termux-build.sh`
   It installs missing Termux packages, checks platform 36, finds your NDK, writes `local.properties` and the aapt2 line,
   downloads Gradle 8.14.3 to `~/gradle-8.14.3` if needed, then builds with `--no-daemon`.
   Gradle only, by hand: `wget https://services.gradle.org/distributions/gradle-8.14.3-bin.zip && unzip gradle-8.14.3-bin.zip -d ~`
   then `~/gradle-8.14.3/bin/gradle assembleDebug --no-daemon`.
3. The APK is at `app/build/outputs/apk/debug/app-debug.apk` (also copied to Downloads when storage access is set up).

If the NDK is missing, the script tells you where to get an aarch64 NDK (lzhiyong/termux-ndk) and where to put it.
Known risk: Termux's own `aapt2` package may be too old for compileSdk 36. If the error mentions `aapt2`, `resources.arsc`
or "failed to load include path", send me the log. The fix is an aapt2 that reads SDK 36 (for example the one in
poordevcode/termux-android-studio) or the GitHub build below. I have not tested any of this on your phone.

### Easier fallback: build on GitHub (no PC needed)
Push this folder to a private GitHub repo, open **Actions > Build APK > Run workflow**, then download the APK artifact.
Never upload your GGUF model (`.gitignore` blocks `*.gguf`). I have not run this workflow.

## Import your model
Install the APK, open ArshX, tap **Model**, tap **Choose GGUF file**, pick `Qwen_Qwen3.5-9B-Q5_K_M.gguf`, tap **Load model**.
The file is read in place. Defaults come from your free memory (4096 context on an 11 GB phone), 6 of 8 threads, and a
512-token reply limit. Keep the file where you chose it; if you move it, ArshX asks you to pick it again.
Then run **Auto-tune** on the Model screen to find the fastest thread count.

## First-run test list (please report what fails)
1. App opens, icon shows the ronin logo. 2. Choose and load the model; note the load time and any error text.
3. Send "hello"; note tokens per second. 4. Stop mid-reply, then Regenerate twice and swipe between versions.
5. Close and reopen the app; check history is there. 6. `/remember I like green tea`, then ask what you like.
7. Tap the mic; allow the microphone; speak; try Interrupt. 8. Say "set a timer for one minute" and confirm.
9. Select text in another app and choose ArshX. 10. Settings > Storage: back up, then restore.
11. Try light theme and Reduce effects. 12. Settings items 1 to 11 each open something sensible.
13. My files: add a .txt file, ask about something in it, check the "Passages from your files" line.
14. Say "brief me". 15. Type `/summarize` and some text. 16. Pin a chat and give it a folder.
17. Translator: type a sentence, translate, tap Speak. 18. Vault: turn on, leave the app for 40 seconds, come back.
19. Back up with a passphrase, then restore it. 20. Add the widget and the quick tile.

## Expectations
A 9B model on a phone is far slower and less capable than cloud AI. Expect a few tokens per second, a pause before
answers, and a warm phone. ArshX never claims desktop-level performance.

## Privacy
Chats, memories and settings stay on the phone. Exports and backups are files you create and are not encrypted.
Speech recognition may use your phone's speech service, which can send audio to its provider unless an on-device
recognizer or offline language pack is installed; the voice screen says which applies.
Permissions: microphone (asked when you tap the mic) and set-alarm (used only after you confirm).

## Known limits
You interrupt voice by tapping, not by speaking over it. Alarm times without am/pm are taken as written ("at 6" is 06:00).
Fonts are bundled (Inter Tight). The resume cache may not help when
the model cannot trim its saved state; ArshX then reprocesses the chat. GPU acceleration is not offered (CPU only).
Not included: the "Hey Arsh" wake phrase, enso loading animation, picture chat.

## Changelog
- 2.2.0: long-press message menu, official logo, Ronin theme. versionCode 14.
- 2.1.0: new Home, Aqua theme, Translator removed. versionCode 13.
- 2.0.0: sharing with friends (see above). versionCode 12.
- 1.5.0: daily-use release (see above). versionCode 11.
- 1.4.0: privacy, safety and reliability update (see above). versionCode 10.
- 1.3.1: Home fix, full About & Legal, How to use, FAQ, Troubleshooting, Security, Permissions, AI Disclaimer, Acknowledgments. versionCode 9.
- 1.3.0: Calm redesign (light + Midnight dark), new Home/Chat/menu/Settings, low-memory model unload. versionCode 8.
- 1.2.2: encrypted database, screenshot block, model downloader, 4 palettes, swipe drawer, pinned Stop, Memory Bank tech stack. versionCode 7.
- 1.2.1: Signal look, memory crash guard, 10 personalities, real profiles, Learn from me, auto-load, safer Quick answers, swipe delete, drafts, chat export, model links. versionCode 6.
- 1.2.0: new Midnight Atelier look, rebuilt Settings, Quick answers, fast-core threads, prompt checkpoint for hybrid
  models, new icon, Delete My Data clears cache. versionCode 5.
- 1.1.1: fixes "Could not load the model". The model is now opened through a duplicate of the file handle Android gives
  the app (re-opening a /proc path can be refused by Android's storage layer), with fallbacks, and when loading still
  fails the screen shows the real reason from the engine instead of a generic message. Please send a screenshot of
  that message if it still fails.
- 1.1.0: chat with your files, widget and quick tile, daily briefing, vault lock and encrypted backups, offline translator,
  prompt library and slash commands, folders/pins/tags, smart clipboard, many models. Database upgrades from 1.0.x
  automatically. New permissions: READ_CALENDAR (optional, asked only for the briefing), USE_BIOMETRIC.
- 1.0.1: Termux helper script (`termux-build.sh`), Gradle 8.14.3 install notes, NDK version detection, first-run welcome
  card on the home screen, founder line in About, zip files now at the zip root.
- 1.0.0: first full release (chat, model screen, voice, actions, memory, backup, auto-tune, thermal guard, resume,
  branching replies, Share to Assistant).
