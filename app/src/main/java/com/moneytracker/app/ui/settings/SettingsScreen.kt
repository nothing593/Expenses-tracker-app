package com.moneytracker.app.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moneytracker.app.BuildConfig
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.ThemeMode
import com.moneytracker.app.reminders.Reminders
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.components.ContentMaxWidth
import com.moneytracker.app.ui.navigation.LocalSnackbar
import com.moneytracker.app.ui.navigation.Navigator
import com.moneytracker.app.util.Money
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: AppViewModel, settings: AppSettings, nav: Navigator) {
    val context = LocalContext.current
    var currencyDialog by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var nameDialog by remember { mutableStateOf(false) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(vm::exportCsv)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importCsv)
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setReminders(granted)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("Settings", fontWeight = FontWeight.SemiBold) },
            )
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState())) {
                val itemColors = ListItemDefaults.colors(containerColor = Color.Transparent)

                Header("Appearance")
                ListItem(
                    colors = itemColors,
                    leadingContent = { Icon(Icons.Filled.DarkMode, null) },
                    headlineContent = { Text("Theme") },
                    supportingContent = {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            ThemeMode.entries.forEachIndexed { i, m ->
                                SegmentedButton(
                                    selected = settings.themeMode == m,
                                    onClick = { vm.setTheme(m) },
                                    shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                                ) { Text(m.label) }
                            }
                        }
                    },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ListItem(
                        colors = itemColors,
                        modifier = Modifier.clickable { vm.setDynamicColor(!settings.dynamicColor) },
                        leadingContent = { Icon(Icons.Filled.Palette, null) },
                        headlineContent = { Text("Match wallpaper colors") },
                        supportingContent = { Text("Use your phone's Material You colors") },
                        trailingContent = { Switch(settings.dynamicColor, { vm.setDynamicColor(it) }) },
                    )
                }

                Header("General")
                ListItem(
                    colors = itemColors,
                    modifier = Modifier.clickable { nameDialog = true },
                    leadingContent = { Icon(Icons.Filled.Person, null) },
                    headlineContent = { Text("Your name") },
                    supportingContent = { Text(settings.userName.ifBlank { "Add your name for a personal greeting" }) },
                )
                val currencyName = Money.currencies.firstOrNull { it.code == settings.currencyCode }?.name ?: settings.currencyCode
                ListItem(
                    colors = itemColors,
                    modifier = Modifier.clickable { currencyDialog = true },
                    leadingContent = { Icon(Icons.Filled.Payments, null) },
                    headlineContent = { Text("Currency") },
                    supportingContent = { Text("$currencyName (${Money.symbol(settings.currencyCode)})") },
                )
                fun toggleReminders(on: Boolean) {
                    if (on && !Reminders.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else vm.setReminders(on)
                }
                ListItem(
                    colors = itemColors,
                    modifier = Modifier.clickable { toggleReminders(!settings.remindersEnabled) },
                    leadingContent = { Icon(Icons.Filled.Notifications, null) },
                    headlineContent = { Text("Bill reminders") },
                    supportingContent = { Text("Get a notification at 9 AM before bills are due") },
                    trailingContent = { Switch(settings.remindersEnabled, { toggleReminders(it) }) },
                )

                Header("Data")
                ListItem(
                    colors = itemColors,
                    modifier = Modifier.clickable { exporter.launch("money-tracker-${LocalDate.now()}.csv") },
                    leadingContent = { Icon(Icons.Filled.Download, null) },
                    headlineContent = { Text("Export to CSV") },
                    supportingContent = { Text("Back up all transactions; opens in Excel or Google Sheets") },
                )
                ListItem(
                    colors = itemColors,
                    modifier = Modifier.clickable {
                        importer.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/vnd.ms-excel"))
                    },
                    leadingContent = { Icon(Icons.Filled.Upload, null) },
                    headlineContent = { Text("Import from CSV") },
                    supportingContent = { Text("Restore a backup made with Export") },
                )
                ListItem(
                    colors = itemColors,
                    modifier = Modifier.clickable { vm.loadSampleData() },
                    leadingContent = { Icon(Icons.Filled.Science, null) },
                    headlineContent = { Text("Load sample data") },
                    supportingContent = { Text("Adds example transactions, budgets and bills") },
                )
                ListItem(
                    colors = itemColors,
                    modifier = Modifier.clickable { confirmClear = true },
                    leadingContent = { Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
                    headlineContent = { Text("Delete all data", color = MaterialTheme.colorScheme.error) },
                    supportingContent = { Text("Removes every transaction, budget and bill") },
                )

                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                ListItem(
                    colors = itemColors,
                    leadingContent = { Icon(Icons.Filled.Info, null) },
                    headlineContent = { Text("Money Tracker") },
                    supportingContent = { Text("Version ${BuildConfig.VERSION_NAME} · Your data stays on this device") },
                )
            }
        }
    }

    if (currencyDialog) {
        AlertDialog(
            onDismissRequest = { currencyDialog = false },
            title = { Text("Currency") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Money.currencies.forEach { c ->
                        RadioRow(c.code == settings.currencyCode, "${c.name} (${Money.symbol(c.code)})") {
                            vm.setCurrency(c.code); currencyDialog = false
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { currencyDialog = false }) { Text("Close") } },
        )
    }

    if (nameDialog) {
        var text by remember { mutableStateOf(settings.userName) }
        AlertDialog(
            onDismissRequest = { nameDialog = false },
            title = { Text("Your name") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 30) text = it },
                    singleLine = true,
                    placeholder = { Text("e.g. Priya") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            },
            confirmButton = { TextButton(onClick = { vm.setUserName(text); nameDialog = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { nameDialog = false }) { Text("Cancel") } },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            icon = { Icon(Icons.Filled.DeleteForever, null) },
            title = { Text("Delete all data?") },
            text = { Text("All transactions, budgets and bills will be permanently removed. Export a backup first if you might need them.") },
            confirmButton = {
                TextButton(onClick = { vm.clearAll(); confirmClear = false }) {
                    Text("Delete everything", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun RadioRow(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, onClick = onClick, role = Role.RadioButton).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null)
        Text(label, Modifier.padding(start = 12.dp))
    }
}
