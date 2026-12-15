package com.example.simats.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.simats.ui.theme.CardBorder
import com.example.simats.ui.theme.PrimaryBlue

@Composable
fun TopBackBar(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    showBell: Boolean = true,
    onBellClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(1.dp, CardBorder),
            shadowElevation = 2.dp,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable { onNavigateBack() },
        ) {
            Box(contentAlignment = Alignment.Center) {
                ArrowLeftIcon(
                    modifier = Modifier.size(16.dp),
                    color = PrimaryBlue,
                )
            }
        }

        if (showBell) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                border = BorderStroke(1.dp, CardBorder),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .let { base ->
                        if (onBellClick != null) base.clickable { onBellClick() } else base
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BellIcon(
                        modifier = Modifier.size(18.dp),
                        color = PrimaryBlue,
                    )
                }
            }
        }
    }
}
