package com.example.irrigation_system

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.irrigation_system.ui.theme.Forest
import com.example.irrigation_system.ui.theme.Muted

@Composable
fun AddPlantScreen(garden: Garden, repository: IrrigationRepository, onAdded: (Int) -> Unit) {
    val slots = (1..CONTROLLER_SLOTS).filter { slot -> garden.plants.none { it.slot == slot } }
    var name by rememberSaveable { mutableStateOf("") }
    var species by rememberSaveable { mutableStateOf("") }
    var slot by rememberSaveable { mutableIntStateOf(slots.firstOrNull() ?: 0) }
    var error by rememberSaveable { mutableStateOf(false) }

    PageTitle(stringResource(R.string.add_plant), stringResource(R.string.choose_channel))
    if (slots.isEmpty()) {
        Panel { Text(stringResource(R.string.all_channels_used)) }
        return
    }
    Field(stringResource(R.string.plant_name), name, { name = it.take(100) }, placeholder = stringResource(R.string.plant_name_example))
    Field(stringResource(R.string.species_optional), species, { species = it.take(100) })
    Panel {
        Text(stringResource(R.string.channel), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            slots.forEach {
                FilterChip(it == slot, { slot = it }, label = { Text(stringResource(R.string.number_label, it)) })
            }
        }
    }
    if (error) Text(stringResource(R.string.plant_fields_required), color = MaterialTheme.colorScheme.error)
    MainButton(stringResource(R.string.save_plant), onClick = {
        if (repository.addPlant(slot, name, species)) onAdded(slot)
        else error = true
    })
}

private val SchedulesSaver = listSaver<List<Schedule>, String>(
    save = { schedules -> schedules.map { "${it.hour}:${it.minute}:${it.days.sorted().joinToString(",")}" } },
    restore = { saved ->
        saved.map { row ->
            val (hour, minute, days) = row.split(":")
            Schedule(hour.toInt(), minute.toInt(), days.split(",").map(String::toInt).toSet())
        }
    },
)

@Composable
fun PlantControl(plant: Plant, active: Watering?, repository: IrrigationRepository, onRemoved: () -> Unit) {
    var mode by rememberSaveable { mutableStateOf(plant.mode) }
    var threshold by rememberSaveable { mutableStateOf(plant.threshold.toString()) }
    var limit by rememberSaveable { mutableStateOf(plant.maxSeconds.toString()) }
    var schedules by rememberSaveable(stateSaver = SchedulesSaver) { mutableStateOf(plant.schedules) }
    var scheduleIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var showStart by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmRemoval by rememberSaveable { mutableStateOf(false) }
    val wateringThisPlant = active?.plantId == plant.id
    val weekdays = stringArrayResource(R.array.weekdays)

    PageTitle(plant.name, listOf(plant.species, stringResource(R.string.channel_number, plant.slot))
        .filter { it.isNotBlank() }.joinToString(" · "))
    Panel {
        Text(stringResource(R.string.manual_watering), style = MaterialTheme.typography.titleLarge)
        val reading = plant.readings.lastOrNull()
        Text(
            if (reading == null) stringResource(R.string.no_soil_moisture)
            else stringResource(R.string.soil_moisture_value, reading.moisture),
            color = Muted,
        )
        MainButton(stringResource(R.string.start_watering), { showStart = true }, enabled = active == null)
    }
    Panel {
        Text(stringResource(R.string.watering_settings), style = MaterialTheme.typography.titleLarge)
        Column {
            WateringMode.entries.forEach {
                FilterChip(mode == it, { mode = it }, label = { Text(stringResource(it.label)) })
            }
        }
        if (mode.usesMoisture) {
            NumberField(stringResource(R.string.moisture_threshold), threshold, { threshold = it })
        }
        NumberField(stringResource(R.string.maximum_duration), limit, { limit = it })

        if (mode.usesSchedule) {
            Text(stringResource(R.string.schedule), style = MaterialTheme.typography.titleMedium)
            if (schedules.isEmpty()) Text(stringResource(R.string.schedule_hint), color = Muted)
            schedules.forEachIndexed { index, schedule ->
                val days = schedule.days.sorted().joinToString(", ") { weekdays[it] }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${schedule.time} · $days", Modifier.weight(1f))
                    TextButton({ scheduleIndex = index }) { Text(stringResource(R.string.edit)) }
                }
            }
            OutlinedButton({ scheduleIndex = schedules.size }, Modifier.fillMaxWidth(), shape = FieldShape) {
                Text(stringResource(R.string.add_watering_time))
            }
        }
        MainButton(stringResource(R.string.save_settings), onClick = {
            val parsedLimit = limit.toIntOrNull()
            val parsedThreshold = threshold.toIntOrNull()
            val validation = when {
                parsedLimit == null || parsedLimit !in 1..MAX_WATERING_SECONDS ->
                    R.string.duration_range
                mode.usesMoisture && (parsedThreshold == null || parsedThreshold !in 0..100) ->
                    R.string.invalid_moisture
                mode.usesSchedule && schedules.isEmpty() -> R.string.schedule_required
                else -> null
            }
            message = validation ?: R.string.settings_saved
            if (validation == null && parsedLimit != null) {
                repository.savePlant(plant.copy(mode = mode, maxSeconds = parsedLimit,
                    threshold = if (mode.usesMoisture) parsedThreshold ?: plant.threshold else plant.threshold,
                    schedules = schedules))
            }
        })
        message?.let {
            val details = if (it == R.string.duration_range) stringResource(it, MAX_WATERING_SECONDS)
                else stringResource(it)
            Text(details, color = if (it == R.string.settings_saved) Forest else MaterialTheme.colorScheme.error)
        }
    }
    OutlinedButton(
        onClick = { confirmRemoval = true },
        modifier = Modifier.fillMaxWidth(),
        shape = FieldShape,
        enabled = !wateringThisPlant,
    ) {
        Text(
            stringResource(R.string.remove_plant),
            color = if (wateringThisPlant) Color.Unspecified else MaterialTheme.colorScheme.error,
        )
    }
    if (wateringThisPlant) {
        Text(stringResource(R.string.stop_before_removal), color = Muted)
    }
    if (confirmRemoval) {
        ConfirmDeletion(
            title = stringResource(R.string.remove_plant_title),
            details = stringResource(R.string.remove_plant_body, plant.name),
            action = stringResource(R.string.delete),
            onDismiss = { confirmRemoval = false },
            onConfirm = {
                confirmRemoval = false
                if (repository.removePlant(plant.id)) onRemoved()
            },
        )
    }

    scheduleIndex?.let { index ->
        val current = schedules.getOrNull(index)
        ScheduleDialog(
            current = current,
            onClose = { scheduleIndex = null },
            onSave = { schedule ->
                schedules = if (current == null) schedules + schedule else schedules.toMutableList().apply {
                    this[index] = schedule
                }
                scheduleIndex = null
            },
            onDelete = current?.let { {
                schedules = schedules.filterIndexed { row, _ -> row != index }
                scheduleIndex = null
            } },
        )
    }
    if (showStart) {
        StartWateringDialog(plant, { showStart = false }) { seconds ->
            if (!repository.startWatering(plant.slot, seconds)) {
                message = R.string.watering_in_progress
            }
            showStart = false
        }
    }
}

