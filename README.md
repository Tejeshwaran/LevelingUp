# GrowUp

GrowUp helps you start the day well.
It gives you a short morning to-do list and a daily German conversation with an AI helper.
It runs on your Android phone and your Windows laptop. Both show the same data.

The full plan is in [PLAN.md](PLAN.md).

## What works now (milestone a)

- The **server** runs on your laptop.
- You can **create an account** and **log in**.
- You can **sync to-dos**: send changes, get changes back.
- If two devices change the same to-do, the **newest change wins**.

Not built yet: the Android app, the desktop app, the German agent, vocabulary, the lock, update banners.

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

## Run the tests

```bash
cd server
npm test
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

## Safety

- Secrets live only in `server/.env`. Git ignores this file.
- Passwords are stored as bcrypt hashes, never as plain text.
- Login tokens last 90 days.
