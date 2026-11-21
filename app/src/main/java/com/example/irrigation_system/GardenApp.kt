package com.example.irrigation_system

import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.irrigation_system.ui.theme.Forest
import com.example.irrigation_system.ui.theme.Line
import com.example.irrigation_system.ui.theme.Muted
import com.example.irrigation_system.ui.theme.Paper
import com.example.irrigation_system.ui.theme.SoftGreen
import com.example.irrigation_system.ui.theme.White
import kotlinx.coroutines.delay
import java.util.Date

private enum class GardenTab(@get:StringRes val label: Int, val icon: Glyph) {
    PLANTS(R.string.tab_plants, Glyph.PLANT),
    DASHBOARD(R.string.tab_sensors, Glyph.CHART),
    HISTORY(R.string.tab_history, Glyph.HISTORY),
    SETTINGS(R.string.settings, Glyph.SETTINGS),
}

@Composable
fun GardenApp(
    account: Account,
    repository: IrrigationRepository,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(GardenTab.PLANTS) }
    var openSlot by rememberSaveable { mutableStateOf<Int?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var selectedSlot by rememberSaveable { mutableStateOf<Int?>(null) }
    val garden = repository.garden
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(garden.events) {
        now = System.currentTimeMillis()
        while (garden.activeWatering(now) != null) {
            delay(500)
            now = System.currentTimeMillis()
        }
    }
    val active = garden.activeWatering(now)
    val openPlant = garden.plants.find { it.slot == openSlot }
    val detail = adding || openPlant != null
    val closeDetail: () -> Unit = { adding = false; openSlot = null }
    val back = stringResource(R.string.back)
    BackHandler(detail || tab != GardenTab.PLANTS) {
        if (detail) closeDetail() else tab = GardenTab.PLANTS
    }
    Scaffold(
        containerColor = Paper,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 4.dp)
                    .heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (detail) {
                    IconButton(closeDetail, Modifier.semantics { contentDescription = back }) {
                        GardenIcon(Glyph.BACK, Modifier.size(24.dp))
                    }
                } else {
                    GardenIcon(Glyph.PLANT, Modifier.size(25.dp))
                }
                Text(stringResource(R.string.app_name), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Surface(color = SoftGreen, shape = FieldShape) {
                    Text(stringResource(R.string.demo_mode), Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium, color = Forest)
                }
            }
        },
        bottomBar = {
            if (!detail) {
                NavigationBar(containerColor = White, contentColor = Forest) {
                    GardenTab.entries.forEach { entry ->
                        NavigationBarItem(
                            selected = tab == entry,
                            onClick = { tab = entry },
                            icon = { GardenIcon(entry.icon, Modifier.size(23.dp)) },
                            label = { Text(stringResource(entry.label), maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
            key(tab, adding, openSlot) {
                Column(
                    Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(15.dp),
                ) {
                    if (active != null) {
                        val remaining = ((active.plannedEnd - now + 999) / 1000).coerceAtLeast(0)
                        Panel {
                            Text(stringResource(R.string.demo_watering, wateringPlantName(active)),
                                style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.seconds_left, remaining), color = Muted)
                            OutlinedButton(repository::stopWatering, Modifier.fillMaxWidth(), shape = FieldShape) {
                                Text(stringResource(R.string.stop_watering))
                            }
                        }
                    }
                    when {
                        adding -> AddPlantScreen(garden, repository) { slot ->
                            adding = false
                            openSlot = slot
                        }
                        openPlant != null -> PlantControl(openPlant, active, repository) {
                            if (selectedSlot == openPlant.slot) selectedSlot = null
                            closeDetail()
                        }
                        tab == GardenTab.PLANTS -> PlantsHome(garden, { adding = true }, { openSlot = it })
                        tab == GardenTab.DASHBOARD -> Dashboard(garden, selectedSlot) { selectedSlot = it }
                        tab == GardenTab.HISTORY -> History(garden, now, repository::clearWateringHistory)
                        else -> AppSettings(account, garden, repository, language, onLanguageChange) { openSlot = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlantsHome(garden: Garden, onAdd: () -> Unit, onPlant: (Int) -> Unit) {
    PageTitle(
        stringResource(R.string.my_plants),
        stringResource(R.string.channels_used, garden.plants.size, CONTROLLER_SLOTS),
    )
    Image(
        painterResource(R.drawable.welcome_plants), stringResource(R.string.plants_image),
        Modifier.fillMaxWidth().height(153.dp).clip(CardShape), contentScale = ContentScale.Crop,
        alignment = Alignment.Center,
    )
    if (garden.plants.isEmpty()) {
        Panel { Text(stringResource(R.string.first_plant_hint)) }
    }
    garden.plants.forEach { plant ->
        Surface(onClick = { onPlant(plant.slot) }, color = White, shape = CardShape,
            modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(color = SoftGreen, shape = FieldShape) {
                    GardenIcon(Glyph.PLANT, Modifier.size(44.dp).padding(11.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(plant.name, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(plant.mode.label), style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
                val moisture = plant.readings.lastOrNull()?.moisture
                Text(moisture?.let { "$it%" } ?: "—", style = MaterialTheme.typography.titleLarge, color = Forest)
            }
        }
    }
    if (garden.plants.size < CONTROLLER_SLOTS) MainButton(stringResource(R.string.add_plant), onAdd)
    else Text(stringResource(R.string.all_channels_used), color = Muted)
}

@Composable
private fun Dashboard(garden: Garden, selectedSlot: Int?, onSelect: (Int) -> Unit) {
    PageTitle(stringResource(R.string.sensor_readings))
    val environment = garden.environment
    if (environment != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Metric(stringResource(R.string.temperature),
                stringResource(R.string.temperature_value, environment.temperature), Modifier.weight(1f))
            Metric(stringResource(R.string.air_humidity), "${environment.humidity}%", Modifier.weight(1f))
        }
        val recordedAt = dateFormatter("d MMM, HH:mm").format(Date(environment.time))
        Text(stringResource(R.string.readings_time, recordedAt), color = Muted,
            style = MaterialTheme.typography.bodyMedium)
    }
    if (garden.plants.isEmpty()) {
        Panel { Text(stringResource(R.string.sensor_needs_plant)) }
        return
    }
    val plant = garden.plants.find { it.slot == selectedSlot } ?: garden.plants.first()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        garden.plants.forEach {
            FilterChip(selected = it.slot == plant.slot, onClick = { onSelect(it.slot) },
                label = { Text(it.name) })
        }
    }
    Panel {
        Text(stringResource(R.string.soil_moisture), style = MaterialTheme.typography.titleLarge)
        val readings = plant.readings
        if (readings.isEmpty()) {
            Text(stringResource(R.string.no_readings), color = Muted)
        } else {
            Text("${readings.last().moisture}%", style = MaterialTheme.typography.headlineMedium, color = Forest)
            MoistureChart(readings)
            val date = dateFormatter("d MMM")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(date.format(Date(readings.first().time)), color = Muted)
                if (readings.size > 1) Text(date.format(Date(readings.last().time)), color = Muted)
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier) {
    Surface(modifier, color = SoftGreen, shape = CardShape) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Muted)
            Text(value, style = MaterialTheme.typography.titleLarge, color = Forest)
        }
    }
}

@Composable
private fun MoistureChart(readings: List<Reading>) {
    val date = dateFormatter("d MMM")
    val description = readings.joinToString(", ") {
        "${date.format(Date(it.time))}: ${it.moisture}%"
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.height(130.dp), verticalArrangement = Arrangement.SpaceBetween) {
            listOf("100%", "50%", "0%").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
        Canvas(Modifier.weight(1f).height(119.dp).semantics { contentDescription = description }) {
            val inset = 4.dp.toPx()
            val end = size.width - inset
            val width = end - inset
            val lineWidth = 2.dp.toPx()
            for (step in 0..4) {
                val y = size.height * step / 4
                drawLine(Line, Offset(inset, y), Offset(end, y), 1.dp.toPx())
            }
            val range = (readings.last().time - readings.first().time).coerceAtLeast(1L)
            val points = readings.map { reading ->
                val x = if (readings.size == 1) size.width / 2 else
                    inset + width * (reading.time - readings.first().time).toFloat() / range
                Offset(x, size.height * (1 - reading.moisture / 100f))
            }
            val shade = Path().apply {
                moveTo(points.first().x, size.height)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, size.height)
                close()
            }
            drawPath(shade, Brush.verticalGradient(listOf(Forest.copy(alpha = .24f), Color.Transparent)))
            points.zipWithNext().forEach { (a, b) -> drawLine(Forest, a, b, lineWidth, StrokeCap.Round) }
            points.forEach { drawCircle(Forest, 3.dp.toPx(), it) }
        }
    }
}

@Composable
private fun History(garden: Garden, now: Long, onClearHistory: () -> Unit) {
    var plantId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    PageTitle(stringResource(R.string.watering_history))
    if (garden.events.isEmpty()) {
        Panel { Text(stringResource(R.string.no_watering_history)) }
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(plantId == null, { plantId = null }, label = { Text(stringResource(R.string.all_plants)) })
        for (plant in garden.plants) {
            FilterChip(plantId == plant.id, { plantId = plant.id }, label = { Text(plant.name) })
        }
    }
    if (garden.events.any { !it.isRunning(now) }) {
        OutlinedButton({ confirmClear = true }, Modifier.fillMaxWidth(), shape = FieldShape) {
            Text(stringResource(R.string.clear_history), color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirmClear) {
        ConfirmDeletion(
            title = stringResource(R.string.clear_history_title),
            details = stringResource(R.string.clear_history_body),
            warning = if (garden.activeWatering(now) != null) stringResource(R.string.clear_history_running_hint)
                else null,
            action = stringResource(R.string.clear),
            onDismiss = { confirmClear = false },
            onConfirm = {
                onClearHistory()
                confirmClear = false
            },
        )
    }
    val events = garden.events.filter { plantId == null || it.plantId == plantId }
    if (events.isEmpty()) Panel { Text(stringResource(R.string.no_plant_history)) }
    val date = dateFormatter("d MMM yyyy, HH:mm")
    events.forEach { event ->
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(wateringPlantName(event), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium)
                Text(stringResource(event.status(now)), color = Forest, style = MaterialTheme.typography.labelMedium)
            }
            Text(date.format(Date(event.startedAt)), color = Muted)
            Text(stringResource(R.string.watering_duration_record,
                stringResource(event.reason.label), event.elapsed(now)), color = Muted)
        }
    }
}

@Composable
private fun wateringPlantName(event: Watering) =
    event.plantName.ifBlank { stringResource(R.string.channel_number, event.slot) }

@Composable
private fun AppSettings(
    account: Account,
    garden: Garden,
    repository: IrrigationRepository,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onPlant: (Int) -> Unit,
) {
    PageTitle(stringResource(R.string.settings))
    Panel {
        Text(stringResource(R.string.language), style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { option ->
                FilterChip(option == language, { onLanguageChange(option) }, label = { Text(option.label) })
            }
        }
    }
    Panel {
        Text(stringResource(R.string.account), style = MaterialTheme.typography.titleLarge)
        Text(if (account.isGuest) stringResource(R.string.guest) else account.name)
        if (!account.isGuest) Text(account.email, color = Muted)
    }
    Panel {
        Text(stringResource(R.string.manage_watering), style = MaterialTheme.typography.titleLarge)
        if (garden.plants.isEmpty()) Text(stringResource(R.string.add_plant_first), color = Muted)
        garden.plants.forEach { plant ->
            OutlinedButton({ onPlant(plant.slot) }, Modifier.fillMaxWidth(), shape = FieldShape) {
                Text(plant.name)
            }
        }
    }
    OutlinedButton(repository::signOut, Modifier.fillMaxWidth(), shape = FieldShape) {
        Text(stringResource(R.string.sign_out))
    }
}
