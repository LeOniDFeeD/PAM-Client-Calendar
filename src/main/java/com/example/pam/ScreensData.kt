package com.example.pam

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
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

@Composable
fun ClientsScreen(clients: List<Client>, headerColor: Color, onBack: () -> Unit, onAddClient: (String, String) -> Unit, onEditClient: (String, String, String) -> Unit, onDeleteClient: (String) -> Unit) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var showAddChoice by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var editingClient by remember { mutableStateOf<Client?>(null) }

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
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(client.name, fontWeight = FontWeight.Medium, fontSize = 16.sp)
                            if (client.phone.isNotBlank()) Text("(${client.phone})", color = Color.Gray, fontSize = 14.sp)
                        }
                        Button(onClick = { editingClient = client }, shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = EditOrange), modifier = Modifier.width(120.dp)) {
                            Icon(Icons.Default.Edit, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    HorizontalDivider()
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

    if (showManualDialog) ClientEditDialog("Новый клиент", "", "", onDismiss = { showManualDialog = false }) { n, p -> onAddClient(n, p); showManualDialog = false }
    if (editingClient != null) {
        val cl = editingClient!!
        ClientEditDialog("Редактировать", cl.name, cl.phone, onDelete = { onDeleteClient(cl.id); editingClient = null }, onDismiss = { editingClient = null }) { n, p -> onEditClient(cl.id, n, p); editingClient = null }
    }
}

@Composable
fun ClientEditDialog(title: String, initialName: String, initialPhone: String, onDelete: (() -> Unit)? = null, onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Имя") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Телефон") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Удалить клиента", color = Color.Red) }
            }
        },
        confirmButton = { Button(onClick = { if (name.isNotBlank()) onConfirm(name.trim(), phone.trim()) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
