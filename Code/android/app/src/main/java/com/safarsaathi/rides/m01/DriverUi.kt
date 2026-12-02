package com.safarsaathi.rides.m01

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.safarsaathi.rides.R
import com.safarsaathi.rides.ui.theme.Border
import com.safarsaathi.rides.ui.theme.Ink
import com.safarsaathi.rides.ui.theme.SoftTeal
import com.safarsaathi.rides.ui.theme.Teal

internal val DriverMuted = Color(0xFF586C68)
internal val DriverCardShape = RoundedCornerShape(20.dp)

@Composable
internal fun DriverHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.back), tint = Ink,
                modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(title, color = Ink, style = MaterialTheme.typography.titleLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun DriverSectionTitle(title: String) {
    Text(title, color = Teal, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
}

@Composable
internal fun DriverSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.border(1.dp, Border, DriverCardShape)
        .background(Color.White, DriverCardShape).padding(16.dp)) { content() }
}

@Composable
internal fun DriverStatusLine(@DrawableRes icon: Int, label: String, value: String,
    onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp)
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).background(SoftTeal, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = Teal,
                modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(label, color = DriverMuted, modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium)
        Text(value, color = Ink, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onClick != null) {
            Spacer(Modifier.width(4.dp))
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null,
                tint = Teal, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun DriverDivider() {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(Border))
}

@Composable
internal fun DriverQuickAction(@DrawableRes icon: Int, title: String, modifier: Modifier = Modifier,
    onClick: () -> Unit) {
    Row(modifier.heightIn(min = 70.dp).border(1.dp, Border, RoundedCornerShape(15.dp))
        .background(Color.White, RoundedCornerShape(15.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(painterResource(icon), contentDescription = null, tint = Teal,
            modifier = Modifier.size(25.dp))
        Text(title, modifier = Modifier.weight(1f), color = Ink,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 2)
    }
}

@Composable
internal fun DriverInfoRow(@DrawableRes icon: Int, title: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).background(SoftTeal, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = Teal,
                modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = Ink, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(detail, color = DriverMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
