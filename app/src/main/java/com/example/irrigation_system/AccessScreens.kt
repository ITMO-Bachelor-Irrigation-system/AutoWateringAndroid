package com.example.irrigation_system

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.irrigation_system.ui.theme.Forest
import com.example.irrigation_system.ui.theme.Muted
import com.example.irrigation_system.ui.theme.Paper
import com.example.irrigation_system.ui.theme.SoftGreen
import kotlinx.coroutines.launch

private enum class AccessPage { WELCOME, LOGIN, REGISTER, RECOVER, EMAIL }

@Composable
fun AccessScreens(
    repository: IrrigationRepository,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(AccessPage.WELCOME) }
    var recoveryEmail by rememberSaveable { mutableStateOf("") }

    fun goBack() {
        page = when (page) {
            AccessPage.RECOVER, AccessPage.EMAIL -> AccessPage.LOGIN
            else -> AccessPage.WELCOME
        }
    }

    BackHandler(page != AccessPage.WELCOME, ::goBack)
    Surface(Modifier.fillMaxSize(), color = Paper) {
        key(page) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AccessHeader(page == AccessPage.WELCOME, language, onLanguageChange, ::goBack)
                    when (page) {
                        AccessPage.WELCOME -> {
                            Image(
                                painterResource(R.drawable.welcome_plants),
                                contentDescription = stringResource(R.string.welcome_image),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().aspectRatio(1.04f).clip(
                                    RoundedCornerShape(topStart = 100.dp, topEnd = 100.dp,
                                        bottomStart = 20.dp, bottomEnd = 20.dp)
                                ),
                            )
                            PageTitle(stringResource(R.string.welcome_title),
                                stringResource(R.string.welcome_intro))
                            MainButton(stringResource(R.string.create_account), { page = AccessPage.REGISTER })
                            OutlinedButton({ page = AccessPage.LOGIN }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = FieldShape) { Text(stringResource(R.string.sign_in)) }
                            TextButton(repository::openDemo, Modifier.align(Alignment.CenterHorizontally)) {
                                Text(stringResource(R.string.try_demo))
                            }
                        }
                        AccessPage.LOGIN, AccessPage.REGISTER -> Credentials(
                            registration = page == AccessPage.REGISTER,
                            repository = repository,
                            onToggle = { page = if (page == AccessPage.LOGIN) AccessPage.REGISTER else AccessPage.LOGIN },
                            onRecover = { email -> recoveryEmail = email; page = AccessPage.RECOVER },
                        )
                        AccessPage.RECOVER -> Recover(recoveryEmail, { recoveryEmail = it },
                            onSend = { page = AccessPage.EMAIL }, onLogin = { page = AccessPage.LOGIN })
                        AccessPage.EMAIL -> RecoveryResult(recoveryEmail,
                            onLogin = { page = AccessPage.LOGIN }, onEdit = { page = AccessPage.RECOVER })
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessHeader(
    welcome: Boolean,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onBack: () -> Unit,
) {
    val back = stringResource(R.string.back)
    Box(Modifier.fillMaxWidth().height(52.dp)) {
        GardenIcon(Glyph.PLANT, Modifier.align(if (welcome) Alignment.CenterStart else Alignment.Center)
            .size(26.dp))
        if (welcome) {
            val otherLanguage = if (language == AppLanguage.RUSSIAN) AppLanguage.ENGLISH else AppLanguage.RUSSIAN
            TextButton({ onLanguageChange(otherLanguage) }, Modifier.align(Alignment.CenterEnd)) {
                Text(otherLanguage.label)
            }
        } else {
            IconButton(onBack, Modifier.align(Alignment.CenterStart)
                .semantics { contentDescription = back }) {
                GardenIcon(Glyph.BACK, Modifier.size(22.dp), Forest)
            }
        }
    }
}

@Composable
private fun ColumnScope.Credentials(
    registration: Boolean,
    repository: IrrigationRepository,
    onToggle: () -> Unit,
    onRecover: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    if (!registration) {
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.welcome_back), style = MaterialTheme.typography.labelLarge, color = Forest)
    }
    if (registration) {
        PageTitle(stringResource(R.string.create_account), stringResource(R.string.register_intro))
        Field(stringResource(R.string.your_name), name, { name = it.take(150) }, placeholder = stringResource(R.string.name_example))
    } else {
        PageTitle(stringResource(R.string.sign_in_title), stringResource(R.string.sign_in_intro))
    }
    Field(stringResource(R.string.email), email, { email = it.take(254) }, placeholder = "you@example.com",
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
    Field(stringResource(R.string.password), password, { password = it.take(128) }, placeholder = stringResource(R.string.password_hint),
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Password),
        transform = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailing = { TextButton({ visible = !visible }) { Text(if (visible) stringResource(R.string.hide) else stringResource(R.string.show)) } })
    if (registration) {
        Text(stringResource(R.string.password_requirement),
            style = MaterialTheme.typography.bodyMedium, color = Muted)
    } else {
        TextButton({ onRecover(email) }, Modifier.align(Alignment.End), enabled = !busy) {
            Text(stringResource(R.string.forgot_password))
        }
    }
    error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    MainButton(
        if (busy) stringResource(R.string.please_wait) else if (registration) stringResource(R.string.register) else stringResource(R.string.sign_in),
        enabled = !busy,
        onClick = {
            error = when {
                registration && name.isBlank() -> R.string.name_required
                !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> R.string.invalid_email
                registration && password.length < 8 -> R.string.password_too_short
                password.isEmpty() -> R.string.password_required
                else -> null
            }
            if (error == null) {
                focus.clearFocus()
                busy = true
                scope.launch {
                    try {
                        error = if (registration) repository.register(name, email, password)
                        else repository.signIn(email, password)
                    } finally {
                        busy = false
                    }
                }
            }
        },
    )
    if (!registration) {
        TextButton(repository::openDemo, Modifier.align(Alignment.CenterHorizontally), enabled = !busy) {
            Text(stringResource(R.string.sign_in_demo))
        }
    }
    TextButton(onToggle, Modifier.align(Alignment.CenterHorizontally), enabled = !busy) {
        Text(if (registration) stringResource(R.string.already_registered) else stringResource(R.string.need_account))
    }
}

