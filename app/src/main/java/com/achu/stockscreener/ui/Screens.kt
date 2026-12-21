package com.achu.stockscreener.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.achu.stockscreener.core.Horizon
import com.achu.stockscreener.core.SizedTrade
import com.achu.stockscreener.core.Suggestion
import com.achu.stockscreener.core.SortDir
import com.achu.stockscreener.core.SortKey
import com.achu.stockscreener.core.TradeLane
import com.achu.stockscreener.core.formatTradeDate
import kotlin.math.cos
import kotlin.math.sin
import com.achu.stockscreener.core.inr
import com.achu.stockscreener.core.plainPct
import com.achu.stockscreener.core.signedPct
import com.achu.stockscreener.core.sizeTrade

@Composable
fun DisclaimerScreen(onAcknowledge: () -> Unit, darkNow: Boolean, onToggleTheme: () -> Unit) {
    var checked by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Streener", color = Blue, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onToggleTheme) {
                    Text(if (darkNow) "Light" else "Dark", color = Blue, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "The best names\navailable right now.",
                color = Navy,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "Each idea shows an entry, an exit, a stop, and the risk as a percentage of the entry. When the market is closed, those figures use the previous close.",
                color = Muted,
                fontSize = 16.sp,
                lineHeight = 23.sp,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "You can still lose money. The risk percentage is the planned loss if the stop fills. A gap can lose more. This is not SEBI-registered advice, and the app does not place orders.",
                color = Ink,
                fontSize = 16.sp,
                lineHeight = 23.sp,
            )
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { checked = it },
                    colors = CheckboxDefaults.colors(checkedColor = Blue, uncheckedColor = Muted, checkmarkColor = OnAccent),
                )
                Text(
                    "I understand the risk percentage is a planned loss, not a guarantee.",
                    color = Ink,
                    modifier = Modifier.clickable { checked = !checked },
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onAcknowledge,
                enabled = checked,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Blue,
                    contentColor = OnAccent,
                    disabledContainerColor = Line,
                    disabledContentColor = Muted,
                ),
            ) {
                Text("Continue", modifier = Modifier.padding(vertical = 6.dp), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun LobbyScreen(state: UiState, viewModel: ScreenerViewModel) {
    val motion = rememberInfiniteTransition(label = "streener")
    val sweep by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing)),
        label = "sweep",
    )
    val pulse by motion.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "pulse",
    )
    val orbit by motion.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        label = "orbit",
    )
    Box(Modifier.fillMaxSize()) {
        GlowOrb(orbit, 0f, 110.dp, Modifier.align(Alignment.Center))
        GlowOrb(orbit, 2.1f, 150.dp, Modifier.align(Alignment.Center))
        GlowOrb(orbit, 4.2f, 90.dp, Modifier.align(Alignment.Center))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            Text(
                "STREENER",
                textAlign = TextAlign.Center,
                fontFamily = StreenerWordmark,
                fontSize = 64.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                    },
                style = TextStyle(
                    brush = Brush.linearGradient(
                        colors = listOf(Navy, Blue, Color.White, Blue, Navy),
                        start = Offset(sweep * 900f, 0f),
                        end = Offset(sweep * 900f + 420f, 120f),
                    ),
                ),
            )
            Text(
                "Pick a list",
                color = Muted,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 22.dp),
            )
            if (state.loading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp)),
                    color = Blue,
                    trackColor = Line,
                )
                Text(state.progress, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
            }
            state.error?.let { message ->
                Text(message, color = Loss, modifier = Modifier.padding(bottom = 12.dp))
            }
            TradeLane.entries.forEach { lane ->
                Text(
                    lane.menu,
                    color = Navy,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .fillMaxWidth()
                        .clickable { viewModel.setLane(lane) }
                        .padding(horizontal = 4.dp, vertical = 16.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            val darkNow = state.isDark(isSystemInDarkTheme())
            TextButton(onClick = { viewModel.useDarkTheme(!darkNow) }) {
                Text(if (darkNow) "Light" else "Dark", color = Blue, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun GlowOrb(angle: Float, phase: Float, radius: androidx.compose.ui.unit.Dp, modifier: Modifier) {
    val dx = cos(angle + phase) * 70f
    val dy = sin(angle + phase) * 46f
    Box(
        modifier
            .offset(x = dx.dp, y = dy.dp)
            .size(radius)
            .clip(CircleShape)
            .background(Blue.copy(alpha = 0.18f)),
    )
}

@Composable
fun HomeScreen(state: UiState, viewModel: ScreenerViewModel) {
    val result = state.result
    val previousClose = result?.pricedFromPreviousClose == true
    val darkNow = state.isDark(isSystemInDarkTheme())
    val listState = rememberLazyListState()
    LaunchedEffect(state.page, state.query, state.lane, state.sortKey, state.sortDir, state.verdictFilter, state.gainsOnly, state.busyVolume) {
        listState.scrollToItem(0)
    }
    val suggestions = state.shownSuggestions()
    val pageCount = ScreenerViewModel.pageCount(suggestions.size)
    val page = state.page.coerceIn(0, pageCount - 1)
    val visible = suggestions.drop(page * ScreenerViewModel.PAGE_SIZE).take(ScreenerViewModel.PAGE_SIZE)
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 4.dp),
                ) {
                    HeaderIcon("←", Modifier.align(Alignment.CenterStart)) { viewModel.showHome() }
                    Row(Modifier.align(Alignment.CenterEnd)) {
                        HeaderIcon("☰") { viewModel.setMenu(true) }
                        HeaderIcon("⌕") { viewModel.setSearchOpen(!state.searchOpen) }
                    }
                }
            }
            if (state.searchOpen) {
                item {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        placeholder = { Text("Search a stock", color = Muted) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .fillMaxWidth(),
                        colors = fieldColors(),
                    )
                }
            }
            item {
                Text(
                    TradeLane.fromId(state.lane).menu,
                    color = Navy,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    lineHeight = 38.sp,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                )
            }
            item { SortAndFilterRow(state, viewModel) }
            if (state.loading) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .padding(horizontal = 22.dp, vertical = 12.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp)),
                        color = Blue,
                        trackColor = Line,
                    )
                    Text(state.progress, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 22.dp))
                }
            }
            state.error?.let { message ->
                item {
                    Text(message, color = Loss, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp))
                }
            }
            if (!state.loading && suggestions.isEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(CardWhite)
                            .border(1.dp, Line, RoundedCornerShape(22.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            when {
                                result == null -> "No names yet"
                                TradeLane.fromId(state.lane) == TradeLane.DAY -> "No same-day trades on this pass"
                                else -> "No names match"
                            },
                            color = Ink,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            if (pageCount > 1) {
                item { PageBar(page, pageCount, viewModel) }
            }
            items(visible, key = { it.id }) { suggestion ->
                StockRow(suggestion, previousClose) { viewModel.open(suggestion.id) }
            }
            if (suggestions.isNotEmpty() && pageCount > 1) {
                item { PageBar(page, pageCount, viewModel) }
            }
        }
        if (state.menuOpen) {
            Box(Modifier.fillMaxSize().clickable { viewModel.setMenu(false) })
            LaneMenu(darkNow, viewModel)
        }
    }
}

