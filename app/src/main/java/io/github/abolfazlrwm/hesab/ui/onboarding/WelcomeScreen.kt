package io.github.abolfazlrwm.hesab.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.abolfazlrwm.hesab.R
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.ui.ShareBar
import io.github.abolfazlrwm.hesab.ui.icon

// On a lower screen the picture would push the last choice over the edge.
private val ROOM_FOR_THE_PICTURE = 650.dp

@Composable
fun WelcomeScreen(
    busy: Boolean,
    message: String?,
    onMessageShown: () -> Unit,
    onSms: () -> Unit,
    onWithoutSms: () -> Unit,
    onRestore: () -> Unit,
    onDemo: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            onMessageShown()
        }
    }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        BoxWithConstraints(Modifier.padding(padding)) {
            val showPicture = maxHeight >= ROOM_FOR_THE_PICTURE
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon()
                    Column {
                        Text(
                            stringResource(R.string.app_name),
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("ببینید هر ماه پولتان کجا رفته", style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (showPicture) ReportPicture()
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Choice(
                    icon = Icons.Outlined.Sms,
                    title = "ثبت خودکار از پیامک بانک",
                    body = "خرج و واریز خودشان ثبت می‌شوند. اول می‌خوانید کدام پیامک‌ها بررسی می‌شوند.",
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    enabled = !busy,
                    onClick = onSms,
                )
                Choice(
                    icon = Icons.Outlined.EditNote,
                    title = "بدون پیامک",
                    body = "خرج‌ها را خودتان با چند لمس می‌نویسید. ثبت خودکار را بعداً هم می‌شود روشن کرد.",
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    enabled = !busy,
                    onClick = onWithoutSms,
                )
                Column {
                    val noPadding = PaddingValues(0.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        TextButton(onRestore, enabled = !busy, contentPadding = noPadding) { Text("پشتیبان دارم") }
                        TextButton(onDemo, enabled = !busy, contentPadding = noPadding) { Text("دیدن با دادهٔ نمونه") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "«حساب» مجوز اینترنت ندارد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onOpenPrivacy, contentPadding = noPadding) { Text("حریم خصوصی") }
                    }
                }
            }
        }
    }
}

/** The launcher icon. A launcher also shows the middle two thirds of each layer. */
@Composable
private fun AppIcon() {
    Box(
        Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(colorResource(R.color.ic_launcher_background)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize(84.dp),
        )
    }
}

@Composable
private fun Choice(
    icon: ImageVector,
    title: String,
    body: String,
    color: Color,
    contentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick,
        Modifier.fillMaxWidth(),
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        color = color,
        contentColor = contentColor,
    ) {
        Row(
            Modifier.heightIn(min = 96.dp).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
        }
    }
}

/** What a monthly report looks like, without any numbers. The bars grow when the screen opens. */
@Composable
private fun ReportPicture() {
    val growth = remember { Animatable(0f) }
    LaunchedEffect(Unit) { growth.animateTo(1f, tween(durationMillis = 900)) }
    val shares = listOf(Category.HOUSING to 0.9f, Category.FOOD to 0.6f, Category.TRANSPORT to 0.35f)
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(20.dp))
            .padding(16.dp)
            .clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for ((category, share) in shares) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        category.icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ShareBar(share * growth.value, MaterialTheme.colorScheme.primary)
            }
        }
    }
}
