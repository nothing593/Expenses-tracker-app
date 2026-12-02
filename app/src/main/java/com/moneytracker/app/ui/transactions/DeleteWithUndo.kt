package com.moneytracker.app.ui.transactions

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.moneytracker.app.data.TransactionEntity
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.navigation.LocalSnackbar
import kotlinx.coroutines.launch

/** Deletes a transaction and offers Undo in a snackbar. */
@Composable
fun rememberDeleteWithUndo(vm: AppViewModel): (TransactionEntity) -> Unit {
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    return { t ->
        vm.deleteTransaction(t)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar("Transaction deleted", "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.restoreTransaction(t)
        }
    }
}
