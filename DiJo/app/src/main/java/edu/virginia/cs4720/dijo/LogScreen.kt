package edu.virginia.cs4720.dijo

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.virginia.cs4720.dijo.data.repositories.HomeBaseManager
import edu.virginia.cs4720.dijo.data.repositories.LocationTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import edu.virginia.cs4720.dijo.data.repositories.LiveSensorManager


private val Cream = Color(0xFFF7F2E7)
private val Ink = Color(0xFF2C352E)
private val ForestDark = Color(0xFF3B4A3F)
private val Hairline = Color(0xFFE2DCB9)
private val MutedText = Color(0xFF6B705C)

@Composable
fun LogRoute(
    viewModel: LogViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LogScreen(
        state = state,
        onToggleEmotion = viewModel::toggleEmotion,
        onStressChange = viewModel::onStressChange,
        onSleepHoursChange = viewModel::onSleepHoursChange,
        onStepsChange = viewModel::onStepsChange,
        onOutsideMinutesChange = viewModel::onOutsideMinutesChange,
        onJournalTextChange = viewModel::onJournalTextChange,
        onWeatherChange = viewModel::onWeatherChange,
        onEditWeather = viewModel::editWeather,
        onRefreshWeather = viewModel::refreshWeather,
        onEnsureWeather = viewModel::ensureWeather,
        onStartStepCounter = viewModel::startStepCounter,
        onSave = viewModel::saveEntry,
        onRetryLoad = viewModel::loadEntry,
        onOpenToday = viewModel::openToday,
        onAcceptLatest = viewModel::acceptLatestVersionForDraft,
        onUseAutomaticSteps = viewModel::useAutomaticSteps,
        onUseAutomaticOutsideTime = viewModel::useAutomaticOutsideTime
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
    onEditWeather: () -> Unit,
    onRefreshWeather: () -> Unit,
    onEnsureWeather: () -> Unit,
    onStartStepCounter: (android.content.Context) -> Unit,
    onSave: () -> Unit,
    onRetryLoad: () -> Unit,
    onOpenToday: () -> Unit,
    onAcceptLatest: () -> Unit,
    onUseAutomaticSteps: () -> Unit,
    onUseAutomaticOutsideTime: () -> Unit
) {
    val measuredSteps by LiveSensorManager.steps.collectAsStateWithLifecycle()
    val measuredOutsideMinutes by LiveSensorManager.outsideMinutes.collectAsStateWithLifecycle()
    val stepTrackingAvailable by LiveSensorManager.stepTrackingAvailable.collectAsStateWithLifecycle()

    val outsideTrackingAvailable by LiveSensorManager.outsideTrackingAvailable.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    if (state.isLoading){
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center){
            Column( horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)){
                CircularProgressIndicator(color=ForestDark)
                Text(
                    text = "Loading your journal...",
                    color = MutedText
                )
            }
        }
        return
    }

    if (state.loadError != null) {
        Box ( modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center){
            Column (horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)){
                Text( text = state.loadError,
                    color = MaterialTheme.colorScheme.error)
                Button(onClick = onRetryLoad) {Text ("Retry")
                }
            }
        }
        return
    }
    val currentDateStr = remember(state.dateId) {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(state.dateId) ?: Date()
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(date)
    }

    var isHomeSet by remember { mutableStateOf(HomeBaseManager.isHomeSet(context)) }
    var homeCoords by remember { mutableStateOf(HomeBaseManager.getHomeBase(context)) }
    var radiusMeters by remember { mutableStateOf(HomeBaseManager.getRadius(context)) }
    var isSettingHome by remember { mutableStateOf(false) }
    var homeError by rememberSaveable { mutableStateOf<String?>(null) }

    val updateHomeLocation: () -> Unit = {
        isSettingHome = true
        homeError = null
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        scope.launch {
            try {
                val loc = LocationTracker.getCurrentLocation(context)
                if (uid == null || uid != com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid) return@launch
                if (loc != null && loc.hasAccuracy() && loc.accuracy <= radiusMeters / 2) {
                    HomeBaseManager.saveHomeBase(context, loc.latitude, loc.longitude)
                    isHomeSet = true
                    homeCoords = loc.latitude to loc.longitude
                    LiveSensorManager.refreshLocationAvailability(context)
                } else {
                    homeError = "Location unavailable or not accurate enough. Try again outdoors."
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
            SensorTrackingService.start(context)
            updateHomeLocation()
        } else {
            homeError = "Precise location is needed for tracking. Manual entry is available."
        }
    }

    var stepPermissionMessage by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    val activityRecognitionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->

        stepPermissionMessage =
            if (granted) {
                null
            } else{
                "Activity permission denied. Enter steps manually."
            }

        onStartStepCounter(context)

    }

    val weatherPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            SensorTrackingService.start(context)
            onRefreshWeather()
        }
    }
    val requestWeather: () -> Unit = {
        if (LocationTracker.hasLocationPermission(context)) onRefreshWeather()
        else weatherPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    LaunchedEffect(Unit) { onEnsureWeather() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (state.dayChanged) {
            Text("A new day has started. Save this entry before opening today.", color = MutedText)
            OutlinedButton(onClick = onOpenToday, enabled = !state.isSaving && !state.hasUnsavedChanges) { Text("Open today’s journal") }
        }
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
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TODAY'S WEATHER", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MutedText)
                if (state.manualWeather || (state.weather.isBlank() && !state.weatherLoading)) {
                    OutlinedTextField(
                        value = state.weather,
                        onValueChange = onWeatherChange,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.weatherLoading,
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
                    Text("Manual entry", fontSize = 12.sp, color = MutedText)
                } else if (state.weather.isNotBlank()) {
                    Text(state.weather, fontSize = 22.sp, fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold, color = Ink)
                    Text("Saved local weather", fontSize = 12.sp, color = MutedText)
                }
                if (state.weatherLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = ForestDark, strokeWidth = 2.dp)
                        Text("Retrieving local weather…", fontSize = 12.sp, color = MutedText)
                    }
                }
                state.weatherError?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
                OutlinedButton(onClick = requestWeather, enabled = !state.weatherLoading,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ForestDark)) {
                    Text(if (!LocationTracker.hasLocationPermission(context)) "Enable local weather"
                    else if (state.manualWeather || state.weather.isBlank()) "Use local weather instead"
                    else "Refresh weather")
                }
                if (!state.manualWeather && state.weather.isNotBlank()) {
                    TextButton(onClick = onEditWeather, colors = ButtonDefaults.textButtonColors(contentColor = ForestDark)) {
                        Text("Edit manually")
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
                    Text("Daily steps: ${state.steps}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MutedText)
                }
                Text(if (stepTrackingAvailable && !state.manualSteps) "Automatically tracked" else "Manually entered", fontSize = 12.sp, color = MutedText)
                Slider(
                    value = state.steps.toFloat().coerceIn(0f, 20000f),
                    onValueChange = { onStepsChange(it.toInt()) },
                    valueRange = 0f..20000f,
                    steps = 39,
                    colors = SliderDefaults.colors(
                        thumbColor = ForestDark,
                        activeTrackColor = ForestDark
                    )
                )
                if (stepTrackingAvailable && state.manualSteps) OutlinedButton(
                    onClick = onUseAutomaticSteps,
                    enabled = stepTrackingAvailable,
                    modifier = Modifier.fillMaxWidth()
                ){
                    Text("Use tracked steps instead ($measuredSteps)")
                }
                if (!stepTrackingAvailable) OutlinedButton(
                    onClick = {

                        val needsPermission =
                            Build.VERSION.SDK_INT >=
                                    Build.VERSION_CODES.Q &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACTIVITY_RECOGNITION
                                    ) != PackageManager.PERMISSION_GRANTED

                        if (needsPermission) {

                            activityRecognitionLauncher.launch(
                                Manifest.permission.ACTIVITY_RECOGNITION
                            )

                        } else {

                            onStartStepCounter(context)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enable automatic step tracking")
                }

                stepPermissionMessage?.let { message ->

                    Text(
                        text = message,
                        fontSize = 12.sp,
                        color = MutedText
                    )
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
                        Text("Time away from home: ${state.outsideMinutes} min", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MutedText)
                    }
                }
                if (outsideTrackingAvailable && state.manualOutsideTime) OutlinedButton (
                    onClick = onUseAutomaticOutsideTime,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Use tracked time instead ($measuredOutsideMinutes min)")
                }

                HorizontalDivider(color = Hairline)

                // Graceful degradation manual entry if permission is disabled or inaccessible
                run {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (outsideTrackingAvailable && !state.manualOutsideTime) "Automatically tracked" else "Manually entered", fontSize = 12.sp, color = MutedText)
                        Slider(
                            value = state.outsideMinutes.toFloat().coerceIn(0f, 1440f),
                            onValueChange = { onOutsideMinutesChange(it.toInt()) },
                            valueRange = 0f..1440f,
                            steps = 143,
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
                            SensorTrackingService.start(context)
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
                Text(if (isHomeSet) "Home location saved on this device" else "Home base not set yet.", fontSize = 11.sp, color = MutedText)
                homeError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                if (isHomeSet) OutlinedButton(onClick = {
                    HomeBaseManager.clearHomeBase(context)
                    isHomeSet = false
                    homeCoords = null
                    LiveSensorManager.refreshLocationAvailability(context)
                }, enabled = !isSettingHome) { Text("Clear saved home") }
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
        Button(onClick = onSave,

            enabled = !state.isLoading &&
                    !state.isSaving &&
                    state.hasUnsavedChanges &&
                    state.loadError == null,

            modifier = Modifier.fillMaxWidth().height(52.dp),

            shape = RoundedCornerShape(24.dp),

            colors = ButtonDefaults.buttonColors(
                containerColor = ForestDark,
                contentColor = Color.White
            )
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )

                Spacer(Modifier.width(8.dp))

                Text ("Saving...")
            } else {
                Text(
                    text = "Save Entry",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
            }
        }
        when {
            state.saveError != null -> {
                Text(
                    text = state.saveError,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    modifier = Modifier.align(
                        Alignment.CenterHorizontally
                    )
                )
            }

            state.isSaving -> {
                Text(
                    text = "Waiting for Firebase confirmation...",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    modifier = Modifier.align(
                        Alignment.CenterHorizontally
                    )
                )
            }

            state.hasUnsavedChanges -> {
                Text(
                    text = "You have unsaved changes",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    modifier = Modifier.align(
                        Alignment.CenterHorizontally
                    )
                )
            }

            else -> {
                Text(
                    text = "No unsaved changes",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    modifier = Modifier.align(
                        Alignment.CenterHorizontally
                    )
                )
            }
        }

        if (state.saveError?.contains("Entry changed") == true) {
            Text("Your draft is safe. Keeping it will replace the other device’s entry on the next save.", color = MutedText)
            OutlinedButton(onClick = onAcceptLatest) { Text("Keep my draft for next save") }
        }
        Spacer(Modifier.height(40.dp))
    }
}
