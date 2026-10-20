# PLAN — Leveling Up

Status: **approved 2026-10-18.** Replaces the GrowUp plan (GrowUp milestones a–c stay in git history).

Leveling Up is a morning discipline app. The phone stays locked from wake-up until the morning mission is done and it is at least 07:00. No AI, no ads, no feeds, nothing to buy.

---

## 0. What I reuse

### From this repo (GrowUp milestones a–c)
| Reused | Changes |
|---|---|
| Server: Express + Kysely (SQLite locally, Postgres on Render), register/login with bcrypt + JWT, rate limit | none |
| Sync engine: UUIDs, `updated_at`, `deleted`, last write wins, `server_seq` cursor, paging, far-future clock guard | runs over the new tables |
| Fixed IDs from UUID v5 (so phone and PC create the same record offline) + shared test vectors | used for mission days, tasks, words, XP |
| Android: Gradle setup, Hilt, Room cache, encrypted token, offline-first sync (WorkManager), login screen, tick animation, Settings | package becomes `com.example.levelingup` |
| Android: German text-to-speech helper (`GermanVoice`) | used by the scenario player |
| `/shared` JSON + test vectors read by server and app tests | more files |

**Removed:** the Claude agent (server `agent/` folder, `/agent/*` routes, `@anthropic-ai/sdk`, `ANTHROPIC_*` settings), the Talk tab, the conversations/messages tables, `shared/agent-prompt.md`, `shared/topics.json`.

### From `PROJECTS/MorningRoutine` (Android)
| Reused | For |
|---|---|
| `FocusAccessibilityService` (narrow: one event type, reads no screen content) | detecting the app in front |
| `FocusMonitorService` foreground-service pattern | keeping the lock alive |
| `BootCompletedReceiver`, `SessionScheduler` (AlarmManager) | restart after reboot, exact alarm times |
| `QrScannerScreen` / `QrScannerViewModel` (CameraX + ML Kit, on-device, free) | scanning the wake-up QR code |
| `QrBitmapFactory` + `QrSetupScreen` | making a QR code you can print |
| `OnboardingScreen` / `PermissionsScreen` / `PermissionChecker` | explaining each permission before asking |

### From `PROJECTS/GermanTeach` (old Unterwegs)
| Reused | For |
|---|---|
| Dialogue idea of `content/challenge/scenes` (partner line / my line, German + English) | the scenario format below |
| `lib/speechMatch.ts` (forgiving word-by-word match: case, ß/ss, punctuation, numbers as words) | ported to Kotlin to check spoken answers |
| `lib/speech.ts` (picks the best German system voice) | text-to-speech in the Windows app |
| `design/tokens.css` (dusk colours, fonts, motion timings) | both apps' look |

The old grammar lessons are not reused: you asked for real-life dialogues.

---

## 1. Architecture

```
 Android (Kotlin, Compose)           Windows (Electron, React)
 alarm · lock · mission · player     mission · player · words · XP
 Room cache = the truth offline      SQLite cache
            \                          /
             \---- HTTPS + JWT -------/
                        |
             Server (Node 20 + TS, Render free)
             auth · sync · content packs · versions
                        |
                    PostgreSQL
```

- **The phone never waits for the server.** Alarm, lock, QR, mission and scenarios all run from the phone's own database and its cached content.
- Sync runs on launch, after changes, every 5 minutes while open, and every 15 minutes in the background.
- Monorepo: `/server`, `/android`, `/desktop`, `/shared`. The folder stays named `GrowUp` (rename it any time).

---

## 2. Data model

Every synced table has `id` (UUID), `user_id`, `updated_at` (ms), `deleted`, `server_seq`.
Multi-user ready: every row has `user_id`. Sign-up is on/off with `ALLOW_REGISTRATION`.

