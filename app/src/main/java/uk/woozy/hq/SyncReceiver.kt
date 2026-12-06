package uk.woozy.hq

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Woozy Fit sends this when it opens or closes, so HQ passes desktop changes into Fit and sends Fit's latest data to
 * the desktop straight away instead of waiting for the next scheduled refresh. Only apps signed with the same key
 * can send it (the receiver needs Woozy Fit's signature permission).
 */
class SyncReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == ACTION && Store.token(c).isNotEmpty()) RefreshWorker.now(c)
    }
    companion object { const val ACTION = "uk.woozy.hq.action.SYNC" }
}
