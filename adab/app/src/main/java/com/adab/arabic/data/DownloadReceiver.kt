package com.adab.arabic.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** يحدّث المكتبة حين يكتمل تحميل، ولو كان التطبيق مغلقًا. */
class DownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            try {
                OfflineStore.init(context.applicationContext)
                OfflineStore.reconcile(context.applicationContext)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
