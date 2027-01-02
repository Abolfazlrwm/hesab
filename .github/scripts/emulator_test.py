"""Tries the release APK on an emulator, with fictional messages.

usage: emulator_test.py PREVIOUS_APK NEXT_APK SCREENSHOT_FOLDER

First a new user starts without SMS and turns it on later. Then it updates 0.4.0, adds the widget, sends an SMS
while the app is closed, enters cash and uses the lock. Both APKs have to be signed with the same key.
"""

import subprocess
import sys
import time
import xml.etree.ElementTree as ElementTree
from pathlib import Path

PACKAGE = "io.github.abolfazlrwm.hesab"
PIN = "1234"

SADERAT = "98700719"
INBOX = [
    (SADERAT, "کارت:7731\\nخرید شتابي:3,400,000\\nمانده:40,718,902"),
    ("9820000", "بانك سامان\\nبرداشت مبلغ 95,000,000 انتقال وجه\\nاز  841-800-2203117-1\\nمانده 505,330,214"),
    (SADERAT, "انتقال: 95,000,000+\\nحساب:93315\\nمانده:120,557,000"),
    ("90000258", "بلو\\nمبلغ 5,000,000 ریال از حساب در باکس «سفر» نشست.\\nموجودی: 95,000,000 ریال"),
]
WITHDRAWAL = ("+9820004861", "بانک خاورمیانه\\nبرداشت وجه از خودپرداز\\n-1,000,000\\nمانده 12,700,410")

LOCKED = "قفل است"


def adb(*arguments):
    result = subprocess.run(["adb", *arguments], capture_output=True, encoding="utf-8", timeout=180)
    if result.returncode != 0:
        raise RuntimeError(f"adb {' '.join(arguments)}: {result.stdout}{result.stderr}")
    return result.stdout


def shell(command):
    return adb("shell", command)


