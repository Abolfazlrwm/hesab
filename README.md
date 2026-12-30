<div align="center">

# حساب · Hesab

Hesab records deposits and withdrawals from Iranian bank messages on Android.
It shows amounts in toman and groups transactions by Jalali month.

[![CI](https://github.com/Abolfazlrwm/hesab/actions/workflows/ci.yml/badge.svg)](https://github.com/Abolfazlrwm/hesab/actions/workflows/ci.yml)
[![Build from source](https://img.shields.io/badge/Android-build%20from%20source-147d64)](#build)
![No INTERNET permission](https://img.shields.io/badge/permission-no%20INTERNET-0f766e)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff)
![minSdk](https://img.shields.io/badge/Android-8.0%2B-3ddc84)
[![License: MIT](https://img.shields.io/badge/license-MIT-green)](LICENSE)

[فارسی](#فارسی) · [Privacy](PRIVACY.md) · [Build from source](#build) · [Release history](https://github.com/Abolfazlrwm/hesab/releases)

![Hesab screens](docs/screenshots/overview.png)

</div>

You can try Hesab without granting SMS access. The [demo](docs/screenshots/9-demo.png) uses a temporary ledger. Its entries and edits disappear on exit and stay out of your own reports and backups. Entries saved by older versions are left untouched.

On a fresh install, exit the demo to open your [empty ledger](docs/screenshots/8-empty-ledger.png). From Settings you can restore a backup before importing any messages.

For example, a fictional 125,004-rial purchase is shown as 12,500.4 toman.
Tap a compact balance on Home to see every rial. On Transactions, paste `۱۲٬۵۰۰٫۴ تومان`
or `125,004 ریال` for an exact match. Search accepts Persian, Arabic and Latin digits. Bare digits also match parts of a number.
Clearing the search keeps the income/expense filter.
The [money and Jalali tests](app/src/test/java/io/github/abolfazlrwm/hesab/domain/DomainTest.kt) check the display and date boundaries.
The [APK permission check](.github/workflows/ci.yml) inspects the built app, not just its manifest source.

## SMS access

With your permission, Hesab reads the text, sender and time of every message in your inbox (`READ_SMS`)
and checks each new message as it arrives (`RECEIVE_SMS`). This includes personal messages.

Only recognized transactions and balance notices from verified bank senders are saved, including the full message,
sender and time. Other messages are not stored. Processing stays on your phone. Hesab has no internet permission.
See the [privacy policy](PRIVACY.md) for details about backups and deletion.

[Before requesting access](docs/screenshots/1-onboarding.png) · [Access denied](docs/screenshots/7-onboarding-denied.png) · [Settings](docs/screenshots/6-settings.png)

## Features

| Screen | What you can do |
|---|---|
| **Home** | Monthly income, spending, net and fees, latest balances and recent activity |
| **Transactions** | Search by bank, category, amount or note and filter by direction |
| **Categories** | Remember a correction for past and future transactions with the same direction and last four counterparty digits |
| **Reports** | Monthly breakdown by category |
| **Backup** | Export and restore password-encrypted records (PBKDF2-HMAC-SHA256 with 210,000 iterations and AES-256-GCM) |

## Architecture

```mermaid
flowchart LR
    SMS[SMS inbox / SMS_RECEIVED] --> Ingestor
    Ingestor -->|strict sender check| Parser[bank-sms-ir · Kotlin]
    Parser --> Categorizer
    Categorizer --> Room[(Room DB)]
    Room --> Repository --> ViewModels --> Compose[Jetpack Compose UI]
    Repository --> Backup[AES-GCM backup]
```

- **Parser:** [bank-sms-ir](https://github.com/Abolfazlrwm/bank-sms-ir). Hesab checks the sender before saving a parsed message.
- **Stack:** Kotlin 2.1, Jetpack Compose (Material 3), Room, Navigation, ViewModel + StateFlow, kotlinx.serialization.
  No DI framework and no network library.
- **Tests:** JVM unit tests, Room tests under Robolectric and Roborazzi screenshots in CI, including the SMS permission denial screen.

If a bank message is parsed incorrectly, report it to [bank-sms-ir](https://github.com/Abolfazlrwm/bank-sms-ir) using a fictional example with the same format.

```text
app/src/main/java/io/github/abolfazlrwm/hesab/
├── sms/        SmsReceiver · SmsReader · SmsIngestor · DemoData
├── data/       Room entities & DAOs · TransactionRepository · Settings
├── domain/     Categorizer · Jalali calendar · money formatting · summaries
├── backup/     BackupCrypto (AES-GCM) · BackupCodec (JSON)
└── ui/         theme · home · transactions · reports · settings · onboarding
```

## Build

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug   # JDK 17, Android SDK 35
./gradlew recordRoborazziDebug                       # screenshots
```

Signed releases are produced by the *Release* workflow on version tags — see [docs/RELEASING.md](docs/RELEASING.md).

## Roadmap

- [ ] Budgets per category with a monthly progress bar
- [ ] Detect transfers between your own accounts (so they are not counted twice)
- [ ] Merchant extraction and per-merchant rules (via bank-sms-ir)
- [ ] App lock (biometric) and home-screen widget
- [ ] Blu Bank app notifications (NotificationListener) for users who disabled SMS
- [ ] Publish on Cafe Bazaar, Myket and F-Droid

---

<div dir="rtl">

## فارسی

«حساب» واریز و برداشت را از روی پیامک‌های بانک‌های ایرانی در اندروید ثبت می‌کند.
مبلغ‌ها را به تومان نشان می‌دهد و تراکنش‌ها را بر اساس ماه شمسی گروه‌بندی می‌کند.

بدون دادن مجوز پیامک می‌توانید «حساب» را در [حالت نمونه](docs/screenshots/9-demo.png) امتحان کنید. این دفتر موقت است. تراکنش‌ها و تغییراتش با خروج پاک می‌شوند و وارد گزارش‌ها یا پشتیبان شما نمی‌شوند. اطلاعات ذخیره‌شده در نسخه‌های قبلی دست نمی‌خورند.

اگر تازه برنامه را نصب کرده‌اید، با خروج از نمونه وارد [دفتر خالی خودتان](docs/screenshots/8-empty-ledger.png) می‌شوید. در تنظیمات می‌توانید پیش از خواندن پیامک‌ها، پشتیبان را برگردانید.

مثلاً خرید فرضی ۱۲۵٬۰۰۴ ریالی به‌صورت ۱۲٬۵۰۰٫۴ تومان نمایش داده می‌شود.
برای دیدن مبلغ دقیق، کارت موجودی را لمس کنید. در تراکنش‌ها برای جست‌وجوی دقیق،
«۱۲٬۵۰۰٫۴ تومان» یا «۱۲۵٬۰۰۴ ریال» را وارد کنید. جست‌وجو با رقم‌های فارسی، عربی و لاتین کار می‌کند.
با وارد کردن رقم‌ها بدون واحد می‌توانید بخشی از عدد را هم پیدا کنید. پاک‌کردن عبارت، فیلتر واریز یا برداشت را تغییر نمی‌دهد.
[آزمون واحد پول و تقویم شمسی](app/src/test/java/io/github/abolfazlrwm/hesab/domain/DomainTest.kt) · [بررسی مجوزهای فایل نصب‌شدنی](.github/workflows/ci.yml)

### دسترسی به پیامک

با اجازهٔ شما، «حساب» متن، فرستنده و زمان همهٔ پیامک‌های صندوق ورودی را می‌خواند (`READ_SMS`)
و هر پیامک جدید را هنگام دریافت بررسی می‌کند (`RECEIVE_SMS`). این دسترسی شامل پیامک‌های شخصی هم می‌شود.

فقط پیامک‌هایی ذخیره می‌شوند که برنامه در آن‌ها تراکنش یا اعلام موجودی از فرستندهٔ بانکی تأییدشده تشخیص دهد.
متن کامل این پیامک‌ها، فرستنده و زمانشان ذخیره می‌شود. پیامک‌های دیگر ذخیره نمی‌شوند.
بررسی روی گوشی انجام می‌شود و «حساب» مجوز اینترنت ندارد. جزئیات پشتیبان و حذف داده‌ها در [سیاست حریم خصوصی](PRIVACY.md) آمده است.

[پیش از درخواست دسترسی](docs/screenshots/1-onboarding.png) · [پس از رد دسترسی](docs/screenshots/7-onboarding-denied.png) · [تنظیمات](docs/screenshots/6-settings.png)

### امکانات

- **خانه:** واریز، هزینه، خالص و کارمزد ماه، آخرین مانده‌ها و تراکنش‌های اخیر.
- **تراکنش‌ها:** جست‌وجو بر اساس بانک، دسته، مبلغ یا یادداشت و فیلتر واریز یا برداشت.
- **دسته‌بندی:** می‌توانید دستهٔ تراکنش‌های قبلی و بعدی را هم تغییر دهید، اگر جهت تراکنش و چهار رقم آخر حساب طرف مقابل یکی باشد.
- **گزارش:** تفکیک ماهانه بر اساس دسته.
- **پشتیبان:** ذخیره و بازیابی با رمز خودتان (`PBKDF2-HMAC-SHA256` با ۲۱۰٬۰۰۰ تکرار و `AES-256-GCM`).

[ساخت از روی کد](#build) · [تاریخچهٔ انتشار](https://github.com/Abolfazlrwm/hesab/releases) · [سیاست حریم خصوصی](PRIVACY.md)

### ساخت و آزمون

برنامه با Kotlin ۲.۱، Compose، Material 3، Navigation، ViewModel و StateFlow ساخته شده است. پس از تحلیل پیامک با [bank-sms-ir](https://github.com/Abolfazlrwm/bank-sms-ir) و بررسی فرستنده، اطلاعات با Room ذخیره می‌شوند. برای پشتیبان از kotlinx.serialization استفاده می‌شود.

در CI تست‌های واحد، آزمون‌های Room با Robolectric و تصویربرداری با Roborazzi اجرا می‌شوند. برای ساخت به JDK ۱۷ و Android SDK ۳۵ نیاز دارید. [دستورهای ساخت](#build) و [راهنمای انتشار نسخهٔ امضاشده](docs/RELEASING.md) در همین مخزن هستند.

اگر پیامکی درست تشخیص داده نمی‌شود، یک نمونهٔ ساختگی با همان قالب را در [bank-sms-ir](https://github.com/Abolfazlrwm/bank-sms-ir) گزارش کنید.

### برنامه‌های بعدی

بودجهٔ ماهانهٔ هر دسته، تشخیص انتقال بین حساب‌های خودتان، شناسایی فروشنده، قفل بیومتریک، ویجت، خواندن اعلان‌های بلوبانک و انتشار در کافه‌بازار، مایکت و F-Droid در [نقشهٔ راه](#roadmap) آمده‌اند.

</div>

## License

[MIT](LICENSE) © Abolfazl Ranjbaran · Vazirmatn font: [SIL OFL 1.1](docs/VAZIRMATN-OFL.txt)
