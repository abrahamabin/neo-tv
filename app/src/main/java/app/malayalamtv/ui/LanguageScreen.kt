package app.malayalamtv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.malayalamtv.LANGUAGES
import app.malayalamtv.LanguageOption
import app.malayalamtv.LocalAppearance
import kotlinx.coroutines.delay

/** First open after installation: the viewer picks one or more languages for the channel list. */
@Composable
fun LanguageScreen(
    currentNames: List<String>,
    onDone: (List<LanguageOption>) -> Unit,
) {
    val accent = LocalAppearance.current.accent
    val first = remember { FocusRequester() }
    var picked by remember { mutableStateOf(currentNames.filter { name -> LANGUAGES.any { it.name == name } }) }
    LaunchedEffect(Unit) {
        delay(250)
        runCatching { first.requestFocus() }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Neo", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Text("TV", color = accent, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Choose your languages",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Select one or more. The first language you select is the main list. The next ones are added after it. You can change this later in Settings → Playlists.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                itemsIndexed(LANGUAGES, key = { _, item -> item.name }) { index, option ->
                    val order = picked.indexOf(option.name)
                    LanguageRow(
                        name = option.name,
                        order = if (order >= 0) order + 1 else 0,
                        onClick = {
                            picked = if (order >= 0) picked - option.name else picked + option.name
                        },
                        modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                    )
                }
            }
            Button(
                onClick = {
                    val options = picked.mapNotNull { name -> LANGUAGES.firstOrNull { it.name == name } }
                    if (options.isNotEmpty()) onDone(options)
                },
                enabled = picked.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(bottom = 8.dp),
            ) {
                Text(if (picked.size > 1) "Continue with ${picked.size} languages" else "Continue", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LanguageRow(
    name: String,
    order: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = order > 0
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val accent = LocalAppearance.current.accent
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = when {
            focused -> accent.copy(alpha = 0.24f)
            selected -> accent.copy(alpha = 0.14f)
            else -> Color.White.copy(alpha = 0.06f)
        },
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = when {
                focused -> accent
                selected -> accent.copy(alpha = 0.7f)
                else -> Color.White.copy(alpha = 0.12f)
            },
        ),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = if (order > 1) " $order" else " Main",
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
