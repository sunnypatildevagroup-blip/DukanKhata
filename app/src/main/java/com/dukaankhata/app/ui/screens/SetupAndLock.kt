package com.dukaankhata.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.dukaankhata.app.MainViewModel
import com.dukaankhata.app.R
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.security.Biometric
import com.dukaankhata.app.ui.components.BigButton
import com.dukaankhata.app.ui.components.LedgerLogo
import com.dukaankhata.app.ui.theme.DK
import kotlinx.coroutines.delay

private fun validPin(p: String) = p.length in 4..6 && p.all { it.isDigit() }

@Composable
fun SplashScreen() {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        LedgerLogo(96.dp)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.splash_tagline), color = DK.Muted)
    }
}

/** First launch: shop name is required, everything else can be skipped. */
@Composable
fun SetupScreen(vm: MainViewModel, onLanguageChanged: () -> Unit) {
    var shopName by rememberSaveable { mutableStateOf("") }
    var owner by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var pin2 by rememberSaveable { mutableStateOf("") }
    var shopError by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val lang = vm.settings.language

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LedgerLogo(56.dp)
            Column {
                Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.setup_subtitle), color = DK.Muted)
            }
        }
        OutlinedTextField(
            value = shopName, onValueChange = { shopName = it; shopError = false }, singleLine = true,
            label = { Text(stringResource(R.string.shop_name)) }, isError = shopError,
            supportingText = { if (shopError) Text(stringResource(R.string.err_required)) }, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(value = owner, onValueChange = { owner = it }, singleLine = true,
            label = { Text(stringResource(R.string.owner_optional)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, singleLine = true,
            label = { Text(stringResource(R.string.mobile_optional)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.currency_info), color = DK.Muted)
        Text(stringResource(R.string.language), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = lang == "en", onClick = { if (lang != "en") { vm.settings.language = "en"; onLanguageChanged() } }, label = { Text("English") })
            FilterChip(selected = lang == "hi", onClick = { if (lang != "hi") { vm.settings.language = "hi"; onLanguageChanged() } }, label = { Text("\u0939\u093F\u0928\u094D\u0926\u0940") })
        }
        Text(stringResource(R.string.pin_optional_title), style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(value = pin, onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; pinError = false } },
            singleLine = true, label = { Text(stringResource(R.string.pin_hint)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pin2, onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin2 = it; pinError = false } },
            singleLine = true, label = { Text(stringResource(R.string.pin_confirm)) }, isError = pinError,
            supportingText = { if (pinError) Text(stringResource(R.string.err_pin_mismatch)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
        BigButton(stringResource(R.string.start), enabled = !saving, modifier = Modifier.fillMaxWidth(), onClick = {
            if (shopName.isBlank()) { shopError = true; return@BigButton }
            val wantsPin = pin.isNotEmpty() || pin2.isNotEmpty()
            if (wantsPin && (!validPin(pin) || pin != pin2)) { pinError = true; return@BigButton }
            saving = true
            vm.saveShop(
                ShopProfileEntity(1, shopName.trim(), owner.trim().ifBlank { null }, phone.trim().ifBlank { null }, null, null, lang),
                newPin = if (wantsPin) pin else null
            ) { saving = false }
        })
    }
}

@Composable
fun LockScreen(vm: MainViewModel, onUnlock: () -> Unit) {
    val ctx = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var wait by remember { mutableIntStateOf(vm.pin.lockedSeconds()) }
    val bioOn = vm.settings.biometric && Biometric.available(ctx)
    val title = stringResource(R.string.unlock_biometric_title)
    val negative = stringResource(R.string.use_pin)
    fun bio() { (ctx as? FragmentActivity)?.let { Biometric.prompt(it, title, negative, onUnlock) } }
    LaunchedEffect(Unit) { if (bioOn) bio() }
    LaunchedEffect(wait) { if (wait > 0) { delay(1000); wait = vm.pin.lockedSeconds() } }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LedgerLogo(72.dp)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.enter_pin), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = pin, onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; wrong = false } },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = wrong, textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth()
        )
        if (wrong) Text(stringResource(R.string.err_wrong_pin), color = DK.Coral, modifier = Modifier.padding(top = 4.dp))
        if (wait > 0) Text(stringResource(R.string.err_too_many, wait), color = DK.Coral, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(16.dp))
        BigButton(stringResource(R.string.unlock), enabled = pin.length >= 4 && wait == 0, modifier = Modifier.fillMaxWidth(), onClick = {
            vm.verifyPin(pin) { ok ->
                if (ok) onUnlock() else { wrong = true; pin = ""; wait = vm.pin.lockedSeconds() }
            }
        })
        if (bioOn) TextButton(onClick = { bio() }) { Text(stringResource(R.string.use_biometric)) }
    }
}
