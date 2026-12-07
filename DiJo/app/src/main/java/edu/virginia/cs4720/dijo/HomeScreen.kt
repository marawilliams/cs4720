package edu.virginia.cs4720.dijo

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import edu.virginia.cs4720.dijo.data.models.DailyEntry
import edu.virginia.cs4720.dijo.data.repositories.HomeBaseManager
import edu.virginia.cs4720.dijo.data.repositories.LiveSensorManager
import edu.virginia.cs4720.dijo.data.repositories.LocationTracker
import edu.virginia.cs4720.dijo.login.LoginActivity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private val Cream = Color(0xFFF7F2E7)
private val Ink = Color(0xFF2C352E)
private val ForestDark = Color(0xFF3B4A3F)
private val Hairline = Color(0xFFE2DCB9)
private val MutedText = Color(0xFF6B705C)

private val PastGrayBg = Color(0xFFE6E2D3)
private val FutureBg = Color(0xFFF4F0E4)

private fun stressColor(stress: Int): Color {
    return when (stress.coerceIn(1, 10)) {
        1, 2 -> Color(0xFF6B8E5F)
        3, 4 -> Color(0xFF8FA87B)
        5, 6 -> Color(0xFFD4A373)
        7, 8 -> Color(0xFFD97757)
        9, 10 -> Color(0xFFC84B31)
        else -> Color(0xFF6B8E5F)
    }
}

private fun stressTextColor(stress: Int): Color {
    return when (stress.coerceIn(1, 10)) {
        1, 2, 9, 10 -> Color.White
        else -> Color(0xFF2C352E)
    }
}

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onNavigateToLog: () -> Unit,
    onSignOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.isLoading && state.entriesMap.isEmpty()) {

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                color = ForestDark
            )
        }

        return
    }

    if (state.error != null) {

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),

            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment =
                    Alignment.CenterHorizontally,

                verticalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                Text(
                    text = state.error!!,
                    color = MaterialTheme.colorScheme.error
                )

                Button(
                    onClick = viewModel::refresh
                ) {
                    Text("Retry")
                }
            }
        }

        return
    }

    HomeScreen(
        state = state,
        onPrevMonth = viewModel::onPrevMonth,
        onNextMonth = viewModel::onNextMonth,
        onDateClick = viewModel::selectDate,
        onDismissDetail = viewModel::dismissDetail,
        onNavigateToLog = onNavigateToLog,
        onSignOut = onSignOut
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDateClick: (String) -> Unit,
    onDismissDetail: () -> Unit,
    onNavigateToLog: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current

    val dateFormat = remember { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()) }
    val currentDateStr = remember { dateFormat.format(Date()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = currentDateStr,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                color = MutedText
            )

            Surface(
                onClick = onSignOut,
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Hairline)
            ) {
                Text(
                    text = "Log out",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFB3261E)
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, Hairline)
        ) {
            Box(modifier = Modifier.padding(16.dp)) {
                CalendarSection(
                    currentCalendar = state.currentYearMonth,
                    entriesMap = state.entriesMap,
                    onPrevMonth = onPrevMonth,
                    onNextMonth = onNextMonth,
                    onJumpToToday = {
                        val now = Calendar.getInstance()
                        val diff = (now.get(Calendar.YEAR) - state.currentYearMonth.get(Calendar.YEAR)) * 12 +
                                (now.get(Calendar.MONTH) - state.currentYearMonth.get(Calendar.MONTH))
                        repeat(kotlin.math.abs(diff)) {
                            if (diff > 0) onNextMonth() else onPrevMonth()
                        }
                    },
                    onDateClick = onDateClick
                )
            }
        }

        TodaysSummaryCard(entriesMap = state.entriesMap, onNavigateToLog = onNavigateToLog)

        if (state.isDetailDialogVisible && state.selectedEntry != null) {
            EntryDetailDialog(
                entry = state.selectedEntry,
                onDismiss = onDismissDetail
            )
        }
    }
}

