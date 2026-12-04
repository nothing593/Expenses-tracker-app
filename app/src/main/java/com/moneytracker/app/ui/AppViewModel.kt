package com.moneytracker.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.moneytracker.app.MoneyTrackerApp
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.BudgetEntity
import com.moneytracker.app.data.LegacyImport
import kotlinx.coroutines.flow.first
import com.moneytracker.app.data.PendingPayment
import com.moneytracker.app.sms.PaymentDetector
import com.moneytracker.app.data.SubscriptionEntity
import com.moneytracker.app.data.ThemeMode
import com.moneytracker.app.data.TransactionEntity
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.util.Csv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

class AppViewModel(
    private val app: MoneyTrackerApp,
    /** Source of "today"; replaceable in tests to simulate a new month starting. */
    var clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val repo = app.container.repository
    private val settingsRepo = app.container.settings

    /** Null until loaded from disk, so the UI doesn't flash the wrong theme or currency. */
    val settings: StateFlow<AppSettings?> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val transactions: StateFlow<List<TransactionEntity>?> = repo.transactions
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val budgets: StateFlow<List<BudgetEntity>> = repo.budgets
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val subscriptions: StateFlow<List<SubscriptionEntity>> = repo.subscriptions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pending: StateFlow<List<PendingPayment>> = repo.pending
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _month = MutableStateFlow(YearMonth.now(clock))
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    private val _today = MutableStateFlow(LocalDate.now(clock))
    /** Changes when the date changes, so date-based numbers (days left, "Today") refresh. */
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    /** One-shot request for History to show only income or only expenses (set by the Home tiles). */
    private val _historyFilter = MutableStateFlow<TransactionType?>(null)
    val historyFilter: StateFlow<TransactionType?> = _historyFilter.asStateFlow()
    fun showHistory(type: TransactionType) { _historyFilter.value = type }
    fun consumeHistoryFilter() { _historyFilter.value = null }

    /** True while you're looking at the current month; then a new month starting moves you along with it. */
    private var followsCurrentMonth = true

    fun setMonth(m: YearMonth) {
        _month.value = m
        followsCurrentMonth = m == YearMonth.now(clock)
    }

    /**
     * Call when the app comes to the foreground or the date changes. Android can keep the app in
     * memory for days, so without this it would stay on last month after the 1st.
     */
    fun onDateMaybeChanged() {
        val now = LocalDate.now(clock)
        _today.value = now
        val current = YearMonth.from(now)
        if (followsCurrentMonth && _month.value != current) _month.value = current
    }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages
    private fun toast(msg: String) { _messages.tryEmit(msg) }

    /** Confirmations shown with the animated check mark. */
    private val _successes = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val successes: SharedFlow<String> = _successes

    init {
        // First launch after installing over the original app: bring its data across once.
        viewModelScope.launch {
            val s = settingsRepo.settings.first()
            if (s.legacyImported) return@launch
            val result = withContext(Dispatchers.IO) { runCatching { LegacyImport.read(app) }.getOrNull() }
            if (result != null && !result.isEmpty) {
                repo.importLegacy(result)
                result.currencyCode?.let { settingsRepo.setCurrency(it) }
                if (s.userName.isBlank()) result.userName?.let { settingsRepo.setUserName(it) }
                toast("Brought over ${result.transactions.size} transactions from your old app")
            }
            settingsRepo.setLegacyImported()
        }
    }

    // Transactions
    suspend fun transaction(id: Long) = repo.transaction(id)
    /** Newly added transactions, so Penny can react to them. */
    private val _added = MutableSharedFlow<TransactionEntity>(extraBufferCapacity = 4)
    val added: SharedFlow<TransactionEntity> = _added

    fun saveTransaction(t: TransactionEntity) = viewModelScope.launch {
        repo.saveTransaction(t)
        if (t.id == 0L) _added.tryEmit(t) else _successes.tryEmit("Updated")
    }
    fun deleteTransaction(t: TransactionEntity) = viewModelScope.launch { repo.deleteTransaction(t) }
    fun restoreTransaction(t: TransactionEntity) = viewModelScope.launch { repo.restoreTransaction(t) }

    // Detected payments
    suspend fun pendingPayment(id: Long) = repo.pendingPayment(id)

    fun confirmDetected(id: Long, edited: TransactionEntity? = null) = viewModelScope.launch {
        val p = repo.pendingPayment(id)
        if (repo.confirmDetected(id, edited) != null) {
            PaymentDetector.cancelPrompt(app, id)
            if (p?.isAutoPay == true) { _successes.tryEmit("Added to Bills"); return@launch }
            p?.let { _added.tryEmit(edited ?: TransactionEntity(type = it.type, amountMinor = it.amountMinor, category = it.category,
                note = it.merchant, date = java.time.LocalDate.now(), paymentMethod = it.method)) }
        }
    }

    fun confirmAllDetected() = viewModelScope.launch {
        val ids = pending.value.map { it.id }
        ids.forEach { repo.confirmDetected(it); PaymentDetector.cancelPrompt(app, it) }
        if (ids.isNotEmpty()) _successes.tryEmit("${ids.size} added")
    }

    fun ignoreDetected(id: Long) = viewModelScope.launch {
        repo.ignoreDetected(id)
        PaymentDetector.cancelPrompt(app, id)
    }

    fun ignoreAllDetected() = viewModelScope.launch {
        pending.value.forEach { repo.ignoreDetected(it.id); PaymentDetector.cancelPrompt(app, it.id) }
    }

    fun setSmsDetection(on: Boolean) = viewModelScope.launch { settingsRepo.setSmsDetection(on) }
    fun setUpiDetection(on: Boolean) = viewModelScope.launch { settingsRepo.setUpiDetection(on) }
    fun setAutoAdd(on: Boolean) = viewModelScope.launch { settingsRepo.setAutoAdd(on) }

    fun importPastSms() = viewModelScope.launch {
        val found = PaymentDetector.importPast(app)
        toast(if (found == 0) "No new bank payments found in the last 90 days" else "Found $found payments to review")
    }

    // Budgets
    fun setBudget(key: String, limitMinor: Long) = viewModelScope.launch { repo.setBudget(key, limitMinor) }
    fun removeBudget(key: String) = viewModelScope.launch { repo.removeBudget(key) }

    // Subscriptions
    suspend fun subscription(id: Long) = repo.subscription(id)
    fun saveSubscription(s: SubscriptionEntity) = viewModelScope.launch {
        repo.saveSubscription(s)
        _successes.tryEmit("Bill saved")
    }
    fun deleteSubscription(s: SubscriptionEntity) = viewModelScope.launch { repo.deleteSubscription(s) }
    fun toggleSubscription(s: SubscriptionEntity) =
        viewModelScope.launch { repo.saveSubscription(s.copy(active = !s.active)) }
    fun markPaid(s: SubscriptionEntity) = viewModelScope.launch {
        repo.markSubscriptionPaid(s)
        _successes.tryEmit("${s.name} paid")
    }

    // Settings
    fun setCurrency(code: String) = viewModelScope.launch { settingsRepo.setCurrency(code) }
    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settingsRepo.setTheme(mode) }
    fun setDynamicColor(on: Boolean) = viewModelScope.launch { settingsRepo.setDynamicColor(on) }
    fun setReminders(on: Boolean) = viewModelScope.launch { settingsRepo.setReminders(on) }
    fun setUserName(name: String) = viewModelScope.launch { settingsRepo.setUserName(name) }
    fun setCelebrated(month: YearMonth) = viewModelScope.launch { settingsRepo.setCelebrated(month.toString()) }

    // Data
    fun loadSampleData() = viewModelScope.launch {
        repo.loadSampleData()
        toast("Sample data added")
    }

    fun clearAll() = viewModelScope.launch {
        repo.clearAll()
        toast("All data cleared")
    }

    fun exportCsv(uri: Uri) = viewModelScope.launch {
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val csv = Csv.export(repo.allTransactions())
                app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(csv.toByteArray()) }
                    ?: error("Could not open file")
            }
        }
        toast(if (result.isSuccess) "Exported to CSV" else "Export failed: ${result.exceptionOrNull()?.message}")
    }

    fun importCsv(uri: Uri) = viewModelScope.launch {
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val text = app.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                    ?: error("Could not open file")
                Csv.import(text).also { repo.importTransactions(it.transactions) }
            }
        }
        result.onSuccess { r ->
            toast(
                buildString {
                    append("Imported ${r.transactions.size} transactions")
                    if (r.skipped > 0) append(" (${r.skipped} rows skipped)")
                }
            )
        }.onFailure { toast("Import failed: ${it.message}") }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { AppViewModel(this[APPLICATION_KEY] as MoneyTrackerApp) }
        }
    }
}
