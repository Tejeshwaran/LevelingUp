# Leveling Up

Leveling Up helps you win the morning.
Your phone stays locked from wake-up until you finish a short morning mission and it is at least 07:00.
The mission: scan a QR code, drink water, practise German, review words, and do one productive task.
Finished missions earn XP, levels and streaks.

No AI, no ads, no feeds, nothing to buy. German practice works offline.

The full plan is in [PLAN.md](PLAN.md).

## What works now (milestone a)

- The **server** runs on your laptop.
- You can **create an account** and **log in**.
- **Sync** works for all the data: mission days, tasks, scenario progress, words, reviews, lock events, XP.
- If two devices change the same thing, the **newest change wins**.
- The phone and the PC make **the same mission ids** for the same day, so their offline copies merge.
- **German scenarios** are JSON files in `shared/content/scenarios`. A **validator** checks them.
- On start-up the server publishes the scenarios as a **content pack** with a version number.

Not built yet: the new Android app (the `android` folder still has the old GrowUp app and does not work with this server), the lock, the 30 scenarios, the Windows app, XP, update banners.

## Folders

| Folder | What is inside |
|---|---|
| `server/` | The server (Node 20 + TypeScript) |
| `shared/` | Data all apps use: mission, rules, scenarios, test vectors |
| `android/` | Android app (rebuilt in milestone b) |
| `desktop/` | Windows app (milestone f) |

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

It says `Leveling Up server on http://localhost:3000` and `Published content pack v1`.
Your data is saved in `server/levelingup.sqlite`.

## Run the tests

```bash
cd server
npm test
```

## Check the German scenarios

```bash
cd server
npm run validate-content
```

It lists every problem with the file name, or says all scenarios are valid.
To publish changed scenarios without restarting the server:

```bash
npm run publish-content
```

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
- The mission day, its 5 tasks, XP and words get fixed IDs. They are made from your user, the day, and the task, reason or word. So two devices that work offline still create the same records.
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
