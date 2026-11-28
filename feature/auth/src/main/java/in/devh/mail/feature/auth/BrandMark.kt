package `in`.devh.mail.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp

/** The Devmail app icon, shown on the onboarding and sign-in screens. */
@Composable
fun BrandTile(size: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.brand_icon),
        contentDescription = "Devmail",
        modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.22f))
    )
}
