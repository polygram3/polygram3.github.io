package com.safarsaathi.rides.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.safarsaathi.rides.R

@Composable
fun PrimaryAction(
    text: String,
    enabled: Boolean = true,
    containerColor: Color? = null,
    minHeight: Dp = 56.dp,
    cornerRadius: Dp = 16.dp,
    labelStyle: TextStyle? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
        shape = RoundedCornerShape(cornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor ?: MaterialTheme.colorScheme.primary,
            contentColor = if (containerColor == null) MaterialTheme.colorScheme.onPrimary else Color.White,
        ),
    ) {
        if (trailingContent == null) {
            Text(text, style = labelStyle ?: MaterialTheme.typography.labelLarge)
        } else {
            Box(Modifier.fillMaxWidth()) {
                Text(
                    text,
                    style = labelStyle ?: MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.Center),
                )
                Box(Modifier.align(Alignment.CenterEnd)) { trailingContent() }
            }
        }
    }
}

@Composable
fun InlineNotice(text: String, error: Boolean = false) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val background = if (error) MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
        else MaterialTheme.colorScheme.secondary
    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(background).padding(16.dp),
    )
}

@Composable
fun PageHeading(title: String, onBack: (() -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onBack != null) TextButton(onClick = onBack) {
            Text("← ${stringResource(R.string.back)}")
        }
        Text(title, style = MaterialTheme.typography.headlineMedium)
    }
}
