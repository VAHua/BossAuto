package io.github.vahuaer.bosshelper.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.extra.SuperCheckbox
import top.yukonga.miuix.kmp.extra.SuperDialog
import top.yukonga.miuix.kmp.extra.SuperSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtil
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

/** Miuix 色彩体系里没有 error 色，这里补一个在明暗主题下都醒目的危险色。 */
val MiuixError = Color(0xFFE53935)
val MiuixSuccess = Color(0xFF18864B)

@Composable
fun MiuixPageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onBackground,
                lineHeight = 34.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = MiuixTheme.colorScheme.onBackgroundVariant
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = trailing
        )
    }
}

@Composable
fun MiuixCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MiuixTheme.colorScheme.surface,
    cornerRadius: Dp = 20.dp,
    insideMargin: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = remember(cornerRadius) { SmoothRoundedCornerShape(cornerRadius) }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = color
        ) {
            Column(modifier = Modifier.padding(insideMargin), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color
        ) {
            Column(modifier = Modifier.padding(insideMargin), content = content)
        }
    }
}

@Composable
fun MiuixSectionCard(
    number: String? = null,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    MiuixCard(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (number != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(MiuixTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = number,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onPrimary
                    )
                }
                Spacer(Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
fun MiuixChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.secondaryContainer
    val fg = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun MiuixTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.tertiaryContainer,
    contentColor: Color = MiuixTheme.colorScheme.onTertiaryContainer
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
fun MiuixSegmentedTabs(
    titles: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(SmoothRoundedCornerShape(16.dp))
            .background(MiuixTheme.colorScheme.secondaryContainer)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        titles.forEachIndexed { index, title ->
            val active = index == selected
            Surface(
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f),
                shape = SmoothRoundedCornerShape(13.dp),
                color = if (active) MiuixTheme.colorScheme.surface else Color.Transparent
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.onSurfaceSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun MiuixProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(MiuixTheme.colorScheme.secondaryContainer)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(MiuixTheme.colorScheme.primary)
        )
    }
}

@Composable
fun MiuixSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        color = MiuixTheme.colorScheme.primary,
        strokeWidth = 2.dp
    )
}

@Composable
fun MiuixPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = SmoothRoundedCornerShape(if (compact) 14.dp else 16.dp),
        color = if (enabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.disabledPrimaryButton
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = if (compact) 40.dp else 48.dp)
                .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = if (compact) 8.dp else 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = if (compact) 14.sp else 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.disabledOnPrimaryButton,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MiuixTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    containerColor: Color = MiuixTheme.colorScheme.tertiaryContainer,
    contentColor: Color = MiuixTheme.colorScheme.onTertiaryContainer
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = SmoothRoundedCornerShape(if (compact) 13.dp else 15.dp),
        color = if (enabled) containerColor else MiuixTheme.colorScheme.disabledSecondaryVariant
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = if (compact) 38.dp else 44.dp)
                .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 7.dp else 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = if (compact) 13.sp else 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) contentColor else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MiuixLinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.primary,
    enabled: Boolean = true,
    fontSize: Int = 14
) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        color = if (enabled) color else MiuixTheme.colorScheme.disabledOnSurface,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1
    )
}

@Composable
fun MiuixTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    Column(modifier = modifier) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            insideMargin = DpSize(14.dp, if (singleLine) 14.dp else 12.dp),
            backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
            cornerRadius = 14.dp,
            label = label,
            labelColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            enabled = enabled,
            readOnly = readOnly,
            keyboardOptions = keyboardOptions,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            visualTransformation = visualTransformation
        )
        if (!hint.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = hint,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}

@Composable
fun MiuixSwitchRow(
    title: String,
    summary: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    SuperSwitch(
        title = title,
        summary = summary,
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
    )
}

@Composable
fun MiuixCheckRow(
    title: String,
    summary: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    SuperCheckbox(
        title = title,
        summary = summary,
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
    )
}

@Composable
fun MiuixArrowRow(
    title: String,
    summary: String? = null,
    rightText: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    SuperArrow(
        title = title,
        summary = summary,
        rightText = rightText,
        onClick = onClick,
        modifier = modifier,
        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 8.dp)
    )
}

@Composable
fun MiuixAlertDialog(
    show: MutableState<Boolean>,
    title: String,
    onDismissRequest: () -> Unit,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissText: String = "取消",
    confirmEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    SuperDialog(
        show = show,
        title = title,
        onDismissRequest = {
            // SuperDialog 通过全局 MiuixPopupUtil 弹出，必须调用 dismissDialog 才会真正关闭
            MiuixPopupUtil.dismissDialog(show)
            onDismissRequest()
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            content()
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (dismissText.isNotEmpty()) {
                    Surface(
                        onClick = {
                            MiuixPopupUtil.dismissDialog(show)
                            onDismissRequest()
                        },
                        modifier = Modifier.weight(1f),
                        shape = SmoothRoundedCornerShape(15.dp),
                        color = MiuixTheme.colorScheme.secondaryVariant
                    ) {
                        Box(
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp).padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dismissText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSecondaryVariant
                            )
                        }
                    }
                }
                if (confirmText != null && onConfirm != null) {
                    Surface(
                        onClick = {
                            onConfirm()
                            MiuixPopupUtil.dismissDialog(show)
                        },
                        enabled = confirmEnabled,
                        modifier = Modifier.weight(1f),
                        shape = SmoothRoundedCornerShape(15.dp),
                        color = if (confirmEnabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.disabledPrimaryButton
                    ) {
                        Box(
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp).padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = confirmText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (confirmEnabled) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.disabledOnPrimaryButton
                            )
                        }
                    }
                }
            }
        }
    }
}