| Table | Fields | ID |
|---|---|---|
| `users` | email, password_hash, token_version, settings (JSON, see §4) | random |
| `mission_days` | date, productive_kind (`job_application` / `portfolio` / `project` / `freelance` / null), completed_at | v5(user, date) |
| `task_completions` | date, kind (`qr` / `water` / `german` / `vocab` / `productive` / `custom`), title, required, done, done_at, sort_order | fixed tasks: v5(user, date, kind); custom: random |
| `scenario_progress` | scenario_id, pack_version, date, started_at, finished_at, correct, total | random |
| `vocabulary_items` | german, english, example, stage (0–3), due_date, last_reviewed_at, source_scenario_id | v5(user, normalized German) → no duplicates across devices |
| `review_logs` | vocab_id, reviewed_at, correct (append-only) | random |
| `lock_events` | date, type (`lock_on` / `alarm_stopped` / `unlocked` / `emergency_exit`), at, detail | random |
| `xp_events` | date, reason, xp | v5(user, date, reason). **Not used since milestone g:** XP is counted from the ticked tasks instead, so devices can never disagree. Kept for later bonuses. |
| `app_versions` | platform, version, min_version, changelog, download_url, released_at | server only |
| `content_packs` | version, created_at, sha256, scenarios (JSON) | server only |

New default tasks get the oldest timestamp (1 ms after 1970), so a device that makes the day's list late never undoes a tick from the other device. (Already built and tested.)

---

## 3. Morning mission

| # | Task | Ticks | Required |
|---|---|---|---|
| 1 | Scan the wake-up QR code | automatic (scan) | yes |
| 2 | Drink a glass of water | manual | yes |
| 3 | German practice: one Unterwegs scenario | automatic (scenario finished) | yes |
| 4 | Review due vocabulary | automatic (review finished) | yes |
| 5 | One productive task: pick job application / portfolio / project / freelance | manual, after picking | yes |
| 6+ | Your own tasks | manual | no, never block unlock |

**Mission complete = tasks 1–5 ticked.**

My defaults (tell me if you want different):
- **Task 4 when no words are due** (for example on day 1): it ticks itself. Otherwise the mission could be impossible.
- **Task 1 without the alarm** (for example, alarm off that day): you can scan the QR code from the mission screen.
- **Task 4 with more than 10 due words:** one session of 10 ticks the task. The rest stay due.
- The PC can tick tasks 2–6 too. Only the phone can do task 1 (camera).

---

## 4. Alarm and QR (Android)

- Settings: wake time (default **06:00**), days it rings, minimum unlock time (default **07:00**), the expected QR value, alarm sound.
- Settings also makes a QR code to print (reused `QrSetupScreen`). You stick it away from the bed.
- `AlarmManager.setAlarmClock` for exact timing. Because the app is sideloaded (no Play Store), it can use `USE_EXACT_ALARM`, so no extra permission screen.
- At wake time: a full-screen alarm screen and the alarm sound (alarm volume channel). It rings until the camera sees the expected QR value. Then task 1 ticks.
- No snooze button.
- The expected QR value can't be changed while the alarm rings or the lock is on.
- Emulator testing: **debug builds only** get a "Simulate scan" button. Release builds don't have it.

---

## 5. Lock rules (Android) — please check this section carefully

**Starts:** at wake time, on the days the alarm is on (the lock follows the alarm settings).
**Ends:** only when BOTH are true:
1. the time is at least the minimum unlock time (default 07:00), **and**
2. the morning mission is complete (tasks 1–5).

**While locked, these can open:** WhatsApp (`com.whatsapp`), the default phone app, emergency calls, the clock/alarm app, the camera app, Leveling Up.
**Everything else**, including **Settings**, the Play Store and the uninstall screen, shows the full-screen lock screen: the unlock time, the mission list, and buttons for Mission, Emergency call and Emergency exit.

**Things the phone needs to keep working.** These are not "apps" you open, but blocking them would break the phone, so the lock ignores them:
- the notification shade and power menu (System UI)
- the keyboard
- the incoming-call screen
- Android's own "Allow camera?" permission dialog, which the QR scan needs
- the home screen: pressing Home just shows the lock screen again

**Emergency exit:**
- 1 per day (setting, default 1).
- You type a German sentence shown from an offline list (`/shared/content/emergency-sentences.json`). Pasting is turned off. Spaces and capital letters must match.
- Every use is saved as a `lock_event` and shows in the Windows app ("Emergency exits this week").

**Added while building (milestone c), to keep the rules from being bypassed:**
- While the lock is on, the app's alarm, unlock time, QR code and log-out settings are frozen.

**Decided with you (2026-10-18):**
- **Mission never finished:** each day's lock ends at **midnight** at the latest. The next lock starts at the next wake time.
- **Emergency exit:** ends the lock **for the rest of the day** and stops the alarm if it is ringing.

