# Money Manager

Track income, spending and monthly budgets on your phone. It installs from the
browser, works offline, and needs no account.

## Make it yours

- **Safe to spend:** enter your usual income and how much you want to save. The
  app takes off your savings and regular bills first, then shows what's left and
  how much that is per day. It doesn't move any money.
- **Regular bills:** add rent, subscriptions or yearly costs once. Yearly costs
  are spread over the months before they're due. A bill due soon appears on
  **Today** when you open the app, with a **Paid** button (you can undo it).
  Bills don't send notifications.
- **Savings goals:** set an amount and a date to see how much to put aside each
  month, and whether your savings target covers it. Spending from a goal doesn't
  reduce what's safe to spend.
- **Spending limits (optional):** set a limit for any category in **Plan** to
  see whether it's on pace.
- **Month review:** when a month ends, see what you saved, what changed and one
  thing to try, then put the savings toward your goals. Past reviews stay in
  **Insights**.
- **Your month:** start it on the day you're paid.
- **Your categories:** choose your own spending categories and income types.

Every part is optional, and you can change it later in Settings or Plan.

The app opens empty. To look around first, choose **Try with sample data** on
Today or in Settings. Setting up your own plan removes the samples.

## Find your way around

- **Today:** what's safe to spend, one notice when something needs you, and
  recent entries. The gear opens **Settings**.
- **Activity:** every entry for the month, with search and filters.
- **+:** add an entry. **Add again** repeats a recent one in one tap.
- **Plan:** how your income splits, bills, savings goals and spending limits.
- **Insights:** spending against pace, where it went, the last six months and
  month reviews.

The app follows your device's light or dark setting. To choose one, open
**Settings > Appearance**.

## Privacy

- Your entries are stored in your browser, on your device. Unless you sign in
  to sync, the app does not upload them.
- If you sign in, your records are encrypted on your device with a key made
  from your password before they are uploaded. The sync server (Supabase)
  stores only that encrypted copy, your email address, and when you sync.
- There are no analytics, ads or other third-party requests. Fonts are included
  in this repository.
- A Content-Security-Policy in `index.html` restricts the page to its own site
  and, for sync, to its Supabase project.
- The hosting provider (such as GitHub Pages) can see ordinary web request
  details, such as your IP address, when the app loads or checks for updates.
- Entries and backups are **not encrypted**. See [SECURITY.md](SECURITY.md) for
  this and other limits.

## Install on a phone

You need internet for this step only.

- **Android (Chrome):** open the app's address and tap **Install app** in the
  Settings, or use the menu > **Install app** / **Add to Home screen**.
- **iPhone (Safari):** open the address in Safari, then tap Share > **Add to
  Home Screen**.

Open it once from the home-screen icon while online. After that it works in
flight mode.

## Sync between devices

Open **Settings > Sync between devices** on each device and sign in with the
same email and password. Changes sync when you open the app and shortly after
you make them. Each device keeps working offline and catches up later.

Your password also unlocks your records, and **it can't be reset**. If you
forget it, the synced copy can't be opened by you or anyone else, so keep
saving backups. Use a long password you don't use anywhere else.

## Daily reminder

Once you're signed in, **Settings > Daily reminder** can remind you each day,
at a time you pick, to add that day's entries. Choose **Email me**, **Notify
this device**, or both. Turn on notifications on each phone or computer that
should get them. On iPhone, notifications work only after you add the app to
the Home Screen. Tapping the reminder opens a new entry.

## Android app with bank SMS suggestions (optional)

The `android` folder wraps the same app for Android phones and adds one thing a
web page can't do: when SBI, Union Bank or HSBC texts you about a transaction,
it notifies you with the amount, date and payee filled in. Pick a category and
save, or dismiss it. Suggestions waiting for you appear under **To review** on
Today. Turn it on in **Settings > Bank SMS**.

- The app checks each new SMS on the phone and ignores OTPs and anything that
  isn't a completed transaction. A bank's safety line such as "Never share
  OTP/PIN/CVV" doesn't count as an OTP. Messages are never uploaded.
- Only messages that arrive after you turn it on are suggested.
- If a transaction text from one of these banks is missed, its wording is
  probably new. Add an example, with made-up account and reference numbers, to
  `android/app/src/test/java/app/moneymanager/offline/SmsParserTest.java` and
  adjust `SmsParser.java` until the tests pass.
- Sync works as on the web, so signing in brings across your existing entries.
  Reminders come by email only; the app can't receive push notifications.
