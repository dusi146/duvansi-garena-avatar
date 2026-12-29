package io.github.yakayna.garenaavatar.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yakayna.garenaavatar.AppScreen
import io.github.yakayna.garenaavatar.CaptchaPrompt
import io.github.yakayna.garenaavatar.MainViewModel
import io.github.yakayna.garenaavatar.R
import io.github.yakayna.garenaavatar.SavedAccount
import io.github.yakayna.garenaavatar.ui.intro.DuvansiIntroOverlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DONATE_BANK = "Techcombank"
private const val DONATE_NUMBER = "9991462006"
private const val FACEBOOK_URL = "https://www.facebook.com/dusi146/"
private const val FACEBOOK_LABEL = "facebook.com/dusi146"

private val SmoothEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

@Composable
fun AvatarApp(vm: MainViewModel) {
    var headerWordmarkTopPx by remember { mutableFloatStateOf(0f) }
    var entranceTriggered by remember { mutableStateOf(false) }

    val shellContent: @Composable (restingWordmarkAlpha: Float) -> Unit = { wordmarkAlpha ->
        AppShell(
            vm = vm,
            wordmarkAlpha = wordmarkAlpha,
            entranceActive = entranceTriggered || !vm.showIntro,
            onWordmarkPositioned = { headerWordmarkTopPx = it },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (vm.showIntro) {
            DuvansiIntroOverlay(
                isDark = vm.isDark,
                headerSlotTopPx = headerWordmarkTopPx,
                onRevealStart = { entranceTriggered = true },
                onIntroComplete = vm::onIntroComplete,
            ) { revealProgress ->
                val restingAlpha = if (revealProgress > 0.90f) {
                    ((revealProgress - 0.90f) / 0.10f).coerceIn(0f, 1f)
                } else {
                    0f
                }
                shellContent(restingAlpha)
            }
        } else {
            shellContent(1f)
        }

        // Keep last crop session briefly so exit animation fades smoothly without leaking.
        var lastCropSession by remember { mutableStateOf(vm.cropSession) }
        LaunchedEffect(vm.cropSession) {
            if (vm.cropSession != null) {
                lastCropSession = vm.cropSession
            } else {
                delay(240)
                lastCropSession = null
            }
        }

        // Global Liquid Glass overlays (Crop, Menu, Captcha, Success).
        GlassModalOverlay(
            visible = vm.cropSession != null,
            onDismiss = {},
        ) {
            lastCropSession?.let { session ->
                ImageCropDialogContent(
                    session = session,
                    initialCircular = vm.previewCircular,
                    onCancel = vm::dismissCrop,
                    onConfirm = vm::confirmCrop,
                )
            }
        }

        GlassModalOverlay(
            visible = vm.menuVisible,
            onDismiss = vm::closeMenu,
        ) {
            MenuDialogContent(vm = vm)
        }

        GlassModalOverlay(
            visible = vm.captcha != null,
            onDismiss = vm::cancelCaptcha,
        ) {
            vm.captcha?.let { prompt ->
                CaptchaDialogContent(prompt = prompt, vm = vm)
            }
        }

        GlassModalOverlay(
            visible = vm.successVisible,
            onDismiss = vm::dismissSuccess,
        ) {
            SuccessDialogContent(preview = vm.previewImage, onDone = vm::dismissSuccess)
        }
    }
}

@Composable
private fun AppShell(
    vm: MainViewModel,
    wordmarkAlpha: Float,
    entranceActive: Boolean,
    onWordmarkPositioned: (Float) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LiquidBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            GlassHeaderBar(
                wordmarkAlpha = wordmarkAlpha,
                onWordmarkPositioned = onWordmarkPositioned,
                onMenuClick = vm::openMenu,
            )

            AnimatedContent(
                targetState = vm.screen,
                transitionSpec = {
                    val forward = targetState == AppScreen.CHANGER
                    val slideIn = slideInHorizontally(
                        animationSpec = tween(420, easing = SmoothEase),
                        initialOffsetX = { if (forward) it / 4 else -it / 4 },
                    ) + fadeIn(tween(320)) + scaleIn(
                        initialScale = 0.97f,
                        animationSpec = tween(420, easing = SmoothEase),
                    )
                    val slideOut = slideOutHorizontally(
                        animationSpec = tween(320, easing = SmoothEase),
                        targetOffsetX = { if (forward) -it / 5 else it / 5 },
                    ) + fadeOut(tween(220)) + scaleOut(
                        targetScale = 0.97f,
                        animationSpec = tween(320, easing = SmoothEase),
                    )
                    slideIn togetherWith slideOut
                },
                label = "screen_transition",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { currentScreen ->
                when (currentScreen) {
                    AppScreen.LOGIN -> LoginScreen(vm = vm, entranceActive = entranceActive)
                    AppScreen.CHANGER -> AvatarChangerScreen(vm = vm)
                }
            }
        }
    }
}

