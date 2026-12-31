# Contributing to Hesab

<div dir="rtl" lang="fa">

برای [گزارش خطا یا پیشنهاد](https://github.com/Abolfazlrwm/hesab/issues/new/choose) می‌توانید فارسی بنویسید. گزارش‌ها عمومی‌اند. اگر ممکن است مشکل را با حالت نمونه نشان دهید. پیامک واقعی، تصویر حساب شخصی، رمز یا فایل پشتیبان نفرستید.

اگر خود پیامک بانکی اشتباه تشخیص داده می‌شود، در [مخزن کتابخانه](https://github.com/Abolfazlrwm/bank-sms-ir/issues) قالب پیامک را با اطلاعات کاملاً ساختگی بازسازی کنید.

</div>

## Where to report a problem

- **App behavior** — [Open an issue](https://github.com/Abolfazlrwm/hesab/issues/new/choose) in Persian or English. Start with the screen you were on, what you did and what changed. If the amount looks wrong, include the unit. Try to reproduce it in the demo.
- **Message parsing** — If a bank message is missed or its fields are read incorrectly, use [bank-sms-ir](https://github.com/Abolfazlrwm/bank-sms-ir/issues). Write a fictional message in the same format, including punctuation and line breaks. Never paste the original.
- **Private reports** — Follow the [security policy](SECURITY.md). Keep real SMS, personal screenshots, passwords and backups out of issues and pull requests.

## Follow a transaction through the code

| Question | Start here | Check |
| --- | --- | --- |
| Which messages become entries? | [Reading the inbox][reader], [receiving SMS][receiver], [sender and parser checks][parser] | [Parser fixtures][domain-tests] |
| How do imports handle duplicates and edits? | [TransactionRepository][repo] matches timestamps and merges edits inside Room transactions. | [Database tests][database-tests] and [upgrade test][upgrade] |
| Why did a price match? | [LedgerQuery][query] handles signed amounts, units and digit sets. [Money][money] formats stored rials as toman. | [Search tests][query-tests] |
| How does a screen get its data? | [ViewModels][viewmodels] expose the ledger as StateFlow for Compose. | [Roborazzi screens][shots] with [demo data][samples] |
| What goes into a backup? | [BackupCodec][codec] serializes entries and rules. [BackupCrypto][crypto] encrypts those bytes. | [Backup tests][backup-tests] |

## Send a change

Start from `main` and keep one behavior per pull request. Use a short, imperative [Conventional Commit](https://www.conventionalcommits.org/) title. Put user-visible changes under **Unreleased** in the [changelog](CHANGELOG.md).

Add a regression test for a fix. For a Room change, migrate a populated database and check that existing notes and categories survive. For UI changes, compare the affected screens before and after in Persian. Use the `screenshots` artifact from [CI](.github/workflows/ci.yml), including empty and denied states where relevant.

See [build commands](README.md#build). Report what actually ran and what remains untested. A CI screenshot is not a physical device test. Neither APK may request network access. Any other new permission also has to be added to [the list CI checks](.github/scripts/check-permissions.sh).

[reader]: app/src/main/java/io/github/abolfazlrwm/hesab/sms/SmsReader.kt
[receiver]: app/src/main/java/io/github/abolfazlrwm/hesab/sms/SmsReceiver.kt
[parser]: app/src/main/java/io/github/abolfazlrwm/hesab/sms/SmsIngestor.kt
[repo]: app/src/main/java/io/github/abolfazlrwm/hesab/data/TransactionRepository.kt
[query]: app/src/main/java/io/github/abolfazlrwm/hesab/domain/LedgerQuery.kt
[money]: app/src/main/java/io/github/abolfazlrwm/hesab/domain/Money.kt
[viewmodels]: app/src/main/java/io/github/abolfazlrwm/hesab/ui/ViewModels.kt
[samples]: app/src/main/java/io/github/abolfazlrwm/hesab/sms/DemoData.kt
[codec]: app/src/main/java/io/github/abolfazlrwm/hesab/backup/BackupCodec.kt
[crypto]: app/src/main/java/io/github/abolfazlrwm/hesab/backup/BackupCrypto.kt
[domain-tests]: app/src/test/java/io/github/abolfazlrwm/hesab/domain/DomainTest.kt
[query-tests]: app/src/test/java/io/github/abolfazlrwm/hesab/domain/LedgerQueryTest.kt
[database-tests]: app/src/test/java/io/github/abolfazlrwm/hesab/data/DatabaseTest.kt
[upgrade]: app/src/test/java/io/github/abolfazlrwm/hesab/data/MigrationTest.kt
[shots]: app/src/test/java/io/github/abolfazlrwm/hesab/ui/ScreenshotTest.kt
[backup-tests]: app/src/test/java/io/github/abolfazlrwm/hesab/backup/BackupTest.kt
