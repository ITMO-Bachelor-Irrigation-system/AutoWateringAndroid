package com.example.irrigation_system

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import com.example.irrigation_system.ui.theme.Forest
import com.example.irrigation_system.ui.theme.White
import java.text.SimpleDateFormat

val CardShape = RoundedCornerShape(22.dp)
val FieldShape = RoundedCornerShape(12.dp)

enum class Glyph { PLANT, CHART, HISTORY, SETTINGS, DROP, MAIL, KEY, BACK, PLUS }

@Composable
fun GardenIcon(glyph: Glyph, modifier: Modifier, tint: Color = Forest) {
    Canvas(modifier) {
        val path = Path()
        val stroke = Stroke(width = 1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(size.width / 24, size.height / 24, pivot = Offset.Zero) {
            when (glyph) {
                Glyph.PLANT -> {
                    path.moveTo(12f, 21f)
                    path.cubicTo(12f, 16f, 11f, 10f, 6f, 7f)
                    path.moveTo(12f, 16f)
                    path.cubicTo(4f, 16f, 3f, 10f, 3f, 5f)
                    path.cubicTo(9f, 5f, 13f, 9f, 12f, 16f)
                    path.cubicTo(12f, 8f, 16f, 4f, 21f, 3f)
                    path.cubicTo(21f, 10f, 17f, 14f, 12f, 14f)
                    path.moveTo(8f, 21f)
                    path.lineTo(16f, 21f)
                }
                Glyph.CHART -> {
                    path.moveTo(4f, 4f)
                    path.lineTo(4f, 20f)
                    path.lineTo(21f, 20f)
                    path.moveTo(8f, 15f)
                    path.lineTo(12f, 10f)
                    path.lineTo(16f, 13f)
                    path.lineTo(21f, 6f)
                }
                Glyph.HISTORY -> {
                    drawCircle(tint, 8.5f, Offset(12f, 12f), style = stroke)
                    path.moveTo(12f, 7f)
                    path.lineTo(12f, 12f)
                    path.lineTo(15.5f, 14f)
                }
                Glyph.SETTINGS -> {
                    path.moveTo(4f, 6f)
                    path.lineTo(20f, 6f)
                    path.moveTo(4f, 12f)
                    path.lineTo(20f, 12f)
                    path.moveTo(4f, 18f)
                    path.lineTo(20f, 18f)
                    drawCircle(tint, 2f, Offset(9f, 6f))
                    drawCircle(tint, 2f, Offset(15f, 12f))
                    drawCircle(tint, 2f, Offset(9f, 18f))
                }
                Glyph.DROP -> {
                    path.moveTo(12f, 3f)
                    path.cubicTo(9f, 8f, 5.5f, 11f, 5.5f, 15f)
                    path.cubicTo(5.5f, 23f, 18.5f, 23f, 18.5f, 15f)
                    path.cubicTo(18.5f, 11f, 15f, 8f, 12f, 3f)
                }
                Glyph.MAIL -> {
                    path.moveTo(3f, 6f)
                    path.lineTo(21f, 6f)
                    path.lineTo(21f, 19f)
                    path.lineTo(3f, 19f)
                    path.close()
                    path.moveTo(3f, 7f)
                    path.lineTo(12f, 13f)
                    path.lineTo(21f, 7f)
                }
                Glyph.KEY -> {
                    drawCircle(tint, 4.5f, Offset(15.5f, 8.5f), style = stroke)
                    path.moveTo(12f, 12f)
                    path.lineTo(4f, 20f)
                    path.moveTo(6f, 18f)
                    path.lineTo(8.5f, 20f)
                }
                Glyph.BACK -> {
                    path.moveTo(19f, 12f)
                    path.lineTo(5f, 12f)
                    path.moveTo(11f, 6f)
                    path.lineTo(5f, 12f)
                    path.lineTo(11f, 18f)
                }
                Glyph.PLUS -> {
                    path.moveTo(12f, 5f)
                    path.lineTo(12f, 19f)
                    path.moveTo(5f, 12f)
                    path.lineTo(19f, 12f)
                }
            }
            drawPath(path, tint, style = stroke)
        }
    }
}

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    placeholder: String? = null,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    transform: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val language = LocalConfiguration.current.locales[0].language
    val keyboardOptions = if (keyboard.keyboardType == KeyboardType.Unspecified ||
        keyboard.keyboardType == KeyboardType.Text
    ) {
        val languages = if (language == "en") "en,ru" else "ru,en"
        keyboard.copy(hintLocales = LocaleList(languages))
    } else {
        keyboard
    }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        modifier = modifier,
        shape = FieldShape,
        singleLine = true,
        visualTransformation = transform,
        keyboardOptions = keyboardOptions,
        trailingIcon = trailing,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = White,
            focusedContainerColor = White,
        ),
    )
}

@Composable
fun MainButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        shape = FieldShape,
    ) {
        Text(text)
    }
}

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = CardShape, color = White, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

@Composable
fun PageTitle(title: String, info: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        if (info != null) {
            Text(info, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ConfirmDeletion(
    title: String,
    details: String,
    action: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    warning: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(listOfNotNull(details, warning).joinToString("\n\n")) },
        confirmButton = {
            TextButton(onConfirm) { Text(action, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
fun dateFormatter(pattern: String): SimpleDateFormat {
    val locale = LocalConfiguration.current.locales[0]
    return remember(pattern, locale) { SimpleDateFormat(pattern, locale) }
}
