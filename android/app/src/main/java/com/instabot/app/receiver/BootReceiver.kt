package com.instabot.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.instabot.app.data.repository.ReelsTrackerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val repository = ReelsTrackerRepository.getInstance(context)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
            repository.logDiagnostic(
                "SYSTEM_BROADCAST",
                "Received system action: $action. Reconciling daily boundary and state."
            )
            repository.reconcileActiveDay()
            } finally { pending.finish() }
        }
    }
}
