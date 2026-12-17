package com.example.contactwidget.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.contactwidget.R
import com.example.contactwidget.data.ContactsRepository
import com.example.contactwidget.data.WidgetPrefs
import com.example.contactwidget.model.ContactGroup
import com.example.contactwidget.model.ContactItem
import com.example.contactwidget.widget.WidgetRefresher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ROW_HEIGHT: Dp = 56.dp

class ContactPickerActivity : ComponentActivity() {

    private val appWidgetId: Int by lazy {
        intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // لو المستخدم خرج من غير حفظ، الويدجيت ماتتضافش
        setResult(RESULT_CANCELED)

        setContent {
            ContactWidgetTheme {
                PickerScreen(widgetId = appWidgetId, onSave = ::saveAndClose)
            }
        }
    }

    private fun saveAndClose(items: List<ContactItem>, columns: Int, rows: Int) {
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            WidgetPrefs.save(this, appWidgetId, items)
            WidgetPrefs.saveLayout(this, appWidgetId, columns, rows)
        }
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        lifecycleScope.launch {
            WidgetRefresher.refreshAll(this@ContactPickerActivity)
            finish()
        }
    }
}

@Composable
private fun PickerScreen(widgetId: Int, onSave: (List<ContactItem>, Int, Int) -> Unit) {
    val context = LocalContext.current

    var granted by remember { mutableStateOf(hasRequiredPermissions(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> granted = result.values.all { it } }

    var groups by remember { mutableStateOf<List<ContactGroup>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(granted) {
        if (granted) {
            loading = true
            groups = withContext(Dispatchers.IO) { ContactsRepository.loadGroups(context) }
            loading = false
        }
    }

    val selected = remember {
        mutableStateListOf<ContactItem>().apply { addAll(WidgetPrefs.load(context, widgetId)) }
    }
    var columns by remember { mutableStateOf(WidgetPrefs.loadColumns(context, widgetId)) }
    var rows by remember { mutableStateOf(WidgetPrefs.loadRows(context, widgetId)) }
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }

    val filtered = remember(groups, query) {
        val q = query.trim()
        if (q.isEmpty()) groups
        else groups.filter { g ->
            g.name.contains(q, ignoreCase = true) || g.numbers.any { it.number.contains(q) }
        }
    }

    val selectedKeys by remember { derivedStateOf { selected.mapTo(HashSet()) { pickKey(it) } } }

    fun isChecked(number: ContactItem): Boolean = pickKey(number) in selectedKeys

    val toggle: (ContactItem) -> Unit = { number ->
        if (isChecked(number)) {
            selected.removeAll { it.id == number.id && it.number == number.number }
        } else if (selected.size < WidgetPrefs.MAX_CONTACTS) {
            selected.add(number)
        }
    }

    // تغيير الترتيب: delta = -1 قبل، و +1 بعد
    val move: (Int, Int) -> Unit = { index, delta ->
        val target = index + delta
        if (target in selected.indices) {
            val moved = selected.removeAt(index)
            selected.add(target, moved)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            if (granted) {
                Button(
                    onClick = { onSave(selected.toList(), columns, rows) },
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(56.dp),
                ) {
                    Text(
                        text = stringResource(R.string.picker_save, selected.size),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        },
    ) { inner ->
        if (!granted) {
            PermissionRequest(modifier = Modifier.padding(inner).fillMaxSize()) {
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)
                )
            }
            return@Scaffold
        }

        Column(modifier = Modifier.padding(inner).fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    text = stringResource(R.string.picker_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.picker_selected_count, selected.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            TabRow(
                selectedTabIndex = tab,
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(stringResource(R.string.picker_tab_add)) },
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(stringResource(R.string.picker_tab_order, selected.size)) },
                )
                Tab(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    text = { Text(stringResource(R.string.picker_tab_settings)) },
                )
            }
            Spacer(Modifier.height(8.dp))

            if (tab == 0) {
                // النافذة الأولى: البحث وإضافة الأسماء
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.picker_search),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (loading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        items(filtered, key = { it.contactId }) { group ->
                            ContactGroupRow(
                                group = group,
                                checkedKeys = selectedKeys,
                                canAdd = selected.size < WidgetPrefs.MAX_CONTACTS,
                                onToggle = toggle,
                            )
                        }
                    }
                }
            } else if (tab == 1) {
                // النافذة التانية: الترتيب والحذف
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.picker_order_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.picker_drag_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (selected.isEmpty()) {
                        Text(
                            text = stringResource(R.string.picker_empty_selected),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        SelectedList(
                            list = selected,
                            onMove = move,
                            onRemove = { item -> selected.remove(item) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                // النافذة التالتة: الإعدادات
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                ) {
                    Stepper(stringResource(R.string.picker_columns), columns, 1, WidgetPrefs.MAX_COLUMNS) { columns = it }
                    Stepper(stringResource(R.string.picker_rows), rows, 1, WidgetPrefs.MAX_ROWS) { rows = it }
                    Text(
                        text = stringResource(R.string.picker_slots, columns * rows),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** قايمة الأسماء المختارة: السحب بالـ ≡ لتغيير الترتيب، و ✕ للحذف */
@Composable
private fun SelectedList(
    list: List<ContactItem>,
    onMove: (Int, Int) -> Unit,
    onRemove: (ContactItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val rowPx = with(density) { ROW_HEIGHT.toPx() }
    var dragId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }

    LazyColumn(modifier = modifier.fillMaxWidth()) {
        items(list, key = { it.id }) { item ->
            val isDragging = dragId == item.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ROW_HEIGHT)
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer { translationY = if (isDragging) dragOffset else 0f }
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "≡",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .pointerInput(item.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    dragId = item.id
                                    dragOffset = 0f
                                },
                                onDragEnd = {
                                    dragId = null
                                    dragOffset = 0f
                                },
                                onDragCancel = {
                                    dragId = null
                                    dragOffset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                    val index = list.indexOfFirst { it.id == item.id }
                                    if (index < 0) return@detectDragGesturesAfterLongPress
                                    if (dragOffset > rowPx / 2f && index < list.lastIndex) {
                                        onMove(index, 1)
                                        dragOffset -= rowPx
                                    } else if (dragOffset < -rowPx / 2f && index > 0) {
                                        onMove(index, -1)
                                        dragOffset += rowPx
                                    }
                                },
                            )
                        },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.number,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                IconButton(onClick = { onRemove(item) }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.picker_remove),
                    )
                }
            }
        }
    }
}

/** صف جهة واحدة: الاسم، وتحته كل أرقامها، كل رقم باختيار مستقل */
@Composable
private fun ContactGroupRow(
    group: ContactGroup,
    checkedKeys: Set<String>,
    canAdd: Boolean,
    onToggle: (ContactItem) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            text = group.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        group.numbers.forEach { number ->
            val checked = pickKey(number) in checkedKeys
            val enabled = checked || canAdd
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled) { onToggle(number) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = number.number,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
            }
        }
    }
}

@Composable
private fun Stepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(
            onClick = { if (value > min) onChange(value - 1) },
            enabled = value > min,
        ) { Text("−") }
        Text(
            text = "$value",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        OutlinedButton(
            onClick = { if (value < max) onChange(value + 1) },
            enabled = value < max,
        ) { Text("+") }
    }
}

@Composable
private fun PermissionRequest(modifier: Modifier, onRequest: () -> Unit) {
    Column(
        modifier = modifier.padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.perm_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.perm_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRequest, shape = RoundedCornerShape(28.dp)) {
            Text(stringResource(R.string.perm_grant))
        }
    }
}

@Composable
private fun ContactAvatar(item: ContactItem, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val photo by produceState<ImageBitmap?>(null, item.photoUri) {
        value = item.photoUri?.let { uri ->
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(uri))?.use {
                        BitmapFactory.decodeStream(it)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }

    Column(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val bitmap = photo
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = item.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(top = size / 4),
            )
        }
    }
}

private fun pickKey(item: ContactItem): String = "${item.id}|${item.number}"

private fun hasRequiredPermissions(context: Context): Boolean =
    listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE).all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
