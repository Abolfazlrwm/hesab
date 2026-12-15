<div align="center">

# 💳 حساب · Hesab

**Offline Android expense tracker for Iranian bank SMS.**
Reads your bank messages, builds a Jalali ledger in Toman — and has **no internet permission at all**.

[![CI](https://github.com/Abolfazlrwm/hesab/actions/workflows/ci.yml/badge.svg)](https://github.com/Abolfazlrwm/hesab/actions/workflows/ci.yml)
[![Build from source](https://img.shields.io/badge/Android-build%20from%20source-147d64)](#build)
![No INTERNET permission](https://img.shields.io/badge/permission-no%20INTERNET-0f766e)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff)
![minSdk](https://img.shields.io/badge/Android-8.0%2B-3ddc84)
[![License: MIT](https://img.shields.io/badge/license-MIT-green)](LICENSE)

[فارسی](#فارسی) · [Privacy](PRIVACY.md) · [Build from source](#build) · [Release history](https://github.com/Abolfazlrwm/hesab/releases)

![Hesab screens](docs/screenshots/overview.png)

</div>

**Preview without your inbox:** [see the sample screens](docs/screenshots/overview.png).
For example, a fictional 125,004-rial purchase is shown as 12,500.4 toman.
Tap a compact balance on Home to see every rial. On Transactions, paste `۱۲٬۵۰۰٫۴ تومان`
or `125,004 ریال` for an exact match. Bare digits also match parts of a number.
Clearing the search keeps the income/expense filter.
The [money and Jalali tests](app/src/test/java/io/github/abolfazlrwm/hesab/domain/DomainTest.kt) check the display and date boundaries.
The [APK permission check](.github/workflows/ci.yml) inspects the built app, not just its manifest source.

## Why

Every Iranian bank texts you after each transaction — but every bank formats it differently, and existing expense
apps either want your data in the cloud or ignore Iranian banks. Hesab turns those SMS into a private ledger:

- **Automatic:** imports the inbox once, then records every new bank SMS the moment it arrives.
- **Private by construction:** the APK requests only `READ_SMS` and `RECEIVE_SMS`. `INTERNET` is removed in the manifest
  and **CI fails if any build requests network access**. Android cloud backup is disabled for app data.
- **Forgery-resistant:** only messages from verified bank sender IDs are stored — a bank-looking text from a personal number is ignored.
- **Made for Iran:** Jalali months, amounts in Toman, Persian RTL UI with Vazirmatn, 19 banks with verified senders.
- **Yours to keep:** AES-256-GCM encrypted backups with your own password.

## Features

| | |
|---|---|
| 🏠 **Home** | This Jalali month's spending, income, net and fees · latest balance of each account · recent activity |
| 📜 **Transactions** | Search by bank, category, amount or note · income/expense filters · grouped by day |
| 🏷️ **Smart categories** | Guessed from the message (card purchase, ATM, transfer, bill, fee, interest…); a correction can be remembered per counterparty and is applied to past and future messages |
| 📊 **Reports** | Monthly breakdown by category with Jalali month navigation |
| 💾 **Backup** | Encrypted export/restore (PBKDF2-HMAC-SHA256 210k + AES-256-GCM) |
| 🧪 **Demo mode** | Explore the app with sample data, without granting SMS access |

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

- **Parser:** [bank-sms-ir](https://github.com/Abolfazlrwm/bank-sms-ir), a bank-agnostic parser whose Python, TypeScript and
  Kotlin implementations are verified identical on 1,500 inputs in CI.
- **Stack:** Kotlin 2.1, Jetpack Compose (Material 3), Room, Navigation, ViewModel + StateFlow, kotlinx.serialization.
  No DI framework and no network library.
- **Tests:** JVM unit tests (parsing → rows, categorisation, Jalali, money formatting, crypto), Room tests under
  Robolectric, and Roborazzi screenshot tests that render every screen in CI (the images above).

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

**بدون دسترسی به پیامک‌های شخصی:** [تصاویر نمونه](docs/screenshots/overview.png) را ببینید.
مثلاً خرید فرضی ۱۲۵٬۰۰۴ ریالی به صورت ۱۲٬۵۰۰٫۴ تومان نمایش داده می‌شود.
برای دیدن مبلغ دقیق، کارت موجودی را لمس کنید. در تراکنش‌ها برای جست‌وجوی دقیق،
«۱۲٬۵۰۰٫۴ تومان» یا «۱۲۵٬۰۰۴ ریال» را وارد کنید. جست‌وجو با رقم‌های فارسی، عربی و لاتین کار می‌کند.
با پاک‌کردن عبارت، فیلتر واریز یا برداشت تغییر نمی‌کند.
[آزمون واحد پول و تقویم شمسی](app/src/test/java/io/github/abolfazlrwm/hesab/domain/DomainTest.kt) · [بررسی مجوزهای فایل نصب‌شدنی](.github/workflows/ci.yml)

**«حساب»** پیامک‌های بانکی شما را می‌خواند و هزینه‌ها و واریزی‌ها را خودکار، با تاریخ شمسی و به تومان ثبت می‌کند.

- **بدون اینترنت:** برنامه اصلاً مجوز اینترنت ندارد و در هر بیلد به‌صورت خودکار بررسی می‌شود.
- **فقط پیامک بانک:** فقط پیامک فرستنده‌های بانکی تأییدشده ذخیره می‌شود؛ پیامک جعلی از شماره‌ی شخصی نادیده گرفته می‌شود.
- **دسته‌بندی هوشمند:** خرید، خودپرداز، انتقال، قبض، کارمزد، سود… و اگر دسته‌ای را برای یک طرف حساب عوض کنید، برای تراکنش‌های قبلی و بعدی او هم اعمال می‌شود.
- **گزارش ماهانه‌ی شمسی** بر اساس دسته‌ها.
- **پشتیبان رمزدار** با رمز خودتان.
- **حالت نمونه** برای امتحان برنامه بدون دادن دسترسی پیامک.

[ساخت از روی کد](#build) · [تاریخچهٔ انتشار](https://github.com/Abolfazlrwm/hesab/releases) · [سیاست حریم خصوصی](PRIVACY.md)

بانک شما درست خوانده نمی‌شود؟ نمونه‌ی ناشناس‌شده را در [bank-sms-ir](https://github.com/Abolfazlrwm/bank-sms-ir) بفرستید.

</div>

## License

[MIT](LICENSE) © Abolfazl Ranjbaran · Vazirmatn font: [SIL OFL 1.1](docs/VAZIRMATN-OFL.txt)
