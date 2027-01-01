package app.malayalamtv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.malayalamtv.CardBg
import app.malayalamtv.Channel
import app.malayalamtv.GROUP_ALL
import app.malayalamtv.GROUP_FAVORITES
import app.malayalamtv.GROUP_RECENT
import android.content.pm.PackageManager
import app.malayalamtv.LocalAppearance
import app.malayalamtv.channelKey
import app.malayalamtv.filterChannels
import app.malayalamtv.groups
import app.malayalamtv.numberChannels
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

private data class Category(val name: String, val count: Int, val icon: ImageVector)

private val GENRES = listOf("All", "Action", "Comedy", "Drama", "Horror", "Thriller", "Western", "Romance")

/** True when a channel name matches the picked movie genre. */
private fun matchesGenre(name: String, genre: String): Boolean {
    if (genre == "All") return true
    val n = name.lowercase()
    return when (genre) {
        "Action" -> n.contains("action")
        "Comedy" -> n.contains("comedy")
        "Drama" -> n.contains("drama")
        "Horror" -> n.contains("horror")
        "Thriller" -> n.contains("thriller")
        "Western" -> n.contains("western")
        "Romance" -> n.contains("romance") || n.contains("romantic")
        else -> true
    }
}

@Composable
private fun GenreChips(selected: String, onSelect: (String) -> Unit) {
    val accent = LocalAppearance.current.accent
    LazyRow(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(GENRES) { genre ->
            val active = genre == selected
            Surface(
                onClick = { onSelect(genre) },
                shape = RoundedCornerShape(12.dp),
                color = if (active) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                border = BorderStroke(1.dp, if (active) accent else Color.White.copy(alpha = 0.12f)),
            ) {
                Text(
                    text = genre,
                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

private fun categoryIcon(group: String): ImageVector {
    val g = group.lowercase()
    return when {
        g.contains("sport") -> Icons.Rounded.SportsSoccer
        g.contains("news") -> Icons.Rounded.Newspaper
        g.contains("movie") || g.contains("cinema") -> Icons.Rounded.Movie
        g.contains("music") -> Icons.Rounded.MusicNote
        g.contains("kid") || g.contains("child") -> Icons.Rounded.ChildCare
        else -> Icons.Rounded.Category
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelListScreen(
    channels: List<Channel>,
    loading: Boolean,
    refreshing: Boolean,
    error: String?,
    query: String,
    onQueryChange: (String) -> Unit,
    group: String,
    onGroupChange: (String) -> Unit,
    favorites: Set<String>,
    recent: List<String>,
    onToggleFavorite: (String) -> Unit,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    languages: List<String> = emptyList(),
    onLanguagesChange: (List<String>) -> Unit = {},
    bigLogos: Boolean = false,
    logoStyle: Int = 0,
    twoLineNames: Boolean = false,
    showChannelNumbers: Boolean = true,
    showAllChannels: Boolean = true,
    showFavoritesGroup: Boolean = true,
    showRecentGroup: Boolean = true,
    groupCounts: Boolean = true,
    favoritesOnly: Boolean = false,
    favoritesSort: Int = 0,
    numberEveryGroup: Boolean = false,
    oneNumberForRepeats: Boolean = false,
    numberFavorites: Boolean = false,
    onHide: (Channel) -> Unit = {},
    onPlay: (Channel) -> Unit,
    listMeta: String = "",
) {
    val groupNames = remember(channels) { channels.groups() }
    val categories = remember(
        channels, favorites, recent, groupNames,
        showAllChannels, showFavoritesGroup, showRecentGroup, favoritesOnly,
    ) {
        buildList {
            if (favoritesOnly) {
                if (favorites.isNotEmpty()) add(Category(GROUP_FAVORITES, favorites.size, Icons.Rounded.Star))
            } else {
                if (showAllChannels) add(Category(GROUP_ALL, channels.size, Icons.Rounded.LiveTv))
                if (showFavoritesGroup && favorites.isNotEmpty()) add(Category(GROUP_FAVORITES, favorites.size, Icons.Rounded.Star))
                if (showRecentGroup && recent.isNotEmpty()) add(Category(GROUP_RECENT, recent.size, Icons.Rounded.History))
                groupNames.forEach { g ->
                    add(Category(g, channels.count { it.group.equals(g, ignoreCase = true) }, categoryIcon(g)))
                }
            }
        }
    }
    // When a group button is hidden, fall back to the first button that is still shown.
    val shownGroup = if (categories.any { it.name == group }) group else (categories.firstOrNull()?.name ?: GROUP_ALL)
    val movieMode = remember(languages) { languages.any { it.equals("English Movies", ignoreCase = true) } }
    var genre by remember { mutableStateOf("All") }
    val activeGenre = if (movieMode) genre else "All"
    val visible = remember(channels, shownGroup, query, favorites, recent, favoritesSort, activeGenre) {
        val base = channels.filterChannels(shownGroup, query, favorites, recent, favoritesSort)
        if (activeGenre == "All") base else base.filter { matchesGenre(it.name, activeGenre) }
    }
    val numbers = remember(visible, shownGroup, numberEveryGroup, oneNumberForRepeats, numberFavorites, showChannelNumbers) {
        if (!showChannelNumbers) {
            emptyMap()
        } else if (numberEveryGroup || (shownGroup == GROUP_FAVORITES && numberFavorites)) {
            numberChannels(visible, shownGroup, numberEveryGroup, oneNumberForRepeats, numberFavorites)
        } else {
            emptyMap()
        }
    }

    val firstCategory = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(200)
        runCatching { firstCategory.requestFocus() }
    }

    var showLanguages by remember { mutableStateOf(false) }
    if (showLanguages) {
        LanguageMultiDialog(
            selected = languages,
            onDone = { names ->
                showLanguages = false
                onLanguagesChange(names)
            },
            onDismiss = { showLanguages = false },
        )
    }

    val context = LocalContext.current
    val touchDevice = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) }

    BoxWithConstraints(
        Modifier.fillMaxSize(),
    ) {
        val wide = maxWidth >= 840.dp
        if (wide) {
            // TV layout: a fixed category rail on the left, channels on the right.
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .width(250.dp)
                        .fillMaxHeight()
                        .padding(start = 16.dp, top = 10.dp, bottom = 10.dp),
                ) {
                    Header(
                        refreshing = refreshing,
                        loading = loading,
                        onRefresh = onRefresh,
                        onSettings = onSettings,
                        small = true,
                        languages = languages,
                        onLanguageClick = { showLanguages = true },
                        tablet = touchDevice,
                    )
                    Text(
                        text = "CATEGORIES",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                    ) {
                        itemsIndexed(categories, key = { _, c -> c.name }) { index, category ->
                            CategoryItem(
                                category = category,
                                selected = shownGroup == category.name,
                                showCount = groupCounts,
                                onClick = { onGroupChange(category.name) },
                                modifier = if (index == 0) Modifier.focusRequester(firstCategory) else Modifier,
                            )
                        }
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    if (movieMode) GenreChips(activeGenre, onSelect = { genre = it })
                    ListMeta(visible.size, shownGroup, if (channels.isEmpty()) null else error, listMeta)
                    ChannelBody(visible, channels, loading, favorites, bigLogos, logoStyle, twoLineNames, numbers, onPlay, onToggleFavorite, onHide, query = query, error = error, onRefresh = onRefresh)
                }
            }
        } else {
            // Phone layout: category cards in a row on the main page.
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            ) {
                Header(
                    refreshing = refreshing,
                    loading = loading,
                    onRefresh = onRefresh,
                    onSettings = onSettings,
                    small = false,
                    languages = languages,
                    onLanguageClick = { showLanguages = true },
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(categories, key = { _, c -> c.name }) { index, category ->
                        CategoryCard(
                            category = category,
                            selected = shownGroup == category.name,
                            showCount = groupCounts,
                            onClick = { onGroupChange(category.name) },
                            modifier = if (index == 0) Modifier.focusRequester(firstCategory) else Modifier,
                        )
                    }
                }
                if (movieMode) GenreChips(activeGenre, onSelect = { genre = it })
                ListMeta(visible.size, shownGroup, if (channels.isEmpty()) null else error, listMeta)
                ChannelBody(visible, channels, loading, favorites, bigLogos, logoStyle, twoLineNames, numbers, onPlay, onToggleFavorite, onHide, query = query, error = error, onRefresh = onRefresh)
            }
        }
    }
}

@Composable
private fun Header(
    refreshing: Boolean,
    loading: Boolean,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    small: Boolean,
    languages: List<String> = emptyList(),
    onLanguageClick: () -> Unit = {},
    tablet: Boolean = false,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp),
    ) {
        if (tablet) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val size = if (small) 19.sp else 24.sp
                Text("Neo", color = Color.White, fontSize = size, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text("TV", color = LocalAppearance.current.accent, fontSize = size, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Spacer(Modifier.weight(1f))
                if (refreshing) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = LocalAppearance.current.accent, strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                ListIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Refresh playlists",
                    enabled = !refreshing && !loading,
                    onClick = onRefresh,
                )
                ListIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    onClick = onSettings,
                )
            }
            Spacer(Modifier.height(8.dp))
            LanguageButton(
                languages = languages,
                onClick = onLanguageClick,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val size = if (small) 19.sp else 24.sp
                Text("Neo", color = Color.White, fontSize = size, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text("TV", color = LocalAppearance.current.accent, fontSize = size, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                LanguageButton(
                    languages = languages,
                    onClick = onLanguageClick,
                    modifier = Modifier.widthIn(max = if (small) 150.dp else 200.dp),
                )
                Spacer(Modifier.weight(1f))
                if (refreshing) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = LocalAppearance.current.accent, strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                ListIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Refresh playlists",
                    enabled = !refreshing && !loading,
                    onClick = onRefresh,
                )
                ListIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    onClick = onSettings,
                )
            }
        }
    }
}

