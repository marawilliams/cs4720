package edu.virginia.cs4720.dijo.login

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import edu.virginia.cs4720.dijo.ui.theme.DiJoTheme

class LoginActivity : ComponentActivity() {

    private val navigator: PostLoginNavigator = DefaultPostLoginNavigator
    private val viewModel: LoginViewModel by viewModels {
        LoginViewModelFactory(FirebaseAuthRepository())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (viewModel.isSignedIn()) {
            navigator.openHome(this)
            return
        }

        enableEdgeToEdge()
        setContent {
            LoginScreenContainer(
                viewModel = viewModel,
                onAuthenticated = { navigator.openHome(this@LoginActivity) }
            )
        }
    }
}

@Composable
fun LoginScreenContainer(
    viewModel: LoginViewModel,
    onAuthenticated: () -> Unit
) {
    DiJoTheme {
        LoginRoute(
            viewModel = viewModel,
            onAuthenticated = onAuthenticated
        )
    }
}
