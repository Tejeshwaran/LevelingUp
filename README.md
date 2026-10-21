# Leveling Up

Leveling Up helps you win the morning.
Your phone stays locked from wake-up until you finish a short morning mission and it is at least 07:00.
The mission: scan a QR code, drink water, practise German, review words, and do one productive task.
Finished missions earn XP, levels and streaks.

No AI, no ads, no feeds, nothing to buy. German practice works offline.

The full plan is in [PLAN.md](PLAN.md).

## What works now (milestones a to h)

**Server**
- Runs on your laptop. You don't need to own a server: it is just a program on your PC.
- You can **create an account** and **log in**.
- **Sync** works for all the data: mission days, tasks, scenario progress, words, reviews, lock events.
- If two devices change the same thing, the **newest change wins**.
- **German scenarios** are JSON files in `shared/content/scenarios`. A **validator** checks them.
- On start-up the server publishes the scenarios as a **content pack** with a version number.

**Android app** (`com.example.levelingup`, a placeholder name)
- **Morning mission** screen: the 5 required tasks, your own optional tasks, progress, and the unlock rule.
- **Wake-up alarm**: rings at your wake time, also with the screen off and over the lock screen. It keeps ringing until the camera reads **your printed QR code**. No snooze. Then task 1 ticks.
- **Productive task**: pick job application, portfolio, project or freelance, then tick it when done.
- **Settings**: wake time, alarm days, earliest unlock time, "Test the alarm now", your QR code (share it to print it, or make a new one), sync, log out.
- **Permissions** screen: explains each permission before asking.
- After a phone restart the alarm is booked again. If it was ringing, it rings again.
- Works **offline**. Changes go to the server when the internet comes back.

**Morning lock** (Android)
- Starts at your wake time, on the days the alarm is on.
- Ends when **both** are true: the time is at least your earliest unlock time (default 07:00) **and** all 5 mission tasks are done.
- Ends at **midnight** at the latest. The next lock starts at the next wake time.
- While locked, these still open: **WhatsApp, the phone app, emergency calls, the clock, the camera, and Leveling Up**.
- Everything else gets covered by the lock page, including **Android Settings**, the home screen, the Play Store and the uninstall screen.
- The lock page shows the unlock rule, today's mission, **Open my mission**, **Emergency call**, and **Emergency exit**.
- **Emergency exit**: 1 per day. You type a German sentence by hand (pasting is off). It ends the lock for the rest of the day and stops the alarm if it rings. It is logged and synced. The Windows app shows it under Progress.
- During the lock, the app's alarm, unlock, QR and log-out settings are frozen.
- After a phone restart the lock comes back by itself.
- Everything is decided on the phone. No internet needed.

