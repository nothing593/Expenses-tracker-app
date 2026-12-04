package com.moneytracker.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.navigation.MoneyTrackerRoot
import com.moneytracker.app.ui.theme.MoneyTrackerTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels { AppViewModel.Factory }
    private val openSubscriptions = mutableStateOf(0)
    private val openReview = mutableStateOf(0)
    /** From the "added" notification's Change button: (kind, id, request counter). */
    private val editRequest = mutableStateOf<Triple<String, Long, Int>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val s = settings ?: return@setContent
            MoneyTrackerTheme(themeMode = s.themeMode, dynamicColor = s.dynamicColor) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    MoneyTrackerRoot(
                        viewModel = viewModel,
                        settings = s,
                        openSubscriptionsSignal = openSubscriptions.value,
                        openReviewSignal = openReview.value,
                        editRequest = editRequest.value,
                    )
                }
            }
        }
    }

    // A new day (or month) can start while the app sits in the background.
    private val dateChanged = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) = viewModel.onDateMaybeChanged()
    }

    override fun onStart() {
        super.onStart()
        viewModel.onDateMaybeChanged()
        val filter = android.content.IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            this, dateChanged, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStop() {
        unregisterReceiver(dateChanged)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_SUBSCRIPTIONS, false) == true) {
            intent.removeExtra(EXTRA_OPEN_SUBSCRIPTIONS)
            openSubscriptions.value += 1
        }
        for (key in listOf(EXTRA_EDIT_TRANSACTION, EXTRA_EDIT_SUBSCRIPTION)) {
            val id = intent?.getLongExtra(key, -1L) ?: -1L
            if (id > 0) {
                intent?.removeExtra(key)
                editRequest.value = Triple(key, id, (editRequest.value?.third ?: 0) + 1)
            }
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_REVIEW, false) == true) {
            intent.removeExtra(EXTRA_OPEN_REVIEW)
            openReview.value += 1
        }
    }

    companion object {
        const val EXTRA_OPEN_SUBSCRIPTIONS = "open_subscriptions"
        const val EXTRA_OPEN_REVIEW = "open_review"
        const val EXTRA_EDIT_TRANSACTION = "edit_transaction"
        const val EXTRA_EDIT_SUBSCRIPTION = "edit_subscription"
    }
}
