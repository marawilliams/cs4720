package edu.virginia.cs4720.dijo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import edu.virginia.cs4720.dijo.ui.theme.DiJoTheme

class LogActivity : ComponentActivity() {

    private val viewModel: LogViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LogScreenContainer(viewModel = viewModel)
        }
    }
}

@Composable
fun LogScreenContainer(viewModel: LogViewModel) {
    DiJoTheme {
        LogRoute(viewModel = viewModel)
    }
}
