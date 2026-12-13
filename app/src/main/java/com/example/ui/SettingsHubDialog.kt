package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.SportsBar
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.data.AppLanguage
import com.example.data.OtherLauncher
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack

internal const val DONATION_URL = ""

@Composable
internal fun SettingsHubDialog(
    currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    onOpenLanguage: () -> Unit = {},
    onOpenFontSettings: () -> Unit,
    onOpenClockSettings: () -> Unit,
    onOpenAlphabetSettings: () -> Unit,
    onOpenIndicators: () -> Unit,
    onOpenIconStyle: () -> Unit,
    onOpenWallpaper: () -> Unit,
    onSwitchLauncher: () -> Unit = {},
    onOpenAbout: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val donationUrl = DONATION_URL.trim()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag("settings_hub_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_hub_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_hub_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_hub_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_dialog),
                        tint = SoftWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsHubRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.settings_item_language_value, currentLanguage.nativeName),
                    onClick = onOpenLanguage,
                    testTag = "settings_hub_row_language",
                )
                SettingsHubRow(
                    icon = Icons.Rounded.TextFields,
                    title = stringResource(R.string.settings_item_font_and_text),
                    onClick = onOpenFontSettings,
                    testTag = "settings_hub_row_font",
                )
                SettingsHubRow(
                    icon = Icons.Rounded.Schedule,
                    title = stringResource(R.string.settings_item_clock),
                    onClick = onOpenClockSettings,
                    testTag = "settings_hub_row_clock",
                )
                SettingsHubRow(
                    icon = Icons.Rounded.SortByAlpha,
                    title = stringResource(R.string.settings_item_alphabet),
                    onClick = onOpenAlphabetSettings,
                    testTag = "settings_hub_row_alphabet",
                )
                SettingsHubRow(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.settings_item_indicators),
                    onClick = onOpenIndicators,
                    testTag = "settings_hub_row_indicators",
                )
                SettingsHubRow(
                    icon = Icons.Rounded.Apps,
                    title = stringResource(R.string.settings_item_icon_style),
                    onClick = onOpenIconStyle,
                    testTag = "settings_hub_row_icon_style",
                )
                SettingsHubRow(
                    icon = Icons.Rounded.Wallpaper,
                    title = stringResource(R.string.settings_item_wallpaper),
                    onClick = onOpenWallpaper,
                    testTag = "settings_hub_row_wallpaper",
                )
                SettingsHubRow(
                    icon = Icons.AutoMirrored.Rounded.ExitToApp,
                    title = stringResource(R.string.settings_item_switch_launcher),
                    onClick = onSwitchLauncher,
                    testTag = "settings_hub_row_switch_launcher",
                )
                if (donationUrl.isNotEmpty()) {
                    SettingsHubRow(
                        icon = Icons.Rounded.FavoriteBorder,
                        title = stringResource(R.string.settings_item_support_author),
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(donationUrl)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                // No browser installed or unable to handle URL
                            }
                        },
                        testTag = "settings_hub_row_support",
                    )
                }
                SettingsHubRow(
                    icon = Icons.Rounded.Info,
                    title = stringResource(R.string.settings_item_about),
                    onClick = onOpenAbout,
                    testTag = "settings_hub_row_about",
                )
            }
        }
    }
}