@Composable
private fun StartWateringDialog(plant: Plant, onClose: () -> Unit, onStart: (Int) -> Unit) {
    var duration by rememberSaveable { mutableStateOf(plant.maxSeconds.toString()) }
    var error by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.start_watering_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.start_watering_details, plant.name, plant.slot))
                NumberField(stringResource(R.string.duration_seconds), duration, { duration = it; error = false })
                if (error) Text(stringResource(R.string.duration_range, plant.maxSeconds),
                    color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton({
            val seconds = duration.toIntOrNull()
            if (seconds != null && seconds in 1..plant.maxSeconds) onStart(seconds) else error = true
        }) { Text(stringResource(R.string.start)) } },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ScheduleDialog(
    current: Schedule?,
    onClose: () -> Unit,
    onSave: (Schedule) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var hour by rememberSaveable { mutableStateOf(current?.hour?.toString() ?: "9") }
    var minute by rememberSaveable { mutableStateOf(current?.minute?.toString() ?: "00") }
    var dayMask by rememberSaveable { mutableIntStateOf(current?.days?.sumOf { 1 shl it } ?: 0) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    val weekdays = stringArrayResource(R.array.weekdays)

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.watering_time)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(stringResource(R.string.hours), hour, { hour = it }, Modifier.weight(1f), maxLength = 2)
                    NumberField(stringResource(R.string.minutes), minute, { minute = it }, Modifier.weight(1f), maxLength = 2)
                }
                weekdays.toList().chunked(4).forEachIndexed { row, days ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        days.forEachIndexed { column, day ->
                            val mask = 1 shl (row * 4 + column)
                            FilterChip((dayMask and mask) != 0, { dayMask = dayMask xor mask },
                                label = { Text(day) })
                        }
                    }
                }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton({
                val h = hour.toIntOrNull()
                val m = minute.toIntOrNull()
                when {
                    h == null || m == null || h !in 0..23 || m !in 0..59 ->
                        error = R.string.invalid_schedule_time
                    dayMask == 0 -> error = R.string.choose_days
                    else -> onSave(Schedule(h, m, weekdays.indices.filter {
                        (dayMask and (1 shl it)) != 0
                    }.toSet()))
                }
            }) { Text(stringResource(R.string.done)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onDelete) { Text(stringResource(R.string.delete)) }
                TextButton(onClose) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    maxLength: Int = 3,
) {
    Field(label, value, { onChange(it.filter { digit -> digit in '0'..'9' }.take(maxLength)) },
        modifier, keyboard = KeyboardOptions(keyboardType = KeyboardType.Number))
}