def screen():
    """The texts on the screen, each with the middle of its bounds."""
    for _ in range(10):
        output = adb("exec-out", "uiautomator", "dump", "/dev/tty")
        end = output.rfind("</hierarchy>")
        if end >= 0:
            break
        time.sleep(1)
    else:
        raise RuntimeError(f"The screen can't be read: {output}")
    found = []
    for node in ElementTree.fromstring(output[output.index("<hierarchy"):end] + "</hierarchy>").iter("node"):
        left, top, right, bottom = map(int, node.get("bounds")[1:-1].replace("][", ",").split(","))
        for text in {node.get("text"), node.get("content-desc")} - {"", None}:
            found.append((text, (left + right) // 2, (top + bottom) // 2))
    return found


def wait_for(*texts, seconds=60):
    """Waits until one of the texts is on the screen and returns where it is."""
    deadline = time.monotonic() + seconds
    while True:
        visible = screen()
        for wanted in texts:
            matches = [found for found in visible if wanted.lower() in found[0].lower()]
            if matches:
                # A label can also be a part of other texts, like «ثبت» in the title «ثبت خرج».
                _, x, y = min(matches, key=lambda found: len(found[0]))
                return x, y
        if time.monotonic() > deadline:
            raise RuntimeError(f"None of {texts} appeared. The screen has {[text for text, _, _ in visible]}")
        time.sleep(1)


def tap(*texts):
    x, y = wait_for(*texts)
    shell(f"input tap {x} {y}")


def scroll_to(text):
    for _ in range(5):
        if any(text in visible for visible, _, _ in screen()):
            return
        shell("input swipe 500 1300 500 700 300")


def assert_absent(text):
    if any(text in visible for visible, _, _ in screen()):
        raise RuntimeError(f"{text} should not be on the screen")


def open_app():
    shell(f"am start -W -n {PACKAGE}/.MainActivity")


def go_home():
    shell("input keyevent KEYCODE_HOME")


def wait_for_widget(text):
    """The launcher may have put the widget on its second page."""
    try:
        wait_for(text, seconds=10)
    except RuntimeError:
        shell("input swipe 900 1000 200 1000 200")
        wait_for(text)


def open_cash_form():
    """Takes the way through the menu of the app icon."""
    for _ in range(4):
        go_home()
        # A swipe gets lost while the launcher is still moving.
        time.sleep(2)
        shell("input swipe 500 1500 500 300 300")
        time.sleep(2)
        visible = [text for text, _, _ in screen()]
        # Android 15 can also suggest the app at the bottom of the home screen, where "At a glance" is.
        if "حساب" in visible and "At a glance" not in visible:
            break
    x, y = wait_for("حساب")
    shell(f"input swipe {x} {y} {x} {y} 1500")
    tap("ثبت خرج")


def enter_pin():
    time.sleep(3)
    shell(f"input text {PIN}")
    shell("input keyevent KEYCODE_ENTER")


def inbox_size():
    """The number of messages, or None on Android 8, where the shell may not count them."""
    answer = shell("content query --uri content://sms/inbox --projection _id")
    return answer.count("Row: ") if "Row: " in answer or "No result" in answer else None


def wake_modem():
    """A fresh emulator can lose messages or deliver them late. The app has no interest in these."""
    for _ in range(6):
        before = inbox_size()
        adb("emu", "sms", "send", "100200", "hello")
        time.sleep(10)
        if before is None or inbox_size() > before:
            break
    time.sleep(10)


def send_sms(sender, text):
    """Sends it only once, because the app would count a second copy as another transaction."""
    before = inbox_size()
    adb("emu", "sms", "send", sender, text)
    if before is None:
        time.sleep(5)
        return
    for _ in range(60):
        time.sleep(1)
        if inbox_size() > before:
            return
    raise RuntimeError(f"The message from {sender} never arrived")


def start_without_sms(picture):
    open_app()
    wait_for("بدون پیامک")
    # The notification of the last message covers the top of the screen for a while.
    time.sleep(10)
    picture("new-user-1-first-screen")
    tap("بدون پیامک")
    tap("ثبت اولین خرج")
    wait_for("مبلغ")
    shell("input text 340")
    tap("هزار")
    wait_for("سیصد و چهل هزار تومان")
    time.sleep(2)
    tap("خوراک و رستوران")
    picture("new-user-2-card-payment")
    tap("ثبت")
    wait_for("کارت · ")
    picture("new-user-3-without-messages")

    tap("تنظیمات")
    tap("ثبت تراکنش‌ها از روی پیامک")
    tap("Allow")
    time.sleep(5)
    shell("input keyevent KEYCODE_BACK")
    wait_for("موجودی حساب‌ها")
    picture("new-user-4-after-turning-on-sms")
    # The inbox has the message of that payment, and it must not count again.
    tap("گزارش")
    wait_for("خوراک و رستوران")
    wait_for("۳۴۰٬۰۰۰ تومان")
    assert_absent("خرید با کارت")
    picture("new-user-5-report")
    tap("خوراک و رستوران")
    wait_for("بانک صادرات ایران")
    picture("new-user-6-category")


def main():
    previous, following, folder = sys.argv[1], sys.argv[2], Path(sys.argv[3])
    folder.mkdir(exist_ok=True)

    def picture(name):
        with open(folder / f"{name}.png", "wb") as file:
            subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=file, check=True, timeout=60)
        print(name, flush=True)

    shell("svc power stayon true")
    wake_modem()
    for message in INBOX:
        send_sms(*message)
    try:
        adb("install", following)
        start_without_sms(picture)
        adb("uninstall", PACKAGE)

        adb("install", previous)
        for permission in ("READ_SMS", "RECEIVE_SMS"):
            shell(f"pm grant {PACKAGE} android.permission.{permission}")
        # 0.4.0 counts the transfer and the box as spending and income.
        open_app()
        tap("درخواست دسترسی به پیامک‌ها")
        wait_for("۹٬۸۴۰٬۰۰۰ تومان")
        picture("1-previous-release")

        adb("install", "-r", following)
        open_app()
        wait_for("۳۴۰٬۰۰۰ تومان")
        wait_for("بین حساب‌های خودم")
        assert_absent("۹٬۸۴۰٬۰۰۰ تومان")
        picture("2-after-the-update")

        shell("input swipe 500 1300 500 800 300")
        tap("۹٬۵۰۰٬۰۰۰ تومان")
        wait_for("همین مبلغ از بانک سامان", "همین مبلغ به بانک صادرات ایران")
        picture("3-own-transfer")
        shell("input keyevent KEYCODE_BACK")
        tap("گزارش")
        wait_for("۳ تراکنش بین حساب‌های خودتان در این جمع‌ها نیست")
        picture("4-report")
        tap("خانه")

        shell("input swipe 500 800 500 1300 300")
        tap("تنظیمات")
        scroll_to("ویجت خرج این ماه")
        tap("ویجت خرج این ماه")
        tap("Add automatically", "Add to home screen")
        time.sleep(2)
        go_home()
        wait_for("۳۴۰٬۰۰۰ تومان")
        picture("5-widget")

        send_sms(*WITHDRAWAL)
        wait_for("۴۴۰٬۰۰۰ تومان")
        picture("6-widget-after-a-new-message")
        # The notification of the message covers the widget for a while.
        time.sleep(10)
        tap("ثبت خرج")
        wait_for("دریافت")
        picture("6-form-from-the-widget")

        open_cash_form()
        wait_for("مبلغ")
        shell("input text 80")
        wait_for("هشتاد تومان")
        picture("7-cash-and-the-keyboard")
        # The keyboard goes away by itself.
        tap("هزار")
        wait_for("هشتاد هزار تومان")
        time.sleep(2)
        tap("خوراک و رستوران")
        scroll_to("۱۰۰٬۰۰۰ تومان از برداشت")
        picture("8-cash-from-the-withdrawal")
        tap("روز دیگر")
        wait_for("انصراف")
        picture("9-calendar")
        tap("انصراف")
        tap("ثبت")
        # The 80,000 toman were already part of the withdrawal.
        wait_for("۴۴۰٬۰۰۰ تومان")
        tap("گزارش")
        wait_for("۸۰٬۰۰۰ تومان")
        wait_for("۲۰٬۰۰۰ تومان")
        picture("10-report-with-cash")

        shell(f"locksettings set-pin {PIN}")
        open_app()
        tap("خانه")
        tap("تنظیمات")
        scroll_to("قفل برنامه")
        tap("قفل برنامه")
        enter_pin()
        wait_for("یک دقیقه بعد از بیرون رفتن دوباره قفل می‌شود")
        go_home()
        wait_for_widget(LOCKED)
        assert_absent("۴۴۰٬۰۰۰ تومان")
        picture("11-widget-while-locked")

        time.sleep(61)
        open_app()
        time.sleep(5)
        # The first press may only close the keyboard.
        for _ in range(3):
            if any(LOCKED in visible for visible, _, _ in screen()):
                break
            shell("input keyevent KEYCODE_BACK")
            time.sleep(2)
        wait_for(LOCKED)
        assert_absent("قفل برنامه")
        tap("باز کردن")
        enter_pin()
        wait_for("یک دقیقه بعد از بیرون رفتن دوباره قفل می‌شود")

        go_home()
        time.sleep(61)
        open_cash_form()
        enter_pin()
        wait_for("مبلغ")

        crashes = adb("logcat", "-d", "-b", "crash")
        if PACKAGE in crashes:
            raise RuntimeError(crashes)
    except Exception:
        picture("failed")
        (folder / "logcat.txt").write_text(adb("logcat", "-d"), encoding="utf-8")
        raise


if __name__ == "__main__":
    main()