@Composable
private fun SettingsHubRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(VoidBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SoftWhite,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = PureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MutedSilver,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
internal fun AboutVoidHomeDialog(
    onDismiss: () -> Unit,
    onShowGesturesHint: () -> Unit = {},
    onOpenDonate: () -> Unit = {},
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 380.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag("about_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.about_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("about_dialog_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("about_dialog_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_dialog),
                        tint = SoftWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VoidBlack)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite,
                    modifier = Modifier.testTag("about_app_name"),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("about_version_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.about_version_format, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver,
                        modifier = Modifier.testTag("about_app_version"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(VoidBlack)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .clickable(onClick = onShowGesturesHint)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("about_show_gestures_hint_button"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = SoftWhite,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.about_show_gestures_hint),
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MutedSilver,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(VoidBlack)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenDonate)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("about_donate_button"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SportsBar,
                    contentDescription = null,
                    tint = SoftWhite,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.about_donate_beer),
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MutedSilver,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

internal const val DONATE_PAYPAL_EMAIL = "themakara2@gmail.com"
internal const val DONATE_PAYPAL_DIRECT_URL =
    "https://www.paypal.com/donate/?business=themakara2%40gmail.com&item_name=Void+Home"
internal const val DONATE_PAYPAL_FALLBACK_URL = "https://www.paypal.com/"

internal fun openPayPalDonate(context: Context) {
    val directIntent = Intent(Intent.ACTION_VIEW, Uri.parse(DONATE_PAYPAL_DIRECT_URL)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launchedDirect = runCatching {
        context.startActivity(directIntent)
    }.isSuccess
    if (!launchedDirect) {
        val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(DONATE_PAYPAL_FALLBACK_URL)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(fallbackIntent)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DonateDialog(
    onDismiss: () -> Unit,
    onOpenPayPal: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var emailCopied by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .testTag("donate_dialog")
                .padding(horizontal = 18.dp, vertical = 18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.donate_dialog_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                    ),
                    color = PureWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("donate_dialog_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("donate_dialog_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_dialog),
                        tint = SoftWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(14.dp))
                    .background(VoidBlack)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.donate_dialog_message),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                    ),
                    color = PureWhite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("donate_dialog_message"),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianSurfaceVariant)
                        .border(
                            width = 1.dp,
                            color = PureWhite.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("PayPal", DONATE_PAYPAL_EMAIL),
                                )
                                emailCopied = true
                            },
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("donate_email_box"),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = DONATE_PAYPAL_EMAIL,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("donate_email_text"),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.donate_email_copy_hint),
                            tint = SoftWhite,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = if (emailCopied) {
                            stringResource(R.string.donate_email_copied)
                        } else {
                            stringResource(R.string.donate_email_copy_hint)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (emailCopied) PureWhite else MutedSilver,
                        modifier = Modifier.testTag("donate_email_copy_status"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurfaceVariant)
                    .border(
                        width = 1.dp,
                        color = PureWhite.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable {
                        if (onOpenPayPal != null) {
                            onOpenPayPal()
                        } else {
                            openPayPalDonate(context)
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("donate_open_paypal_button"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.donate_open_paypal),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                    ),
                    color = PureWhite,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
internal fun LanguageSelectionDialog(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 380.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag("language_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.language_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("language_dialog_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("language_dialog_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_dialog),
                        tint = SoftWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(AppLanguage.RUSSIAN, AppLanguage.ENGLISH).forEach { option ->
                    val isSelected = option == selectedLanguage
                    val label = when (option) {
                        AppLanguage.RUSSIAN -> stringResource(R.string.language_option_russian)
                        AppLanguage.ENGLISH -> stringResource(R.string.language_option_english)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) ObsidianSurfaceVariant else VoidBlack)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) PureWhite.copy(alpha = 0.55f) else HairlineBorder,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .semantics { selected = isSelected }
                            .holdToActivate(
                                shape = RoundedCornerShape(14.dp),
                                onActivate = { onSelectLanguage(option) },
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("language_option_${option.tag}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) PureWhite else SoftWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.language_option_selected_description),
                                tint = PureWhite,
                                modifier = Modifier
                                    .size(20.dp)
                                    .testTag("language_option_check_${option.tag}"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OtherLauncherChoiceDialog(
    launchers: List<OtherLauncher>,
    onSelectLauncher: (OtherLauncher) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 380.dp)
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag("launcher_choice_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.launcher_choice_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("launcher_choice_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("launcher_choice_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_dialog),
                        tint = SoftWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                launchers.forEach { launcher ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(VoidBlack)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                            .clickable { onSelectLauncher(launcher) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("launcher_choice_item_${launcher.packageName}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = launcher.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = SoftWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MutedSilver,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VoidBlack)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("launcher_choice_cancel"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.wallpaper_crop_cancel),
                    style = MaterialTheme.typography.titleMedium,
                    color = SoftWhite,
                )
            }
        }
    }
}