@Composable
private fun ListIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (focused) LocalAppearance.current.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) LocalAppearance.current.accent else Color.White.copy(alpha = 0.12f)),
        interactionSource = interaction,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (focused) LocalAppearance.current.accent else if (enabled) Color.White else Color.White.copy(alpha = 0.4f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun LanguageButton(languages: List<String>, onClick: () -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val accent = LocalAppearance.current.accent
    val label = if (languages.isEmpty()) "Choose languages" else languages.joinToString(" + ")
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (focused) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) accent else Color.White.copy(alpha = 0.12f)),
        interactionSource = interaction,
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = "Change languages",
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("Search channels") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                ListIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    onClick = { onQueryChange("") },
                )
            }
        },
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LocalAppearance.current.accent,
            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
            focusedContainerColor = Color.White.copy(alpha = 0.08f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
            cursorColor = LocalAppearance.current.accent,
            focusedLeadingIconColor = LocalAppearance.current.accent,
            unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

@Composable
private fun RetryButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val accent = LocalAppearance.current.accent
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (focused) accent.copy(alpha = 0.30f) else accent.copy(alpha = 0.16f),
        border = BorderStroke(if (focused) 2.dp else 1.dp, accent.copy(alpha = if (focused) 1f else 0.5f)),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Try again", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ListMeta(count: Int, group: String, error: String?, listMeta: String = "") {
    Column(Modifier.padding(top = 8.dp, bottom = 2.dp)) {
        if (count > 0) {
            Text(
                text = "$count channels · $group",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
        if (listMeta.isNotBlank()) {
            Text(
                text = listMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                fontSize = 11.sp,
            )
        }
        if (error != null) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ChannelBody(
    visible: List<Channel>,
    channels: List<Channel>,
    loading: Boolean,
    favorites: Set<String>,
    bigLogos: Boolean,
    logoStyle: Int,
    twoLineNames: Boolean,
    numbers: Map<String, Int>,
    onPlay: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onHide: (Channel) -> Unit,
    query: String = "",
    error: String? = null,
    onRefresh: () -> Unit = {},
) {
    when {
        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = LocalAppearance.current.accent)
                Spacer(Modifier.height(12.dp))
                Text("Loading channels…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // The playlist could not load and the app has no saved copy: show the problem and a way to try again.
        channels.isEmpty() && error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 460.dp).padding(horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LinkOff,
                    contentDescription = null,
                    tint = Color(0xFFFF8A80),
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Could not load the channels",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$error\nCheck the internet connection, then try again.",
                    color = Color(0xFFFF8A80),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
                )
                RetryButton(onClick = onRefresh)
            }
        }

        visible.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = when {
                    channels.isEmpty() -> "No channels yet. Press refresh to load the playlist."
                    query.isNotBlank() -> "No channels match your search."
                    else -> "No channels here. Hidden channels and dead links stay out of the list."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
        ) {
            // The index keeps keys unique when a playlist lists the same channel twice.
            itemsIndexed(visible, key = { index, ch -> channelKey(ch) + "#" + index }) { _, channel ->
                ChannelRow(
                    channel = channel,
                    favorite = channel.url in favorites,
                    bigLogos = bigLogos,
                    logoStyle = logoStyle,
                    twoLineNames = twoLineNames,
                    number = numbers[channelKey(channel)],
                    onPlay = { onPlay(channel) },
                    onToggleFavorite = { onToggleFavorite(channel.url) },
                    onHide = { onHide(channel) },
                )
            }
        }
    }
}

@Composable
private fun CategoryItem(
    category: Category,
    selected: Boolean,
    showCount: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = when {
            focused -> LocalAppearance.current.accent.copy(alpha = 0.24f)
            selected -> LocalAppearance.current.accent.copy(alpha = 0.20f)
            else -> Color.White.copy(alpha = 0.06f)
        },
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = when {
                focused -> LocalAppearance.current.accent
                selected -> LocalAppearance.current.accent.copy(alpha = 0.75f)
                else -> Color.White.copy(alpha = 0.12f)
            },
        ),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = if (focused || selected) LocalAppearance.current.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = category.name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (showCount) {
                Text(
                    text = category.count.toString(),
                    color = if (selected || focused) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: Category,
    selected: Boolean,
    showCount: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        modifier = modifier.widthIn(min = 118.dp),
        shape = RoundedCornerShape(14.dp),
        color = when {
            focused -> LocalAppearance.current.accent.copy(alpha = 0.24f)
            selected -> LocalAppearance.current.accent.copy(alpha = 0.20f)
            else -> Color.White.copy(alpha = 0.06f)
        },
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = when {
                focused -> LocalAppearance.current.accent
                selected -> LocalAppearance.current.accent.copy(alpha = 0.75f)
                else -> Color.White.copy(alpha = 0.12f)
            },
        ),
        interactionSource = interaction,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = if (focused || selected) LocalAppearance.current.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = category.name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showCount) {
                Text(
                    text = "${category.count} channels",
                    color = if (selected || focused) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChannelRow(
    channel: Channel,
    favorite: Boolean,
    bigLogos: Boolean = false,
    logoStyle: Int = 0,
    twoLineNames: Boolean = false,
    number: Int? = null,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onHide: (() -> Unit)? = null,
) {
    var actionsOpen by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    // On a TV, press and hold OK on a channel (or press Menu) to open the channel options.
    // The star and eye buttons stay as a second way to do the same thing.
    if (actionsOpen) {
        ChannelActionDialog(
            channel = channel,
            favorite = favorite,
            onPlay = {
                actionsOpen = false
                onPlay()
            },
            onToggleFavorite = {
                actionsOpen = false
                onToggleFavorite()
            },
            onHide = onHide?.let { hide ->
                {
                    actionsOpen = false
                    hide()
                }
            },
            onDismiss = { actionsOpen = false },
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (focused) LocalAppearance.current.accent.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) LocalAppearance.current.accent else Color.White.copy(alpha = 0.10f),
        ),
    ) {
        Row(
            Modifier.padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The channel part takes focus as one item. The buttons beside it stay focusable,
            // so a TV remote can move to them with the right arrow key.
            Row(
                Modifier
                    .weight(1f)
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onPlay,
                        onLongClick = { actionsOpen = true },
                    )
                    .onKeyEvent { event ->
                        val code = event.nativeKeyEvent.keyCode
                        if (event.type == KeyEventType.KeyDown &&
                            (code == android.view.KeyEvent.KEYCODE_MENU || code == android.view.KeyEvent.KEYCODE_INFO)
                        ) {
                            actionsOpen = true
                            true
                        } else {
                            false
                        }
                    }
                    .padding(start = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (number != null) {
                    Text(
                        text = number.toString(),
                        color = LocalAppearance.current.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(26.dp),
                    )
                }
                Box(
                    Modifier
                        .size(if (bigLogos) 62.dp else 46.dp)
                        .clip(
                            when (logoStyle) {
                                1 -> RoundedCornerShape(2.dp)
                                2 -> CircleShape
                                else -> RoundedCornerShape(10.dp)
                            }
                        )
                        .background(Color.White.copy(alpha = 0.07f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!channel.logo.isNullOrBlank()) {
                        AsyncImage(
                            model = channel.logo,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().padding(3.dp),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = if (twoLineNames) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (channel.group.isNotBlank()) {
                        Text(
                            text = channel.group,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (onHide != null) {
                ListIconButton(
                    icon = Icons.Rounded.VisibilityOff,
                    contentDescription = "Hide channel",
                    onClick = onHide,
                )
            }
            ListIconButton(
                icon = if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (favorite) "Remove from favorites" else "Add to favorites",
                onClick = onToggleFavorite,
            )
        }
    }
}

/** Options for one channel. It opens on a TV when the viewer holds OK or presses Menu on a channel. */
@Composable
private fun ChannelActionDialog(
    channel: Channel,
    favorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onHide: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(150)
        runCatching { first.requestFocus() }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(min = 320.dp, max = 460.dp),
            shape = RoundedCornerShape(22.dp),
            color = CardBg,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        ) {
            Column(
                Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = channel.name,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (channel.group.isNotBlank()) {
                    Text(
                        text = channel.group,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                ChannelActionRow(
                    text = "Play",
                    icon = Icons.Rounded.PlayArrow,
                    modifier = Modifier.focusRequester(first),
                    onClick = onPlay,
                )
                ChannelActionRow(
                    text = if (favorite) "Remove from favorites" else "Add to favorites",
                    icon = if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    selected = favorite,
                    onClick = onToggleFavorite,
                )
                if (onHide != null) {
                    ChannelActionRow(
                        text = "Hide this channel",
                        icon = Icons.Rounded.VisibilityOff,
                        onClick = onHide,
                    )
                }
                ChannelActionRow(
                    text = "Close",
                    icon = Icons.Rounded.Close,
                    onClick = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun ChannelActionRow(
    text: String,
    icon: ImageVector,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val accent = LocalAppearance.current.accent
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = when {
            focused -> accent.copy(alpha = 0.24f)
            selected -> accent.copy(alpha = 0.12f)
            else -> Color.White.copy(alpha = 0.06f)
        },
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) accent else Color.White.copy(alpha = 0.12f),
        ),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused || selected) accent else Color.White,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
