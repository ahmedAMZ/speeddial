package com.example.contactwidget.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.glance.appwidget.updateAll

/** بيحدّث كل نسخ الويدجيت الموجودة على الشاشة، بطريقتين عشان التحديث يحصل فوراً */
object WidgetRefresher {
    private const val TAG = "WidgetRefresher"

    suspend fun refreshAll(context: Context) {
        try {
            ContactWidget().updateAll(context)
        } catch (e: Exception) {
            Log.e(TAG, "updateAll failed", e)
        }

        val ids = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, ContactWidgetReceiver::class.java))
        if (ids.isNotEmpty()) {
            context.sendBroadcast(
                Intent(context, ContactWidgetReceiver::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            )
        }
    }
}
