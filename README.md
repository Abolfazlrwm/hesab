[![Hesab · حساب — Home and monthly report with fictional transactions](docs/screenshots/overview.png)][download]

<p align="center">
  <a href="https://github.com/Abolfazlrwm/hesab/releases/latest"><strong>دریافت آخرین نسخه · Download APK</strong></a>
  &nbsp; · &nbsp; <a href="https://github.com/Abolfazlrwm/hesab/releases/latest/download/SHA256SUMS.txt">SHA-256</a>
  &nbsp; · &nbsp; <a href="#فارسی">فارسی</a>
  &nbsp; · &nbsp; <a href="#english">English</a>
  &nbsp; · &nbsp; <a href="PRIVACY.md">حریم خصوصی · Privacy</a>
</p>

## English

Hesab records deposits and withdrawals from Iranian bank SMS. It shows amounts in toman and groups transactions by Jalali month. The interface is in Persian. Messages are processed on the phone, without internet permission.

**Install on Android 8 or newer.** Choose the signed APK under **Assets** in the [latest release][download], not a source archive. Back up your ledger in Settings before upgrading.

**“App blocked to protect your device”** means that Google Play Protect stopped the installation. In some countries it [blocks every APK that asks for SMS access][blocked] and is opened from a browser, a messenger or a file manager. The reason is the permission, not something found in the file. Compare the file with its [SHA-256][sums] first. If you still want to install it, tap your profile picture in Play Store, open **Play Protect** and its settings, and turn off [**Scan apps with Play Protect**][protect]. Turn it back on right after installing Hesab.

**“App was denied access”** on Android 15 or newer means that SMS access is blocked because the APK didn't come from a store. Go back to App info, choose [**Allow restricted settings**][restricted] from the three-dot menu, then allow SMS under Permissions.

**Start with or without bank SMS.** The [first screen][start] asks how you want to keep your ledger. **ثبت خودکار از پیامک بانک** first [explains][setup] which messages are checked and then asks for access. **بدون پیامک** opens an [empty ledger][empty] for entries you add yourself, and you can turn on SMS later in Settings. **پشتیبان دارم** restores a backup from another phone. **دیدن با دادهٔ نمونه** opens a [demo][demo] with a separate ledger. Its entries and edits disappear on exit and stay out of your reports and backups.

### Follow a purchase

The screenshots use fictional messages. A purchase for **3,400,000 rials** appears as **340,000 toman**.

- [Transactions][search] — Search for `۳۴۰٬۰۰۰ تومان` or `3,400,000 ریال`. You can also search by bank, category or note and filter by direction.
- [Purchase details][detail] — Read the SMS, add a note or change the category. For a transfer, you can also apply the category to every past and future transfer in the same direction with that card or account. If the bank only prints the last four digits, Hesab goes by those.
- [Your own entries][cash] — Add what your bank sends no message for, such as cash, with the button on Home, or hold down the app icon and choose **ثبت خرج**. Say whether you paid in cash or by card, and pick a past day from a [Persian calendar][days]. What you enter often is offered again, so the daily taxi takes one tap. The entry counts in the report and budgets, and you can edit or delete it. No message brings it back after that, only a backup. If the bank message of a card payment arrives later, for example once you turn on SMS, it takes the place of your entry and keeps the category and note. If the cash came from an ATM, leave **از پول خودپرداز** on. The entry is then taken off [that withdrawal][withdrawal], so it doesn't count twice.
- [Own transfers][own] — When the same amount leaves one of your accounts and reaches another within 10 minutes, neither entry counts as spending or income. If they have nothing to do with each other, change the category of one and both count again. Money you move into or out of a Blu box is left out as well. For slower transfers such as Paya, choose **بین حساب‌های خودم** for both entries yourself.
- [Monthly report][report] — See totals by category, a chart of the last six months and whether you have spent more or less than the month before. Until a month is over, only the same days of the last one count. Once you have two whole months, the report also estimates what the current one will come to, going by what you usually spend after this day. Tap a month in the chart to open it, or a [category][category] for its own chart and every entry in it. [Home][home] shows income, spending, net, fees and the last reported balances, and how the month compares so far. Tap a balance for the exact amount.
- [Budgets][budgets] — Set the most you want to spend on a category in a Jalali month. Home and the report show how much is left, and warn you when the rest of the month will probably cost more than that.
- [Hidden amounts][hidden] — Tap the eye above Home, the transactions or the report to hide the amounts on every screen and in the widget, and tap it again to bring them back. What you type into a form stays visible.
- [App lock][lock] — Turn it on in Settings, and Hesab asks for your fingerprint, face or screen lock when it opens and after a minute away. You can't take screenshots of the app while it is on.
- [Widget][widget] — See this month's spending on the home screen. Add it from Settings or from the phone's own list of widgets. It changes with every new bank message and hides the amount while the lock is on. If it is at least three cells wide, it also has a button that opens the form for a new entry.

