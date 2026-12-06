package com.example.pam

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun RecordFormScreen(
    initialDate: String,
    existingRecord: AppointmentRecord?,
    allRecords: List<AppointmentRecord>,
    clients: List<Client>,
    services: List<ServiceItem>,
    headerColor: Color,
    onQuickAddClient: (String, String) -> Client,
    onSave: (AppointmentRecord) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var selectedDate by remember { mutableStateOf(try { LocalDate.parse(existingRecord?.date ?: initialDate) } catch (_: Exception) { LocalDate.now() }) }
    var selectedTime by remember { mutableStateOf(try { LocalTime.parse(existingRecord?.time ?: "12:00") } catch (_: Exception) { LocalTime.of(12, 0) }) }
    var selectedClient by remember {
        mutableStateOf(existingRecord?.let { clients.find { c -> c.id == it.clientId } ?: Client(it.clientId, it.clientNameSnapshot, it.clientPhoneSnapshot) })
    }
    var selectedServices by remember {
        mutableStateOf(existingRecord?.services?.map { ServiceItem(it.serviceId, it.name, it.price) } ?: listOfNotNull(services.firstOrNull()))
    }
    var comment by remember { mutableStateOf(existingRecord?.comment ?: "") }
    var showClientPicker by remember { mutableStateOf(false) }
    var showNewClientDialog by remember { mutableStateOf(false) }
    var pickingServiceIndex by remember { mutableStateOf<Int?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopScreenBar(title = if (existingRecord == null) "Новая запись" else "Редактирование", headerColor = headerColor, onBack = onCancel)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { DatePickerDialog(context, { _, y, m, d -> selectedDate = LocalDate.of(y, m + 1, d) }, selectedDate.year, selectedDate.monthValue - 1, selectedDate.dayOfMonth).show() },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(selectedDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")))
                }
                OutlinedButton(
                    onClick = { TimePickerDialog(context, { _, h, min -> selectedTime = LocalTime.of(h, min) }, selectedTime.hour, selectedTime.minute, true).show() },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.AccessTime, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(selectedTime.format(DateTimeFormatter.ofPattern("HH:mm")))
                }
            }

            Text("Клиент:", fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { showClientPicker = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                    Text(selectedClient?.let { "${it.name} (${it.phone})" } ?: "Выбрать клиента...", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { showNewClientDialog = true }, modifier = Modifier.background(headerColor, RoundedCornerShape(10.dp))) {
                    Icon(Icons.Default.PersonAdd, null, tint = Color.White)
                }
            }

            Text("Услуги (от 1 до 5):", fontWeight = FontWeight.Bold)
            selectedServices.forEachIndexed { index, srv ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickingServiceIndex = index }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                        Text("${srv.name} — ${srv.price} ₽")
                    }
                    if (selectedServices.size > 1) {
                        IconButton(onClick = { selectedServices = selectedServices.filterIndexed { i, _ -> i != index } }) {
                            Icon(Icons.Default.Close, null, tint = Color.Red)
                        }
                    }
                }
            }
            if (selectedServices.size < 5 && services.isNotEmpty()) {
                TextButton(onClick = { selectedServices = selectedServices + services.first() }) {
                    Icon(Icons.Default.Add, null); Spacer(modifier = Modifier.width(4.dp)); Text("Добавить еще услугу")
                }
            }
            OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Комментарий") }, modifier = Modifier.fillMaxWidth())
            Text("Итого: ${selectedServices.sumOf { it.price }} ₽", fontSize = 20.sp, fontWeight = FontWeight.Bold)

            Button(
                onClick = {
                    val client = selectedClient ?: return@Button Toast.makeText(context, "Выберите клиента!", Toast.LENGTH_SHORT).show()
                    if (selectedServices.isEmpty()) return@Button Toast.makeText(context, "Добавьте услугу!", Toast.LENGTH_SHORT).show()
                    val dateStr = selectedDate.toString()
                    val timeStr = selectedTime.format(DateTimeFormatter.ofPattern("HH:mm"))
                    val conflict = allRecords.find { it.date == dateStr && it.time == timeStr && it.id != existingRecord?.id }
                    if (conflict != null) {
                        return@Button Toast.makeText(context, "Время $timeStr уже занято (${conflict.clientNameSnapshot})!", Toast.LENGTH_LONG).show()
                    }
                    val snapshots = selectedServices.map { ServiceSnapshot(it.id, it.name, it.price) }
                    onSave(AppointmentRecord(existingRecord?.id ?: UUID.randomUUID().toString(), dateStr, timeStr, client.id, client.name, client.phone, snapshots, snapshots.sumOf { it.price }, comment))
                },
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = headerColor)
            ) { Text("Сохранить запись", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }
    }

    if (showClientPicker) {
        var q by remember { mutableStateOf("") }
        val filtered = clients.filter { it.name.contains(q, ignoreCase = true) || it.phone.contains(q) }
        AlertDialog(
            onDismissRequest = { showClientPicker = false }, title = { Text("Выберите клиента") },
            text = {
                Column(modifier = Modifier.heightIn(max = 400.dp)) {
                    OutlinedTextField(value = q, onValueChange = { q = it }, placeholder = { Text("Поиск...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyColumn { items(items = filtered, key = { it.id }) { cl -> Text("${cl.name} (${cl.phone})", modifier = Modifier.fillMaxWidth().clickable { selectedClient = cl; showClientPicker = false }.padding(vertical = 10.dp)); HorizontalDivider() } }
                }
            },
            confirmButton = { TextButton(onClick = { showClientPicker = false }) { Text("Закрыть") } }
        )
    }

    if (showNewClientDialog) {
        ClientEditDialog("Новый клиент", "", "", onDismiss = { showNewClientDialog = false }) { n, p -> selectedClient = onQuickAddClient(n, p); showNewClientDialog = false }
    }

    if (pickingServiceIndex != null) {
        val idx = pickingServiceIndex!!
        AlertDialog(
            onDismissRequest = { pickingServiceIndex = null }, title = { Text("Выберите услугу") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    items(items = services, key = { it.id }) { srv ->
                        Text("${srv.name} — ${srv.price} ₽", modifier = Modifier.fillMaxWidth().clickable { selectedServices = selectedServices.mapIndexed { i, o -> if (i == idx) srv else o }; pickingServiceIndex = null }.padding(vertical = 12.dp)); HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingServiceIndex = null }) { Text("Отмена") } }
        )
    }
}
