package com.example.pam

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth

val LightHeaderBlue = Color(0xFF1976D2)
val DarkHeaderGray = Color(0xFF242424)
val DarkBgGray = Color(0xFF121212)
val DarkCardGray = Color(0xFF1E1E1E)
val EditOrange = Color(0xFFFF9800)
val MoveCyan = Color(0xFF29B6F6)

@Composable
fun TopScreenBar(
    title: String,
    headerColor: Color,
    onBack: () -> Unit,
    onAdd: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerColor)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(onClick = onBack, shape = RoundedCornerShape(10.dp), color = Color.White) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = LightHeaderBlue, modifier = Modifier.padding(8.dp))
        }
        Text(text = title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (onAdd != null) {
            Surface(onClick = onAdd, shape = RoundedCornerShape(10.dp), color = Color.White) {
                Icon(Icons.Default.Add, contentDescription = "Добавить", tint = LightHeaderBlue, modifier = Modifier.padding(8.dp))
            }
        } else {
            Spacer(modifier = Modifier.size(40.dp))
        }
    }
}
@Composable
fun CalendarScreen(
    currentMonth: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    records: List<AppointmentRecord>,
    lastOpenedDate: LocalDate?,
    headerColor: Color,
    isDark: Boolean,
    onOpenMenu: () -> Unit,
    onDateClick: (LocalDate) -> Unit
) {
    val recordsCountByDate = remember(records) {
        records.groupingBy { it.date }.eachCount()
    }
    val monthTotalsMap = remember(records) {
        records.groupBy { it.date.take(7) }.mapValues { (_, list) -> list.sumOf { it.totalPrice } }
    }
    val monthTotal = monthTotalsMap[currentMonth.toString()] ?: 0
    val monthNamesRu = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    )
    val today = remember { LocalDate.now() }
    val cellShape = remember { RoundedCornerShape(10.dp) }
    val hasWallpaper = MaterialTheme.colorScheme.background == Color.Transparent
    val mainTextColor = if (isDark) Color.White else Color(0xFF1C1B1F)
    val subTextColor = if (isDark || hasWallpaper) Color(0xFFD0D0D0) else Color(0xFF616161)
    val activeCellBg = (if (isDark) DarkCardGray else Color(0xFFECEFF1)).copy(alpha = if (hasWallpaper) 0.85f else 1f)
    val emptyCellBg = (if (isDark) Color(0xFF181818) else Color(0xFFF4F6F8)).copy(alpha = if (hasWallpaper) 0.45f else 1f)
    val dotColor = if (isDark) Color(0xFF64B5F6) else LightHeaderBlue
    val todayBorderColor = if (isDark) Color.White else Color.Black
    val lastOpenedBorderColor = if (isDark) Color(0xFF64B5F6) else LightHeaderBlue
    var dragOffset by remember { mutableFloatStateOf(0f) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerColor)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "p.a.m", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Surface(onClick = onOpenMenu, shape = cellShape, color = Color.White) {
                Icon(Icons.Default.Menu, contentDescription = "Меню", tint = LightHeaderBlue, modifier = Modifier.padding(8.dp))
            }
        }

        Text(
            text = "${monthNamesRu[currentMonth.monthValue - 1]}: $monthTotal ₽",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = mainTextColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp)
        )
        Text(
            text = "${currentMonth.year} год",
            fontSize = 13.sp,
            color = subTextColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onMonthChange(currentMonth.minusMonths(1)) },
                modifier = Modifier.weight(1f).height(44.dp),
                shape = cellShape,
                colors = ButtonDefaults.buttonColors(containerColor = headerColor)
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Назад", tint = Color.White)
            }
            Button(
                onClick = { onMonthChange(YearMonth.now()) },
                modifier = Modifier.width(52.dp).height(44.dp),
                shape = cellShape,
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = headerColor)
            ) {
                Icon(Icons.Default.Today, contentDescription = "Сегодня", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Button(
                onClick = { onMonthChange(currentMonth.plusMonths(1)) },
                modifier = Modifier.weight(1f).height(44.dp),
                shape = cellShape,
                colors = ButtonDefaults.buttonColors(containerColor = headerColor)
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Вперед", tint = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        val weekDays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            weekDays.forEach { day ->
                Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = subTextColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        val firstDayOfMonth = currentMonth.atDay(1)
        val startOffset = firstDayOfMonth.dayOfWeek.value - 1
        val daysInMonth = currentMonth.lengthOfMonth()
        val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7
        val monthStr = currentMonth.toString()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .pointerInput(currentMonth) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragOffset < -60f) onMonthChange(currentMonth.plusMonths(1))
                            else if (dragOffset > 60f) onMonthChange(currentMonth.minusMonths(1))
                            dragOffset = 0f
                        },
                        onHorizontalDrag = { _, dragAmount -> dragOffset += dragAmount }
                    )
                },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (row in 0 until (totalCells / 7)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0 until 7) {
                        val dayNum = (row * 7 + col) - startOffset + 1
                        if (dayNum in 1..daysInMonth) {
                            val date = currentMonth.atDay(dayNum)
                            val dateKey = if (dayNum < 10) "$monthStr-0$dayNum" else "$monthStr-$dayNum"
                            val dayRecordsCount = recordsCountByDate[dateKey] ?: 0
                            val isToday = date == today
                            val isLastOpened = date == lastOpenedDate && !isToday

                            val baseModifier = Modifier
                                .weight(1f)
                                .aspectRatio(0.95f)
                                .clip(cellShape)
                                .background(activeCellBg)
                                .clickable { onDateClick(date) }

                            val cellModifier = when {
                                isToday -> baseModifier.border(2.dp, todayBorderColor, cellShape)
                                isLastOpened -> baseModifier.border(2.dp, lastOpenedBorderColor, cellShape)
                                else -> baseModifier
                            }

                            Column(
                                modifier = cellModifier,
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(dayNum.toString(), color = mainTextColor, fontSize = 16.sp, fontWeight = if (isToday || isLastOpened) FontWeight.Bold else FontWeight.Medium)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val dots = dayRecordsCount.coerceAtMost(4)
                                    repeat(dots) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                    if (dots == 0) Spacer(modifier = Modifier.height(5.dp))
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.95f)
                                    .clip(cellShape)
                                    .background(emptyCellBg)
                            )
                        }
                    }
                }
            }
        }
    }
}
