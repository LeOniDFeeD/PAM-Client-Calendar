package com.example.pam

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun ClientsScreen(
    clients: List<Client>,
    headerColor: Color,
    onBack: () -> Unit,
    onClientClick: (Client) -> Unit,
    onAddClient: (String, String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var showAddChoice by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }

    val contactPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { contactUri: Uri? ->
        if (contactUri != null) {
            try {
                context.contentResolver.query(contactUri, null, null, null, null)?.use {
                    if (it.moveToFirst()) {
                        val idIdx = it.getColumnIndex(ContactsContract.Contacts._ID)
                        val nameIdx = it.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                        val hasPhoneIdx = it.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER)
                        val contactId = if (idIdx >= 0) it.getString(idIdx) else ""
                        val name = if (nameIdx >= 0) it.getString(nameIdx) ?: "Без имени" else "Без имени"
                        var phone = ""
                        if (hasPhoneIdx >= 0 && it.getInt(hasPhoneIdx) > 0 && contactId.isNotEmpty()) {
                            context.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, null, "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?", arrayOf(contactId), null)?.use { pc ->
                                if (pc.moveToFirst()) {
                                    val numIdx = pc.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                                    if (numIdx >= 0) phone = pc.getString(numIdx) ?: ""
                                }
                            }
                        }
                        onAddClient(name, phone)
                        Toast.makeText(context, "Контакт «$name» добавлен", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (_: Exception) { Toast.makeText(context, "Ошибка чтения контакта", Toast.LENGTH_SHORT).show() }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) contactPickerLauncher.launch(null)
        else Toast.makeText(context, "Нужно разрешение на контакты", Toast.LENGTH_SHORT).show()
    }

    val filtered = clients.filter { it.name.contains(searchQuery, ignoreCase = true) || it.phone.contains(searchQuery) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopScreenBar("Клиенты", headerColor, onBack, onAdd = { showAddChoice = true })
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Всего: ${clients.size}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, placeholder = { Text("Поиск клиента...") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items = filtered, key = { it.id }) { client ->
                    Card(
                        onClick = { onClientClick(client) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text(client.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            if (client.phone.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(client.phone, color = Color.Gray, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddChoice) {
        AlertDialog(
            onDismissRequest = { showAddChoice = false }, title = { Text("Добавить клиента") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { showAddChoice = false; showManualDialog = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = headerColor)) { Text("Ввести вручную", color = Color.White) }
                    OutlinedButton(onClick = {
                        showAddChoice = false
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) contactPickerLauncher.launch(null)
                        else permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Contacts, null); Spacer(modifier = Modifier.width(8.dp)); Text("Из контактов телефона") }
                }
            },
            confirmButton = { TextButton(onClick = { showAddChoice = false }) { Text("Отмена") } }
        )
    }

    if (showManualDialog) {
        ClientEditDialog("Новый клиент", "", "", onDismiss = { showManualDialog = false }) { n, p -> onAddClient(n, p); showManualDialog = false }
    }
}

@Composable
fun ClientDetailsScreen(
    client: Client,
    records: List<AppointmentRecord>,
    headerColor: Color,
    onBack: () -> Unit,
    onEditClient: (String, String, String) -> Unit,
    onDeleteClient: (String) -> Unit,
    onRecordDateClick: (LocalDate) -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val now = LocalDateTime.now()

    fun isFuture(r: AppointmentRecord): Boolean {
        return try {
            val d = LocalDate.parse(r.date)
            val t = try { LocalTime.parse(r.time) } catch (_: Exception) { LocalTime.MAX }
            LocalDateTime.of(d, t).isAfter(now)
        } catch (_: Exception) { false }
    }

    val sortedRecords = records.sortedWith(compareByDescending<AppointmentRecord> { it.date }.thenByDescending { it.time })

    Column(modifier = Modifier.fillMaxSize()) {
        TopScreenBar("Карточка клиента", headerColor, onBack)
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(client.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (client.phone.isNotBlank()) {
                        Text(client.phone, fontSize = 15.sp, color = Color.Gray)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { showEditDialog = true },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = EditOrange),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Редактировать", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    Button(
                        onClick = { showDeleteConfirm = true },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(12.dp))
            Text("Записи клиента (${sortedRecords.size}):", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            if (sortedRecords.isEmpty()) {
                Text("У этого клиента пока нет записей.", color = Color.Gray, modifier = Modifier.padding(top = 12.dp))
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(items = sortedRecords, key = { it.id }) { rec ->
                        val upcoming = isFuture(rec)
                        val parsedDate = try { LocalDate.parse(rec.date) } catch (_: Exception) { null }
                        val dateText = parsedDate?.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) ?: rec.date

                        Card(
                            onClick = { if (parsedDate != null) onRecordDateClick(parsedDate) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = if (upcoming) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("$dateText в ${rec.time}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    if (upcoming) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = "Предстоит",
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                rec.services.forEach { srv ->
                                    Text("• ${srv.name} — ${srv.price} ₽", fontSize = 14.sp)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Итого: ${rec.totalPrice} ₽", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        ClientEditDialog("Редактировать", client.name, client.phone, onDismiss = { showEditDialog = false }) { n, p ->
            onEditClient(client.id, n, p)
            showEditDialog = false
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Удалить клиента?") },
            text = { Text("Клиент «${client.name}» будет удален из списка, но его прошлые записи и статистика сохранятся.") },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; onDeleteClient(client.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
                ) { Text("Удалить", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Отмена") } }
        )
    }
}

@Composable
fun ClientEditDialog(title: String, initialName: String, initialPhone: String, onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Имя") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Телефон") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
            }
        },
        confirmButton = { Button(onClick = { if (name.isNotBlank()) onConfirm(name.trim(), phone.trim()) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
