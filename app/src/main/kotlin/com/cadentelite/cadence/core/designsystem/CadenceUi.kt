package com.cadentelite.cadence.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

@Composable
fun CadenceAtmosphere(modifier: Modifier = Modifier) {
    val dark = LocalCadenceIsDarkTheme.current
    Canvas(modifier.fillMaxSize()) {
        val base = if (dark) Color(0xFF050608) else Color(0xFFE7E9EF)
        drawRect(base)
        if (!dark) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.96f), Color(0xFFD9DCE4).copy(alpha = 0.2f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.12f, size.height * 0.24f),
                    radius = size.maxDimension * 0.86f
                )
            )
        } else {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF252A34).copy(alpha = 0.54f), Color(0xFF090A0D), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.9f, size.height * 0.08f),
                    radius = size.maxDimension * 0.95f
                )
            )
        }
        val center = androidx.compose.ui.geometry.Offset(size.width * 0.89f, size.height * 0.075f)
        val radius = size.minDimension * 0.42f
        val disc = if (dark) Color.Black else Color(0xFF090A0E)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(disc, Color(0xFF242832), Color(0xFF59606C).copy(alpha = 0.36f), Color.Transparent),
                center = center,
                radius = radius * 1.28f
            ),
            radius = radius * 1.28f,
            center = center
        )
        for (i in 0..3) {
            drawCircle(
                color = (if (dark) Color.White else Color(0xFF9EA4AF)).copy(alpha = if (dark) 0.065f else 0.24f - i * 0.035f),
                radius = radius * (0.92f + i * 0.16f),
                center = center.copy(x = center.x - i * 3f, y = center.y + i * 5f),
                style = Stroke(width = (1.2f + i * 0.4f).dp.toPx())
            )
        }
        drawCircle(
            brush = Brush.linearGradient(listOf(Color.White.copy(alpha = if (dark) 0.10f else 0.62f), Color.Transparent)),
            radius = radius * 0.63f,
            center = center.copy(x = center.x - radius * 0.12f, y = center.y - radius * 0.2f)
        )
    }
}

@Composable
fun CadencePageHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = CadenceSpacing.Screen, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            GlassIconButton(icon = Icons.Outlined.ArrowBack, contentDescription = "Back", size = 42.dp) { onBack() }
            Spacer(Modifier.width(10.dp))
        } else {
            CadenceMark(size = 42.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun CadenceSectionHeading(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = CadenceSpacing.Screen, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (action != null && onAction != null) {
            Row(Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(action, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun CadenceArtwork(
    uri: String?,
    modifier: Modifier = Modifier,
    description: String = "Album artwork",
    radius: Int = 18
) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(radius.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (!uri.isNullOrBlank()) {
            AsyncImage(model = uri, contentDescription = description, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        } else {
            Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
fun CadenceMetaLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier = modifier, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold, letterSpacing = 1.15.sp)
}

@Composable
fun CadenceOutlinePill(text: String, selected: Boolean = false, modifier: Modifier = Modifier) {
    val shape = CircleShape
    Box(
        modifier = modifier.clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface.copy(alpha = 0.42f), shape)
            .border(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.48f), shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun CadenceFeaturePanel(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    action: (@Composable () -> Unit)? = null,
    content: (@Composable () -> Unit)? = null
) {
    GlassCard(modifier = modifier.fillMaxWidth(), contentPadding = 18.dp) {
        if (eyebrow != null) CadenceMetaLabel(eyebrow)
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (content != null) content()
        if (action != null) action()
    }
}
