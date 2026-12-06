# Security policy

## Reporting a vulnerability

Please don't open a public issue for a security problem. Use **Security >
Report a vulnerability** on this repository to report it privately. Include
the steps to reproduce it and the browser you used, but never attach a real
backup file.

Only the latest version is supported.

## Known limits

- Entries and backup files are not encrypted. Anyone with access to the
  unlocked device, browser profile or backup file can read them.
- Browser storage is shared by every page on the same origin. On GitHub Pages,
  all project sites under one `NAME.github.io` address can read each other's
  storage, so host this app only alongside sites you trust.
- Whoever controls the hosting account controls the code that installed copies
  receive as updates.
