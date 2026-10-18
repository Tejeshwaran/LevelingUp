# PLAN — GrowUp (German practice + Morning Routine)

Status: **approved 2026-10-18.** App name: **GrowUp**.

---

## 0. What already exists on this PC (and what I reuse)

I found two older projects next to this folder.

### `PROJECTS/GermanTeach` — the old "Unterwegs" app
- It is a **Tauri** app (React + TypeScript + Rust), not Electron. There is no Electron app on this PC.
- Content is A1–B2 **grammar lessons** in TypeScript files. You said "no grammar drills", so I do not copy the lessons.

| I reuse | Where it goes |
|---|---|
| German voice picker (`lib/speech.ts`: picks the best `de-DE` system voice) | desktop app, for text-to-speech later |
| Design tokens (`design/tokens.css`: dusk colours, fonts, motion timings) | Tailwind theme in desktop app, colours in Android theme |
| "Deutsch — English" example format | vocabulary JSON in `/shared` |
| The helper character "Funke" | agent persona name (the app itself is called **GrowUp**) |

### `PROJECTS/MorningRoutine` — the "Morning Discipline" Android app
- Kotlin + Compose + Hilt + Room. It already builds on this PC (JDK 21, AGP 9.4, Kotlin 2.2.10).
- It already has an AccessibilityService, a foreground service, AlarmManager scheduling, boot receiver, onboarding and permission screens.

| I reuse | Where it goes |
|---|---|
| Gradle setup + `libs.versions.toml` (known to build here) | `/android` |
| `FocusAccessibilityService` (narrow config: one event type, no screen reading) | lock detection |
| `FocusMonitorService` foreground-service pattern | keeps lock alive |
| `SessionScheduler` (exact alarm with fallback) + `BootCompletedReceiver` | lock start/end timing |
| `OnboardingScreen` / `PermissionsScreen` / `PermissionChecker` | permission onboarding |
| Clean architecture layout (data / domain / presentation), `TimeProvider` + `FakeTimeProvider` for tests | whole Android app |

Not reused: QR codes, statistics, the overlay window (`SYSTEM_ALERT_WINDOW`). You asked for a full-screen lock **screen** (an Activity), which needs one permission less.

---

## 1. Architecture

```
 Android app (Kotlin)        Windows app (Electron)
   Room cache                   SQLite cache
        \                         /
         \---- HTTPS + JWT ------/
                     |
            Server (Node 20 + TS, Render)
              |                \
        PostgreSQL          Anthropic API
     (SQLite locally)     (key only on server)
```

- Both apps work **offline first**. They read and write their local cache. A sync runs on launch, every 5 minutes while open, after each change (debounced), and when the network comes back.
- Only the server talks to Claude. The apps never see the API key.

### Monorepo layout
```
/server    Node 20 + TypeScript + Express + Kysely (one query builder for SQLite and Postgres)
/android   Kotlin + Jetpack Compose, package com.tejesh.growup (separate from Morning Discipline)
/desktop   Electron + Vite + React + TypeScript + Tailwind + better-sqlite3
/shared    JSON: topics, starter vocabulary, default to-dos, SRS intervals, test vectors
PLAN.md  README.md  .gitignore (.env, node_modules, build folders)
```

---

## 2. Data model

Every synced table has: `id` (UUID), `user_id`, `updated_at` (ms since 1970, set by the device that made the change), `deleted` (0/1), `server_seq` (set by the server, see Sync).

| Table | Fields |
|---|---|
| `users` | id, email (unique), password_hash (bcrypt), token_version, settings (JSON: wake_time, unlock_time, require_todos_done, timezone, allowed_apps), created_at |
| `todo_items` | + date (`YYYY-MM-DD`, local day), kind (`water` / `german` / `vocab` / `custom`), title, done, done_at, sort_order |
| `vocabulary_items` | + german, english, example, stage (0–4), due_date, last_reviewed_at, source_conversation_id |
| `conversations` | + date, topic_id, exchange_count, ended, summary (JSON: new words, mistakes) |
| `messages` | + conversation_id, role (`user` / `assistant`), text, corrections (JSON) |
| `app_versions` | id, platform (`android` / `windows`), version, min_version, changelog, download_url, released_at (not synced; read-only for apps) |

Multi-user ready: every row has `user_id`. Registration is controlled by `ALLOW_REGISTRATION` in `.env`. I turn it off after your account exists.

