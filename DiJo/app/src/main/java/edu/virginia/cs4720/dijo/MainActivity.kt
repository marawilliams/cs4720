package edu.virginia.cs4720.dijo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import edu.virginia.cs4720.dijo.login.LoginActivity
import edu.virginia.cs4720.dijo.ui.theme.DiJoTheme
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.virginia.cs4720.dijo.data.repositories.LiveSensorManager
import android.Manifest
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

enum class DiJoTab(val label: String) {
    HOME("Home"),
    LOG("Log today"),
    COMMUNITY("Encourage")
}

private val Ink = Color(0xFF2A2931)
private val ForestDark = Color(0xFF3B4A3F)

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            // Tracking does not depend on notification permission.
        }

    private fun requestNotificationPermission() {

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermission()

        if (FirebaseAuth.getInstance().currentUser == null) {
            val intent = Intent(this, LoginActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            startActivity(intent)
            finish()
            return
        }

        enableEdgeToEdge()
        setContent {
            MainScreenContainer(
                onSignOut = {
                    SensorTrackingService.stop(this)
                    FirebaseAuth.getInstance().signOut()
                    val intent = Intent(this, LoginActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    }
                    startActivity(intent)
                    finish()
                }
            )
        }
    }

    override fun onStart() {
        super.onStart()

        if (
            FirebaseAuth.getInstance().currentUser != null
        ) {
            SensorTrackingService.start(this)
        }
    }

}

@Composable
fun MainScreenContainer(onSignOut: () -> Unit) {
    DiJoTheme {
        MainScreenContent(onSignOut = onSignOut)
    }
}

@Composable
fun MainScreenContent(onSignOut: () -> Unit) {
    var selectedTab by rememberSaveable { mutableStateOf(DiJoTab.HOME) }

    val homeViewModel: HomeViewModel = viewModel()
    val logViewModel: LogViewModel = viewModel()
    val communityViewModel: CommunityViewModel = viewModel()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 8.dp
            ) {
                DiJoTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            selectedTab = tab
                        },
                        icon = {
                            Text(
                                text = tab.label,
                                fontSize = 12.sp,
                                fontWeight = fontWeightIfSelected(selected),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = Ink,
                            indicatorColor = ForestDark,
                            unselectedIconColor = Ink.copy(alpha = 0.6f),
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                DiJoTab.HOME -> HomeRoute(
                    viewModel = homeViewModel,
                    onNavigateToLog = { selectedTab = DiJoTab.LOG },
                    onSignOut = onSignOut
                )
                DiJoTab.LOG -> LogRoute(
                    viewModel = logViewModel
                )
                DiJoTab.COMMUNITY -> CommunityRoute(viewModel = communityViewModel)
            }
        }
    }
}

@Composable
private fun fontWeightIfSelected(selected: Boolean): FontWeight =
    if (selected) FontWeight.Bold else FontWeight.Normal
