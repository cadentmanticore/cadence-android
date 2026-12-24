// FILE: app/src/main/kotlin/com/cadentelite/cadence/core/designsystem/GlassComponents.kt
// PURPOSE: Provides reusable lightweight glass cards and dedicated rich glass chrome surfaces, plus buttons, artwork frames, loading indicators and empty states.
package com.cadentelite.cadence.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.data.local.datastore.GlassIntensity

@Composable
fun GlassContainer(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(CadenceRadii.Xl),
    contentPadding: Dp = CadenceSpacing.Lg,
    intensity: GlassIntensity? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val settings = LocalCadenceSettings.current
    val dark = LocalCadenceIsDarkTheme.current
    Box(
        modifier = modifier
            .then(
                glassSurface(
                    settings = settings.glass,
                    dark = dark,
                    shape = shape,
                    intensity = intensity ?: settings.glass.intensity
                )
            )
            .clip(shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassChromeContainer(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(CadenceRadii.Xl),
    contentPadding: Dp = CadenceSpacing.Sm,
    intensity: GlassIntensity? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val settings = LocalCadenceSettings.current
    val dark = LocalCadenceIsDarkTheme.current
    Box(
        modifier = modifier
            .then(
                glassChromeSurface(
                    settings = settings.glass,
                    dark = dark,
                    shape = shape,
                    intensity = intensity ?: settings.glass.intensity
                )
            )
            .clip(shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(CadenceRadii.Xl),
    contentPadding: Dp = CadenceSpacing.Lg,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val settings = LocalCadenceSettings.current
    val dark = LocalCadenceIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .then(
                glassSurface(
                    settings = settings.glass,
                    dark = dark,
                    shape = shape
                )
            )
            .clip(shape)
            .then(clickModifier)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    shape: Shape = RoundedCornerShape(CadenceRadii.Lg),
    onClick: () -> Unit
) {
    val settings = LocalCadenceSettings.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) {
            CadencePressMotion.PressedScale
        } else {
            CadencePressMotion.DefaultScale
        },
        animationSpec = CadenceMotion.tweenSpec(
            intensity = settings.animationIntensity,
            durationMillis = CadenceMotion.Fast
        ),
        label = "cadence_glass_button_scale"
    )
    val foreground = MaterialTheme.colorScheme.onSurface.copy(
        alpha = if (enabled) 1f else 0.38f
    )
    val backgroundColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        selected -> MaterialTheme.colorScheme.primary.copy(
            alpha = if (LocalCadenceIsDarkTheme.current) 0.24f else 0.12f
        )
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = CadenceSize.ControlLg)
            .clip(shape)
            .background(backgroundColor, shape)
            .border(
                BorderStroke(
                    width = 0.8.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    }
                ),
                shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(
                horizontal = CadenceSpacing.Lg,
                vertical = CadenceSpacing.Sm
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(CadenceSize.IconSm)
            )
            Spacer(Modifier.width(CadenceSpacing.Sm))
        }
        Text(
            text = text,
            color = foreground,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    size: Dp = CadenceSize.ControlLg,
    iconSize: Dp = CadenceSize.IconMd,
    onClick: () -> Unit
) {
    val settings = LocalCadenceSettings.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) {
            CadencePressMotion.PressedScale
        } else {
            CadencePressMotion.DefaultScale
        },
        animationSpec = CadenceMotion.tweenSpec(
            intensity = settings.animationIntensity,
            durationMillis = CadenceMotion.Fast
        ),
        label = "cadence_icon_button_scale"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)
                }
            )
            .border(
                width = 0.8.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface.copy(
                alpha = if (enabled) 1f else 0.38f
            ),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun GlassArtworkFrame(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(CadenceRadii.Lg),
    contentPadding: Dp = 2.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val settings = LocalCadenceSettings.current
    val dark = LocalCadenceIsDarkTheme.current
    Box(
        modifier = modifier
            .then(
                glassSurface(
                    settings = settings.glass,
                    dark = dark,
                    shape = shape
                )
            )
            .clip(shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassNavigationSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(CadenceRadii.Xxl),
    contentPadding: Dp = CadenceSpacing.Xs,
    content: @Composable RowScope.() -> Unit
) {
    val settings = LocalCadenceSettings.current
    val dark = LocalCadenceIsDarkTheme.current
    Row(
        modifier = modifier
            .then(
                glassChromeSurface(
                    settings = settings.glass,
                    dark = dark,
                    shape = shape
                )
            )
            .clip(shape)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceAround,
        content = content
    )
}

@Composable
fun GlassLoadingIndicator(
    modifier: Modifier = Modifier,
    message: String? = null,
    indicatorSize: Dp = 28.dp
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CadenceSpacing.Sm)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(indicatorSize),
            strokeWidth = 2.5.dp,
            color = MaterialTheme.colorScheme.primary
        )
        if (!message.isNullOrBlank()) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun GlassEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = CadenceSpacing.Xxl,
                vertical = CadenceSpacing.Section
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CadenceSpacing.Md)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(Modifier.size(CadenceSpacing.Xs))
            action()
        }
    }
}

@Composable
fun GlassDisabledContent(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.then(
            if (enabled) {
                Modifier
            } else {
                Modifier.background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.22f)
                )
            }
        )
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides
                MaterialTheme.colorScheme.onSurface.copy(
                    alpha = if (enabled) 1f else 0.38f
                )
        ) {
            content()
        }
    }
}
