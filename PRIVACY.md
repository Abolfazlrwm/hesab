<div dir="rtl">

# حریم خصوصی «حساب»

«حساب» واریز، برداشت و ماندهٔ حساب را از روی پیامک‌های بانکی ثبت می‌کند. برای ثبت دستی و دیدن دادهٔ نمونه نیازی به دسترسی به پیامک‌ها نیست.

## چه پیامک‌هایی خوانده می‌شوند؟

- با مجوز `READ_SMS`، در راه‌اندازی اولیه و هر بار که از تنظیمات درخواست می‌کنید، برنامه متن، فرستنده و زمان همهٔ پیامک‌های صندوق ورودی را می‌خواند.
- با مجوز `RECEIVE_SMS`، برنامه همین اطلاعات را هنگام رسیدن هر پیامک جدید بررسی می‌کند، حتی وقتی برنامه باز نیست.

این بررسی شامل پیامک‌های شخصی هم می‌شود و در حافظهٔ گوشی انجام می‌گیرد. «حساب» مجوز اینترنت ندارد و از ابزارهای تبلیغات، تحلیل رفتار یا ردیابی استفاده نمی‌کند.

## چه چیزی ذخیره می‌شود؟

«حساب» از میان پیامک‌های دریافتی فقط پیام‌های تراکنش و اعلام موجودی را که از فرستنده‌های بانکی تأییدشده تشخیص می‌دهد، ذخیره می‌کند. متن کامل پیامک، فرستنده، زمان و اطلاعات مالی آن در پایگاه دادهٔ داخلی برنامه می‌ماند. پیامک‌های دیگر در برنامه یا پشتیبان آن ذخیره نمی‌شوند.

برای اینکه پیامک هنگام دریافت و خواندن دوبارهٔ صندوق دو بار ثبت نشود، «حساب» از فرستنده، متن و زمان پیامک یک شناسه می‌سازد و کنار تراکنش نگه می‌دارد. اگر اندروید زمان ارسال و دریافت را جداگانه بدهد، برنامه برای هر دو زمان شناسه نگه می‌دارد.

تراکنش‌هایی که خودتان ثبت می‌کنید، یادداشت‌ها، بودجه‌ها و قواعد دسته‌بندی هم روی گوشی ذخیره می‌شوند. لغو دسترسی به پیامک در تنظیمات اندروید، اطلاعات قبلی را پاک نمی‌کند.

## قفل برنامه

اگر قفل را از تنظیمات روشن کنید، اندروید پیش از نمایش تراکنش‌ها اثر انگشت، چهره یا رمز گوشی را بررسی می‌کند. این کار مجوز `USE_BIOMETRIC` می‌خواهد. «حساب» فقط می‌فهمد که بررسی موفق بوده است و به اثر انگشت، تصویر چهره یا رمز شما دسترسی ندارد.

تا وقتی قفل روشن است، محتوای برنامه در اسکرین‌شات و فهرست برنامه‌های اخیر دیده نمی‌شود و ویجت صفحهٔ اصلی مبلغ را نشان نمی‌دهد. این قفل جلوی باز کردن برنامه را می‌گیرد، ولی پایگاه داده را رمزنگاری نمی‌کند. پیامک‌های بانکی جدید هنگام قفل بودن هم ثبت می‌شوند.

## حالت نمونه

نمونه در یک پایگاه دادهٔ جدا در حافظه اجرا می‌شود. با خروج از نمونه، تراکنش‌های ساختگی و تغییرات آن پاک می‌شوند و در پشتیبان شما قرار نمی‌گیرند. اگر از قبل مجوز دریافت پیامک داده باشید، پیامک‌های بانکی جدید همچنان در دفتر واقعی ثبت می‌شوند، نه در نمونه.

نسخه‌های قبلی تراکنش‌های نمونه را از تراکنش‌های واقعی جدا نمی‌کردند. «حساب» برای جلوگیری از حذف اشتباهی اطلاعات، آن رکوردها را خودکار پاک نمی‌کند.

## پشتیبان و حذف داده‌ها

پشتیبان‌گیری ابری و انتقال خودکار داده‌های برنامه به دستگاه دیگر در اندروید غیرفعال شده‌اند. اگر خودتان پشتیبان بگیرید، فایل شامل رکوردها، متن پیامک‌های ذخیره‌شده، یادداشت‌ها، بودجه‌ها و قواعد دسته‌بندی است. برنامه فایل را با رمز شما و `AES-256-GCM` رمزنگاری می‌کند و در محلی که انتخاب می‌کنید می‌نویسد.

خروجی اکسل هم در محلی نوشته می‌شود که انتخاب می‌کنید، ولی رمز ندارد. تاریخ، مبلغ، دسته، یادداشت، بانک، چهار رقم آخر حساب و ماندهٔ هر تراکنش در آن هست و متن پیامک‌ها نیست.

«حذف همه‌ی داده‌ها» رکوردها، یادداشت‌ها، بودجه‌ها و قواعد دسته‌بندی را از برنامه پاک می‌کند، نه پیامک‌های گوشی یا فایل‌های پشتیبان و اکسل را. برای توقف ثبت پیامک‌های بعدی، دسترسی به پیامک را هم در تنظیمات اندروید لغو کنید.

</div>

# Hesab privacy policy

Hesab records deposits, withdrawals and balances from bank messages. You can enter everything yourself or look at sample data without granting SMS access.

## Which messages does Hesab read?

- With `READ_SMS`, Hesab reads the text, sender and time of every message in your inbox during initial setup and whenever you request another import in Settings.
- With `RECEIVE_SMS`, it checks the same information for each incoming message, even when the app is not open.

This includes personal messages. Processing happens in memory on your phone. Hesab has no internet permission and uses no ads, analytics or tracking.

## What does Hesab store?

Hesab saves a message in its local database only if it recognizes a transaction or balance notice from a verified bank sender. Each entry includes the full message, sender, time and extracted financial details. Other messages are not saved in the app or its backups.

To match a new message with its inbox copy, Hesab stores a fingerprint of the sender, text and timestamp alongside the entry. When Android supplies both send and receipt times, Hesab keeps a fingerprint for each time.

Entries you add yourself, notes, budgets and category rules are also stored on your phone. Revoking SMS access in Android settings does not erase existing data.

## App lock

If you turn on the lock in Settings, Android checks your fingerprint, face or screen lock before Hesab shows your entries. This needs the `USE_BIOMETRIC` permission. Hesab only learns that the check succeeded. It has no access to your fingerprint, face or PIN.

While the lock is on, the app's content is left out of screenshots and the recent apps list, and the home screen widget doesn't show the amount. The lock keeps others from opening the app, but it does not encrypt the database. New bank messages are still recorded while it is locked.

## Demo mode

The demo runs in a separate in-memory database. Its sample entries and edits are discarded on exit and are not included in your backups. If you already granted permission to receive SMS, new recognized bank messages still go to your own ledger, not the demo.

Older versions did not distinguish sample entries from real transactions. Hesab leaves those records in place to avoid deleting real data by mistake.

## Backups and deletion

Android cloud backup and automatic device transfer are disabled for app data. If you create a backup, it includes the entries, full saved messages, notes, budgets and category rules. Hesab encrypts the file with your password using `AES-256-GCM` and writes it to the location you choose.

An Excel export is also written where you choose, but it is not encrypted. It holds the date, amount, category, note, bank, last four account digits and balance of every transaction, and not the messages themselves.

Deleting all data in Hesab removes entries, notes, budgets and category rules from the app. It does not delete messages from your inbox or any backup or Excel files. To stop recording new messages, also revoke SMS access in Android settings.
