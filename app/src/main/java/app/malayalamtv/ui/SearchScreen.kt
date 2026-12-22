package app.malayalamtv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.malayalamtv.Channel
import app.malayalamtv.GROUP_ALL
import app.malayalamtv.LocalAppearance
import app.malayalamtv.channelKey
import app.malayalamtv.filterChannels

@Composable
fun SearchScreen(
    channels: List<Channel>,
    favorites: Set<String>,
    recent: List<String>,
    onToggleFavorite: (String) -> Unit,
    onHide: (Channel) -> Unit = {},
    onPlay: (Channel) -> Unit,
    favoritesFirst: Boolean = true,
    recentSearches: List<String> = emptyList(),
    historyOn: Boolean = true,
    logoStyle: Int = 0,
    twoLineNames: Boolean = false,
    onRememberSearch: (String) -> Unit = {},
    onClearSearches: () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    val results = remember(channels, query, favorites, recent, favoritesFirst) {
        if (query.isBlank()) {
            val recentChannels = recent.mapNotNull { url -> channels.firstOrNull { it.url == url } }
            val seen = recentChannels.map { it.url }.toSet()
            recentChannels + channels.filter { it.url in favorites && it.url !in seen }
        } else {
            val found = channels.filterChannels(GROUP_ALL, query, favorites, emptyList())
            if (favoritesFirst) found.sortedBy { if (it.url in favorites) 0 else 1 } else found
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = "Search",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search channels") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            shape = RoundedCornerShape(18.dp),
        )
        if (query.isBlank() && historyOn && recentSearches.isNotEmpty()) {
            Text(
                text = "Recent searches",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                recentSearches.forEach { word ->
                    SearchChip(text = word, onClick = { query = word })
                }
                SearchChip(text = "Clear", onClick = onClearSearches)
            }
        }
        if (results.isNotEmpty()) {
            Text(
                text = when {
                    query.isNotBlank() -> "${results.size} channels"
                    recent.isNotEmpty() && results.any { it.url in recent } -> "Recent and favorites"
                    else -> "Favorites"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
            )
        }
        if (results.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (query.isBlank()) "Search for a channel by name." else "No channels match your search.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // The index keeps keys unique when the same channel appears more than once.
                itemsIndexed(results, key = { index, ch -> channelKey(ch) + "#" + index }) { _, channel ->
                    ChannelRow(
                        channel = channel,
                        favorite = channel.url in favorites,
                        logoStyle = logoStyle,
                        twoLineNames = twoLineNames,
                        onPlay = {
                            if (query.isNotBlank()) onRememberSearch(query)
                            onPlay(channel)
                        },
                        onToggleFavorite = { onToggleFavorite(channel.url) },
                        onHide = { onHide(channel) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchChip(text: String, onClick: () -> Unit) {
    val accent = LocalAppearance.current.accent
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}
