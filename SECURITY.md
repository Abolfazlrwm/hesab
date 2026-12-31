# Security Policy

Hesab handles financial data, so its threat model is explicit:

- **No network.** The manifest removes `INTERNET` and `ACCESS_NETWORK_STATE`; CI fails if any APK requests them or anything else outside [a fixed list](.github/scripts/check-permissions.sh).
- **Forged SMS.** Anyone can send a message that *looks* like a bank alert. Only messages whose sender ID matches an
  observed bank sender are stored (strict mode of bank-sms-ir); a bank-shaped text from a personal number is ignored.
- **Backups** use AES-256-GCM with a key derived by PBKDF2-HMAC-SHA256 (210,000 iterations) from the user's password,
  a random 16-byte salt and 12-byte IV. Passwords are never stored.
- **Platform backup** (cloud and device transfer) is disabled for app data.

Report vulnerabilities privately via GitHub **Security → Report a vulnerability**. Please do not open public issues for them.