- The daily reminder and the SMS alerts are separate. The reminder comes once a
  day at the time you choose; an SMS alert comes as each bank text arrives.

### Install it

It isn't on the Play Store. In India, Google Play Protect blocks installing
apps that receive SMS from a browser, file manager or messaging app, so install
it from a computer over USB instead:

1. On the phone, open **Settings > About phone** and tap **Build number** seven
   times. Then turn on **USB debugging** in **Developer options**.
2. On the computer, download Google's
   [SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools),
   unzip it, and put the APK in that folder.
3. Connect the phone with a data cable, unlock it, and run `adb devices` in that
   folder (`./adb devices` on Mac or Linux). Allow USB debugging when the phone
   asks; the phone should then be listed as `device`, not `unauthorized`.
4. Run `adb -d install -r MoneyManager.apk` with the APK's file name. `-d` picks
   the phone over any emulator, and `-r` updates an installed copy and keeps its
   data.
5. Turn **USB debugging** off again, then in the app sign in and turn on
   **Settings > Bank SMS**.

### Build it

To build it you need JDK 17 and Android SDK platform 35. In `android`, run
`./gradlew testDebugUnitTest assembleRelease`. The build copies in the current
`index.html`, so rebuild after changing it. Release builds are signed with a key
kept in `~/.money-manager-signing`, outside the repository; without it, use
`assembleDebug`. Updates to an installed copy need the same key.

## Keep your data safe

- Without sync, each device has its own copy of its entries.
- Deleting the app or clearing the browser's data deletes the entries.
- Use **Save a backup** regularly and keep the file somewhere private.
  **Restore or import** brings it back.
- To import a CSV, open **Paste a backup or CSV instead**. It needs `Date`
  (like `2026-12-01`) and `Amount` columns; `Type`, `Category` and `Note` are
  optional.
- **Export CSV** in Settings saves your entries as a spreadsheet file. Sample
  entries are left out.

## Host your own copy

Any static host with HTTPS works. For GitHub Pages:

1. Fork this repository, or create a new one containing all of its files,
   including the `fonts` folder.
2. Open **Settings > Pages**. Under **Branch** choose `main` and `/ (root)`,
   then save.
3. After a minute or two the address appears on that page, like
   `https://YOUR-NAME.github.io/money/`.

When you change any app file, also change `VERSION` at the top of `sw.js`.

### Set up sync (optional)

Without these steps the app works as before, and the sync option stays hidden.

1. Create a free project at [supabase.com](https://supabase.com).
2. In **SQL Editor**, run [`supabase.sql`](supabase.sql).
3. In **Authentication > URL Configuration**, set **Site URL** to your app's
   address.
4. In `index.html`, set `SYNC` to your project URL and its publishable (anon)
   key, and add the project URL to `connect-src` in the
   Content-Security-Policy. Never use the secret or `service_role` key.
5. After creating your own account, turn off **Allow new users to sign up** in
   **Authentication > Sign In / Providers**, so strangers can't use your
   project.

### Set up daily reminders (optional)

Needs sync set up first. Reminders run on Supabase's free plan. Email uses
[Resend](https://resend.com)'s free plan. Without a domain of your own, Resend
delivers only to the address you signed up to Resend with.

1. Make the keys on your computer: `npx web-push generate-vapid-keys` gives a
   public and private key. Also make a random `CRON_SECRET`, for example with
   `openssl rand -base64 24`. Keep all three out of the repository.
2. In `index.html`, set `VAPID` to the public key.
3. In Supabase, open **Edge Functions > Deploy a new function > Via editor**.
   Name it `daily-reminder` and paste
   [`supabase/functions/daily-reminder/index.ts`](supabase/functions/daily-reminder/index.ts).
   Deploy it, then in its **Details** turn off **Verify JWT**. The function
   checks `CRON_SECRET` instead.
4. In **Edge Functions > Secrets**, add `VAPID_PUBLIC_KEY`,
   `VAPID_PRIVATE_KEY`, `CRON_SECRET`, `APP_URL` (your app's address) and
   `RESEND_API_KEY` (from Resend > API Keys, with sending access).
5. In **SQL Editor**, open [`supabase/reminders.sql`](supabase/reminders.sql).
   Replace `YOUR-PROJECT-REF` and `YOUR-CRON-SECRET`, then run it.
Phones pick up the new version when the app is next opened with internet.

## License

The app is under the [MIT License](LICENSE). The bundled Inter font is under
the SIL Open Font License 1.1; see [fonts/OFL-Inter.txt](fonts/OFL-Inter.txt).
