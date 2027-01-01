package io.github.abolfazlrwm.hesab

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.graphics.drawable.IconCompat

/** Leads to the form for an entry. Shortcuts on the home screen keep this link, so it has to stay the same. */
internal const val ENTRY_LINK = "hesab://cash"

/** For the menu that opens when the app icon is held down. */
internal fun entryShortcut(context: Context): ShortcutInfoCompat {
    val open = Intent(Intent.ACTION_VIEW, Uri.parse(ENTRY_LINK), context, MainActivity::class.java)
        // The link is only followed when the activity starts, so an open app has to start over.
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    return ShortcutInfoCompat.Builder(context, "cash")
        .setShortLabel("ثبت خرج")
        .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_shortcut_cash))
        .setIntent(open)
        .build()
}
