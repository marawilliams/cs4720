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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import edu.virginia.cs4720.dijo.login.LoginActivity
import edu.virginia.cs4720.dijo.ui.theme.DiJoTheme

enum class DiJoTab(val label: String) {
    HOME("Home"),
    LOG("Log today"),
    COMMUNITY("Encourage")
}

private val Ink = Color(0xFF2A2931)
private val ForestDark = Color(0xFF3B4A3F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
}

@Composable
fun MainScreenContainer(onSignOut: () -> Unit) {
    DiJoTheme {
        MainScreenContent(onSignOut = onSignOut)
    }
}

@Composable
fun MainScreenContent(onSignOut: () -> Unit) {
    var selectedTab by remember { mutableStateOf(DiJoTab.HOME) }
    val context = LocalContext.current
    val application = context.applicationContext as android.app.Application

    val homeViewModel = remember { HomeViewModel(application) }
    val logViewModel = remember { LogViewModel(application) }
    val communityViewModel = remember { CommunityViewModel() }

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
                            if (tab == DiJoTab.HOME) {
                                homeViewModel.refresh()
                            }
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
                    onNavigateToLog = { selectedTab = DiJoTab.LOG }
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