### Which messages does Hesab keep?

With permission, Hesab reads the text, sender and time of **every inbox message** on import (`READ_SMS`) and checks new messages as they arrive (`RECEIVE_SMS`). This includes personal SMS.

Only recognized transactions and balance notices from verified bank senders are saved, including the full text, sender and time. Other messages are not saved. If you [decline access][denied], you can go on without SMS.

In [Settings][settings], choose where to save a password-encrypted backup. It includes saved messages, notes, budgets and category rules. If an entry already exists, restoring can recover missing notes and categories without overwriting local edits. **خروجی اکسل** in the same place saves every transaction and the totals of each month as a spreadsheet. It leaves the messages out and has no password. [Privacy and deletion](PRIVACY.md) · [Release notes](CHANGELOG.md)

[Build and tests](#build) · [Roadmap][issues] · [Report a bug][feedback] with [fictional data only](CONTRIBUTING.md)

---

<div dir="rtl" lang="fa">

## فارسی

«حساب» واریز و برداشت را از روی پیامک‌های بانکی ایران ثبت می‌کند، مبلغ‌ها را به تومان نشان می‌دهد و برای هر ماه شمسی گزارش می‌سازد. رابط «حساب» فارسی است. پیامک‌ها روی گوشی بررسی می‌شوند و برنامه مجوز اینترنت ندارد.

**نصب روی اندروید ۸ و بالاتر.** از بخش **Assets** در [آخرین انتشار][download]، فایل امضاشدهٔ APK را بگیرید، نه فایل‌های Source code. پیش از به‌روزرسانی از تنظیمات پشتیبان بگیرید.

**«App blocked to protect your device»** یعنی Google Play Protect جلوی نصب را گرفته است. این سرویس در بعضی کشورها [هر APK را که دسترسی پیامک بخواهد][blocked] و از مرورگر، پیام‌رسان یا مدیر فایل باز شود می‌بندد. دلیلش نوع دسترسی است، نه چیزی که در فایل پیدا شده باشد. اول فایل را با [SHA-256][sums] آن مقایسه کنید. اگر باز هم می‌خواهید نصبش کنید، در Play Store روی عکس پروفایل بزنید، **Play Protect** و بعد تنظیماتش را باز کنید و [**Scan apps with Play Protect**][protect] را خاموش کنید. بلافاصله بعد از نصب «حساب» دوباره روشنش کنید.

**«App was denied access»** در اندروید ۱۵ و بالاتر یعنی دسترسی پیامک بسته است، چون APK از فروشگاه نصب نشده. به «اطلاعات برنامه» برگردید، از منوی سه‌نقطه [**Allow restricted settings**][restricted] (اجازه دادن به تنظیمات محدودشده) را انتخاب کنید و بعد در بخش «اجازه‌ها» پیامک را مجاز کنید.

**شروع با پیامک بانک یا بدون آن.** در [صفحهٔ شروع][start] انتخاب می‌کنید دفترتان چطور پر شود. «ثبت خودکار از پیامک بانک» اول [توضیح می‌دهد][setup] کدام پیامک‌ها بررسی می‌شوند و بعد اجازه می‌خواهد. «بدون پیامک» یک [دفتر خالی][empty] باز می‌کند تا خرج‌ها را خودتان ثبت کنید. ثبت خودکار را بعداً هم می‌توانید از تنظیمات روشن کنید. «پشتیبان دارم» دفتر گوشی قبلی‌تان را از فایل پشتیبان برمی‌گرداند. «دیدن با دادهٔ نمونه» یک [نمونه][demo] با دفتر جداگانه است. با خروج، تراکنش‌ها و تغییرات آن پاک می‌شوند و وارد گزارش‌ها و پشتیبان شما نمی‌شوند.

### از خرید تا گزارش ماهانه

پیامک‌های داخل تصویرها ساختگی‌اند. خرید **۳٬۴۰۰٬۰۰۰ ریالی** را در برنامه به‌صورت **۳۴۰٬۰۰۰ تومان** می‌بینید.

- [تراکنش‌ها][search] — «۳۴۰٬۰۰۰ تومان» یا «۳٬۴۰۰٬۰۰۰ ریال» را جست‌وجو کنید. با نام بانک، دسته یا یادداشت هم می‌توانید جست‌وجو کنید و فقط واریزها یا برداشت‌ها را ببینید.
- [جزئیات خرید][detail] — متن پیامک را ببینید، یادداشت بنویسید یا دسته را عوض کنید. برای یک انتقال می‌توانید همان دسته را به همهٔ انتقال‌های قبلی و بعدی با همان جهت و همان کارت یا حساب هم بدهید. اگر بانک فقط چهار رقم آخر را نوشته باشد، «حساب» همان چهار رقم را ملاک می‌گیرد.
- [ثبت دستی][cash] — خرجی را که پیامک بانک ندارد، مثل پول نقد، با دکمهٔ صفحهٔ خانه ثبت کنید، یا انگشت را روی آیکون برنامه نگه دارید و «ثبت خرج» را بزنید. مشخص کنید نقدی بوده یا با کارت، و روزهای قبل را از [تقویم شمسی][days] انتخاب کنید. خرج‌های پرتکرار، مثلاً تاکسی هر روز، دفعهٔ بعد با یک لمس پر می‌شوند. این تراکنش هم در گزارش و بودجه حساب می‌شود و می‌توانید ویرایش یا حذفش کنید. بعد از حذف، هیچ پیامکی آن را برنمی‌گرداند و فقط در پشتیبان می‌ماند. اگر پیامک یک خرج کارتی بعداً برسد، مثلاً وقتی ثبت خودکار را روشن می‌کنید، جای همان خرج را می‌گیرد و دسته و یادداشتش می‌ماند. اگر پول نقد را از خودپرداز گرفته‌اید، «از پول خودپرداز» را روشن نگه دارید تا این خرج از [همان برداشت][withdrawal] کم شود و دو بار حساب نشود.
- [انتقال بین حساب‌های خودتان][own] — وقتی مبلغی از یک حساب شما برداشت شود و همان مبلغ تا ۱۰ دقیقه بعد به حساب دیگرتان برسد، هیچ‌کدام در جمع خرج و واریز نمی‌آید. اگر این دو به هم ربطی ندارند، دستهٔ یکی را عوض کنید تا هر دو دوباره حساب شوند. پولی که در بلوبانک به باکس می‌برید یا از آن برمی‌دارید هم در این جمع نیست. برای انتقال‌های کندتر مثل پایا، خودتان برای هر دو تراکنش «بین حساب‌های خودم» را انتخاب کنید.
- [گزارش ماهانه][report] — جمع هر دسته، نمودار شش ماه اخیر و کمتر یا بیشتر شدن خرج نسبت به ماه قبل را ببینید. تا ماه تمام نشده، فقط همان روزهای ماه قبل مقایسه می‌شوند. وقتی دو ماه کامل از خرج‌هایتان ثبت شده باشد، گزارش تخمین می‌زند این ماه در آخر به چقدر می‌رسد. ملاکش خرجی است که معمولاً از این روز تا آخر ماه دارید. برای باز کردن هر ماه، ستونش را در نمودار لمس کنید و برای دیدن روند و تراکنش‌های [یک دسته][category]، روی آن بزنید. [خانه][home] واریز، هزینه، خالص، کارمزد، آخرین مانده‌های اعلام‌شده و مقایسهٔ خرج تا امروز را نشان می‌دهد. برای دیدن مبلغ دقیق، مانده را لمس کنید.
- [بودجهٔ ماهانه][budgets] — سقف خرج یک ماه شمسی را برای هر دسته مشخص کنید. خانه و گزارش نشان می‌دهند چقدر مانده است و اگر خرج بقیهٔ ماه احتمالاً از آن بیشتر شود، از قبل خبر می‌دهند.
- [پنهان کردن مبلغ‌ها][hidden] — چشم بالای خانه، تراکنش‌ها یا گزارش را بزنید تا مبلغ‌ها در همهٔ صفحه‌ها و ویجت پنهان شوند. با یک لمس دیگر برمی‌گردند. مبلغی که خودتان در فرم می‌نویسید دیده می‌شود.
- [قفل برنامه][lock] — از تنظیمات روشنش کنید تا «حساب» هنگام باز شدن و بعد از یک دقیقه بیرون بودن، اثر انگشت، چهره یا رمز گوشی را بخواهد. تا وقتی روشن است، نمی‌شود از برنامه اسکرین‌شات گرفت.
- [ویجت][widget] — خرج این ماه را روی صفحهٔ اصلی گوشی ببینید. از تنظیمات یا فهرست ویجت‌های گوشی اضافه‌اش کنید. با هر پیامک بانکی جدید به‌روز می‌شود و تا وقتی قفل روشن است، مبلغ را نشان نمی‌دهد. اگر دست‌کم سه خانه پهن باشد، دکمه‌ای هم دارد که فرم ثبت خرج را باز می‌کند.

### کدام پیامک‌ها ذخیره می‌شوند؟

با اجازهٔ شما، «حساب» هنگام وارد کردن پیامک‌ها متن، فرستنده و زمان **همهٔ پیامک‌های صندوق ورودی** را می‌خواند (`READ_SMS`) و هر پیامک جدید را هنگام دریافت بررسی می‌کند (`RECEIVE_SMS`). این دسترسی شامل پیامک‌های شخصی هم می‌شود.

فقط پیامک‌هایی که برنامه به‌عنوان تراکنش یا اعلام موجودی از فرستنده‌های بانکی تأییدشده تشخیص می‌دهد، با متن کامل، فرستنده و زمان ذخیره می‌شوند. پیامک‌های دیگر ذخیره نمی‌شوند. اگر [اجازه ندهید][denied]، می‌توانید بدون پیامک ادامه دهید.

در [تنظیمات][settings] محل ذخیرهٔ پشتیبان رمزدار را خودتان انتخاب می‌کنید. این فایل پیامک‌های ذخیره‌شده، یادداشت‌ها، بودجه‌ها و قواعد دسته‌بندی را هم دارد. اگر تراکنشی از قبل ثبت شده باشد، «حساب» می‌تواند یادداشت و دستهٔ جاافتاده را از پشتیبان برگرداند و ویرایش‌های شما را نگه دارد. «خروجی اکسل» هم در همان‌جا، همهٔ تراکنش‌ها و جمع هر ماه را در یک فایل اکسل ذخیره می‌کند. متن پیامک‌ها در این فایل نیست و رمز هم ندارد. [حریم خصوصی و حذف داده‌ها](PRIVACY.md) · [تغییرات نسخه‌ها](CHANGELOG.md)

[ساخت و آزمون](#build) · [نقشهٔ راه][issues] · [گزارش خطا][feedback] فقط با [اطلاعات ساختگی](CONTRIBUTING.md)

</div>

## Build

[![CI on main](https://github.com/Abolfazlrwm/hesab/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Abolfazlrwm/hesab/actions/workflows/ci.yml) &nbsp; JDK 17 · Android SDK 35 · [Contributing](CONTRIBUTING.md) · [Signed releases](docs/RELEASING.md)

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
./gradlew recordRoborazziDebug
```

Kotlin · Jetpack Compose · Material 3 · Room · [bank-sms-ir](https://github.com/Abolfazlrwm/bank-sms-ir)

[CI][ci] runs JVM and Robolectric tests, lint and [Roborazzi][shots] with [fictional SMS][samples]. It fails if the debug or release APK requests a permission that isn't [on this list][permissions], such as `INTERNET`.

<div dir="rtl" lang="fa">

برای ساخت با دستورهای بالا به JDK ۱۷ و Android SDK ۳۵ نیاز دارید. در [CI][ci] آزمون‌های JVM و Robolectric و بررسی lint اجرا می‌شوند. [Roborazzi][shots] تصویرها را با [پیامک‌های نمونه][samples] می‌سازد. اگر نسخهٔ دیباگ یا ریلیز مجوزی مثل `INTERNET` بخواهد که در [این فهرست][permissions] نیست، CI رد می‌شود. [مشارکت](CONTRIBUTING.md) · [انتشار نسخهٔ امضاشده](docs/RELEASING.md)

</div>

[MIT](LICENSE) © Abolfazl Ranjbaran · Vazirmatn: [SIL Open Font License 1.1](docs/VAZIRMATN-OFL.txt)

[download]: https://github.com/Abolfazlrwm/hesab/releases/latest
[blocked]: https://developers.google.com/android/play-protect/warning-dev-guidance
[sums]: https://github.com/Abolfazlrwm/hesab/releases/latest/download/SHA256SUMS.txt
[protect]: https://support.google.com/googleplay/answer/2812853
[restricted]: https://support.google.com/android/answer/12623953
[issues]: https://github.com/Abolfazlrwm/hesab/issues
[feedback]: https://github.com/Abolfazlrwm/hesab/issues/new/choose
[start]: docs/screenshots/1-onboarding.png
[setup]: docs/screenshots/26-sms-setup.png
[home]: docs/screenshots/2-home.png
[search]: docs/screenshots/3-transactions.png
[detail]: docs/screenshots/4-detail.png
[cash]: docs/screenshots/23-cash.png
[days]: docs/screenshots/24-day-picker.png
[withdrawal]: docs/screenshots/25-withdrawal.png
[own]: docs/screenshots/19-own-transfer.png
[report]: docs/screenshots/5-reports.png
[category]: docs/screenshots/28-category.png
[budgets]: docs/screenshots/17-budgets.png
[hidden]: docs/screenshots/29-hidden-amounts.png
[lock]: docs/screenshots/20-lock.png
[widget]: docs/screenshots/21-widget.png
[settings]: docs/screenshots/6-settings.png
[denied]: docs/screenshots/7-onboarding-denied.png
[empty]: docs/screenshots/8-empty-ledger.png
[demo]: docs/screenshots/9-demo.png
[ci]: .github/workflows/ci.yml
[permissions]: .github/scripts/check-permissions.sh
[shots]: app/src/test/java/io/github/abolfazlrwm/hesab/ui/ScreenshotTest.kt
[samples]: app/src/main/java/io/github/abolfazlrwm/hesab/sms/DemoData.kt
