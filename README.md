# GrowUp

GrowUp helps you start the day well.
It gives you a short morning to-do list and a daily German conversation with an AI helper.
It runs on your Android phone and your Windows laptop. Both show the same data.

The full plan is in [PLAN.md](PLAN.md).

## What works now (milestones a, b and c)

- The **server** runs on your laptop.
- You can **create an account** and **log in**.
- You can **sync to-dos**: send changes, get changes back.
- If two devices change the same to-do, the **newest change wins**.
- The **Android app** runs in the emulator. It has Login, Today's to-do list, Talk, and Settings.
- Tick a task: the circle pops and the text gets a line through it.
- Add your own tasks. Delete your own tasks (the 3 morning tasks always stay).
- The app works **offline**. Changes go to the server when the internet comes back.
- **Talk with Funke**, the German conversation partner:
  - Each day has a new topic (small talk, doctor, Berlin life, …).
  - Funke answers in German, short, a bit above B2.
  - Under each answer you see **Feedback** in English: what you wrote, the better German, and why.
  - New words are shown in **bold** and saved for review later.
  - Tap the speaker icon to hear the German answer.
  - After **8 exchanges** the German task on your list ticks by itself.
  - Tap **End** to finish. You see a short summary: new words and main mistakes.

Not built yet: flashcards (milestone d), the desktop app, the lock, update banners, voice input.

## Turn on the German agent

The agent needs an Anthropic API key. It costs a little money per message.

1. Get a key at https://console.anthropic.com (API Keys).
2. Open `server/.env`.
3. Put the key after `ANTHROPIC_API_KEY=`. Save.
4. Restart the server (`Ctrl+C`, then `npm run dev`). It says `German agent on`.

The key stays on the server. The apps never see it.
`AGENT_DAILY_LIMIT` (default 200) caps how many messages one user can send per day.

## Folders

| Folder | What is inside |
|---|---|
| `server/` | The server (Node 20 + TypeScript) |
| `shared/` | Data both apps use (JSON files) |
| `android/` | Android app (milestone b) |
| `desktop/` | Windows app (milestone e) |

## Run the server on your laptop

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

It says `GrowUp server on http://localhost:3000`.
Your data is saved in `server/growup.sqlite`.

## Run the Android app in the emulator

1. Start the server first (see above). Keep its window open.
2. Double-click `android\run.bat`.
   It starts the emulator `MorningTest`, builds the app, installs it, and opens it.
   The first build takes a few minutes.
3. In the app, tap **New here? Create an account**. Use your own email and password.

The emulator reaches your laptop's server at `http://10.0.2.2:3000`. That address means "the PC" inside the emulator.

To try offline: in the emulator, turn on airplane mode, tick a task, turn airplane mode off. Wait a few seconds. Open Settings: it says "Everything is on the server."

You can also open the `android` folder in Android Studio and press the green Run button.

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

## Try it by hand

Create your account (use your own email and password):

```bash
curl -X POST http://localhost:3000/auth/register -H "Content-Type: application/json" -d "{\"email\":\"you@example.com\",\"password\":\"your-password\"}"
```

You get back a `token`. Copy it. Then ask for your to-dos:

```bash
curl http://localhost:3000/sync?since=0 -H "Authorization: Bearer PASTE_TOKEN_HERE"
```

After you made your account, set `ALLOW_REGISTRATION=false` in `server/.env`. Then nobody else can sign up.

## How sync works (short)

- Every to-do has an ID, a "last changed" time, and a "deleted" flag.
- A device sends its changes and the number it got last time (`since`).
- The server keeps the newest version of each to-do. It sends back everything new since that number, plus a new number (`cursor`).
- Deleting only marks a to-do as deleted. So the delete reaches the other device too.
- The 3 morning to-dos get fixed IDs made from your user, the day, and the task type. So if phone and laptop both make today's list offline, they still match.
- New morning to-dos get the oldest possible "last changed" time. So a device that makes the list late can never undo a tick from the other device.
- The phone syncs: when you open the app, a few seconds after each change, every 5 minutes while open, and every 15 minutes in the background.

## Safety

- Secrets live only in `server/.env`. Git ignores this file.
- Passwords are stored as bcrypt hashes, never as plain text.
- Login tokens last 90 days. On the phone, the token is encrypted with a key in the Android Keystore.
- Release builds of the app only use HTTPS. Only debug builds may use plain HTTP to the laptop.
