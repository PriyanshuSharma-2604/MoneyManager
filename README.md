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

- Your entries are stored only in your browser, on your device. The app does
  not upload them.
- There are no accounts, analytics, ads or third-party requests. Fonts are
  included in this repository.
- A Content-Security-Policy in `index.html` restricts the page to loading
  resources from, and connecting to, its own site.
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

## Keep your data safe

- Each phone has its own copy of its entries. Nothing syncs.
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
Phones pick up the new version when the app is next opened with internet.

## License

The app is under the [MIT License](LICENSE). The bundled Inter and Inter Tight
fonts are under the SIL Open Font License 1.1; see
[Inter](fonts/OFL-Inter.txt) and [Inter Tight](fonts/OFL-InterTight.txt).
