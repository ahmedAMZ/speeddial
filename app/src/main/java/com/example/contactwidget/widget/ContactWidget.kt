package com.example.contactwidget.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ColorFilter
import androidx.glance.ImageProvider
import androidx.glance.Image
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.example.contactwidget.R
import com.example.contactwidget.data.WidgetPrefs
import com.example.contactwidget.model.ContactItem
import com.example.contactwidget.ui.ContactPickerActivity
import com.example.contactwidget.ui.RefreshActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ContactWidget : GlanceAppWidget() {

    // الويدجيت بياخد حجمه الفعلي، والتخطيط بيتعدل تلقائي مع التكبير والتصغير
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)

        val columns = withContext(Dispatchers.IO) { WidgetPrefs.loadColumns(context, appWidgetId) }
        val rows = withContext(Dispatchers.IO) { WidgetPrefs.loadRows(context, appWidgetId) }
        val contacts = withContext(Dispatchers.IO) {
            WidgetPrefs.load(context, appWidgetId)
        }.take(WidgetPrefs.MAX_CONTACTS)

        provideContent {
            GlanceTheme {
                WidgetContent(appWidgetId, columns, rows, contacts)
            }
        }
    }
}

@Composable
private fun WidgetContent(
    appWidgetId: Int,
    columns: Int,
    rows: Int,
    contacts: List<ContactItem>,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .padding(8.dp),
    ) {
        Header(appWidgetId)
        Spacer(modifier = GlanceModifier.height(4.dp))
        if (contacts.isEmpty()) {
            EmptyState(appWidgetId)
        } else {
            ContactGrid(contacts, columns, rows)
        }
    }
}

@Composable
private fun Header(appWidgetId: Int) {
    val context = LocalContext.current
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = context.getString(R.string.widget_title),
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        Text(
            text = "↻",
            modifier = GlanceModifier
                .background(GlanceTheme.colors.secondaryContainer)
                .cornerRadius(17.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clickable(actionStartActivity(refreshIntent(context))),
            style = TextStyle(
                color = GlanceTheme.colors.onSecondaryContainer,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        Box(
            modifier = GlanceModifier
                .size(34.dp)
                .cornerRadius(17.dp)
                .background(GlanceTheme.colors.primaryContainer)
                .clickable(actionStartActivity(pickerIntent(context, appWidgetId))),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_edit),
                contentDescription = context.getString(R.string.widget_edit),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer),
                modifier = GlanceModifier.size(18.dp),
            )
        }
    }
}

private fun refreshIntent(context: Context): Intent =
    Intent(context, RefreshActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** الأسماء في صفوف داخل قايمة قابلة للسحب، وعدد الأعمدة بيتحدد من الإعدادات */
@Composable
private fun ContactGrid(
    contacts: List<ContactItem>,
    columns: Int,
    rows: Int,
) {
    val size = LocalSize.current
    // 16 و48 هوامش تقريبية للـ padding وصف الهيدر
    val cellWidth = (size.width.value - 16f) / columns
    // الصف بيتحسب من عدد الصفوف الظاهرة في الإعدادات
    val rowHeight = ((size.height.value - 48f) / rows).coerceAtLeast(40f)
    val nameSize: TextUnit = if (cellWidth < 100f) 15.sp else 18.sp
    val lines = contacts.chunked(columns)

    LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
        items(lines, itemId = { line -> line.first().id }) { lineItems ->
            Row(modifier = GlanceModifier.fillMaxWidth().height(rowHeight.dp)) {
                for (col in 0 until columns) {
                    val item = lineItems.getOrNull(col)
                    Box(modifier = GlanceModifier.defaultWeight().fillMaxHeight().padding(3.dp)) {
                        if (item != null) {
                            ContactCell(item, nameSize)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(appWidgetId: Int) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionStartActivity(pickerIntent(context, appWidgetId))),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "+",
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Text(
            text = context.getString(R.string.widget_empty),
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

/** خانة الاسم: اسم بخط كبير وواضح، والضغطة عليه بتتصل */
@Composable
private fun ContactCell(item: ContactItem, nameSize: TextUnit) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.secondaryContainer)
            .cornerRadius(16.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clickable(actionStartActivity(callIntent(item.number))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.name,
            maxLines = 2,
            style = TextStyle(
                color = GlanceTheme.colors.onSecondaryContainer,
                fontSize = nameSize,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

private fun callIntent(number: String): Intent =
    Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

internal fun pickerIntent(context: Context, appWidgetId: Int): Intent =
    Intent(context, ContactPickerActivity::class.java)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
