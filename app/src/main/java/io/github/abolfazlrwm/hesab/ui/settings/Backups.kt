package io.github.abolfazlrwm.hesab.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/** Lets the user pick a backup file and then asks for its password. */
@Composable
fun rememberBackupRestore(onRestore: (Uri, CharArray) -> Unit): () -> Unit {
    // Android may close the app while the file picker is open, so the choice has to survive that.
    var picked by rememberSaveable { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked = it }
    picked?.let { file ->
        PasswordDialog(
            title = "رمز فایل پشتیبان",
            requireConfirmation = false,
            onDismiss = { picked = null },
            onConfirm = { password ->
                picked = null
                onRestore(file, password)
            },
        )
    }
    return { picker.launch(arrayOf("*/*")) }
}

@Composable
internal fun PasswordDialog(
    title: String,
    requireConfirmation: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (CharArray) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val valid = password.length >= 8 && (!requireConfirmation || password == repeat)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("رمز (حداقل ۸ نویسه)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                if (requireConfirmation) {
                    OutlinedTextField(
                        value = repeat,
                        onValueChange = { repeat = it },
                        label = { Text("تکرار رمز") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    Text(
                        "این رمز جایی ذخیره نمی‌شود؛ اگر فراموشش کنید پشتیبان قابل بازگردانی نیست.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onConfirm(password.toCharArray()) }) { Text("ادامه") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}