@Composable
fun TodaysSummaryCard(
    entriesMap: Map<String, DailyEntry>,
    onNavigateToLog: () -> Unit
) {
    val todayId = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val entry = entriesMap[todayId]

    // Steps and outside time always come from the live sensors for today.
    val liveSteps by LiveSensorManager.steps.collectAsStateWithLifecycle()
    val liveOutside by LiveSensorManager.outsideMinutes.collectAsStateWithLifecycle()

    val sleepText = entry?.let { "%.1f".format(it.sleepHours) } ?: "—"
    val weatherText = entry?.weather.orEmpty()
    val emotions = entry?.emotions ?: emptyList()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, Hairline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today's Summary",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Ink
                )
                if (weatherText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFF0EAD6),
                        border = BorderStroke(1.dp, Hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = weatherText, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Ink)
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBox(label = "Tracked Steps", value = "$liveSteps", unit = "steps", modifier = Modifier.weight(1f))
                MetricBox(label = "Tracked Away Time", value = "$liveOutside", unit = "mins", modifier = Modifier.weight(1f))
            }
            // Emotions logged in today's journal entry
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Emotions Today
                Column(
                    modifier = Modifier
                        .weight(1.5f)
                        .background(Color(0xFFF9F6F0), RoundedCornerShape(16.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Emotions Today",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MutedText
                    )

                    if (emotions.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            emotions.forEach { emotion ->

                                // Find which category this emotion belongs to
                                val category = defaultEmotionCategories.find {
                                    emotion in it.emotions
                                }

                                // Use that category's color
                                val emotionColor = category?.paleBackgroundColor ?: Color(0xFFE7ECD5)

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = emotionColor
                                ) {
                                    Text(
                                        text = emotion,
                                        modifier = Modifier.padding(
                                            horizontal = 10.dp,
                                            vertical = 6.dp
                                        ),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = ForestDark
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "No emotions logged yet",
                            fontSize = 13.sp,
                            color = MutedText
                        )
                    }
                }

                // Sleep
                MetricBox(
                    label = "Sleep",
                    value = sleepText,
                    unit = "hrs",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}


@Composable
fun MetricBox(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF9F6F0),
        border = BorderStroke(1.dp, Hairline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MutedText)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(text = unit, fontSize = 11.sp, color = MutedText, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
    }
}

@Composable
fun CalendarSection(
    currentCalendar: Calendar,
    entriesMap: Map<String, DailyEntry>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onDateClick: (String) -> Unit
) {
    val monthTitle = remember(currentCalendar) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(currentCalendar.time)
    }

    val todayCalendar = remember { Calendar.getInstance() }
    val todayDateId = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val isCurrentMonth = currentCalendar.get(Calendar.YEAR) == todayCalendar.get(Calendar.YEAR) &&
            currentCalendar.get(Calendar.MONTH) == todayCalendar.get(Calendar.MONTH)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount ->
                    if (dragAmount > 40f) {
                        onPrevMonth()
                    } else if (dragAmount < -40f) {
                        onNextMonth()
                    }
                }
            },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = monthTitle, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Ink)
                if (!isCurrentMonth) {
                    Surface(
                        onClick = onJumpToToday,
                        shape = RoundedCornerShape(10.dp),
                        color = ForestDark,
                        shadowElevation = 2.dp
                    ) {
                        Text(
                            text = "Today",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    onClick = onPrevMonth,
                    shape = CircleShape,
                    color = Color(0xFFF0EAD6),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("‹", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
                    }
                }
                Surface(
                    onClick = onNextMonth,
                    shape = CircleShape,
                    color = Color(0xFFF0EAD6),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("›", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { day ->
                Text(text = day, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MutedText)
            }
        }

        val daysGrid = remember(currentCalendar) {
            generateDaysGrid(currentCalendar)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            daysGrid.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    week.forEach { dateObj ->
                        if (dateObj == null) {
                            Spacer(modifier = Modifier.size(36.dp))
                        } else {
                            val dateId = dateObj.first
                            val dayNum = dateObj.second
                            val entry = entriesMap[dateId]
                            val isToday = dateId == todayDateId
                            val isPast = dateId < todayDateId
                            val isFuture = dateId > todayDateId

                            val bg = when {
                                entry != null -> stressColor(entry.stress)
                                isToday -> Color.White
                                isPast -> PastGrayBg
                                else -> FutureBg
                            }

                            val textColor = when {
                                entry != null -> stressTextColor(entry.stress)
                                isPast -> MutedText
                                isFuture -> MutedText.copy(alpha = 0.4f)
                                else -> Ink
                            }

                            val borderColor = when {
                                isToday -> ForestDark
                                entry != null -> stressColor(entry.stress)
                                else -> Hairline
                            }

                            val borderWidth = if (isToday) 2.5.dp else 1.dp

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(borderWidth, borderColor, CircleShape)
                                    .then(
                                        if (!isFuture && isPast) {
                                            Modifier.clickable { onDateClick(dateId) }
                                        } else if (isToday) {
                                            Modifier.clickable { onDateClick(dateId) }
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold.takeIf { isToday || entry != null } ?: FontWeight.Normal,
                                    color = textColor
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(stressColor(1)))
                Text(text = "Least (Green)", fontSize = 11.sp, color = MutedText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(stressColor(10)))
                Text(text = "Most (Red)", fontSize = 11.sp, color = MutedText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(PastGrayBg))
                Text(text = "No Log", fontSize = 11.sp, color = MutedText)
            }
        }
    }
}

private fun generateDaysGrid(cal: Calendar): List<Pair<String, Int>?> {
    val clone = cal.clone() as Calendar
    clone.set(Calendar.DAY_OF_MONTH, 1)
    val firstDayOfWeek = clone.get(Calendar.DAY_OF_WEEK) - 1
    val maxDays = clone.getActualMaximum(Calendar.DAY_OF_MONTH)
    val year = clone.get(Calendar.YEAR)
    val month = clone.get(Calendar.MONTH) + 1

    val list = mutableListOf<Pair<String, Int>?>()
    repeat(firstDayOfWeek) {
        list.add(null)
    }
    for (d in 1..maxDays) {
        val dateId = String.format(Locale.US, "%04d-%02d-%02d", year, month, d)
        list.add(dateId to d)
    }
    while (list.size % 7 != 0) {
        list.add(null)
    }
    return list
}

private fun formatReadableDate(dateId: String): String {
    return try {
        val sdfIn = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val date = sdfIn.parse(dateId)
        val sdfOut = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
        if (date != null) sdfOut.format(date) else dateId
    } catch (_: Exception) {
        dateId
    }
}

@Composable
fun EntryDetailDialog(entry: DailyEntry, onDismiss: () -> Unit) {
    val readableDate = remember(entry.dateId) { formatReadableDate(entry.dateId) }
    val isNoLogDay = entry.emotions.isEmpty() && entry.journalText.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ForestDark, fontWeight = FontWeight.Bold)
            }
        },
        title = {
            Text(text = readableDate, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = Ink)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isNoLogDay) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Cream,
                        border = BorderStroke(1.dp, Hairline)
                    ) {
                        Text(
                            text = "No manual journal log recorded — showing automatic sensor data:",
                            modifier = Modifier.padding(10.dp),
                            fontSize = 12.sp,
                            color = MutedText
                        )
                    }
                }
                if (entry.weather.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = entry.weather, fontSize = 14.sp, color = Ink)
                    }
                }
                if (entry.emotions.isNotEmpty()) {
                    Text(text = "Emotions: ${entry.emotions.joinToString(", ")}", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ForestDark)
                }
                Text(text = "Stress Level: ${entry.stress} / 10", fontSize = 14.sp, color = Ink)
                Text(text = "Sleep: %.1f hours".format(entry.sleepHours), fontSize = 14.sp, color = Ink)
                Text(text = "Time Outside: ${entry.outsideMinutes} minutes", fontSize = 14.sp, color = Ink)
                Text(text = "Steps: ${entry.steps} steps", fontSize = 14.sp, color = Ink)
                if (entry.journalText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(text = "Notes:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MutedText)
                    Text(text = entry.journalText, fontSize = 14.sp, color = Ink)
                }
            }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp)
    )
}