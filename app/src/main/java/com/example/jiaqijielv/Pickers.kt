package com.example.jiaqijielv

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth

private val ITEM_HEIGHT = 44.dp
private const val VISIBLE = 5

/** One scrolling wheel column; the centered row is the selected value. */
@Composable
private fun WheelColumn(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val snap = rememberSnapFlingBehavior(state)
    val itemPx = with(LocalDensity.current) { ITEM_HEIGHT.toPx() }
    val centered by remember {
        derivedStateOf {
            val offsetItems = (state.firstVisibleItemScrollOffset / itemPx).let {
                if (it > 0.5f) 1 else 0
            }
            (state.firstVisibleItemIndex + offsetItems).coerceIn(0, labels.lastIndex)
        }
    }
    LaunchedEffect(centered) { if (centered != selectedIndex) onSelected(centered) }
    LaunchedEffect(selectedIndex) {
        if (!state.isScrollInProgress && centered != selectedIndex) {
            state.scrollToItem(selectedIndex)
        }
    }
    Box(modifier.height(ITEM_HEIGHT * VISIBLE)) {
        Box(
            Modifier.align(Alignment.Center).fillMaxWidth().height(ITEM_HEIGHT)
                .clip(RoundedCornerShape(10.dp))
                .background(primaryBlue.copy(alpha = 0.12f))
        )
        LazyColumn(
            state = state,
            flingBehavior = snap,
            contentPadding = PaddingValues(vertical = ITEM_HEIGHT * (VISIBLE / 2)),
            modifier = Modifier.fillMaxSize()
        ) {
            items(labels.size) { i ->
                val isCenter = i == centered
                Box(
                    Modifier.fillMaxWidth().height(ITEM_HEIGHT),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        labels[i],
                        fontSize = if (isCenter) 19.sp else 16.sp,
                        fontWeight = if (isCenter) FontWeight.Bold else FontWeight.Normal,
                        color = if (isCenter) ink else muted.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private fun two(v: Int) = v.toString().padStart(2, '0')

@Composable
fun TimeWheelDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val parts = initial.split(":").mapNotNull { it.toIntOrNull() }
    var hour by remember { mutableIntStateOf(parts.getOrElse(0) { 8 }.coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf((parts.getOrElse(1) { 0 }.coerceIn(0, 59) + 2) / 5 * 5 % 60) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择时间") },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WheelColumn((0..23).map(::two), hour, { hour = it }, Modifier.weight(1f))
                Text(":", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ink)
                WheelColumn((0..55 step 5).map(::two), minute / 5, { minute = it * 5 }, Modifier.weight(1f))
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm("${two(hour)}:${two(minute)}") }) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun DateWheelDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val start = runCatching { LocalDate.parse(initial) }.getOrElse { LocalDate.now() }
    val years = (start.year - 5)..(start.year + 5)
    var year by remember { mutableIntStateOf(start.year) }
    var month by remember { mutableIntStateOf(start.monthValue) }
    var day by remember { mutableIntStateOf(start.dayOfMonth) }
    val maxDay = YearMonth.of(year, month).lengthOfMonth()
    LaunchedEffect(maxDay) { if (day > maxDay) day = maxDay }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择日期") },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WheelColumn(years.map { "${it}年" }, year - years.first,
                    { year = years.first + it }, Modifier.weight(1.2f))
                WheelColumn((1..12).map { "${it}月" }, month - 1,
                    { month = it + 1 }, Modifier.weight(1f))
                WheelColumn((1..maxDay).map { "${it}日" }, (day - 1).coerceAtMost(maxDay - 1),
                    { day = it + 1 }, Modifier.weight(1f))
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(LocalDate.of(year, month, day.coerceAtMost(maxDay)).toString())
            }) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** Read-only field that opens a wheel picker instead of the keyboard. */
@Composable
fun PickerField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isDate: Boolean,
    onPicked: (String) -> Unit
) {
    var show by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth()
        )
        Box(Modifier.matchParentSize().clip(RoundedCornerShape(4.dp)).clickable { show = true })
    }
    if (show) {
        if (isDate) DateWheelDialog(value, { show = false }) { onPicked(it); show = false }
        else TimeWheelDialog(value, { show = false }) { onPicked(it); show = false }
    }
}
