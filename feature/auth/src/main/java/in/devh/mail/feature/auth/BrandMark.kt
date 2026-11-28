package `in`.devh.mail.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The Devmail envelope mark on a rounded tile. */
@Composable
fun BrandTile(size: Dp, modifier: Modifier = Modifier, tile: Color, mark: Color) {
    Box(
        modifier = modifier.size(size).background(tile, RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(R.drawable.ic_signin_mark),
            contentDescription = null,
            tint = mark,
            modifier = Modifier.size(size * 0.8f)
        )
    }
}