**If something ever goes wrong:** restart the phone in **Safe Mode** (hold the power-off button on your phone's screen, then tap "Safe mode"). Safe Mode turns off all downloaded apps, including this lock. Restart normally to leave Safe Mode.

**German practice: "Unterwegs"** (Android)
- The **Practice** tab lists **30 short dialogues** in 10 topics, for example job interview, doctor, Bürgeramt and bakery. 19 are level B2 and 11 are level C1.
- Filter by level (All, B2, C1). A **"Suggested for you"** card picks one you have not done yet. The topic changes every day.
- In a dialogue, the other person speaks German out loud (the phone's text-to-speech voice). Tap **Show English** to see the meaning. Tap the speaker to hear a line again.
- On your turn, pick 1 of 3 answers. Or tap the **mic** and say the answer in German.
- After each answer you see "Richtig!" or "Not quite.", the correct line, and a short English tip.
- At the end you see your score and the new words. The words go to your deck in the **Words** tab.
- Finishing **one** dialogue ticks the mission task **"German practice"**. The Mission screen has a **Practice now** button for it.
- All of this works **offline**. The dialogues are inside the app.

**For the voice and the mic:**
- The voice uses the phone's **Google text-to-speech** with German. If you hear nothing: phone Settings → search "Text-to-speech" → set **Speech Services by Google**, and install the **German** voice.
- The mic needs the **German offline speech pack**. If the app shows **Download German speech recognition**, tap it. Without it, just tap the answers.
- If the mic heard you wrong, tap **I said it right**. It counts as correct.

**Word review** (Android)
- The **Words** tab shows your deck: how many words are due today, and when each word comes back.
- A word comes back after **1 day**, then **3**, **7** and **14** days. After that, every 14 days. This is called spaced repetition: you see a word again just before you would forget it.
- **Start review** shows one card at a time: first the German word, then tap **Show the meaning** to see the English and an example. Then tap **Knew it** or **Missed it**.
- **Knew it**: the word moves one step further (3, 7, then 14 days). **Missed it**: the word comes back tomorrow.
- One review has at most **10 words**. If more are due, the rest wait. You can tap **Review more**.
- Finishing one review ticks mission task 4, **"Review due vocabulary"**. The Mission screen has a **Review now** button for it.
- On a day with **no words due** (for example your first day), task 4 ticks by itself. Otherwise you could never finish the mission.
- Every answer is saved at once. If you close the review early, you lose nothing, but task 4 is not ticked yet.
- Works offline. The review dates sync to the server. The Windows app uses the same rules, so both compute the same dates.

**Windows app** (`desktop/`)
- The same account and the same data as the phone. Log in with the same email and password.
- **Mission**: today's 5 tasks. You can tick water and the productive task, and add your own tasks. The QR scan needs the phone.
- **Practice**: the same 30 Unterwegs dialogues. Pick an answer with the mouse or the keys **1**, **2**, **3**. **Enter** goes on. Finishing one ticks "German practice".
- **Words**: your deck and the word review. **Space** shows the meaning. **1** (or ←) = Missed it, **2** (or →) = Knew it. Finishing a review ticks task 4.
- **Progress**: your level, XP and streaks, the last 7 mornings, emergency exits this week, scenarios done, words.
- **Settings**: account, sync, "Start with Windows", the German voice, log out.
- **Tray icon** (bottom right, near the clock): shows how many tasks are left, or a tick when the mission is done. Closing the window keeps the app there. Right-click the icon → **Quit** to close it fully.
- **No lock on the PC.**
- Works offline. Changes sync every 5 minutes, after each change, and with **Sync now**.
- Your login is stored encrypted with Windows' own protection.

**German voice on the PC:** the app reads German lines with a Windows voice. This PC has only English voices now. To add German: Windows Settings → Time & language → Speech → Manage voices → **Add voices** → **Deutsch (Deutschland)**. Then restart the app. Without it, everything works, just silently.

**Leveling up: XP, levels, streaks** (phone and PC)
- **10 XP** for each of the 5 mission tasks you tick, plus **50 XP** when all 5 are done. A full morning = **100 XP**.
- Your own tasks give no XP. Unticking a task takes its XP away again.
- **Levels**: level 1 → 2 costs 100 XP, 2 → 3 costs 200 XP, 3 → 4 costs 300 XP, and so on. At first that is about one level per full morning, later slower.
- **Streak**: days in a row with a complete mission. Today counts once your mission is complete. Until then, yesterday's streak still shows.
- **Best streak**: your longest streak ever. So one missed day doesn't erase what you did.
- Every calendar day counts for the streak, also days when the alarm is off.
- The phone shows it on the Mission screen. The PC shows it on Mission and Progress, and the tray icon tooltip shows the streak.
- XP is counted from the ticked tasks themselves. So the phone and the PC always show the same numbers once they have synced.
- No coins, no shop, no leaderboards.

**Update banners** (phone and PC)
- **New app version**: a banner with the version, what changed, **Download** and **Later**. Download opens your browser; nothing installs by itself.
- **New scenarios**: "New scenarios available" on the Practice screen. **Download** gets them and uses them right away.
- The apps ask the server on start and once a day. How to publish: see "Publish updates" below.

**Live setup** (milestone i): `render.yaml` runs the server on Render's free plan with a free Neon database. The phone's release APK and the installed Windows app use the live address in `shared/server.json`. See "Put the server online" and "Install on your phone" below.

## Folders

| Folder | What is inside |
|---|---|
| `server/` | The server (Node 20 + TypeScript) |
| `shared/` | Data all apps use: mission, rules, scenarios, test vectors |
| `android/` | Android app (Kotlin) |
| `desktop/` | Windows app (Electron + React) |

## Start the server the easy way

Double-click **`start-server.bat`** in the main folder.
- The first time, it installs what the server needs and makes `server/.env` with a random secret.
- Keep its window open while you use the app. Close the window to stop the server.

## Run the Android app in the emulator

1. Start the server first (see above).
2. Double-click `android\run.bat`. It starts the emulator, builds the app, installs it, and opens it.
3. Tap **New here? Create an account**.
4. Tap **Fix** on the red card, and allow each permission.

**Try the alarm in the emulator** (the emulator's camera can't see a real QR code):
- Settings → **Test the alarm now**. The alarm page opens and rings.
- Tap **Simulate scan (debug only)**. The alarm stops and task 1 ticks.
- Or Settings → **Ring in 1 minute (debug only)**, then turn the emulator screen off and wait.

**Try the lock in the emulator:**
- Allow every permission on the permissions screen. For **Accessibility**: in the list, open "Downloaded apps" → "Leveling Up morning lock" → turn it on → Allow.
- Untick a task (for example water), so the mission is not done.
- Settings → **Start the lock now (debug only)**.
- Open another app, for example Settings or Chrome: the lock page covers it. The phone, clock and camera apps still open.
- To end it: finish the mission, or use the **Emergency exit**. Settings → **Stop test lock** also ends a test lock.

**Try the word review in the emulator:**
- Finish one scenario in the Practice tab. Its words go to your deck, due tomorrow.
- So you don't have to wait a day: Settings → **Make all words due now (debug only)**. Task 4 unticks.
- Mission → **Review now**, or the Words tab → **Start review**. Answer every card. Task 4 ticks.

The debug buttons ("Simulate scan", "Ring in 1 minute", "Start the lock now", "Make all words due now", long-press to tick any task) exist only in test builds. The APK you put on your phone later won't have them.

**On your real phone:**
- Settings → Your QR code → **Share to print**. Print it, stick it in the kitchen, then use "Test the alarm now".
- Accessibility for an app you install yourself may say **"Restricted setting"**. Then open the phone's Settings → Apps → Leveling Up → ⋮ (top right) → **Allow restricted settings**, and turn it on again.

## Put the server online (Render + Neon, both free)

You do this once. The server then runs on the internet, so the phone works anywhere.

1. **Code on GitHub.** The code is in your private GitHub repository. Render reads it from there.
2. **Database (Neon).** On neon.tech: make a free account → **New project** → region **AWS Europe Central (Frankfurt)**. Then **Connect** → copy the **connection string** (it starts with `postgresql://`). It is a password: don't share it, don't put it in any file in this project.
3. **Server (Render).** On render.com: make a free account and connect your GitHub → **New** → **Blueprint** → choose this repository. Render reads `render.yaml`.
   - When it asks for **DATABASE_URL**, paste the Neon connection string.
   - Render makes **JWT_SECRET** by itself.
   - Click **Apply**. The first build takes a few minutes.
4. **Check it.** Open `https://levelingup-server-iuqf.onrender.com/health` in a browser. It must say `{"ok":true}`.
5. **Your account.** Create your account once, in the phone or the PC app (step "Install on your phone" below).
6. **Close sign-ups.** In Render → your service → **Environment** → set `ALLOW_REGISTRATION` to `false` → **Save**. Now nobody else can sign up.

Good to know:
- The free server **sleeps** after 15 minutes without use. The first request then takes up to a minute. The phone never waits for it: alarm, lock and mission work offline and sync later.
- Every push to GitHub makes Render update the server by itself (`autoDeploy`).
- If the address Render gives you differs from `shared/server.json`, change it there and build the APK and the installer again.

## Install on your phone

1. Build the APK (needs Java 21). In a Command Prompt:

   ```bash
   cd android
   set JAVA_HOME=C:\Users\tejes\AppData\Local\Programs\jdk21
   gradlew.bat assembleRelease
   ```

   The file is `android\app\build\outputs\apk\release\app-release.apk`. This version has no debug buttons and talks to the live server.
2. Copy the APK to your phone. Easiest: the built files are also copied to the `release` folder of this project (`release\LevelingUp.apk`). That folder is in your OneDrive, so open the **OneDrive app** on the phone, find `PROJECTS\GrowUp\release\LevelingUp.apk`, and tap it. (A USB cable or Google Drive work too. The `release` folder is never uploaded to GitHub.)
3. On the phone, open the file. Android asks to **allow installing from this source**: allow it for that app (Files or Drive), then tap **Install**. Google Play Protect may warn about an unknown app: tap **More details** → **Install anyway**.
4. Open Leveling Up, **create your account** (or log in), then tap **Fix** on the red card and allow each permission (see "On your real phone" above for Accessibility).
5. Settings → Your QR code → **Share to print**. Print it and stick it where you have to walk to.

**The signing key:** Android only installs updates signed with the same key. Yours is in `C:\Users\tejes\.levelingup\` (`levelingup-release.jks` and `keystore.properties`). It is not in the project and not on GitHub. **Back up that folder** (for example on a USB stick). If it is lost, you can still install a new APK, but only after uninstalling the old one.

## Install the Windows app

1. The installed app talks to the live server (address in `shared/server.json`). To use the server on this PC instead, type `http://localhost:3000` as the server address when you log in.
2. Run `desktop\release\Leveling Up Setup 0.1.0.exe`.
3. Windows may say **"Windows protected your PC"**, because the installer is not signed (signing costs money). Click **More info** → **Run anyway**.
4. Log in with the same email and password as on the phone.

To build the installer again after a change (needs Node 20):

```bash
cd desktop
npm install
npm run dist
```

The new installer lands in `desktop\release`. To try changes without installing, use `npm run dev` in the `desktop` folder.

## Run the server by hand (optional)

You need Node 20. Check it:

```bash
node -v
```

It must say `v20.something`. If not, run `nvm use 20`.

First time only:

```bash
cd server
npm install
```

Then make your settings file. Copy `server/.env.example` to `server/.env`.
Put a long random text after `JWT_SECRET=`. This command makes one:

```bash
node -e "console.log(require('crypto').randomBytes(48).toString('base64url'))"
```

Start the server:

```bash
npm run dev
```

It says `Leveling Up server on http://localhost:3000` and `Published content pack v1`.
Your data is saved in `server/levelingup.sqlite`.

## Run the tests

Server:

```bash
cd server
npm test
```

Android (needs Java 21). In a Command Prompt:

```bash
cd android
set JAVA_HOME=C:\Users\tejes\AppData\Local\Programs\jdk21
gradlew.bat testDebugUnitTest
```

Windows app:

```bash
cd desktop
npm test
```

All three check the same shared test files in `shared/test-vectors`, so the server, the phone and the PC follow the same rules.

The server tests use SQLite. To run them on a real Postgres too (like on Render), point them at an **empty throwaway** database: it gets wiped for every test. Never use your Neon database for this.

```bash
cd server
set TEST_DATABASE_URL=postgres://user:password@localhost:5432/throwaway
npm run test:pg
```

## Check the German scenarios

```bash
cd server
npm run validate-content
```

It lists every problem with the file name, or says all scenarios are valid.
It also counts the levels and says how many are still marked `draft`.

All 30 scenarios are **drafts**. Please read them. When one is good, change its `"status"` to `"reviewed"`.

`shared/content/scenario.schema.json` describes the file format. Code editors such as VS Code can use it to check a file while you type.

**After you change scenarios** (or the rules in `server/src/content/scenario.ts`), run:

```bash
npm run validate-content -- --write
```

It checks the files and writes two helper files: the schema, and `shared/content/builtin-pack.json` (a fingerprint of the scenarios built into the apps). The tests remind you if you forget.

To publish changed scenarios without restarting the server:

```bash
npm run publish-content
```

The apps then show **"New scenarios available"** (see "Publish updates" below).

## Publish updates

**New scenarios:** change the files, run `npm run validate-content -- --write`, then `npm run publish-content` (or restart the server: it publishes changed scenarios by itself). The phone (Practice tab) and the PC (Practice) show **"New scenarios available"**. Tap **Download**. A scenario you are in keeps its old copy until you finish it. Your progress stays.

**New app version:** put the new APK or installer somewhere you can download it with an `https://` link (for example a GitHub release, which is free). Then tell the server:

```bash
cd server
npm run publish-version -- --platform android --version 0.2.0 --url https://example.com/LevelingUp.apk --changelog "What changed"
```

Use `--platform windows` for the PC. Add `--min 0.2.0` if older versions must update; their banner then says "Please update" and has no "Later".
- The apps check on start and once a day. The PC also has **Settings → Check for updates**.
- The banner shows the version, what changed, **Download** (opens your browser) and **Later**.
- Nothing installs by itself. Bump `versionName` in `android/app/build.gradle.kts` or `version` in `desktop/package.json` before you build the new version.

## Try it by hand

Create your account (use your own email and password):

```bash
curl -X POST http://localhost:3000/auth/register -H "Content-Type: application/json" -d "{\"email\":\"you@example.com\",\"password\":\"your-password\"}"
```

You get back a `token`. Copy it. Then ask for your data:

```bash
curl http://localhost:3000/sync?since=0 -H "Authorization: Bearer PASTE_TOKEN_HERE"
```

See the newest content pack (no login needed):

```bash
curl http://localhost:3000/content/latest
```

After you made your account, set `ALLOW_REGISTRATION=false` in `server/.env`. Then nobody else can sign up.

## How sync works (short)

- Every record has an ID, a "last changed" time, and a "deleted" flag.
- A device sends its changes and the number it got last time (`since`).
- The server keeps the newest version of each record. It sends back everything new since that number, plus a new number (`cursor`).
- Deleting only marks a record as deleted. So the delete reaches the other device too.
- The mission day, its 5 tasks and words get fixed IDs. They are made from your user, the day, and the task or word. So two devices that work offline still create the same records.
- New mission tasks get the oldest possible "last changed" time. So a device that makes the list late can never undo a tick from the other device.

## Scenario files (short)

Each file in `shared/content/scenarios` is one dialogue:
- `id`, `status` (`draft` or `reviewed`), `topic`, `title`, `level` (`B2` or `C1`), `goal_en`, `partner`
- `vocabulary`: 5 to 8 words, each with German, English and an example sentence
- `turns`: 8 to 12. A `partner` turn is a line from the other person. A `user` turn has the `correct` answer, 2 `wrong` answers and a short English `note_en`.

The list of topics is in `shared/content/topics.json`.

## Safety

- Secrets live only in `server/.env`. Git ignores this file.
- Passwords are stored as bcrypt hashes, never as plain text.
- Login tokens last 90 days.
- The Windows app stores its login token encrypted with Windows' own protection (DPAPI). Its screens can't reach files or the internet; only the app's main part can.
