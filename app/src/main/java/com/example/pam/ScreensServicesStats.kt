package com.example.pam

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun ServicesScreen(services: List<ServiceItem>, headerColor: Color, onBack: () -> Unit, onAddService: (String, Int) -> Unit, onEditService: (String, String, Int) -> Unit, onDeleteService: (String) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ServiceItem?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopScreenBar("Услуги", headerColor, onBack, onAdd = { showAdd = true })
        LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items = services, key = { it.id }) { srv ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${srv.name} — ${srv.price} ₽", fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(end = 8.dp))
                        Button(onClick = { editing = srv }, shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = EditOrange), modifier = Modifier.width(100.dp).height(36.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
    if (showAdd) ServiceEditDialog("Новая услуга", "", "", onDismiss = { showAdd = false }) { n, p -> onAddService(n, p); showAdd = false }
    if (editing != null) {
        val s = editing!!
        ServiceEditDialog("Редактировать", s.name, s.price.toString(), onDelete = { onDeleteService(s.id); editing = null }, onDismiss = { editing = null }) { n, p -> onEditService(s.id, n, p); editing = null }
    }
}

@Composable
fun ServiceEditDialog(title: String, initialName: String, initialPrice: String, onDelete: (() -> Unit)? = null, onDismiss: () -> Unit, onConfirm: (String, Int) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var priceStr by remember { mutableStateOf(initialPrice) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название") }, singleLine = true)
                OutlinedTextField(value = priceStr, onValueChange = { priceStr = it.filter { c -> c.isDigit() } }, label = { Text("Цена (₽)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Удалить услугу", color = Color.Red) }
            }
        },
        confirmButton = { Button(onClick = { if (name.isNotBlank()) onConfirm(name.trim(), priceStr.toIntOrNull() ?: 0) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
@Composable
fun StatsScreen(records: List<AppointmentRecord>, headerColor: Color, onBack: () -> Unit) {
    val now = LocalDateTime.now()
    val year = now.year
    fun isPast(r: AppointmentRecord) = try { LocalDateTime.of(LocalDate.parse(r.date), try { LocalTime.parse(r.time) } catch (_: Exception) { LocalTime.MAX }).isBefore(now) } catch (_: Exception) { true }

    val past = records.filter { isPast(it) }
    val future = records.filter { !isPast(it) }
    val srvCounts = mutableMapOf<String, Int>().apply { records.forEach { r -> r.services.forEach { s -> put(s.name, (get(s.name) ?: 0) + 1) } } }
    val top5Services = srvCounts.entries.sortedByDescending { it.value }.take(5)
    val clCounts = mutableMapOf<String, Int>().apply { records.forEach { r -> put(r.clientNameSnapshot, (get(r.clientNameSnapshot) ?: 0) + 1) } }
    val top5Clients = clCounts.entries.sortedByDescending { it.value }.take(5)
    val cardTitleColor = MaterialTheme.colorScheme.primary

    Column(modifier = Modifier.fillMaxSize()) {
        TopScreenBar("Статистика", headerColor, onBack)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            StatsCard("Финансы (за всё время)", cardTitleColor) {
                StatRow("Заработано (факт):", "${past.sumOf { it.totalPrice }} ₽")
                StatRow("Планируется (будущие):", "${future.sumOf { it.totalPrice }} ₽")
            }
            StatsCard("За $year год", cardTitleColor) {
                StatRow("Заработано в $year:", "${past.filter { it.date.startsWith("$year-") }.sumOf { it.totalPrice }} ₽")
                StatRow("Планируется в $year:", "${future.filter { it.date.startsWith("$year-") }.sumOf { it.totalPrice }} ₽")
            }
            StatsCard("Записи", cardTitleColor) {
                StatRow("Всего записей:", "${records.size}")
                StatRow("Активных (предстоящих):", "${future.size}")
            }
            StatsCard("🔥 Топ-5 популярных услуг", cardTitleColor) {
                if (top5Services.isEmpty()) Text("Пока нет данных", color = Color.Gray)
                else top5Services.forEachIndexed { i, e -> StatRow("${i + 1}. ${e.key}", "${e.value} раз") }
            }
            StatsCard("🏆 Топ-5 частых клиентов", cardTitleColor) {
                if (top5Clients.isEmpty()) Text("Пока нет записей", color = Color.Gray)
                else top5Clients.forEachIndexed { i, e -> StatRow("${i + 1}. ${e.key}", "${e.value} визитов") }
            }
        }
    }
}

@Composable
fun StatsCard(title: String, titleColor: Color, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = titleColor)
            content()
        }
    }
}

@Composable
fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BackupScreen(lastBackupText: String, headerColor: Color, onBack: () -> Unit, onExportJson: () -> String, onBackupSaved: () -> Unit, onImportJson: (String) -> Unit) {
    val context = LocalContext.current
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) try {
            context.contentResolver.openOutputStream(uri)?.use { it.write(onExportJson().toByteArray(Charsets.UTF_8)) }
            onBackupSaved()
            Toast.makeText(context, "Резервная копия сохранена!", Toast.LENGTH_LONG).show()
        } catch (e: Exception) { Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show() }
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) try {
            val txt = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!txt.isNullOrBlank()) { onImportJson(txt); Toast.makeText(context, "Данные восстановлены!", Toast.LENGTH_LONG).show() }
        } catch (e: Exception) { Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopScreenBar("Резервная копия", headerColor, onBack)
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            StatsCard("Последний бэкап", MaterialTheme.colorScheme.primary) {
                Text(lastBackupText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Card(onClick = { saveLauncher.launch("pam_backup_${LocalDate.now()}.json") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = headerColor)) {
                Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = Color.White.copy(0.2f), modifier = Modifier.size(50.dp)) { Icon(Icons.Default.CloudDownload, null, tint = Color.White, modifier = Modifier.padding(12.dp)) }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Сохранить бэкап", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Скачать файл со всеми данными на телефон", color = Color.White.copy(0.85f), fontSize = 13.sp)
                    }
                }
            }
            Card(onClick = { openLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = EditOrange)) {
                Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = Color.White.copy(0.2f), modifier = Modifier.size(50.dp)) { Icon(Icons.Default.RestorePage, null, tint = Color.White, modifier = Modifier.padding(12.dp)) }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Восстановить из файла", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Загрузить сохраненный файл (включая старый из браузера)", color = Color.White.copy(0.9f), fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
