package com.soundpad.studio.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Ícone com caixa quadrada fixa e ContentScale.Fit: nunca amassa, corta ou deforma. */
@Composable
fun Ico(@DrawableRes res: Int, size: Dp = 24.dp, modifier: Modifier = Modifier, alpha: Float = 1f, description: String? = null) {
    Image(
        painterResource(res), description, modifier.size(size),
        alignment = Alignment.Center, contentScale = ContentScale.Fit, alpha = alpha
    )
}

/** Botão de ícone circular (alvo de toque de 44 dp, ícone centralizado de 24 dp). */
@Composable
fun IconTap(
    @DrawableRes res: Int, description: String?, onClick: () -> Unit,
    modifier: Modifier = Modifier, highlight: Color? = null, iconSize: Dp = 24.dp, box: Dp = 44.dp
) {
    Box(
        modifier.size(box).clip(CircleShape)
            .background(highlight?.copy(alpha = 0.22f) ?: Color.White.copy(alpha = 0.06f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Ico(res, iconSize, description = description) }
}