### Default to-dos without duplicates
Each morning a device creates the 3 default tasks. Their IDs are made from `user + date + kind` (UUID v5). If phone and laptop both create them offline, they get the **same IDs**. So sync merges them. No duplicates.

---

## 3. Sync

- `POST /sync` body: `{ since: <last server_seq>, changes: [records] }`.
  Reply: `{ changes: [records changed since], cursor: <new server_seq> }`.
- `GET /sync?since=N` does the same with no upload.
- **Last write wins** on `updated_at`. Older incoming record → ignored. Newer → saved.
- The "since" cursor is a server counter (`server_seq`), not a clock. Reason: if the phone clock is wrong, a clock-based cursor can skip changes. The counter can not.
- Deletes are soft (`deleted = 1`) so they sync too.
- Tests: newer wins, older loses, equal time is stable, delete beats older edit, offline edits on two devices merge, cursor never skips.

---

## 4. Server endpoints

| Endpoint | What it does |
|---|---|
| `POST /auth/register` | email + password → JWT (only if registration is on) |
| `POST /auth/login` | email + password → JWT (valid 90 days; `token_version` lets me revoke all tokens) |
| `GET/POST /sync` | see section 3 |
| `POST /agent/start` | `{ local_date }` → opens today's session; Funke greets you |
| `POST /agent/message` | `{ local_date, text }` → agent reply + corrections + saved words |
| `POST /agent/end` | `{ local_date }` → Funke says goodbye and saves the session summary |
| `GET /app-version?platform=` | latest version, min version, changelog, download URL |
| `GET /health` | for Render |

Safety: rate limit on login; daily message cap on `/agent/message` (`AGENT_DAILY_LIMIT`, default 200) so a bug can not burn API money.

---

## 5. The German agent ("Funke")

- System prompt (in `/shared/agent-prompt.md`): German slightly above B2, short replies (1–3 sentences), about 3 new words per session, after each user turn a short correction block **in plain English**.
- Reply format from the server: `{ reply_de, corrections: [{wrong, right, why_en}], new_words: [...] }`.
- Tools (the server runs them in a loop until Claude answers):
  - `save_word(german, english, example)` → new `vocabulary_items` row, due tomorrow
  - `get_due_words()` → words with `due_date <= today` so the agent can reuse them in chat
  - `complete_german_task()` → ticks today's `german` to-do. **Server checks `exchange_count >= 8`.** If not, the tool says "not yet".
  - `end_session(summary)` → saves summary, marks conversation ended, then completes the German task (same rule)
- Topic rotates daily: `/shared/topics.json` (work, shopping, doctor appointment, Berlin life, travel, Behörde, housing, restaurant, small talk, news …). Topic = day number mod list length.
- Model: `CLAUDE_MODEL` in `.env`. Default `claude-sonnet-5-5` (good German, lower cost than Opus). System prompt is cached to cut cost.
- The German task also ticks **automatically** on the 8th exchange, even if Funke forgets to call the tool.
- If Claude declines a message, the server retries it on a fallback model (`fallbacks: "default"`). If that also declines, nothing is saved and the app shows a short note.
- The exact Claude history is kept on the server only (`conversations.api_history`) and is only ever appended to. The apps get the visible messages through sync.

---

## 6. Spaced repetition

