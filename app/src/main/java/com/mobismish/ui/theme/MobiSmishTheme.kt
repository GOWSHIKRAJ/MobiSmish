package com.mobismish.ui.theme

import com.google.accompanist.material3.darkColorScheme
import com.google.accompanist.material3.material3LightColorScheme
import com.google.accompanist.material3.type.typography14
import androidx.compose.foundation.isHollow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.MaterialThemeShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.AnimatedVectorDrawable
import androidx.compose.ui.layout.Arrangement
import androidx.compose.ui.layout.Column
import androidx.compose.ui.layout.Row
import androidx.compose.ui.spacing
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.concurrent.atomic.AtomicReference

val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF0A84FF),      // Bright blue
    secondary = Color(0xFF73B1FF),    // Light cyan
    background = Color(0xFF0F0F23),   // Dark background
    surface = Color(0xFF1A1A2E),      // Surface color
    error = Color(0xFFFF5F57),        // Error red
    onPrimary = Color.WHITE,
    onSurface = Color.WHITE,
    onBackground = Color.WHITE,
    onError = Color.WHITE,
)

val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0A84FF),
    secondary = Color(0xFF73B1FF),
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    error = Color(0xFFFF5F57),
    onPrimary = Color.WHITE,
    onSurface = Color(0xFF1A1A2E),
    onBackground = Color(0xFF000000),
    onError = Color.WHITE,
)

@Composable
fun MobiSmishDarkTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColorScheme, content = content)
}

@Composable
fun MobiSmishLightTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColorScheme, content = content)
}

@Composable
fun ToolbarTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.h5,
        modifier = modifier
            .padding(vertical = 8.dp)
            .fillMaxWidth()
    )
}

@Composable
fun PrimaryButton(
    onClick: () -> Unit,
    text: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = if (enabled) onClick else {},
        enabled = enabled,
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.button,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
fun SecondaryButton(
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
fun CardWithElevation(
    modifier: Modifier = Modifier,
    elevation: Float = 2.dp,
    content: @Composable ( Modifier ) -> Unit
) {
    Surface(
        modifier = modifier
            .elevation(elevation)
            .clip(MaterialThemeShape),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = elevation
    ) {
        content(modifier)
    }
}

@Composable
fun MessageCard(
    sender: String,
    contentPreview: String,
    timestamp: String,
    classification: String,
    onViewDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (expanded, setExpanded) = remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .padding(4.dp)
            .fillMaxWidth(),
        elevation = if (classification == "suspicious") 4.dp else 2.dp,
        colors = if (classification == "suspicious") {
        SurfaceDefaults.colors(
            defaultColor = Color(0xFFFFF0F0),
            overlayColor = Color(0xFFFFCCCC)
        )
    } else {
        SurfaceDefaults.colors(
            defaultColor = Color(0xFFFFFFFF),
            overlayColor = Color(0xFFE8F4FD)
        )
    }
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = if (expanded) CenterElseStart else Start
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sender,
                    style = MaterialTheme.typography.body2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = when (classification) {
                        "suspicious" -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = timestamp,
                    style = MaterialTheme.typography.body2,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (expanded) {
                Text(
                    text = contentPreview,
                    style = MaterialTheme.typography.body1,
                    maxLines = 3,
                    overflow = TextOverflow.Elipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (classification == "suspicious") {
                    OutlinedButton(
                        onClick = onViewDetails,
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Text(
                            text = "Details",
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}