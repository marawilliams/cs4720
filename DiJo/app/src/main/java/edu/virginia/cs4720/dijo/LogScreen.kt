package edu.virginia.cs4720.dijo

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import edu.virginia.cs4720.dijo.data.repositories.HomeBaseManager
import edu.virginia.cs4720.dijo.data.repositories.LocationTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Cream = Color(0xFFF7F2E7)
private val Ink = Color(0xFF2C352E)
private val ForestDark = Color(0xFF3B4A3F)
private val Hairline = Color(0xFFE2DCB9)
private val MutedText = Color(0xFF6B705C)

@Composable
fun LogRoute(
    viewModel: LogViewModel
) {
    val state by viewModel.uiState.collectAsState()

    LogScreen(
        state = state,
        onToggleEmotion = viewModel::toggleEmotion,
        onStressChange = viewModel::onStressChange,
        onSleepHoursChange = viewModel::onSleepHoursChange,
        onStepsChange = viewModel::onStepsChange,
        onOutsideMinutesChange = viewModel::onOutsideMinutesChange,
        onJournalTextChange = viewModel::onJournalTextChange,
        onWeatherChange = viewModel::onWeatherChange,
        onStartStepCounter = viewModel::startStepCounter
    )
}

@Composable
fun LogScreen(
    state: LogUiState,
    onToggleEmotion: (String) -> Unit,
    onStressChange: (Int) -> Unit,
    onSleepHoursChange: (Float) -> Unit,
    onStepsChange: (Int) -> Unit,
    onOutsideMinutesChange: (Int) -> Unit,
    onJournalTextChange: (String) -> Unit,
    onWeatherChange: (String) -> Unit,
    onStartStepCounter: (android.content.Context) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentDateStr = remember {
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
    }

    var isHomeSet by remember { mutableStateOf(HomeBaseManager.isHomeSet(context)) }
    var homeCoords by remember { mutableStateOf(HomeBaseManager.getHomeBase(context)) }
    var radiusMeters by remember { mutableStateOf(HomeBaseManager.getRadius(context)) }
    var isSettingHome by remember { mutableStateOf(false) }

    val updateHomeLocation: () -> Unit = {
        isSettingHome = true
        scope.launch {
            try {
                val loc = LocationTracker.getCurrentLocation(context)
                if (loc != null) {
                    HomeBaseManager.saveHomeBase(context, loc.latitude, loc.longitude)
                    isHomeSet = true
                    homeCoords = loc.latitude to loc.longitude
                }
            } finally {
                isSettingHome = false
            }
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        if (fineLocationGranted) {
            updateHomeLocation()
        }
    }

    val activityRecognitionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onStartStepCounter(context)
    }

    LaunchedEffect(Unit) {
        onStartStepCounter(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = currentDateStr.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MutedText
        )

        Text(
            text = "How are you feeling?",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            color = Ink
        )

        if (state.showManualWeatherField) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, Hairline)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("WEATHER (MANUAL ENTRY)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB3261E))
                    OutlinedTextField(
                        value = state.weather,
                        onValueChange = onWeatherChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("e.g. Sunny, 58°F") },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ForestDark,
                            unfocusedBorderColor = Hairline,
                            focusedContainerColor = Cream,
                            unfocusedContainerColor = Cream
                        ),
                        singleLine = true
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            defaultEmotionCategories.forEach { category ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = category.paleBackgroundColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    border = BorderStroke(1.dp, Hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = category.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Ink
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            category.emotions.forEach { emotion ->
                                val isSelected = state.selectedEmotions.contains(emotion)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onToggleEmotion(emotion) },
                                    label = { Text(emotion, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = Color.White,
                                        selectedContainerColor = ForestDark,
                                        selectedLabelColor = Color.White,
                                        labelColor = Ink
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        borderColor = Hairline,
                                        selectedBorderColor = ForestDark,
                                        enabled = true,
                                        selected = isSelected
                                    ),
                                    modifier = Modifier.height(32.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, Hairline)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("STEPS TODAY", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MutedText)
                    Text("${state.steps} steps", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ForestDark)
                }
                Slider(
                    value = state.steps.toFloat().coerceIn(0f, 20000f),
                    onValueChange = { onStepsChange(it.toInt()) },
                    valueRange = 0f..20000f,
                    steps = 40,
                    colors = SliderDefaults.colors(
                        thumbColor = ForestDark,
                        activeTrackColor = ForestDark
                    )
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, Hairline)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("STRESS LEVEL", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MutedText)
                    Text("${state.stress} / 10", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ForestDark)
                }
                Slider(
                    value = state.stress.toFloat(),
                    onValueChange = { onStressChange(it.toInt()) },
                    valueRange = 1f..10f,
                    steps = 8,
                    colors = SliderDefaults.colors(
                        thumbColor = ForestDark,
                        activeTrackColor = ForestDark
                    )
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, Hairline)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("SLEEP (HOURS)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MutedText)
                    Text("%.1f hrs".format(state.sleepHours), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                }
                Slider(
                    value = state.sleepHours,
                    onValueChange = { onSleepHoursChange(it) },
                    valueRange = 0f..16f,
                    steps = 31,
                    colors = SliderDefaults.colors(
                        thumbColor = ForestDark,
                        activeTrackColor = ForestDark
                    )
                )
            }
        }

        // Combined Time Outside & Home Location Geofence Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, Hairline)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("TIME OUTSIDE & HOME LOCATION", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MutedText)
                        Spacer(Modifier.height(4.dp))
                        Text("${state.outsideMinutes} mins outside today", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                    }
                }

                HorizontalDivider(color = Hairline)

                // Graceful degradation manual entry if permission is disabled or inaccessible
                if (state.showManualOutsideSlider) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Location unavailable / permission needed. Adjust manually:", fontSize = 11.sp, color = Color(0xFFB3261E))
                        Slider(
                            value = state.outsideMinutes.toFloat(),
                            onValueChange = { onOutsideMinutesChange(it.toInt()) },
                            valueRange = 0f..360f,
                            steps = 35,
                            colors = SliderDefaults.colors(
                                thumbColor = ForestDark,
                                activeTrackColor = ForestDark
                            )
                        )
                    }
                }

                Button(
                    onClick = {
                        val hasPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED

                        if (hasPermission) {
                            updateHomeLocation()
                        } else {
                            permissionsLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    enabled = !isSettingHome,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ForestDark, contentColor = Color.White)
                ) {
                    if (isSettingHome) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Set home to current location", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Home Radius", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Ink)
                        Text("${radiusMeters.toInt()} meters", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ForestDark)
                    }
                    Slider(
                        value = radiusMeters,
                        onValueChange = { newVal ->
                            radiusMeters = newVal
                            HomeBaseManager.saveRadius(context, newVal)
                        },
                        valueRange = 50f..1000f,
                        steps = 19,
                        colors = SliderDefaults.colors(
                            thumbColor = ForestDark,
                            activeTrackColor = ForestDark
                        )
                    )
                }

                val statusText = if (isHomeSet && homeCoords != null) {
                    "Current Home: %.4f, %.4f".format(homeCoords!!.first, homeCoords!!.second)
                } else {
                    "Home base not set yet."
                }
                Text(statusText, fontSize = 11.sp, color = MutedText)
            }
        }

        // Journal Notes
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, Hairline)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("NOTES", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MutedText)
                OutlinedTextField(
                    value = state.journalText,
                    onValueChange = onJournalTextChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("What stood out today?") },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ForestDark,
                        unfocusedBorderColor = Hairline,
                        focusedContainerColor = Cream,
                        unfocusedContainerColor = Cream
                    ),
                    maxLines = 5
                )
            }
        }

        Spacer(Modifier.height(40.dp))
    }
}