**Honest limits (Android allows these; I can't block them):**
- Restarting in **Safe Mode** turns off all downloaded apps' services, including this lock. It is your real escape if the app ever has a bug.
- A computer with ADB can always turn it off.
- That's fine for a self-discipline tool, and it means you can never be truly locked out.

**How it works:**
- An AccessibilityService sees which app comes to the front (reused; it reads no screen content).
- A foreground service keeps the lock alive and shows "Locked until 07:00 + mission".
- A boot receiver restarts the lock and the alarm after a reboot.
- All decisions use the phone's clock and database. No network needed.
- Onboarding explains each permission before asking: Accessibility, notifications, full-screen alarm (Android 14+), battery optimization exemption, camera.

---

## 6. Unterwegs scenarios (offline German practice)

Files: `/shared/content/scenarios/<id>.json`, one scenario per file.

```json
{
  "id": "bewerbung-01",
  "status": "draft",
  "topic": "bewerbungsgespraech",
  "title": "Erzählen Sie etwas über sich",
  "level": "B2",
  "goal_en": "Introduce yourself and your data experience in a job interview.",
  "partner": { "name": "Frau Keller", "role": "Personalerin" },
  "vocabulary": [
    { "de": "die Berufserfahrung", "en": "work experience", "example": "Ich habe drei Jahre Berufserfahrung in der Datenanalyse." }
  ],
  "turns": [
    { "type": "partner", "de": "Erzählen Sie doch mal etwas über sich.", "en": "Tell me a bit about yourself." },
    {
      "type": "user",
      "correct": "Gern. Ich bin Datenanalyst und habe drei Jahre Berufserfahrung.",
      "wrong": ["Gern. Ich bin Datenanalyst und habe drei Jahre Berufserfahrungen gemacht.", "Gern. Ich arbeite seit drei Jahren als Daten."],
      "note_en": "\"Berufserfahrung\" is usually singular, and you \"have\" it; you don't \"make\" it."
    }
  ]
}
```

- **Topics (10):** Bewerbungsgespräch, Telefonat mit einer Personalerin, Arzttermin, Bürgeramt, Wohnungsbesichtigung, Supermarkt, Bäckerei, Smalltalk im Büro, Beschwerde im Restaurant, Handwerker bestellen.
- **30 drafts:** 3 per topic, a mix of B2 and C1. Each has 8–12 turns and 5–8 words. All marked `"status": "draft"` for your review. Interview and recruiter scenarios use data-role examples.
- **Validator** (`npm run validate-content` in `/server`, Node, no Python needed). It checks the schema, unique ids, 8–12 turns, 5–8 words, 1 correct + exactly 2 different wrong options, no empty notes, a known topic and level, and the file name = id. It runs in the tests too.
- **Player:**
  - Partner lines are shown and read aloud (German text-to-speech).
  - User turns show 3 options in a shuffled order.
  - On Android you can also tap the mic and say the answer. On-device speech recognition checks it with the matcher ported from Unterwegs. If it says "no match", you can tap "I said it right".
  - After each answer: the correct line and the English note.
  - When all turns are done: task 3 ticks and the scenario's words go into your deck.
  - It suggests scenarios you haven't done yet, at your chosen level.

---

## 7. Vocabulary and spaced repetition

- Words from finished scenarios join your deck, due the next day.
- Intervals in `/shared/rules.json`: **1, 3, 7, 14 days**.
- Correct → next interval (stays at 14 at the end). Miss → back to 1 day.
- A review session has at most **10 words**.
- Flashcard: German side → tap to flip → English + example → "Knew it" / "Missed it".
- Same test vectors for the TypeScript and Kotlin code, so both apps compute the same dates.

---

## 8. Leveling up (XP, levels, streaks)

Numbers in `/shared/rules.json`, the same on both apps:
- **10 XP** per required task, **+50 XP** bonus for a complete mission → 100 XP for a full morning.
- Unticking a task removes its XP.
- **Level curve:** going from level L to L+1 costs 100 × L XP (1→2: 100, 2→3: 200, …). That's about one level per full morning at first, then slower.
- **Streak:** days in a row with a complete mission. Today counts once it's complete; until then, the streak from yesterday still shows.
- **Best streak** is shown too, so one missed day doesn't erase your progress.
- Not included: coins, loot, shop, leaderboards.

---

## 9. Content packs and updates

- `npm run publish-content` (server) validates all scenario files and stores them as a new **content pack** with the next version number.
- `GET /content/latest?have=N` returns the newest pack, or "up to date".
- Both apps **ship with the current pack built in**, so they work offline from the first launch.
- When a newer pack exists, a banner says "New scenarios available". Tapping it downloads the pack.
- The new pack is used only when no scenario is open. A scenario you are in keeps its own copy until you finish it.
- `GET /app-version?platform=android|windows` on launch and once a day. If newer, a banner shows the version + changelog + a Download button. Nothing installs by itself.

---

## 10. Server endpoints

| Endpoint | What |
|---|---|
| `POST /auth/register`, `POST /auth/login` | email + password → JWT (90 days) |
| `GET /sync?since=N`, `POST /sync` | push/pull all synced tables (§2) |
| `GET /content/latest?have=N` | newest content pack |
| `GET /app-version?platform=` | latest version, min version, changelog, download URL |
| `GET /health` | for Render |

---

## 11. Windows app

- Electron + Vite + React + TypeScript + Tailwind, local SQLite cache (better-sqlite3), token in Windows encrypted storage.
- Screens: Login, Mission, Scenarios (multiple choice; partner lines read aloud with Windows German voices), Vocabulary review, Progress (XP, level, streaks, emergency exits this week), Settings.
- Tray icon shows how many required tasks are left.
- No lock on the PC.
- Installer: `.exe` built with electron-builder.

---

## 12. Tests

| Area | Where |
|---|---|
| Sync (existing 20+ tests, adapted to new tables) | server |
| Lock release logic (time × mission × midnight × emergency exit) | Android, pure Kotlin |
| Mission completion (required vs custom, auto-ticks, no due words) | server + Android + desktop via shared vectors |
| Emergency exit limit (1/day, resets next day, typed sentence check) | Android |
| Spaced repetition intervals | shared vectors → TS + Kotlin |
| XP, levels, streaks, best streak | shared vectors → TS + Kotlin |
| Scenario validator (good file passes, each kind of bad file fails) | server |
| Offline: mission + lock + scenario + review work with the server unreachable; changes sync later | Android + desktop |
| Speech matcher (ported cases from Unterwegs) | Android |

---

## 13. Milestones (I stop after each one for you to test)

| # | What | Done when |
|---|---|---|
| a | Server: remove agent, new tables, auth, sync, mission data, content endpoint | tests pass; curl shows a mission day and a content pack |
| b | Android: rename, mission screen, QR alarm, sync, emulator | alarm rings in the emulator, "Simulate scan" stops it, task 1 ticks, syncs |
| c | Android lock: allowlist, Settings blocked, emergency exit, boot restart | lock screen appears over blocked apps; unlock rules work; survives reboot |
| d | Scenario schema, validator, 30 drafts, Android player + TTS + speech check | validator passes; finishing a scenario ticks task 3 |
| e | Vocabulary + spaced repetition (Android) | words from scenarios review on 1/3/7/14 days; task 4 ticks |
| f | Windows app (mission, scenarios, review, tray) | installer runs; same data as the phone |
| g | XP, levels, streaks (both apps) | numbers match on phone and PC |
| h | Update banners (app + content) | banners show when I publish a newer version or pack |
| i | Deploy to Render + debug APK | server live; APK to sideload |

After each: run the tests, commit with a clear message, update README.md in plain English.

---

## 14. Things you need to know / decide

- Wake-time default is 06:00 (change it in Settings).
- **Free only:** Render's free web service sleeps after 15 minutes (the phone doesn't care: it never waits). For the database, Render's free Postgres expires after a while. I'd use Neon's free Postgres instead, which doesn't expire. I'll ask again at milestone i.
- **Speech check on Android:** your phone needs the German offline speech pack (Android settings → speech recognition languages). If it is missing, the mic button hides; tapping options always works.
- **Your local test database will be reset** in milestone a (new tables). You register again; it takes 10 seconds.
- **Package name:** `com.example.levelingup` until you give me a real one.
- **GitHub:** `gh` isn't installed. Create an empty repo on github.com and send me the URL when you want to push.
- **Play Store:** not prepared, as asked. The APK is for sideloading only.
