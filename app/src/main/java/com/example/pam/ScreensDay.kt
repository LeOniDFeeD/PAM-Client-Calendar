package com.example.pam

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

val SmsGreen = Color(0xFF43A047)

@Composable
fun DayDetailsScreen(
    date: LocalDate,
    records: List<AppointmentRecord>,
    headerColor: Color,
    onBack: () -> Unit,
    onAddRecord: () -> Unit,
    onEditRecord: (AppointmentRecord) -> Unit,
    onMoveRecord: (AppointmentRecord, String, String) -> Unit,
    onDeleteRecord: (AppointmentRecord) -> Unit,
    onOpenClient: (AppointmentRecord) -> Unit
) {
    val context = LocalContext.current
    val dayTotal = records.sumOf { it.totalPrice }
    val formattedDate = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    var movingRecord by remember { mutableStateOf<AppointmentRecord?>(null) }

    fun sendSmsReminder(rec: AppointmentRecord) {
        if (rec.clientPhoneSnapshot.isBlank()) {
            Toast.makeText(context, "У клиента не указан номер телефона!", Toast.LENGTH_SHORT).show()
            return
        }
        val recDateFormatted = try { LocalDate.parse(rec.date).format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) } catch (_: Exception) { rec.date }
        val servicesList = rec.services.joinToString(", ") { it.name }
        val messageText = "Здравствуйте! Напоминаю о вашей записи $recDateFormatted в ${rec.time} ($servicesList, сумма: ${rec.totalPrice} ₽). Жду вас!"

        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${rec.clientPhoneSnapshot}")
                putExtra("sms_body", messageText)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Не найдено приложение для отправки SMS", Toast.LENGTH_SHORT).show()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopScreenBar(title = formattedDate, headerColor = headerColor, onBack = onBack, onAdd = onAddRecord)

        LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("Доход за день: $dayTotal ₽", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            if (records.isEmpty()) {
                item { Text("На этот день записей пока нет. Нажмите «+» сверху.", color = Color.Gray, modifier = Modifier.padding(top = 24.dp)) }
            }
            items(items = records, key = { it.id }) { rec ->
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(2.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${rec.clientNameSnapshot} ${if (rec.clientPhoneSnapshot.isNotBlank()) "(${rec.clientPhoneSnapshot})" else ""}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenClient(rec) }
                                    .padding(vertical = 4.dp)
                            )
                            IconButton(onClick = { onDeleteRecord(rec) }) { Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = Color.Gray) }
                        }
                        Text("Время: ${rec.time}", fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp))
                        rec.services.forEach { srv ->
                            Surface(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.background) {
                                Text("${srv.name} — ${srv.price} ₽", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontSize = 14.sp)
                            }
                        }

                        if (rec.comment.isNotBlank()) {
                            Text("Заметка: ${rec.comment}", fontSize = 13.sp, color = Color.Gray, modifier = Modifier.padding(top = 6.dp))
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Button(onClick = { onEditRecord(rec) }, modifier = Modifier.fillMaxWidth().height(40.dp), shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = EditOrange)) {
                            Icon(Icons.Default.Edit, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Редактировать", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(onClick = { movingRecord = rec }, modifier = Modifier.fillMaxWidth().height(40.dp), shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = MoveCyan)) {
                            Icon(Icons.Default.SyncAlt, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Перенести", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(onClick = { sendSmsReminder(rec) }, modifier = Modifier.fillMaxWidth().height(40.dp), shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = SmsGreen)) {
                            Icon(Icons.AutoMirrored.Filled.Send, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Напомнить (SMS)", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (movingRecord != null) {
        val rec = movingRecord!!
        var selectedDate by remember { mutableStateOf(try { LocalDate.parse(rec.date) } catch (_: Exception) { LocalDate.now() }) }
        var selectedTime by remember { mutableStateOf(try { LocalTime.parse(rec.time) } catch (_: Exception) { LocalTime.of(12, 0) }) }

        AlertDialog(
            onDismissRequest = { movingRecord = null },
            title = { Text("Перенести запись") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { DatePickerDialog(context, { _, y, m, d -> selectedDate = LocalDate.of(y, m + 1, d) }, selectedDate.year, selectedDate.monthValue - 1, selectedDate.dayOfMonth).show() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Default.CalendarToday, null); Spacer(modifier = Modifier.width(8.dp)); Text("Дата: ${selectedDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))}")
                    }
                    OutlinedButton(onClick = { TimePickerDialog(context, { _, h, min -> selectedTime = LocalTime.of(h, min) }, selectedTime.hour, selectedTime.minute, true).show() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Default.AccessTime, null); Spacer(modifier = Modifier.width(8.dp)); Text("Время: ${selectedTime.format(DateTimeFormatter.ofPattern("HH:mm"))}")
                    }
                }
            },
            confirmButton = { Button(onClick = { onMoveRecord(rec, selectedDate.toString(), selectedTime.format(DateTimeFormatter.ofPattern("HH:mm"))); movingRecord = null }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { movingRecord = null }) { Text("Отмена") } }
        )
    }
}
