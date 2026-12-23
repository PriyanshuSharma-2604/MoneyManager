# Security policy

## Reporting a vulnerability

Please don't open a public issue for a security problem. Use **Security >
Report a vulnerability** on this repository to report it privately. Include
the steps to reproduce it and the browser you used, but never attach a real
backup file.

Only the latest version is supported.

## Known limits

- Entries on the device and backup files are not encrypted. Anyone with access
  to the unlocked device, browser profile or backup file can read them.
- Synced records are encrypted with AES-GCM using a key derived from the
  password with PBKDF2-SHA-256 (600,000 rounds). A different part of the same
  derivation is used as the account password, so the server never receives the
  key. Anyone who obtains the encrypted copy can still try to guess the
  password offline, so a weak password weakens the encryption.
- The sync server sees the email address, when each device syncs, and roughly
  how large the records are.
- With the daily reminder on, the server also stores the reminder time, time
  zone and push addresses, and copies the account email so it can send the
  email. Reminder emails pass through Resend. Notifications pass through the
  browser's push service, encrypted so only the device can read them. Neither
  contains any records.
- The publishable Supabase key in `index.html` is public by design. Access to
  the records depends on the row-level security in `supabase.sql`.
- Browser storage is shared by every page on the same origin. On GitHub Pages,
  all project sites under one `NAME.github.io` address can read each other's
  storage, so host this app only alongside sites you trust.
- Whoever controls the hosting account controls the code that installed copies
  receive as updates.
- In the Android app, bank SMS are read only on the phone. The app keeps the
  amount, date and payee of each suggestion until it is saved or dismissed, and
  never stores or uploads the message itself, account digits or balance. Only
  entries the user saves are synced, encrypted as above. The app can reach the
  internet only for sync; the page's Content-Security-Policy blocks every other
  address. Its signing key is kept outside this repository.
