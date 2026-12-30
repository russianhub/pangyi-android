package app.pangyi.android.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.MuseumGuideStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuseumGuideScreen(
    onBack: () -> Unit,
    injectedStore: MuseumGuideStore? = null
) {
    val context = LocalContext.current
    val store = remember(injectedStore) { injectedStore ?: MuseumGuideStore.fromContext(context) }
    var snapshot by remember(store) { mutableStateOf(store.snapshot) }
    var selectedTab by remember(store) { mutableIntStateOf(0) }

    // Derive full immutable UI state from the single observable snapshot in the parent scope
    // so every store mutation (next hall, close/reopen hall, favorite toggle) triggers parent recomposition.
    val uiState = remember(store, snapshot) { store.uiStateFor(snapshot) }
    val openHalls = uiState.openHalls
    val currentHall = uiState.currentHall
    val favorites = uiState.favorites

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("博物馆离线导览") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = store.exhibition.titleZh,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "离线三厅导览 · 闭馆展厅自动跳过，已收藏展签仍可按收藏顺序回看俄文原文与展厅",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("museum_tab_tour"),
                    label = { Text("展厅导览 (${openHalls.size})") }
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("museum_tab_favorites"),
                    label = { Text("收藏展签 (${favorites.size})") }
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("museum_tour_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.orderedHalls, key = { it.id }) { hall ->
                        val closed = hall.id in uiState.snapshot.closedHallIds
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("museum_hall_row_${hall.id}"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (closed) "${hall.titleZh}（已闭馆）" else hall.titleZh,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (currentHall?.id == hall.id) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { snapshot = store.setHallClosed(hall.id, !closed) },
                                    modifier = Modifier.testTag("museum_toggle_close_${hall.id}")
                                ) {
                                    Text(if (closed) "重新开放" else "关闭此厅")
                                }
                            }
                        }
                    }

                    if (currentHall != null) {
                        item(key = "current_hall_card") {
                            ElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("museum_current_hall_card"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = currentHall.titleZh,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("museum_current_hall")
                                        )
                                        Button(
                                            onClick = {
                                                store.advanceToNextOpenHall()
                                                snapshot = store.snapshot
                                            },
                                            modifier = Modifier.testTag("museum_next_hall")
                                        ) {
                                            Text("下一展厅")
                                        }
                                    }
                                    Text(
                                        text = currentHall.summaryZh,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        items(currentHall.exhibits, key = { it.id }) { exhibit ->
                            val isFav = exhibit.id in uiState.snapshot.favoriteExhibitIds
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("museum_exhibit_card_${exhibit.id}"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${exhibit.code} · ${exhibit.titleZh}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { snapshot = store.toggleFavorite(exhibit.id) },
                                            modifier = Modifier.testTag("museum_fav_${exhibit.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                contentDescription = if (isFav) "取消收藏" else "收藏展签"
                                            )
                                        }
                                    }
                                    Text(exhibit.labelRu, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        exhibit.labelZh,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("museum_favorites_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (favorites.isEmpty()) {
                        item {
                            Text(
                                "暂无收藏展签，请先在「展厅导览」中收藏展品。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(favorites, key = { it.exhibit.id }) { entry ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("museum_fav_card_${entry.exhibit.id}"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "#${entry.favoriteOrder} · ${entry.hallTitleZh}" +
                                            if (entry.isHallClosed) "（展厅已闭馆 · 仍可回看）" else "",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(entry.exhibit.titleZh, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(entry.exhibit.labelRu, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        entry.exhibit.labelZh,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}
