# Changelog

Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) · [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added
- See what the month will probably come to. Home and the report add what you usually spend between this day and the end of a month to what you have spent so far. They need at least two whole months for that, and a payment you make once a month isn't counted again if it was early this time.
- Get a warning when a budget will probably run out before the month does.
- Hide every amount with one tap on the eye above Home, the transactions or the report, for example on a bus. The widget hides them too, and the app remembers the choice.
- Export every transaction and the totals of each month to an Excel file, from Settings. The file reads from right to left, has filters and leaves the messages out. It isn't encrypted, and the app says so before saving it.
- Add an entry from the widget. A widget that is at least three cells wide has a button for it, and a narrower one only shows the amount, as before.

## [0.7.0] - 2027-01-02

<div dir="rtl" lang="fa">

[دریافت حساب برای اندروید ۸ و بالاتر](https://github.com/Abolfazlrwm/hesab/releases/download/v0.7.0/hesab-v0.7.0.apk) · [حریم خصوصی](https://github.com/Abolfazlrwm/hesab/blob/v0.7.0/PRIVACY.md)

- گزارش ماهانه نمودار شش ماه اخیر را دارد و می‌گوید نسبت به ماه قبل کمتر خرج کرده‌اید یا بیشتر. تا ماه تمام نشده، فقط همان روزهای ماه قبل مقایسه می‌شوند. همین مقایسه در خانه هم هست.
- در گزارش روی هر دسته بزنید تا روند ماه‌به‌ماه و همهٔ تراکنش‌هایش را ببینید.
- بدون دسترسی به پیامک هم می‌توانید شروع کنید. صفحهٔ اول می‌پرسد خرج‌ها از پیامک بانک ثبت شوند یا خودتان بنویسید. پشتیبان را هم از همان‌جا می‌توانید برگردانید.
- برای خرجی که خودتان می‌نویسید، مشخص کنید نقدی بوده یا با کارت. اگر بعداً ثبت خودکار را روشن کنید، پیامک همان خرج کارتی جایش را می‌گیرد تا دو بار حساب نشود.
- یادداشت هر تراکنش در فهرست‌ها هم دیده می‌شود.

پیش از ارتقا از تنظیمات پشتیبان بگیرید. اگر گوشی با پیام «App blocked to protect your device» جلوی نصب را گرفت، دلیل و راه نصب را در [راهنما](https://github.com/Abolfazlrwm/hesab/tree/v0.7.0#فارسی) ببینید.

</div>

### Added
- Compare months in the report. A chart shows what you spent in the last six months, and the line above it says whether this month is more or less than the one before. Until the month is over, only the same days of the last one count.
- Tap a category in the report to see how it changed from month to month and every entry in it.
- Home says how this month compares with the same days of the last one.
- Start without bank SMS. The first screen asks whether Hesab should read bank messages or you want to enter everything yourself. SMS access is only explained and requested after you choose it, and you can turn it on later.
- Restore a backup right from the first screen, for example on a new phone.
- Say whether an entry you add yourself was paid in cash or by card. Without bank messages, the form starts with the card and then with what you chose last.
- Turn on SMS later without counting the card payments you entered yourself twice. A bank message with the same amount on the same day takes the place of your entry and keeps its category and note.

### Changed
- Lists show the note of an entry below its category.
- An empty ledger has a button for the first entry. Home no longer warns about missing bank messages if the ledger never had any.
- When you restore a backup, you pick the file first and then enter its password.
- The button and the shortcut for your own entries are called «ثبت خرج», because they are no longer only for cash.

Back up your ledger in Settings before upgrading. If your phone blocks the installation, [the README](https://github.com/Abolfazlrwm/hesab/tree/v0.7.0#english) explains why and what you can do.

## [0.6.0] - 2027-01-01

<div dir="rtl" lang="fa">

[دریافت حساب برای اندروید ۸ و بالاتر](https://github.com/Abolfazlrwm/hesab/releases/download/v0.6.0/hesab-v0.6.0.apk) · [حریم خصوصی](https://github.com/Abolfazlrwm/hesab/blob/v0.6.0/PRIVACY.md)

- خرج و دریافت نقدی را با دکمهٔ «خرج نقدی» در خانه یا تراکنش‌ها ثبت کنید. «۱۸۰» را بنویسید و «هزار» را بزنید. مبلغ به حروف هم نشان داده می‌شود.
- برای روزهای قبل، روز را از تقویم شمسی انتخاب کنید. تراکنش نقدی را بعداً می‌توانید ویرایش یا حذف کنید.
- پولی که از خودپرداز گرفته‌اید دو بار خرج حساب نمی‌شود. خرج نقدی از همان برداشت کم می‌شود و جزئیات برداشت نشان می‌دهد پولش کجا رفته است.
- خرج‌های پرتکرار، مثلاً تاکسی هر روز، دفعهٔ بعد با یک لمس پر می‌شوند.
- انگشت را روی آیکون برنامه نگه دارید و «خرج نقدی» را بزنید تا مستقیم به فرم بروید.

پیش از ارتقا از تنظیمات پشتیبان بگیرید. تراکنش نقدی پیامک ندارد و اگر حذف شود فقط از پشتیبان برمی‌گردد. اگر گوشی با پیام «App blocked to protect your device» جلوی نصب را گرفت، دلیل و راه نصب را در [راهنما](https://github.com/Abolfazlrwm/hesab/tree/v0.6.0#فارسی) ببینید.

</div>

### Added
- Cash entries. Add what you pay or receive in cash with the button on Home and Transactions. Type «۱۸۰», tap «هزار» and check the amount in words, then pick a category and a day from a Persian calendar. You can edit and delete these entries later, and encrypted backups include them. Hold down the app icon to get to the form faster. Entries you make often are offered again and fill in the form with one tap.
- Cash from an ATM isn't counted twice. A cash entry is taken off the last withdrawal unless you switch that off, and the details of a withdrawal list what it was spent on. Only the rest still counts as «برداشت نقدی», in the month of the withdrawal.

### Fixed
- The arrows next to the month in Reports point the way they go.

Back up your ledger in Settings before upgrading. If your phone blocks the installation, [the README](https://github.com/Abolfazlrwm/hesab/tree/v0.6.0#english) explains why and what you can do.

## [0.5.0] - 2026-12-31

<div dir="rtl" lang="fa">

[دریافت حساب برای اندروید ۸ و بالاتر](https://github.com/Abolfazlrwm/hesab/releases/download/v0.5.0/hesab-v0.5.0.apk) · [حریم خصوصی](https://github.com/Abolfazlrwm/hesab/blob/v0.5.0/PRIVACY.md)

- برای هر دسته سقف خرج ماهانه بگذارید. خانه و گزارش نشان می‌دهند چقدر مانده است.
- انتقال بین حساب‌های خودتان دیگر خرج یا واریز حساب نمی‌شود. اگر دو تراکنش به هم ربطی نداشتند، دستهٔ یکی را عوض کنید تا هر دو دوباره حساب شوند.
- پولی که در بلوبانک به باکس می‌برید یا از آن برمی‌دارید در جمع خرج و واریز نمی‌آید.
- «حساب» را از تنظیمات با اثر انگشت، چهره یا رمز گوشی قفل کنید.
- خرج این ماه را با ویجت روی صفحهٔ اصلی گوشی ببینید. از تنظیمات اضافه‌اش کنید.
- عنوان و دکمه‌های بالای صفحه‌ها دیگر زیر نوار وضعیت گوشی نمی‌روند.

بار اول که بعد از ارتقا برنامه را باز کنید، تراکنش‌های قبلی هم بررسی می‌شوند. برای همین جمع ماه‌های گذشته ممکن است کمتر شود.

پیش از ارتقا از تنظیمات پشتیبان بگیرید. اگر گوشی با پیام «App blocked to protect your device» جلوی نصب را گرفت، دلیل و راه نصب را در [راهنما](https://github.com/Abolfazlrwm/hesab/tree/v0.5.0#فارسی) ببینید.

</div>

### Added
- Monthly budgets. Set the most you want to spend on a category, and Home and Reports show what is left. It starts over with each Jalali month and is part of encrypted backups.
- Transfers between your own accounts no longer count as spending or income. When the same amount leaves one account and reaches another within 10 minutes, Hesab files both entries under «بین حساب‌های خودم». Change the category of one and both count again. Entries you already have are checked once after the upgrade, so the totals of past months can go down.
- App lock. Turn it on in Settings, and Hesab asks for your fingerprint, face or screen lock when it opens and after a minute away. While it is on, the app stays out of screenshots and the recent apps list. Android does the checking, which needs the `USE_BIOMETRIC` permission.
- Home screen widget with this month's spending. Add it from Settings or the phone's own list of widgets. It is redrawn with every new bank message and hides the amount while the app lock is on.

### Changed
- When Android 15 or newer blocks SMS access, the help starts with the step that lifts the block and uses the names Android shows, in English and Persian.

### Fixed
- Moving money into a Blu box is no longer recorded as a deposit, and taking it out no longer counts as income. Entries you already have are corrected once after the upgrade.
- The title and buttons at the top of each screen no longer slip under the status bar.
- When another account reports its balance, its card is the first one you see on Home.
- Masked account numbers no longer break into two lines on Android 8.

Back up your ledger in Settings before upgrading. If your phone blocks the installation, [the README](https://github.com/Abolfazlrwm/hesab/tree/v0.5.0#english) explains why and what you can do.

## [0.4.0] - 2026-12-31

<div dir="rtl" lang="fa">

[دریافت حساب برای اندروید ۸ و بالاتر](https://github.com/Abolfazlrwm/hesab/releases/download/v0.4.0/hesab-v0.4.0.apk) · [حریم خصوصی](https://github.com/Abolfazlrwm/hesab/blob/v0.4.0/PRIVACY.md)

- عوض کردن دستهٔ یک تراکنش دیگر بقیه را تغییر نمی‌دهد. اگر همان دسته را برای همهٔ انتقال‌های یک کارت یا حساب بخواهید، خودتان انتخابش می‌کنید و قبلش می‌بینید چند تراکنش عوض می‌شود.
- اگر دسترسی به پیامک بسته باشد، برنامه راه باز کردنش را نشان می‌دهد و بعد از اجازه خودش ادامه می‌دهد. خانه هم خبر می‌دهد که پیامک‌های جدید ثبت نمی‌شوند.
- خانه و گزارش با شروع ماه شمسی خودشان به ماه جدید می‌روند.
- متن کامل حریم خصوصی داخل برنامه است. از صفحهٔ اول یا تنظیمات بازش کنید.
- دسته‌ها آیکون دارند، علامت مثبت و منفی سمت چپ مبلغ است و مبلغ‌ها در پوستهٔ روشن خواناترند.

دسته‌هایی که نسخه‌های قبلی برای یک کارت یا حساب به خاطر سپرده‌اند، هنوز فعال‌اند. اگر یکی را نمی‌خواهید، در جزئیات یکی از همان انتقال‌ها «فراموش کردن» را بزنید.

پیش از ارتقا از تنظیمات پشتیبان بگیرید. در اندروید ۱۵ و بالاتر ممکن است لازم باشد اول در «اطلاعات برنامه» تنظیمات محدودشده را مجاز کنید.

</div>

### Added
- The full privacy policy is in the app. Open it from the first screen or Settings.
- Transaction details show a category you chose for every transfer with a card or account, and can forget it.

### Changed
- Categories and empty screens use icons instead of emoji. They look the same on every phone, and a screen reader no longer reads the emoji before the name.

### Fixed
- Deposit and payment amounts are easier to read in the light theme. Selected tabs and filters use the app's teal instead of purple.
- Plus and minus signs sit to the left of the amount, as they should in Persian. Masked account numbers and sender numbers also read in the right order.
- Changing a category only affects that entry. Applying it to every transfer with the same card or account used to be on by default. It is now a box you tick, next to the number of entries it will change.
- Category rules compare the whole number when the bank prints it, so two accounts that end in the same four digits no longer share a category.
- Onboarding and Settings explain what to do when SMS access is blocked, including the extra step Android 15 can require for a downloaded APK. They continue on their own once you allow it in App info.
- A failed inbox import is reported and can be retried. The first screen used to stop without saying anything.
- Home says when Android has stopped passing new messages to Hesab, for example after access was revoked or reset.
- Home and Reports move to the new Jalali month at midnight in Tehran, even if the app stays open. A month you picked in Reports stays selected.

Categories that earlier versions remembered for a card or account still apply. To remove one, open any of those transfers and choose «فراموش کردن». Back up your ledger in Settings before upgrading.

## [0.3.0] - 2026-12-30

<div dir="rtl" lang="fa">

[دریافت حساب برای اندروید ۸ و بالاتر](https://github.com/Abolfazlrwm/hesab/releases/download/v0.3.0/hesab-v0.3.0.apk) · [حریم خصوصی](https://github.com/Abolfazlrwm/hesab/blob/v0.3.0/PRIVACY.md)

- بدون دسترسی به پیامک، برنامه را در یک دفتر موقت امتحان کنید. تراکنش‌های نمونه وارد گزارش‌ها و پشتیبان شما نمی‌شوند.
- پیش از درخواست مجوز، برنامه توضیح می‌دهد کدام پیامک‌ها را می‌خواند و چه چیزی را نگه می‌دارد.
- اگر پیش از بازیابی پشتیبان، پیامک‌ها را وارد کرده‌اید، یادداشت‌ها و دسته‌بندی‌های جاافتاده بدون جایگزینی ویرایش‌های شما برمی‌گردند.
- اگر اندروید زمان ارسال پیامک را هم بدهد، خواندن دوبارهٔ صندوق همان تراکنش را دوبار ثبت نمی‌کند.
- «حساب» علامت منفی مانده‌های قدیمی را با متن پیامک ذخیره‌شده تطبیق می‌دهد. این بررسی هنگام ارتقا و بازیابی پشتیبان انجام می‌شود.

پیش از ارتقا از تنظیمات پشتیبان بگیرید. برای جلوگیری از حذف تراکنش‌های واقعی، ردیف‌های تکراری یا نمونهٔ نسخه‌های قبلی خودکار پاک نمی‌شوند.

</div>

### Fixed
- Keep the demo in a temporary ledger, separate from personal reports and backups.
- Restore missing notes and category corrections after an inbox import without replacing local edits or rules.
- Match incoming SMS to inbox entries when Android provides both send and receipt times.
- Recheck stored messages for missing minus signs on overdrawn balances after an upgrade and on backup restore.

### Changed
- Explain which messages Hesab reads and saves before requesting SMS access and in Settings.
- Update [bank-sms-ir to 0.3.2](https://github.com/Abolfazlrwm/bank-sms-ir/releases/tag/v0.3.2) for signed balances and validation of Esfand dates.

Back up your ledger in Settings before upgrading. Existing duplicates and sample entries are not deleted automatically.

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

[Unreleased]: https://github.com/Abolfazlrwm/hesab/compare/v0.7.0...HEAD
[0.7.0]: https://github.com/Abolfazlrwm/hesab/releases/tag/v0.7.0
[0.6.0]: https://github.com/Abolfazlrwm/hesab/releases/tag/v0.6.0
[0.5.0]: https://github.com/Abolfazlrwm/hesab/releases/tag/v0.5.0
[0.4.0]: https://github.com/Abolfazlrwm/hesab/releases/tag/v0.4.0
[0.3.0]: https://github.com/Abolfazlrwm/hesab/releases/tag/v0.3.0
[0.2.0]: https://github.com/Abolfazlrwm/hesab/releases/tag/v0.2.0
[0.1.0]: https://github.com/Abolfazlrwm/hesab/tree/7b33bf5f6c89da6dc6de0270e3f5c3d197ce40ff
