package com.example.contactwidget.data

import android.content.Context
import com.example.contactwidget.model.ContactItem

/** تخزين الأسماء وشكل الشبكة لكل ويدجيت على حدة باستخدام appWidgetId */
object WidgetPrefs {
    private const val FILE = "contact_widget_prefs"
    private const val DEFAULT_COLUMNS = 2
    private const val DEFAULT_ROWS = 2

    const val MAX_COLUMNS = 4
    const val MAX_ROWS = 4
    // حد أقصى للأسماء عشان حجم البيانات اللي بتتبعت للويدجيت يفضل ضمن الحدود
    const val MAX_CONTACTS = 60

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context, widgetId: Int): List<ContactItem> =
        prefs(context).getString("w_$widgetId", null)
            ?.let { runCatching { ContactItem.listFromJson(it) }.getOrNull() }
            ?: emptyList()

    fun save(context: Context, widgetId: Int, items: List<ContactItem>) {
        prefs(context).edit()
            .putString("w_$widgetId", ContactItem.listToJson(items.take(MAX_CONTACTS)))
            .commit()
    }

    fun loadColumns(context: Context, widgetId: Int): Int =
        prefs(context).getInt("c_$widgetId", DEFAULT_COLUMNS).coerceIn(1, MAX_COLUMNS)

    fun loadRows(context: Context, widgetId: Int): Int =
        prefs(context).getInt("r_$widgetId", DEFAULT_ROWS).coerceIn(1, MAX_ROWS)

    fun saveLayout(context: Context, widgetId: Int, columns: Int, rows: Int) {
        prefs(context).edit()
            .putInt("c_$widgetId", columns.coerceIn(1, MAX_COLUMNS))
            .putInt("r_$widgetId", rows.coerceIn(1, MAX_ROWS))
            .commit()
    }

    fun delete(context: Context, widgetId: Int) {
        prefs(context).edit()
            .remove("w_$widgetId")
            .remove("c_$widgetId")
            .remove("r_$widgetId")
            .apply()
    }
}