@Composable
private fun SortAndFilterRow(state: UiState, viewModel: ScreenerViewModel) {
    Column(Modifier.padding(bottom = 8.dp)) {
        Text(
            "Sort by",
            color = Navy,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            modifier = Modifier.padding(start = 22.dp, bottom = 8.dp),
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoiceChip("Page order", state.sortKey == SortKey.LANE.id) {
                viewModel.setSort(SortKey.LANE, SortDir.DESC)
            }
            ChoiceChip("Score high", state.sortKey == SortKey.SCORE.id && state.sortDir == SortDir.DESC.id) {
                viewModel.setSort(SortKey.SCORE, SortDir.DESC)
            }
            ChoiceChip("Score low", state.sortKey == SortKey.SCORE.id && state.sortDir == SortDir.ASC.id) {
                viewModel.setSort(SortKey.SCORE, SortDir.ASC)
            }
            ChoiceChip("Risk high", state.sortKey == SortKey.RISK.id && state.sortDir == SortDir.DESC.id) {
                viewModel.setSort(SortKey.RISK, SortDir.DESC)
            }
            ChoiceChip("Risk low", state.sortKey == SortKey.RISK.id && state.sortDir == SortDir.ASC.id) {
                viewModel.setSort(SortKey.RISK, SortDir.ASC)
            }
            ChoiceChip("Both high", state.sortKey == SortKey.COMBINED.id && state.sortDir == SortDir.DESC.id) {
                viewModel.setSort(SortKey.COMBINED, SortDir.DESC)
            }
            ChoiceChip("Both low", state.sortKey == SortKey.COMBINED.id && state.sortDir == SortDir.ASC.id) {
                viewModel.setSort(SortKey.COMBINED, SortDir.ASC)
            }
        }
        Text(
            "Filter",
            color = Navy,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            modifier = Modifier.padding(start = 22.dp, top = 12.dp, bottom = 8.dp),
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("All", "Buy", "Sell", "Watch").forEach { verdict ->
                ChoiceChip(verdict, state.verdictFilter == verdict) { viewModel.setVerdictFilter(verdict) }
            }
            ChoiceChip("Up moves", state.gainsOnly) { viewModel.setGainsOnly(!state.gainsOnly) }
            ChoiceChip("Busy volume", state.busyVolume) { viewModel.setBusyVolume(!state.busyVolume) }
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.White else Navy,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Blue else CardWhite)
            .border(1.dp, if (selected) Blue else Line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun LaneMenu(darkNow: Boolean, viewModel: ScreenerViewModel) {
    Column(
        modifier = Modifier
            .width(300.dp)
            .fillMaxSize()
            .clip(RoundedCornerShape(topEnd = 40.dp, bottomEnd = 40.dp))
            .background(Color(0xFF24143F))
            .clickable(enabled = false) {}
            .padding(start = 22.dp, end = 28.dp, top = 36.dp),
    ) {
        Text("Streener", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Text(
            "Pick a kind of trade",
            color = Color(0xFFD5C6F5),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 22.dp),
        )
        TradeLane.entries.forEach { lane ->
            Text(
                lane.menu,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { viewModel.setLane(lane) }
                    .padding(vertical = 14.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            if (darkNow) "Light" else "Dark",
            color = Color(0xFFD5C6F5),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clickable {
                    viewModel.useDarkTheme(!darkNow)
                    viewModel.setMenu(false)
                }
                .padding(bottom = 28.dp),
        )
    }
}

@Composable
fun AddMoneyScreen(state: UiState, viewModel: ScreenerViewModel) {
    val book = state.capitalText.toDoubleOrNull() ?: 0.0
    val risk = state.riskText.toFloatOrNull()?.coerceIn(0.1f, 2f) ?: 0.5f
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            HeaderIcon("←") { viewModel.setAddMoney(false) }
            Text(
                "Add Money",
                color = Navy,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            HeaderIcon("✎") { }
        }
        Column(
            modifier = Modifier
                .padding(top = 18.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(HeroBrush)
                .padding(vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(inr(book), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 40.sp)
            Text(
                "Sizing book only. No money is transferred.",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Text(
            "Risk budget ${"%.1f".format(risk)}%",
            color = Muted,
            modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
        )
        androidx.compose.material3.Slider(
            value = risk,
            onValueChange = { viewModel.setRisk("%.1f".format(it)) },
            valueRange = 0.1f..2f,
        )
        val keys = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "del"),
        )
        keys.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (key.isEmpty()) Color.Transparent else CardWhite)
                            .border(1.dp, if (key.isEmpty()) Color.Transparent else Line, RoundedCornerShape(18.dp))
                            .clickable(enabled = key.isNotEmpty()) { viewModel.pressCapital(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (key == "del") "⌫" else key, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = { viewModel.setAddMoney(false) },
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = OnAccent),
        ) {
            Text("Add Money Securely", modifier = Modifier.padding(vertical = 8.dp), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HeaderIcon(mark: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .padding(4.dp)
            .size(40.dp)
            .clip(CircleShape)
            .background(ChipWash)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(mark, color = Blue, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ActionPill(mark: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Blue)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(mark, color = OnAccent, fontSize = 13.sp)
        Text(
            label,
            color = OnAccent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun BottomBar(
    darkNow: Boolean,
    searchOn: Boolean,
    onHome: () -> Unit,
    onSearch: () -> Unit,
    onRefresh: () -> Unit,
    onTheme: () -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier = modifier
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(CardWhite)
            .border(1.dp, Line, RoundedCornerShape(28.dp))
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavDot("Home", true, onHome)
        NavDot("Find", searchOn, onSearch)
        NavDot("Sync", false, onRefresh)
        NavDot(if (darkNow) "Light" else "Dark", false, onTheme)
    }
}

@Composable
private fun NavDot(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(6.dp)) {
        Box(
            modifier = Modifier
                .size(if (selected) 36.dp else 28.dp)
                .clip(CircleShape)
                .background(if (selected) Blue else ChipWash),
            contentAlignment = Alignment.Center,
        ) {
            Text(label.take(1), color = if (selected) OnAccent else Blue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}

@Composable
fun DetailScreen(state: UiState, suggestion: Suggestion, viewModel: ScreenerViewModel) {
    val sized = rememberSize(suggestion, state.capitalText, state.riskText)
    val now = System.currentTimeMillis() / 1000
    val dates = formatTradeDate(suggestion.asOfEpochSec, now, suggestion.expectedSessions ?: 3)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(HeroBrush)
                    .padding(20.dp),
            ) {
                TextButton(onClick = viewModel::closeDetail, contentPadding = PaddingValues(0.dp)) {
                    Text("Back", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Text(suggestion.stock.symbol, color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
                Text(suggestion.stock.name, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)
                Text(suggestion.stock.sector, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(18.dp))
                Text(
                    suggestion.verdict ?: "Watch",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 13.sp,
                )
                Text(
                    suggestion.swingScore?.let { "%.1f".format(it) } ?: "—",
                    color = Color.White,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (suggestion.horizon == Horizon.INTRADAY) {
                    Text("Day score", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
                }
                Text("Risk ${plainPct(suggestion.riskPct)}", color = Color.White, fontSize = 16.sp)
            }
        }
        item {
            SectionTitle("Trade plan")
            WhiteCard {
                Metric("Entry point", inr(suggestion.entry))
                Metric("Exit at", inr(suggestion.target1))
                Metric("Stop loss", inr(suggestion.stop))
                Metric("Entry date", dates.first)
                Metric("Expected exit date", dates.second)
            }
        }
        item {
            SectionTitle("Score inputs")
            WhiteCard {
                Metric("Day change", signedPct(suggestion.dayChangePct))
                Metric("RSI", "%.1f".format(suggestion.rsi))
                Metric("Volume vs 20-day", "%.1fx".format(suggestion.volumeRatio))
                Metric("Reward / risk", "%.2f".format(suggestion.rewardRisk))
            }
        }
        item {
            SectionTitle("Why this name")
            WhiteCard {
                suggestion.reasons.forEach { reason ->
                    Text("•  $reason", color = Ink, modifier = Modifier.padding(bottom = 8.dp), lineHeight = 20.sp)
                }
            }
        }
        item {
            SectionTitle(if (suggestion.horizon == Horizon.INTRADAY) "Entry and exit" else "How to use it")
            WhiteCard {
                suggestion.exitPlan.forEachIndexed { index, step ->
                    Text("${index + 1}.  $step", color = Ink, modifier = Modifier.padding(bottom = 8.dp), lineHeight = 21.sp)
                }
            }
        }
        item {
            SectionTitle("Loss budget")
            WhiteCard {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = state.capitalText,
                        onValueChange = viewModel::setCapital,
                        label = { Text("Capital ₹") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = fieldColors(),
                    )
                    OutlinedTextField(
                        value = state.riskText,
                        onValueChange = viewModel::setRisk,
                        label = { Text("Budget %") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = fieldColors(),
                    )
                }
                Spacer(Modifier.height(10.dp))
                SizeCopy(sized)
            }
        }
    }
}

@Composable
private fun StockRow(suggestion: Suggestion, previousClose: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(CardWhite)
            .border(1.dp, Line, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            suggestion.stock.symbol.take(1),
            color = Blue,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(ChipWash)
                .padding(top = 12.dp),
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(suggestion.stock.name, color = Ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                buildString {
                    append(suggestion.stock.symbol)
                    append("  ·  ")
                    append(if (previousClose) "Prev. close " else "Last ")
                    append(inr(suggestion.entry))
                },
                color = Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "Exit ${inr(suggestion.target1)}   ·   Stop ${inr(suggestion.stop)}",
                color = Ink,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                suggestion.verdict ?: "Watch",
                color = Ink,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
            Text(
                suggestion.swingScore?.let { "%.1f".format(it) } ?: "",
                color = Blue,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
            Text(
                plainPct(suggestion.riskPct),
                color = Loss,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun PageBar(page: Int, pageCount: Int, viewModel: ScreenerViewModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TextButton(onClick = { viewModel.showPage(page - 1) }, enabled = page > 0) {
            Text("Previous", color = if (page > 0) Blue else Muted, fontWeight = FontWeight.SemiBold)
        }
        Text("Page ${page + 1} of $pageCount", color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        TextButton(onClick = { viewModel.showPage(page + 1) }, enabled = page < pageCount - 1) {
            Text("Next", color = if (page < pageCount - 1) Blue else Muted, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(CardWhite)
            .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
        Text(label, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = Navy, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        color = Navy,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 8.dp),
    )
}

@Composable
private fun WhiteCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(CardWhite)
            .padding(16.dp),
    ) {
        content()
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = Muted)
        Text(value, color = Ink, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SizeCopy(sized: SizedTrade) {
    val reason = sized.blockedReason
    if (reason != null) {
        Text(reason, color = Loss, lineHeight = 20.sp)
        return
    }
    Text(
        "${plainPct(sized.riskPercentUsed)} of capital. ${sized.shares} shares, about ${inr(sized.positionValue)}. Planned loss if the stop fills: ${inr(sized.maxLoss)}. Planned gain at the exit: ${inr(sized.gainAtTarget1)}.",
        color = Ink,
        lineHeight = 21.sp,
    )
    Text(
        "One idea is also capped at 20% of capital. A gap through the stop can lose more than the planned amount.",
        color = Muted,
        fontSize = 13.sp,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun rememberSize(suggestion: Suggestion, capitalText: String, riskText: String): SizedTrade {
    val capital = capitalText.toDoubleOrNull() ?: 0.0
    val risk = riskText.toDoubleOrNull() ?: 0.0
    return sizeTrade(suggestion, capital, risk)
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Blue,
    unfocusedBorderColor = Line,
    focusedLabelColor = Blue,
    unfocusedLabelColor = Muted,
    cursorColor = Blue,
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
)
