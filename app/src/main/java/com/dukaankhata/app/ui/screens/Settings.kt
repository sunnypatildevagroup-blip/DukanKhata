package com.dukaankhata.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dukaankhata.app.MainViewModel
import com.dukaankhata.app.R
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.domain.BackupData
import com.dukaankhata.app.domain.BackupCrypto
import com.dukaankhata.app.domain.BackupError
import com.dukaankhata.app.domain.BackupException
import com.dukaankhata.app.domain.Fmt
import com.dukaankhata.app.export.Csv
import com.dukaankhata.app.export.Share
import com.dukaankhata.app.security.Biometric
import com.dukaankhata.app.ui.components.BigButton
import com.dukaankhata.app.ui.components.ConfirmDialog
import com.dukaankhata.app.ui.components.DkTopBar
import com.dukaankhata.app.ui.components.MessageDialog
import com.dukaankhata.app.ui.theme.DK
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

private enum class PinMode { SET, CHANGE, REMOVE }

@Composable
private fun SettingRow(title: String, subtitle: String? = null, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (subtitle != null) Text(subtitle, color = DK.Muted, style = MaterialTheme.typography.bodySmall)
    }
    HorizontalDivider(color = DK.Divider)
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = DK.Green, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp))
}

@Composable
fun SettingsScreen(
    vm: MainViewModel, shop: ShopProfileEntity,
    onProfile: () -> Unit, onAbout: () -> Unit, onPrivacy: () -> Unit, onLanguageChanged: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    var hasPin by remember { mutableStateOf(vm.pin.hasPin()) }
    var bio by remember { mutableStateOf(vm.settings.biometric) }
    var autoLock by remember { mutableStateOf(vm.settings.autoLockMs) }
    var showLang by remember { mutableStateOf(false) }
    var showAuto by remember { mutableStateOf(false) }
    var pinMode by remember { mutableStateOf<PinMode?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var askBackupPass by remember { mutableStateOf(false) }
    var pendingPass by remember { mutableStateOf("") }
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }
    var askRestorePass by remember { mutableStateOf(false) }
    var restoreData by remember { mutableStateOf<BackupData?>(null) }
    val bioAvailable = remember { Biometric.available(ctx) }

    fun backupErrorText(e: BackupException) = ctx.getString(
        when (e.error) {
            BackupError.NOT_A_BACKUP -> R.string.restore_err_not_backup
            BackupError.UNSUPPORTED_VERSION -> R.string.restore_err_version
            BackupError.CORRUPT -> R.string.restore_err_corrupt
            BackupError.WRONG_PASSPHRASE -> R.string.restore_err_pass
        }
    )

    fun tryParse(bytes: ByteArray, pass: String) {
        scope.launch {
            try {
                restoreData = vm.parseBackup(bytes, pass)
                askRestorePass = false
            } catch (e: BackupException) {
                if (e.error == BackupError.WRONG_PASSPHRASE && BackupCrypto.isEncrypted(bytes)) {
                    askRestorePass = true
                    if (pass.isNotEmpty()) message = backupErrorText(e)
                } else message = backupErrorText(e)
            } catch (e: Exception) { message = ctx.getString(R.string.restore_err_corrupt) }
        }
    }

    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) scope.launch {
            try {
                val (bytes, c, e) = vm.createBackup(pendingPass)
                withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw java.io.IOException() }
                message = ctx.getString(R.string.backup_done, c, e)
            } catch (e: Exception) { message = ctx.getString(R.string.backup_failed) }
            pendingPass = ""
        }
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                if (bytes == null || bytes.size > 50_000_000) { message = ctx.getString(R.string.restore_err_corrupt); return@launch }
                pendingBytes = bytes
                tryParse(bytes, "")
            } catch (e: Exception) { message = ctx.getString(R.string.restore_err_corrupt) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        DkTopBar(stringResource(R.string.nav_settings))
        Column(Modifier.verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(R.string.section_shop))
            SettingRow(stringResource(R.string.shop_profile), shop.shopName, onProfile)
            SettingRow(stringResource(R.string.language), if (vm.settings.language == "hi") "\u0939\u093F\u0928\u094D\u0926\u0940" else "English") { showLang = true }

            SectionTitle(stringResource(R.string.section_security))
            if (!hasPin) {
                SettingRow(stringResource(R.string.set_pin), stringResource(R.string.pin_help)) { pinMode = PinMode.SET }
            } else {
                SettingRow(stringResource(R.string.change_pin)) { pinMode = PinMode.CHANGE }
                SettingRow(stringResource(R.string.remove_pin)) { pinMode = PinMode.REMOVE }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.biometric_unlock))
                        if (!bioAvailable) Text(stringResource(R.string.biometric_unavailable), color = DK.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = bio && bioAvailable, enabled = bioAvailable, onCheckedChange = { bio = it; vm.settings.biometric = it })
                }
                HorizontalDivider(color = DK.Divider)
                SettingRow(stringResource(R.string.auto_lock), autoLockLabel(autoLock)) { showAuto = true }
            }

            SectionTitle(stringResource(R.string.section_data))
            SettingRow(stringResource(R.string.backup), stringResource(R.string.backup_help)) { askBackupPass = true }
            SettingRow(stringResource(R.string.restore), stringResource(R.string.restore_help)) { openLauncher.launch(arrayOf("*/*")) }
            SettingRow(stringResource(R.string.export_data), stringResource(R.string.export_help)) {
                scope.launch {
                    try {
                        val f = withContext(Dispatchers.IO) {
                            Share.newFile(ctx, "dukaan-khata-transactions.csv").also { it.writeText(Csv.transactions(snap.customers, snap.entries)) }
                        }
                        Share.file(ctx, f, "text/csv", ctx.getString(R.string.export_data))
                    } catch (e: Exception) { message = ctx.getString(R.string.err_generic) }
                }
            }

            SectionTitle(stringResource(R.string.section_about))
            SettingRow(stringResource(R.string.about), null, onAbout)
            SettingRow(stringResource(R.string.privacy), null, onPrivacy)
        }
    }

    if (showLang) {
        AlertDialog(
            onDismissRequest = { showLang = false },
            title = { Text(stringResource(R.string.language)) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("en" to "English", "hi" to "\u0939\u093F\u0928\u094D\u0926\u0940").forEach { (code, label) ->
                        FilterChip(selected = vm.settings.language == code, onClick = {
                            showLang = false
                            if (vm.settings.language != code) {
                                vm.settings.language = code
                                vm.saveShop(shop.copy(preferredLanguage = code)) { onLanguageChanged() }
                            }
                        }, label = { Text(label) })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLang = false }) { Text(stringResource(R.string.close)) } }
        )
    }
    if (showAuto) {
        AlertDialog(
            onDismissRequest = { showAuto = false },
            title = { Text(stringResource(R.string.auto_lock)) },
            text = {
                Column {
                    listOf(0L, 60_000L, 300_000L, 900_000L).forEach { ms ->
                        Row(Modifier.fillMaxWidth().clickable { autoLock = ms; vm.settings.autoLockMs = ms; showAuto = false }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = autoLock == ms, onClick = { autoLock = ms; vm.settings.autoLockMs = ms; showAuto = false })
                            Text(autoLockLabel(ms))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAuto = false }) { Text(stringResource(R.string.close)) } }
        )
    }
    pinMode?.let { mode ->
        PinDialog(vm, mode, onDismiss = { pinMode = null }, onDone = {
            pinMode = null
            hasPin = vm.pin.hasPin()
            if (!hasPin) { bio = false; vm.settings.biometric = false }
            message = ctx.getString(R.string.pin_saved)
        })
    }
    if (askBackupPass) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askBackupPass = false },
            title = { Text(stringResource(R.string.backup)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.backup_pass_help), color = DK.Muted)
                    OutlinedTextField(value = pass, onValueChange = { pass = it }, singleLine = true,
                        label = { Text(stringResource(R.string.backup_passphrase)) },
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    if (pass.isEmpty()) Text(stringResource(R.string.backup_plain_warning), color = DK.Coral, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingPass = pass
                    askBackupPass = false
                    createLauncher.launch("dukaan-khata-backup-" + LocalDate.now() + ".dkbackup")
                }) { Text(stringResource(R.string.backup_save)) }
            },
            dismissButton = { TextButton(onClick = { askBackupPass = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (askRestorePass) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askRestorePass = false; pendingBytes = null },
            title = { Text(stringResource(R.string.restore)) },
            text = {
                OutlinedTextField(value = pass, onValueChange = { pass = it }, singleLine = true,
                    label = { Text(stringResource(R.string.backup_passphrase)) },
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            },
            confirmButton = { TextButton(onClick = { pendingBytes?.let { tryParse(it, pass) } }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton(onClick = { askRestorePass = false; pendingBytes = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    restoreData?.let { d ->
        ConfirmDialog(
            title = stringResource(R.string.restore_confirm_title),
            text = stringResource(R.string.restore_confirm_msg, d.customers.size, d.entries.size, if (d.createdAt > 0) Fmt.dateTime(d.createdAt) else "-"),
            confirmLabel = stringResource(R.string.restore),
            onConfirm = {
                restoreData = null
                vm.restore(d) { ok -> message = ctx.getString(if (ok) R.string.restore_done else R.string.restore_failed) }
            },
            onDismiss = { restoreData = null }
        )
    }
    message?.let { MessageDialog(stringResource(R.string.app_name), it) { message = null } }
}

@Composable
private fun autoLockLabel(ms: Long): String = stringResource(
    when (ms) {
        0L -> R.string.lock_immediately
        60_000L -> R.string.lock_1min
        300_000L -> R.string.lock_5min
        else -> R.string.lock_15min
    }
)

@Composable
private fun PinDialog(vm: MainViewModel, mode: PinMode, onDismiss: () -> Unit, onDone: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var new1 by remember { mutableStateOf("") }
    var new2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    val needsCurrent = mode != PinMode.SET
    val needsNew = mode != PinMode.REMOVE

    @Composable
    fun field(value: String, label: Int, onChange: (String) -> Unit) {
        OutlinedTextField(value = value, onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { onChange(it); error = null } },
            singleLine = true, label = { Text(stringResource(label)) }, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(when (mode) { PinMode.SET -> R.string.set_pin; PinMode.CHANGE -> R.string.change_pin; PinMode.REMOVE -> R.string.remove_pin })) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (needsCurrent) field(current, R.string.current_pin) { current = it }
                if (needsNew) {
                    field(new1, R.string.pin_hint) { new1 = it }
                    field(new2, R.string.pin_confirm) { new2 = it }
                }
                error?.let { Text(stringResource(it), color = DK.Coral) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (needsNew && (new1.length !in 4..6 || new1 != new2)) { error = R.string.err_pin_mismatch; return@TextButton }
                busy = true
                fun apply() {
                    if (mode == PinMode.REMOVE) { vm.pin.clear(); busy = false; onDone() }
                    else vm.setPin(new1) { busy = false; onDone() }
                }
                if (needsCurrent) {
                    vm.verifyPin(current) { ok -> if (ok) apply() else { busy = false; error = R.string.err_wrong_pin } }
                } else apply()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
fun ShopProfileScreen(vm: MainViewModel, shop: ShopProfileEntity, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var name by rememberSaveable { mutableStateOf(shop.shopName) }
    var owner by rememberSaveable { mutableStateOf(shop.ownerName.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(shop.phone.orEmpty()) }
    var address by rememberSaveable { mutableStateOf(shop.address.orEmpty()) }
    var footer by rememberSaveable { mutableStateOf(shop.receiptFooter.orEmpty()) }
    var nameError by remember { mutableStateOf(false) }
    var logoVersion by remember { mutableIntStateOf(0) }
    val logoFile = remember { File(ctx.filesDir, "logo.png") }
    val logo = remember(logoVersion) { if (logoFile.exists()) BitmapFactory.decodeFile(logoFile.path) else null }
    var problem by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                if (src != null) {
                    val scale = 256f / maxOf(src.width, src.height)
                    val bmp = if (scale < 1f) Bitmap.createScaledBitmap(src, (src.width * scale).toInt().coerceAtLeast(1), (src.height * scale).toInt().coerceAtLeast(1), true) else src
                    FileOutputStream(logoFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    logoVersion++
                } else problem = ctx.getString(R.string.err_generic)
            } catch (e: Exception) { problem = ctx.getString(R.string.err_generic) }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        DkTopBar(stringResource(R.string.shop_profile), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(value = name, onValueChange = { name = it; nameError = false }, singleLine = true,
                label = { Text(stringResource(R.string.shop_name)) }, isError = nameError,
                supportingText = { if (nameError) Text(stringResource(R.string.err_required)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = owner, onValueChange = { owner = it }, singleLine = true,
                label = { Text(stringResource(R.string.owner_optional)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, singleLine = true,
                label = { Text(stringResource(R.string.mobile_optional)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(stringResource(R.string.address_optional)) },
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = footer, onValueChange = { footer = it }, label = { Text(stringResource(R.string.receipt_footer)) },
                modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.logo_optional), color = DK.Muted)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (logo != null) Image(bitmap = logo.asImageBitmap(), contentDescription = null, modifier = Modifier.size(64.dp))
                OutlinedButton(onClick = { picker.launch(arrayOf("image/*")) }) { Text(stringResource(R.string.choose_logo)) }
                if (logo != null) TextButton(onClick = { logoFile.delete(); logoVersion++ }) { Text(stringResource(R.string.remove_logo)) }
            }
            BigButton(stringResource(R.string.save), modifier = Modifier.fillMaxWidth(), onClick = {
                if (name.isBlank()) { nameError = true; return@BigButton }
                vm.saveShop(shop.copy(shopName = name.trim(), ownerName = owner.trim().ifBlank { null }, phone = phone.trim().ifBlank { null },
                    address = address.trim().ifBlank { null }, receiptFooter = footer.trim().ifBlank { null })) { onBack() }
            })
        }
    }
    problem?.let { MessageDialog(stringResource(R.string.app_name), it) { problem = null } }
}

@Composable
fun InfoScreen(title: String, body: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        DkTopBar(title, onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { Text(body) }
    }
}
