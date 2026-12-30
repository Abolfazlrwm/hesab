# Changelog

Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) · [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Fixed
- On first open after upgrading and when restoring a backup, Hesab checks saved bank messages for missing minus signs on overdrawn balances.
- Inbox scans no longer count a live SMS twice when Android supplies its original send time as well as its receipt time.
- Restoring after an inbox import now recovers missing notes and category corrections without replacing local edits or rules.
- Opening the demo no longer adds sample entries to your ledger, reports or backups. Entries from earlier versions are unchanged.

### Changed
- Onboarding and Settings now explain why Hesab reads the whole inbox and which messages it saves.
- Parser updated to [bank-sms-ir 0.3.2](https://github.com/Abolfazlrwm/bank-sms-ir/releases/tag/v0.3.2): an overdrawn account now shows a negative balance instead of a positive one, and impossible Esfand dates are rejected.

## [0.2.0] - 2026-12-18

### Added
- Tap a compact account balance to toggle its exact toman value. Clear the search text without losing the direction filter.
- Search copied prices in toman or rial, including signed amounts, balance notices and Persian, Arabic or Latin digits.

### Fixed
- Preserve single rials on full amounts, including negative sub-toman values. Round compact thousands consistently with larger units.
- Keep the words in a mixed query such as `قسط ۱۲۵` instead of matching unrelated amounts just because they contain those digits.

## [0.1.0] - 2026-12-08

### Added
- Reads the SMS inbox once and every new bank SMS automatically; only verified bank senders are stored (parser: [bank-sms-ir](https://github.com/Abolfazlrwm/bank-sms-ir)).
- Home: this Jalali month's spending, income, net and fees; latest balance of every account; recent transactions.
- Transactions: search (bank, category, amount, note), income/expense filters, grouped by Jalali day.
- Detail: category picker that can be remembered per counterparty (applies to past and future messages), notes, original SMS.
- Monthly report by category with Jalali month navigation.
- AES-256-GCM encrypted backup and restore with a user password.
- Demo data mode for trying the app without granting SMS access.
- Persian, right-to-left Material 3 UI with the Vazirmatn font; dark and light themes.

### Security & privacy
- No `INTERNET` / `ACCESS_NETWORK_STATE` permission — enforced in the manifest and verified on every CI build.
- Android cloud backup and device-to-device transfer disabled for app data.

[Unreleased]: https://github.com/Abolfazlrwm/hesab/compare/v0.2.0...HEAD
[0.2.0]: https://github.com/Abolfazlrwm/hesab/releases/tag/v0.2.0
[0.1.0]: https://github.com/Abolfazlrwm/hesab/releases/tag/v0.1.0