@Composable
private fun ColumnScope.Recover(email: String, onEmail: (String) -> Unit, onSend: () -> Unit, onLogin: () -> Unit) {
    var error by rememberSaveable { mutableStateOf(false) }
    Surface(shape = CardShape, color = SoftGreen) {
        GardenIcon(Glyph.KEY, Modifier.size(74.dp).padding(22.dp))
    }
    PageTitle(stringResource(R.string.forgot_password), stringResource(R.string.recovery_intro))
    Field(stringResource(R.string.email), email, { onEmail(it.take(254)); error = false },
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
    if (error) Text(stringResource(R.string.invalid_email), color = MaterialTheme.colorScheme.error)
    Text(stringResource(R.string.recovery_demo),
        color = Muted, style = MaterialTheme.typography.bodyMedium)
    MainButton(stringResource(R.string.preview_email), onClick = {
        if (Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) onSend() else error = true
    })
    TextButton(onLogin, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.back_to_sign_in)) }
}

@Composable
private fun ColumnScope.RecoveryResult(email: String, onLogin: () -> Unit, onEdit: () -> Unit) {
    Surface(Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp),
        shape = CardShape, color = SoftGreen) {
        GardenIcon(Glyph.MAIL, Modifier.size(96.dp).padding(28.dp))
    }
    Text(stringResource(R.string.check_inbox), Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.headlineMedium)
    Text(email, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Forest)
    Panel { Text(stringResource(R.string.recovery_result_demo)) }
    MainButton(stringResource(R.string.back_to_sign_in), onLogin)
    TextButton(onEdit, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.change_email)) }
}