- Intervals in `/shared/srs.json`: `[1, 3, 7, 14]` days.
- New word: stage 0, due tomorrow.
- "Knew it" → next stage, due in that many days. At the last stage it stays at 14 days.
- "Didn't know" → back to stage 0, due tomorrow.
- The vocab to-do ticks when no words are due today (or when the review of today's due words is finished).
- Same test vectors file (`/shared/test-vectors/srs.json`) is used by the TypeScript tests **and** the Kotlin tests. So both apps compute the same dates.

---

## 7. To-do rules

| Task | Ticks when |
|---|---|
| Drink a glass of water | you tick it |
| Ten-minute German conversation | agent session has ≥ 8 exchanges and ends (or you tick it by hand) |
| Review today's due vocabulary | all due words reviewed, or none due |
| Your own tasks | you tick them |

Tests cover each rule, plus "new day creates fresh defaults" and "custom tasks stay on their own day".

---

## 8. Android app

- Screens: Login, Home (today's list, checkbox + small tick animation), Conversation (chat, text-to-speech with Android `TextToSpeech` de-DE, voice input after milestone d), Vocabulary (flashcards), Settings, Onboarding, Lock screen.
- Room cache + WorkManager sync job. Retrofit + kotlinx.serialization. Token in encrypted storage.
- Emulator: the existing AVD `MorningTest`. It reaches the local server at `http://10.0.2.2:3000`.

### Morning lock (how it works — please check this part)
1. AlarmManager fires at **wake time** → lock turns on. It fires again at **unlock time** (default **07:00**) → lock turns off (unless "Require to-do list complete" is on and tasks are open).
2. A foreground service keeps running during the lock window. It shows a notification "Morning lock until 07:00".
3. The AccessibilityService only watches "which app came to the front". If that app is not allowed, the app opens a full-screen Lock screen: unlock time + today's to-do list + buttons to Home tasks and Emergency call.
4. Always allowed: this app, WhatsApp (`com.whatsapp`), the default phone dialer, emergency dialer, home screen (launcher), system UI, keyboard, Android Settings.
5. Allowing Settings means you can always turn the lock off. No tricks against that, as you asked.
6. Onboarding explains each permission first, then asks: Accessibility, Notifications, Battery optimization exemption, **and Alarms & reminders** (Android 14+ needs this for exact timing; I add it as a 4th screen).
7. Boot receiver re-books the alarms after a restart.
8. Default wake time: **05:00** (you only gave the unlock time; change it in Settings).

---

## 9. Windows desktop app

- Electron + Vite + React + TypeScript + Tailwind. Same screens (no lock, typed chat only).
- Local cache: better-sqlite3 in the main process. The React side talks to it through a small, safe preload bridge (no Node in the window).
- Tray icon: shows tasks left today (a small number badge icon, plus tooltip "3 tasks left").
- At unlock time: a Windows notification if tasks are still open.
- Token stored with Electron `safeStorage` (Windows encrypted storage).
- Installer: electron-builder NSIS `.exe` (the GermanTeach app already uses an installer flow, so you know the pattern).

---

## 10. Updates (both apps)

- On launch and once a day: `GET /app-version?platform=…`.
- If newer: banner with version, changelog, **Download** button (opens the URL in the browser). Nothing installs on its own.
- If below `min_version`: banner says "This version is too old to sync. Please update." Sync pauses. You still choose when.

---

## 11. Milestones (I stop after each one for you to test)

| # | What | Done when |
|---|---|---|
| a | Server skeleton, auth, sync for to-dos | tests pass; you can register/login and sync with `curl` |
| b | Android: login, to-do list, sync | app runs in emulator `MorningTest`, ticks sync to server |
| c | Agent chat on server + Android | you can chat; German task ticks after 8 exchanges |
| d | Vocabulary + spaced repetition | words saved by agent show as flashcards; dates follow 1/3/7/14 |
| e | Windows app, same features | installer `.exe`, tray count, unlock notification |
| f | Android morning lock | lock works in emulator from wake to unlock time |
| g | Update banners | banner shows when I add a newer row to `app_versions` |
| h | Deploy to Render + debug APK | server live; APK file you can copy to your phone |

After each one: run tests, commit with a clear message, update README.md in plain English.

---

## 12. Things you need to know / do

- **Anthropic API key**: you put it in `/server/.env` as `ANTHROPIC_API_KEY=…`. I never write it into code.
- **GitHub**: `gh` (GitHub CLI) is not installed. I will `git init` locally and commit. To push, you create an empty repo on github.com and give me the URL (or install `gh`).
- **Render cost** (decide at milestone h, I will ask again): the free web service sleeps after 15 minutes idle (first request then takes ~1 minute). The free Postgres database expires after a time limit. A paid Postgres is a few dollars a month. I will not add anything paid without your yes.
- **Python**: nothing needs Python so far. If a script needs it, I use a venv in `/scripts/.venv`.
- **OneDrive**: this folder is synced by OneDrive. `node_modules` and Gradle build folders can make OneDrive slow or lock files. If builds fail with "EPERM" or "file in use", pause OneDrive sync while building.
- Node: you have Node 20.18.0 active via nvm. Good. Android build uses JDK 21 at `C:\Users\tejes\AppData\Local\Programs\jdk21` (your default `java` is Java 8; the build scripts point at JDK 21).
