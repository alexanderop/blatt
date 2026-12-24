package io.github.alexanderop.blatt.core.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val colors = darkColorScheme(
    background = Color(0xFF0B0C0E), surface = Color(0xFF15171B),
    primary = Color(0xFFC8F031), onPrimary = Color(0xFF11140A),
    onSurface = Color(0xFFF4F5F7), onBackground = Color(0xFFF4F5F7),
    onSurfaceVariant = Color(0xFFA4ABB7), outlineVariant = Color(0xFF2B2F37),
    secondaryContainer = Color(0xFF272B31), onSecondaryContainer = Color(0xFFF4F5F7)
)

@Composable fun Panel(hero: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = if (hero) Color(0xFF20251A) else colors.surface) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable fun Heading(text: String) =
    Text(text, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)

@Composable fun Hint(text: String) =
    Text(text, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable fun Primary(text: String, enabled: Boolean = true, action: () -> Unit) {
    Button(action, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled,
        shape = RoundedCornerShape(16.dp)) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable fun Field(value: String, name: String, single: Boolean = true, change: (String) -> Unit) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), label = { Text(name) },
        singleLine = single, maxLines = if (single) 1 else 5, shape = RoundedCornerShape(14.dp))
}
