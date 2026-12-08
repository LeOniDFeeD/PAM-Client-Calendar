package com.example.pam

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val storage = StorageManager(this)
        setContent { PamApp(storage) }
    }
}

@Composable
fun PamApp(storage: StorageManager) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var dbState by remember { mutableStateOf(storage.loadDatabase()) }
    var themeMode by remember { mutableStateOf(storage.getThemeMode()) }
    var lastBackupText by remember { mutableStateOf(storage.getLastBackupDate()) }
    var wallpaperBitmap by remember { mutableStateOf(storage.loadWallpaperBitmap()) }
    var wallpaperSettings by remember { mutableStateOf(storage.getWallpaperSettings()) }

    val renderedWallpaper = remember(wallpaperBitmap, wallpaperSettings.blur) {
        wallpaperBitmap?.let { storage.applyBlur(it, wallpaperSettings.blur) }
    }
    val renderedBackdrop = remember(wallpaperBitmap) {
        wallpaperBitmap?.let { storage.applyBlur(it, 0.9f) }
    }

    var showWallpaperMenu by remember { mutableStateOf(false) }
    var editingWallpaperBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var draftSettings by remember { mutableStateOf(WallpaperSettings()) }

    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val bmp = storage.decodeCompressedBitmap(uri)
            if (bmp != null) {
                editingWallpaperBitmap = bmp
                draftSettings = WallpaperSettings()
            } else {
                Toast.makeText(context, "Не удалось открыть картинку", Toast.LENGTH_SHORT).show()
            }
        }
    }
    fun updateDb(newState: AppDatabaseState) {
        dbState = newState
        storage.saveDatabase(newState)
    }

    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.AUTO -> isSystemInDarkTheme()
    }

    val hasWallpaper = wallpaperBitmap != null
    val surfaceAlpha = if (hasWallpaper) 0.88f else 1f
    val bgColor = if (hasWallpaper) Color.Transparent else if (isDark) DarkBgGray else Color(0xFFF8F9FA)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = Color(0xFF64B5F6),
            background = bgColor,
            surface = DarkCardGray.copy(alpha = surfaceAlpha),
            onBackground = Color.White,
            onSurface = Color.White
        )
    } else {
        lightColorScheme(
            primary = LightHeaderBlue,
            background = bgColor,
            surface = Color.White.copy(alpha = surfaceAlpha),
            onBackground = Color(0xFF1C1B1F),
            onSurface = Color(0xFF1C1B1F)
        )
    }

    val headerColor = if (isDark) DarkHeaderGray else LightHeaderBlue
    var currentScreen by remember { mutableStateOf(Screen.CALENDAR) }
    var clientBackScreen by remember { mutableStateOf(Screen.CLIENTS) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var lastOpenedDate by remember { mutableStateOf<LocalDate?>(null) }
    var selectedClientId by remember { mutableStateOf<String?>(null) }
    var editingRecord by remember { mutableStateOf<AppointmentRecord?>(null) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var secretClicks by remember { mutableIntStateOf(0) }
    var showEasterEgg by remember { mutableStateOf(false) }

    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        ModalDrawerSheet(modifier = Modifier.fillMaxWidth(0.8f), drawerContainerColor = if (isDark) DarkCardGray else Color.White) {
                            Column(modifier = Modifier.fillMaxHeight().padding(16.dp)) {
                                Text(
                                    text = "Pro Amore Meo",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color.White else LightHeaderBlue,
                                    modifier = Modifier
                                        .clickable {
                                            secretClicks++
                                            if (secretClicks >= 5) {
                                                secretClicks = 0
                                                showEasterEgg = true
                                            }
                                        }
                                        .padding(vertical = 12.dp, horizontal = 8.dp)
                                )
                                HorizontalDivider()
                                Spacer(modifier = Modifier.height(12.dp))
                                DrawerMenuButton("Календарь", Icons.Default.CalendarMonth, currentScreen == Screen.CALENDAR, headerColor) { currentMonth = YearMonth.now(); currentScreen = Screen.CALENDAR; scope.launch { drawerState.close() } }
                                DrawerMenuButton("Клиенты", Icons.Default.People, currentScreen == Screen.CLIENTS || currentScreen == Screen.CLIENT_DETAILS, headerColor) { currentScreen = Screen.CLIENTS; scope.launch { drawerState.close() } }
                                DrawerMenuButton("Услуги", Icons.Default.ContentCut, currentScreen == Screen.SERVICES, headerColor) { currentScreen = Screen.SERVICES; scope.launch { drawerState.close() } }
                                DrawerMenuButton("Статистика", Icons.Default.BarChart, currentScreen == Screen.STATS, headerColor) { currentScreen = Screen.STATS; scope.launch { drawerState.close() } }
                                DrawerMenuButton("Бэкап", Icons.Default.Save, currentScreen == Screen.BACKUP, headerColor) { currentScreen = Screen.BACKUP; scope.launch { drawerState.close() } }
                                Spacer(modifier = Modifier.weight(1f))
                                HorizontalDivider()
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(onClick = { showThemeDialog = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                                    Icon(Icons.Default.Palette, null); Spacer(modifier = Modifier.width(8.dp)); Text("Тема: ${themeMode.title}")
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(onClick = { showWallpaperMenu = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                                    Icon(Icons.Default.Wallpaper, null); Spacer(modifier = Modifier.width(8.dp)); Text(if (hasWallpaper) "Фон: Установлен" else "Фон приложения")
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "p.a.m • Pro Amore Meo v1.2",
                                    fontSize = 12.sp,
                                    color = Color.Gray,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            secretClicks++
                                            if (secretClicks >= 5) {
                                                secretClicks = 0
                                                showEasterEgg = true
                                            }
                                        }
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    var boxSize by remember { mutableStateOf(IntSize.Zero) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (isDark) DarkBgGray else Color(0xFFF8F9FA))
                            .onSizeChanged { boxSize = it }
                    ) {
                        if (renderedWallpaper != null) {
                            if (renderedBackdrop != null) {
                                Image(
                                    bitmap = renderedBackdrop.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Image(
                                bitmap = renderedWallpaper.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = wallpaperSettings.scale * (if (wallpaperSettings.flipX) -1f else 1f),
                                        scaleY = wallpaperSettings.scale,
                                        rotationZ = wallpaperSettings.rotation,
                                        translationX = wallpaperSettings.offsetX * boxSize.width,
                                        translationY = wallpaperSettings.offsetY * boxSize.height
                                    )
                            )

                            val overlayColor = if (wallpaperSettings.dim < 0f) {
                                Color.Black.copy(alpha = abs(wallpaperSettings.dim))
                            } else {
                                Color.White.copy(alpha = wallpaperSettings.dim)
                            }
                            Box(modifier = Modifier.fillMaxSize().background(overlayColor))
                        }
                        Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
                            when (currentScreen) {
                                Screen.CALENDAR -> CalendarScreen(currentMonth, { currentMonth = it }, dbState.records, lastOpenedDate, headerColor, isDark, { scope.launch { drawerState.open() } }, { selectedDate = it; lastOpenedDate = it; currentScreen = Screen.DAY_DETAILS })
                                Screen.DAY_DETAILS -> DayDetailsScreen(
                                    date = selectedDate,
                                    records = dbState.records.filter { it.date == selectedDate.toString() }.sortedBy { it.time },
                                    headerColor = headerColor,
                                    onBack = { currentScreen = Screen.CALENDAR },
                                    onAddRecord = { editingRecord = null; currentScreen = Screen.RECORD_FORM },
                                    onEditRecord = { editingRecord = it; currentScreen = Screen.RECORD_FORM },
                                    onMoveRecord = { rec, d, t ->
                                        val conflict = dbState.records.find { it.date == d && it.time == t && it.id != rec.id }
                                        if (conflict != null) {
                                            Toast.makeText(context, "Время $t уже занято (${conflict.clientNameSnapshot})!", Toast.LENGTH_LONG).show()
                                        } else {
                                            updateDb(dbState.copy(records = dbState.records.map { if (it.id == rec.id) it.copy(date = d, time = t) else it }))
                                            lastOpenedDate = try { LocalDate.parse(d) } catch (_: Exception) { lastOpenedDate }
                                            Toast.makeText(context, "Перенесено", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onDeleteRecord = { rec -> updateDb(dbState.copy(records = dbState.records.filter { it.id != rec.id })) },
                                    onOpenClient = { rec ->
                                        val found = dbState.clients.find { !it.isDeleted && (it.id == rec.clientId || (rec.clientId.isBlank() && it.name == rec.clientNameSnapshot)) }
                                        if (found != null) {
                                            selectedClientId = found.id
                                            clientBackScreen = Screen.DAY_DETAILS
                                            currentScreen = Screen.CLIENT_DETAILS
                                        } else {
                                            Toast.makeText(context, "Клиент удален из базы", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                Screen.RECORD_FORM -> RecordFormScreen(selectedDate.toString(), editingRecord, dbState.records, dbState.clients.filter { !it.isDeleted }.sortedBy { it.name }, dbState.services.filter { !it.isDeleted }, headerColor, { n, p -> val c = Client(name = n, phone = p); updateDb(dbState.copy(clients = dbState.clients + c)); c }, { saved -> val list = if (editingRecord == null) dbState.records + saved else dbState.records.map { if (it.id == saved.id) saved else it }; updateDb(dbState.copy(records = list)); val parsed = LocalDate.parse(saved.date); selectedDate = parsed; lastOpenedDate = parsed; currentMonth = YearMonth.from(parsed); currentScreen = Screen.DAY_DETAILS }, { currentScreen = Screen.DAY_DETAILS })
                                Screen.CLIENTS -> ClientsScreen(dbState.clients.filter { !it.isDeleted }.sortedBy { it.name }, headerColor, { currentScreen = Screen.CALENDAR }, { cl -> selectedClientId = cl.id; clientBackScreen = Screen.CLIENTS; currentScreen = Screen.CLIENT_DETAILS }, { n, p -> updateDb(dbState.copy(clients = dbState.clients + Client(name = n, phone = p))) })
                                Screen.CLIENT_DETAILS -> {
                                    val client = dbState.clients.find { it.id == selectedClientId }
                                    if (client == null) {
                                        currentScreen = clientBackScreen
                                    } else {
                                        val clientRecords = dbState.records.filter { it.clientId == client.id || (it.clientId.isBlank() && it.clientNameSnapshot == client.name) }
                                        ClientDetailsScreen(
                                            client = client,
                                            records = clientRecords,
                                            headerColor = headerColor,
                                            onBack = { currentScreen = clientBackScreen },
                                            onEditClient = { id, n, p -> updateDb(dbState.copy(clients = dbState.clients.map { if (it.id == id) it.copy(name = n, phone = p) else it })) },
                                            onDeleteClient = { id -> updateDb(dbState.copy(clients = dbState.clients.map { if (it.id == id) it.copy(isDeleted = true) else it })); currentScreen = clientBackScreen },
                                            onRecordDateClick = { d ->
                                                selectedDate = d
                                                lastOpenedDate = d
                                                currentMonth = YearMonth.from(d)
                                                currentScreen = Screen.DAY_DETAILS
                                            }
                                        )
                                    }
                                }
                                Screen.SERVICES -> ServicesScreen(dbState.services.filter { !it.isDeleted }, headerColor, { currentScreen = Screen.CALENDAR }, { n, p -> updateDb(dbState.copy(services = dbState.services + ServiceItem(name = n, price = p))) }, { id, n, p -> updateDb(dbState.copy(services = dbState.services.map { if (it.id == id) it.copy(name = n, price = p) else it })) }, { id -> updateDb(dbState.copy(services = dbState.services.map { if (it.id == id) it.copy(isDeleted = true) else it })) })
                                Screen.STATS -> StatsScreen(dbState.records, headerColor) { currentScreen = Screen.CALENDAR }
                                Screen.BACKUP -> BackupScreen(lastBackupText, headerColor, { currentScreen = Screen.CALENDAR }, { storage.exportBackupJson(dbState) }, { storage.updateLastBackupDate(); lastBackupText = storage.getLastBackupDate() }, { raw ->
                                    updateDb(storage.parseBackupJson(raw))
                                    wallpaperBitmap = storage.loadWallpaperBitmap()
                                    wallpaperSettings = storage.getWallpaperSettings()
                                })
                            }
                        }
                    }
                }
            }
        }
        if (showThemeDialog) {
            AlertDialog(
                onDismissRequest = { showThemeDialog = false }, title = { Text("Выберите тему") },
                text = { Column { ThemeMode.entries.forEach { m -> Row(modifier = Modifier.fillMaxWidth().clickable { themeMode = m; storage.setThemeMode(m); showThemeDialog = false }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { RadioButton(selected = themeMode == m, onClick = { themeMode = m; storage.setThemeMode(m); showThemeDialog = false }); Spacer(modifier = Modifier.width(8.dp)); Text(m.title, fontSize = 16.sp) } } } },
                confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Закрыть") } }
            )
        }
        if (showWallpaperMenu) {
            AlertDialog(
                onDismissRequest = { showWallpaperMenu = false },
                title = { Text("Фон приложения") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showWallpaperMenu = false; imagePickerLauncher.launch("image/*") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = headerColor)
                        ) { Text("Выбрать фото из галереи", color = Color.White) }
                        if (wallpaperBitmap != null) {
                            OutlinedButton(
                                onClick = {
                                    showWallpaperMenu = false
                                    draftSettings = wallpaperSettings
                                    editingWallpaperBitmap = wallpaperBitmap
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Настроить фон / кадрирование") }
                            TextButton(
                                onClick = {
                                    storage.clearWallpaper()
                                    wallpaperBitmap = null
                                    showWallpaperMenu = false
                                    Toast.makeText(context, "Фон убран", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Убрать фон", color = Color.Red) }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showWallpaperMenu = false }) { Text("Закрыть") } }
            )
        }
        if (editingWallpaperBitmap != null) {
            FullScreenWallpaperEditor(
                bitmap = editingWallpaperBitmap!!,
                initialSettings = draftSettings,
                isDark = isDark,
                headerColor = headerColor,
                storage = storage,
                onDismiss = { editingWallpaperBitmap = null },
                onApply = { newSettings ->
                    storage.saveWallpaper(editingWallpaperBitmap!!, newSettings)
                    wallpaperBitmap = editingWallpaperBitmap
                    wallpaperSettings = newSettings
                    editingWallpaperBitmap = null
                    Toast.makeText(context, "Фон сохранен", Toast.LENGTH_SHORT).show()
                }
            )
        }
        if (showEasterEgg) {
            AlertDialog(
                onDismissRequest = { showEasterEgg = false },
                title = { Text("❤️ Pro Amore Meo ❤️", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                text = { Text("Стеша, ты любовь моей жизни ❤️", fontSize = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                confirmButton = { Button(onClick = { showEasterEgg = false }, modifier = Modifier.fillMaxWidth()) { Text("❤️") } }
            )
        }
    }
}

@Composable
fun DrawerMenuButton(text: String, icon: ImageVector, selected: Boolean, headerColor: Color, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(50.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = if (selected) headerColor else headerColor.copy(alpha = 0.85f), contentColor = Color.White)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
            Icon(icon, null); Spacer(modifier = Modifier.width(12.dp)); Text(text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}