@Composable
private fun StaggeredReveal(
    visible: Boolean,
    delayMs: Int,
    content: @Composable () -> Unit,
) {
    var shown by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible && !shown) {
            delay(delayMs.toLong())
            shown = true
        }
    }
    val offsetY by animateDpAsState(
        targetValue = if (shown) 0.dp else 32.dp,
        animationSpec = tween(durationMillis = 720, easing = SmoothEase),
        label = "stagger_y",
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 420),
        label = "stagger_a",
    )
    Box(
        modifier = Modifier
            .offset(y = offsetY)
            .graphicsLayer { this.alpha = alpha },
    ) {
        content()
    }
}

@Composable
private fun LoginScreen(
    vm: MainViewModel,
    entranceActive: Boolean,
) {
    val p = DuvansiTheme.palette
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val passwordFocus = remember { FocusRequester() }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(top = 26.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
        ) {
            StaggeredReveal(visible = entranceActive, delayMs = 420) {
                BasicText(
                    text = stringResource(R.string.login_title),
                    style = TextStyle(
                        fontFamily = AppFonts.Display,
                        fontWeight = FontWeight.Medium,
                        fontSize = 24.sp,
                        color = p.textPrimary,
                    ),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Spacer(Modifier.height(20.dp))

            StaggeredReveal(visible = entranceActive, delayMs = 500) {
                GlassCard(
                    cornerRadius = 30.dp,
                    contentPadding = PaddingValues(20.dp),
                ) {
                    GlassTextField(
                        value = vm.username,
                        onValueChange = vm::onUsernameChange,
                        placeholder = stringResource(R.string.field_account_label),
                        enabled = !vm.busy,
                        leadingIcon = AppIcons.User,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { passwordFocus.requestFocus() },
                        ),
                    )

                    Spacer(Modifier.height(12.dp))

                    GlassTextField(
                        value = vm.password,
                        onValueChange = vm::onPasswordChange,
                        placeholder = stringResource(R.string.field_password_label),
                        enabled = !vm.busy,
                        leadingIcon = AppIcons.Lock,
                        modifier = Modifier.focusRequester(passwordFocus),
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                keyboard?.hide()
                                focusManager.clearFocus()
                                vm.submitLogin()
                            },
                        ),
                        trailing = {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        enabled = !vm.busy,
                                        onClick = { passwordVisible = !passwordVisible },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    imageVector = if (passwordVisible) AppIcons.EyeOff else AppIcons.Eye,
                                    contentDescription = stringResource(
                                        if (passwordVisible) R.string.password_hide else R.string.password_show,
                                    ),
                                    colorFilter = ColorFilter.tint(p.textSecondary),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        },
                    )

                    Spacer(Modifier.height(14.dp))

                    // Minimal remember toggle.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = !vm.busy,
                                role = Role.Checkbox,
                                onClick = vm::toggleRememberAccount,
                            )
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassMiniCheckbox(checked = vm.rememberAccount)
                        Spacer(Modifier.width(10.dp))
                        BasicText(
                            text = stringResource(R.string.login_remember),
                            style = TextStyle(
                                fontFamily = AppFonts.Body,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.5.sp,
                                color = p.textSecondary,
                            ),
                        )
                    }

                    AnimatedVisibility(
                        visible = vm.errorCode != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        ErrorPill(
                            code = vm.errorCode,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    GlassPrimaryButton(
                        text = stringResource(R.string.action_login),
                        loadingText = stringResource(R.string.action_logging_in),
                        loading = vm.busy,
                        enabled = !vm.busy,
                        onClick = {
                            keyboard?.hide()
                            focusManager.clearFocus()
                            vm.submitLogin()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (vm.savedAccounts.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                StaggeredReveal(visible = entranceActive, delayMs = 580) {
                    SavedAccountsCard(
                        accounts = vm.savedAccounts,
                        enabled = !vm.busy,
                        onSelect = { saved ->
                            keyboard?.hide()
                            focusManager.clearFocus()
                            vm.loginWithSavedAccount(saved)
                        },
                        onRemove = vm::removeSavedAccount,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassMiniCheckbox(checked: Boolean) {
    val p = DuvansiTheme.palette
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "chk_scale",
    )
    Box(
        modifier = Modifier
            .size(21.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(7.dp))
            .background(
                if (checked) {
                    Brush.linearGradient(listOf(p.primary, p.primaryEnd))
                } else {
                    Brush.linearGradient(listOf(p.fieldBg, p.fieldBg))
                },
            )
            .border(
                width = 1.dp,
                color = if (checked) Color.White.copy(alpha = 0.35f) else p.glassBorderTop,
                shape = RoundedCornerShape(7.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Image(
                imageVector = AppIcons.Check,
                contentDescription = null,
                colorFilter = ColorFilter.tint(p.onPrimary),
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun SavedAccountsCard(
    accounts: List<SavedAccount>,
    enabled: Boolean,
    onSelect: (SavedAccount) -> Unit,
    onRemove: (SavedAccount) -> Unit,
) {
    val p = DuvansiTheme.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        BasicText(
            text = stringResource(R.string.saved_accounts_title),
            style = TextStyle(
                fontFamily = AppFonts.Body,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = p.textSecondary,
            ),
            modifier = Modifier.padding(start = 8.dp, bottom = 10.dp),
        )
        GlassCard(
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 8.dp),
        ) {
            accounts.forEachIndexed { index, saved ->
                SavedAccountRow(
                    account = saved,
                    enabled = enabled,
                    onClick = { onSelect(saved) },
                    onRemove = { onRemove(saved) },
                )
                if (index < accounts.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .height(0.8.dp)
                            .background(p.divider),
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedAccountRow(
    account: SavedAccount,
    enabled: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val p = DuvansiTheme.palette
    val initial = remember(account.username) {
        account.username.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "G"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(p.primary.copy(alpha = 0.85f), p.primaryEnd.copy(alpha = 0.85f))))
                .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = initial,
                style = TextStyle(
                    fontFamily = AppFonts.Display,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = p.onPrimary,
                ),
            )
        }
        Spacer(Modifier.width(12.dp))
        BasicText(
            text = account.username,
            style = TextStyle(
                fontFamily = AppFonts.Body,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                color = p.textPrimary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                imageVector = AppIcons.Close,
                contentDescription = stringResource(R.string.action_remove_account),
                colorFilter = ColorFilter.tint(p.textTertiary),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun AvatarChangerScreen(vm: MainViewModel) {
    val p = DuvansiTheme.palette
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.onImagePicked(uri)
    }
    val launchPicker: () -> Unit = {
        if (!vm.busy && !vm.imageBusy) {
            try {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } catch (_: ActivityNotFoundException) {
                vm.reportPickerError()
            }
        }
    }

    val previewCorner by animateDpAsState(
        targetValue = if (vm.previewCircular) 110.dp else 36.dp,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "preview_corner",
    )
    val controlsEnabled = !vm.busy && !vm.imageBusy

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Compact active account pill.
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(p.glassFill)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(listOf(p.glassBorderTop, p.glassBorderBottom)),
                        shape = CircleShape,
                    )
                    .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(p.primary, p.primaryEnd))),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = vm.activeAccount.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "G",
                        style = TextStyle(
                            fontFamily = AppFonts.Display,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = p.onPrimary,
                        ),
                    )
                }
                Spacer(Modifier.width(9.dp))
                BasicText(
                    text = vm.activeAccount,
                    style = TextStyle(
                        fontFamily = AppFonts.Body,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = p.textPrimary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(20.dp))

            // Main Liquid Glass Avatar Card.
            GlassCard(
                cornerRadius = 32.dp,
                contentPadding = PaddingValues(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val previewShape = RoundedCornerShape(previewCorner)
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .shadow(
                                elevation = 20.dp,
                                shape = previewShape,
                                ambientColor = p.shadowColor,
                                spotColor = p.shadowColor,
                            )
                            .clip(previewShape)
                            .background(p.fieldBg)
                            .border(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(
                                    listOf(p.glassBorderTop, p.primary.copy(alpha = 0.25f), p.glassBorderBottom),
                                ),
                                shape = previewShape,
                            )
                            .clickable(
                                enabled = controlsEnabled,
                                role = Role.Button,
                                onClick = {
                                    if (vm.previewImage != null) {
                                        vm.togglePreviewShape()
                                    } else {
                                        launchPicker()
                                    }
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        val preview = vm.previewImage
                        when {
                            vm.imageBusy -> LiquidSpinner(color = p.primary, size = 34.dp)
                            preview != null -> Image(
                                bitmap = preview,
                                contentDescription = stringResource(R.string.avatar_preview_description_ready),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(p.primary.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        imageVector = AppIcons.Photo,
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(p.primary),
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                BasicText(
                                    text = stringResource(R.string.action_choose_photo),
                                    style = TextStyle(
                                        fontFamily = AppFonts.Body,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.5.sp,
                                        color = p.textSecondary,
                                    ),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    if (vm.canRecrop && vm.imageReady) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GlassSecondaryButton(
                                text = stringResource(R.string.action_change_photo),
                                icon = AppIcons.Photo,
                                enabled = controlsEnabled,
                                onClick = launchPicker,
                                modifier = Modifier.weight(1f),
                            )
                            GlassSecondaryButton(
                                text = stringResource(R.string.action_recrop),
                                icon = AppIcons.Crop,
                                enabled = controlsEnabled,
                                onClick = vm::reopenCrop,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        GlassSecondaryButton(
                            text = stringResource(
                                if (vm.imageReady) R.string.action_change_photo else R.string.action_choose_photo,
                            ),
                            icon = AppIcons.Photo,
                            enabled = controlsEnabled,
                            onClick = launchPicker,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    AnimatedVisibility(
                        visible = vm.errorCode != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        ErrorPill(
                            code = vm.errorCode,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    GlassPrimaryButton(
                        text = stringResource(R.string.action_submit),
                        loadingText = stringResource(R.string.action_submitting),
                        loading = vm.busy,
                        enabled = controlsEnabled && vm.imageReady,
                        onClick = vm::submitAvatar,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorPill(
    code: String?,
    modifier: Modifier = Modifier,
) {
    val p = DuvansiTheme.palette
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(p.errorBg)
            .border(1.dp, p.error.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        BasicText(
            text = stringResource(errorMessageRes(code)),
            style = TextStyle(
                fontFamily = AppFonts.Body,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = p.errorText,
            ),
        )
    }
}

@Composable
private fun MenuDialogContent(vm: MainViewModel) {
    val p = DuvansiTheme.palette
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }

    GlassCard(
        cornerRadius = 30.dp,
        strong = true,
        contentPadding = PaddingValues(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = "Menu",
                style = TextStyle(
                    fontFamily = AppFonts.Display,
                    fontWeight = FontWeight.Medium,
                    fontSize = 20.sp,
                    color = p.textPrimary,
                ),
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                icon = AppIcons.Close,
                contentDescription = stringResource(R.string.action_close),
                onClick = vm::closeMenu,
                size = 36.dp,
            )
        }

        Spacer(Modifier.height(18.dp))

        BasicText(
            text = stringResource(R.string.menu_theme),
            style = TextStyle(
                fontFamily = AppFonts.Body,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = p.textSecondary,
            ),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        GlassThemeToggle(
            isDark = vm.isDark,
            onSelectDark = vm::setDarkMode,
        )

        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.8.dp)
                .background(p.divider),
        )
        Spacer(Modifier.height(16.dp))

        // Donate Techcombank with official VietQR code.
        DonateVietQrCard(
            copied = copied,
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Techcombank", DONATE_NUMBER))
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                copied = true
                scope.launch {
                    delay(1800)
                    copied = false
                }
            },
        )

        Spacer(Modifier.height(10.dp))

        // Facebook contact card.
        MenuLinkCard(
            icon = AppIcons.ExternalLink,
            label = "Facebook",
            value = FACEBOOK_LABEL,
            trailingIcon = AppIcons.ExternalLink,
            trailingTint = p.primary,
            onClick = {
                runCatching { uriHandler.openUri(FACEBOOK_URL) }
            },
        )

        if (vm.screen == AppScreen.CHANGER && vm.activeAccount.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.8.dp)
                    .background(p.divider),
            )
            Spacer(Modifier.height(16.dp))
            GlassSecondaryButton(
                text = stringResource(R.string.action_logout),
                icon = AppIcons.Logout,
                tint = p.error,
                onClick = vm::logout,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DonateVietQrCard(
    copied: Boolean,
    onCopy: () -> Unit,
) {
    val p = DuvansiTheme.palette
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.glassFillSubtle)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(p.glassBorderTop, p.glassBorderBottom)),
                shape = shape,
            )
            .clickable(role = Role.Button, onClick = onCopy)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(164.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.donate_vietqr),
                contentDescription = "VietQR Techcombank $DONATE_NUMBER",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                BasicText(
                    text = "Donate · $DONATE_BANK",
                    style = TextStyle(
                        fontFamily = AppFonts.Body,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = p.textSecondary,
                    ),
                )
                BasicText(
                    text = DONATE_NUMBER,
                    style = TextStyle(
                        fontFamily = AppFonts.Body,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = p.textPrimary,
                    ),
                )
            }
            Image(
                imageVector = if (copied) AppIcons.Check else AppIcons.Copy,
                contentDescription = null,
                colorFilter = ColorFilter.tint(if (copied) p.success else p.primary),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun MenuLinkCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    trailingTint: Color,
    onClick: () -> Unit,
) {
    val p = DuvansiTheme.palette
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.glassFillSubtle)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(p.glassBorderTop, p.glassBorderBottom)),
                shape = shape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(p.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                imageVector = icon,
                contentDescription = null,
                colorFilter = ColorFilter.tint(p.primary),
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = label,
                style = TextStyle(
                    fontFamily = AppFonts.Body,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = p.textSecondary,
                ),
            )
            BasicText(
                text = value,
                style = TextStyle(
                    fontFamily = AppFonts.Body,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = p.textPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Image(
            imageVector = trailingIcon,
            contentDescription = null,
            colorFilter = ColorFilter.tint(trailingTint),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun CaptchaDialogContent(prompt: CaptchaPrompt, vm: MainViewModel) {
    val p = DuvansiTheme.palette
    val focusRequester = remember { FocusRequester() }
    var answer by remember(prompt.handle, prompt.image) { mutableStateOf("") }

    LaunchedEffect(prompt.handle, prompt.image) {
        focusRequester.requestFocus()
    }

    GlassCard(
        cornerRadius = 30.dp,
        strong = true,
        contentPadding = PaddingValues(20.dp),
    ) {
        BasicText(
            text = stringResource(R.string.captcha_title),
            style = TextStyle(
                fontFamily = AppFonts.Display,
                fontWeight = FontWeight.Medium,
                fontSize = 19.sp,
                color = p.textPrimary,
            ),
        )
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = prompt.image,
                contentDescription = stringResource(R.string.captcha_image_description),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .padding(horizontal = 12.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        GlassTextField(
            value = answer,
            onValueChange = {
                answer = it
                vm.clearCaptchaInputError()
            },
            placeholder = stringResource(R.string.captcha_input_label),
            enabled = !vm.captchaBusy,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (!vm.captchaBusy) vm.submitCaptcha(answer)
                },
            ),
            modifier = Modifier.focusRequester(focusRequester),
        )
        if (prompt.errorCode != null) {
            ErrorPill(
                code = prompt.errorCode,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassSecondaryButton(
                text = stringResource(R.string.action_cancel),
                enabled = !vm.captchaBusy,
                onClick = vm::cancelCaptcha,
                modifier = Modifier.weight(1f),
            )
            GlassPrimaryButton(
                text = stringResource(R.string.action_verify),
                loadingText = stringResource(R.string.captcha_retrying),
                loading = vm.captchaBusy,
                enabled = !vm.captchaBusy,
                onClick = { vm.submitCaptcha(answer) },
                height = 48.dp,
                cornerRadius = 20.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SuccessDialogContent(
    preview: ImageBitmap?,
    onDone: () -> Unit,
) {
    val p = DuvansiTheme.palette
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    GlassCard(
        cornerRadius = 30.dp,
        strong = true,
        contentPadding = PaddingValues(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (preview != null) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Image(
                        bitmap = preview,
                        contentDescription = stringResource(R.string.success_preview_description),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .border(2.dp, p.success.copy(alpha = 0.65f), CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(p.success)
                            .border(2.dp, p.glassFillStrong, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            imageVector = AppIcons.Check,
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            BasicText(
                text = stringResource(R.string.success_title),
                style = TextStyle(
                    fontFamily = AppFonts.Display,
                    fontWeight = FontWeight.Medium,
                    fontSize = 20.sp,
                    color = p.textPrimary,
                    textAlign = TextAlign.Center,
                ),
            )
            Spacer(Modifier.height(20.dp))
            GlassPrimaryButton(
                text = stringResource(R.string.action_done),
                onClick = onDone,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@StringRes
private fun errorMessageRes(code: String?): Int = when (code) {
    "missing_username" -> R.string.err_missing_username
    "missing_password" -> R.string.err_missing_password
    "missing_image" -> R.string.err_missing_image
    "image_loading" -> R.string.err_image_loading
    "image_unreadable" -> R.string.err_image_unreadable
    "image_picker_unavailable" -> R.string.err_image_picker_unavailable
    "image_busy" -> R.string.err_image_busy
    "image_too_large" -> R.string.err_image_too_large
    "unsupported_format" -> R.string.err_unsupported_format
    "captcha_empty" -> R.string.err_captcha_empty
    "captcha_wrong" -> R.string.err_captcha_wrong
    "captcha_fetch_failed" -> R.string.err_captcha_fetch
    "captcha_required" -> R.string.err_captcha_required
    "login_rejected" -> R.string.err_login_rejected
    "network_error" -> R.string.err_network
    "server_error" -> R.string.err_server
    "http_error" -> R.string.err_http
    "invalid_image" -> R.string.err_invalid_image
    "invalid_state" -> R.string.err_invalid_state
    "integrity_error" -> R.string.err_integrity
    "invalid_argument" -> R.string.err_invalid_argument
    "not_logged_in" -> R.string.err_not_logged_in
    "internal_error" -> R.string.err_internal
    else -> R.string.err_generic
}
