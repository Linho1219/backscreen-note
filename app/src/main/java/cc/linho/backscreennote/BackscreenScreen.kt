package cc.linho.backscreennote

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
internal fun BackscreenScreen(
    cropEnabled: Boolean,
    onCropEnabledChange: (Boolean) -> Unit,
    onPinText: (String) -> Boolean,
    onTakePhoto: () -> Unit,
    onOpenProject: () -> Unit,
    offerOriginal: Boolean,
    onOriginalDecision: (Boolean) -> Unit,
) {
    var settingsSelected by rememberSaveable { mutableStateOf(false) }
    var writing by rememberSaveable { mutableStateOf(false) }
    val draft = rememberTextFieldState()
    BackHandler(enabled = settingsSelected && !writing) { settingsSelected = false }

    val theme = remember { ThemeController(ColorSchemeMode.System) }
    MiuixTheme(controller = theme) {
        BackscreenPages(
            settingsSelected = settingsSelected,
            onSelectSettings = { settingsSelected = it },
            cropEnabled = cropEnabled,
            onCropEnabledChange = onCropEnabledChange,
            onWrite = { writing = true },
            onTakePhoto = onTakePhoto,
            onOpenProject = onOpenProject,
        ) {
            WriteSheet(
                show = writing,
                draft = draft,
                onDismiss = { writing = false },
                onPin = onPinText,
            )
        }

        if (offerOriginal) {
            ActionDialog(
                title = stringResource(R.string.crop_unavailable),
                confirmLabel = stringResource(R.string.pin_original),
                onDismiss = { onOriginalDecision(false) },
                onConfirm = { onOriginalDecision(true) },
            ) {
                Text(stringResource(R.string.crop_unavailable_summary), style = MiuixTheme.textStyles.body2)
            }
        }
    }
}

@Composable
private fun BackscreenPages(
    settingsSelected: Boolean,
    onSelectSettings: (Boolean) -> Unit,
    cropEnabled: Boolean,
    onCropEnabledChange: (Boolean) -> Unit,
    onWrite: () -> Unit,
    onTakePhoto: () -> Unit,
    onOpenProject: () -> Unit,
    overlay: @Composable () -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    val surface = MiuixTheme.colorScheme.surface
    Scaffold(
        bottomBar = {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                GlassNavigationBar(
                    items = listOf(
                        GlassNavigationItem(
                            icon = ImageVector.vectorResource(R.drawable.ic_home),
                            label = stringResource(R.string.home),
                        ),
                        GlassNavigationItem(
                            icon = ImageVector.vectorResource(R.drawable.ic_settings),
                            label = stringResource(R.string.settings),
                        ),
                    ),
                    selectedIndex = if (settingsSelected) 1 else 0,
                    onSelect = { onSelectSettings(it == 1) },
                    backdrop = backdrop,
                    modifier = Modifier.widthIn(max = 232.dp).fillMaxWidth(),
                )
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = settingsSelected,
            modifier = Modifier.fillMaxSize().layerBackdrop(backdrop).background(surface).padding(padding).clipToBounds(),
            transitionSpec = {
                val direction = if (targetState) SlideDirection.Left else SlideDirection.Right
                slideIntoContainer(direction, tween(280)) togetherWith slideOutOfContainer(direction, tween(280))
            },
            label = "page slide",
        ) { showSettings ->
            Column(Modifier.fillMaxSize()) {
                Text(
                    text = stringResource(if (showSettings) R.string.settings else R.string.app_name),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp)
                        .semantics { heading() },
                    style = MiuixTheme.textStyles.title3,
                    textAlign = TextAlign.Center,
                )
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()
                            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (showSettings) {
                            CropPreference(cropEnabled, onCropEnabledChange)
                            AboutSection(onOpenProject)
                        } else {
                            HomeAction(R.string.write_text, R.drawable.ic_text, onWrite)
                            HomeAction(R.string.take_photo, R.drawable.ic_camera, onTakePhoto)
                        }
                    }
                }
            }
        }
        overlay()
    }
}

@Composable
private fun HomeAction(label: Int, icon: Int, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        colors = CardDefaults.defaultColors(color = colors.surfaceContainer),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 88.dp).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(46.dp)
                    .background(colors.primary.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(ImageVector.vectorResource(icon), null, Modifier.size(24.dp), tint = colors.primary)
            }
            Text(
                text = stringResource(label),
                style = MiuixTheme.textStyles.title3,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_chevron),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colors.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun CropPreference(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) { enabled ->
                onCheckedChange(enabled)
                haptics.performHapticFeedback(if (enabled) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            }
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.crop_after_capture), style = MiuixTheme.textStyles.headline1)
                Text(
                    text = stringResource(R.string.crop_after_capture_summary),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun AboutSection(onOpenProject: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Column {
        SmallTitle(stringResource(R.string.about), Modifier.semantics { heading() })
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            colors = CardDefaults.defaultColors(color = colors.surfaceContainer),
            pressFeedbackType = PressFeedbackType.Sink,
            onClick = onOpenProject,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.project_address), style = MiuixTheme.textStyles.headline1)
                    Text(
                        text = stringResource(R.string.project_url),
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_chevron),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = colors.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun WriteSheet(
    show: Boolean,
    draft: TextFieldState,
    onDismiss: () -> Unit,
    onPin: (String) -> Boolean,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val dismiss = {
        keyboard?.hide()
        onDismiss()
    }
    OverlayBottomSheet(
        show = show,
        title = stringResource(R.string.write_text),
        backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
        insideMargin = DpSize(24.dp, 16.dp),
        onDismissRequest = dismiss,
    ) {
        val focusRequester = remember { FocusRequester() }
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TextField(
                state = draft,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                label = stringResource(R.string.text_hint),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 5),
            )
            ActionButtons(
                confirmLabel = stringResource(R.string.pin),
                confirmEnabled = draft.text.isNotBlank(),
                onCancel = dismiss,
                onConfirm = {
                    val text = draft.text.toString()
                    if (text.isNotBlank() && onPin(text)) {
                        dismiss()
                        draft.edit { replace(0, length, "") }
                    }
                },
            )
        }
        LaunchedEffect(show) {
            if (show) {
                focusRequester.requestFocus()
                keyboard?.show()
            }
        }
    }
}

@Composable
private fun ActionDialog(
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            cornerRadius = 26.dp,
            colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(title, Modifier.semantics { heading() }, style = MiuixTheme.textStyles.title3)
                content()
                ActionButtons(confirmLabel, onCancel = onDismiss, onConfirm = onConfirm)
            }
        }
    }
}

@Composable
private fun ActionButtons(
    confirmLabel: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(
            text = stringResource(R.string.cancel),
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onCancel()
            },
            modifier = Modifier.weight(1f),
        )
        TextButton(
            text = confirmLabel,
            modifier = Modifier.weight(1f),
            enabled = confirmEnabled,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onConfirm()
            },
            colors = ButtonDefaults.textButtonColorsPrimary(),
        )
    }
}
