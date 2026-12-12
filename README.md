# Money Manager

Track income, spending and monthly budgets on your phone. It installs from the
browser, works offline, and needs no account.

## Make it yours

- **Safe to spend:** enter your usual income and how much you want to save. The
  app takes off your savings and regular bills first, then shows what's left and
  how much that is per day. It doesn't move any money.
- **Regular bills:** add rent, subscriptions or yearly costs once. Yearly costs
  are spread over the months before they're due. Bills due soon appear on the
  home screen when you open the app; it doesn't send notifications.
- **Savings goals:** set an amount and a date to see how much to put aside each
  month, and whether your savings target covers it. Spending from a goal doesn't
  reduce what's safe to spend.
- **Month review:** when a month ends, see what you saved, what changed and one
  thing to try, then put the savings toward your goals.
- **Your month:** start it on the day you're paid.
- **Your categories:** choose your own spending categories and income types.

Every part is optional, and you can change it later in Settings or Plan.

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
  page, or use the menu > **Install app** / **Add to Home screen**.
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

## Keep your data safe

- Without sync, each device has its own copy of its entries.
- Deleting the app or clearing the browser's data deletes the entries.
- Use **Save a backup** regularly and keep the file somewhere private.
  **Restore or import** brings it back.
- To import a CSV, open **Paste a backup or CSV instead**. It needs `Date`
  (like `2026-12-01`) and `Amount` columns; `Type`, `Category` and `Note` are
  optional.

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
Phones pick up the new version when the app is next opened with internet.

## License

The app is under the [MIT License](LICENSE). The bundled Inter and Inter Tight
fonts are under the SIL Open Font License 1.1; see
[Inter](fonts/OFL-Inter.txt) and [Inter Tight](fonts/OFL-InterTight.txt).
