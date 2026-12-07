package edu.virginia.cs4720.dijo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.virginia.cs4720.dijo.data.models.Encouragement

private val Cream = Color(0xFFF7F2E7)
private val Ink = Color(0xFF2C352E)
private val ForestDark = Color(0xFF3B4A3F)
private val Hairline = Color(0xFFE2DCB9)
private val MutedText = Color(0xFF6B705C)

@Composable
fun CommunityRoute(
    viewModel: CommunityViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    CommunityScreen(
        state = state,
        onTextChange = viewModel::onTextChange,
        onSubmitClick = viewModel::submitEncouragement,
        onRetry = viewModel::refresh
    )
}

@Composable
fun CommunityScreen(
    state: CommunityUiState,
    onTextChange: (String) -> Unit,
    onSubmitClick: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream)
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "COMMUNITY",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MutedText
            )
            Text(
                text = "Encouragements",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                color = Ink
            )
        }

        // write an encouragement
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, Hairline)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "WRITE AN ENCOURAGEMENT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MutedText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = state.newEncouragementText,
                        onValueChange = onTextChange,
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Say something kind...", color = MutedText) },
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ForestDark,
                            unfocusedBorderColor = Hairline,
                            focusedContainerColor = Cream,
                            unfocusedContainerColor = Cream
                        ),
                        singleLine = true
                    )
                    Button(
                        onClick = onSubmitClick,
                        enabled = !state.isSubmitting && state.newEncouragementText.isNotBlank(),
                        modifier = Modifier.size(52.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestDark,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        if (state.isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Post", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("${state.newEncouragementText.length}/500 · Display name hidden, account ID stored", fontSize = 11.sp, color = MutedText)
                if (state.posted) Text("Encouragement posted", color = ForestDark, fontSize = 12.sp)
                if (state.error != null) {
                    Text(text = state.error!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        }

        Text(
            text = "FROM OTHERS",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MutedText
        )

        if (state.isLoading) CircularProgressIndicator(color = ForestDark)
        state.feedError?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = onRetry) { Text("Retry") }
        }
        if (!state.isLoading && state.feedError == null && state.encouragements.isEmpty()) Text("No encouragements yet. Be the first!", color = MutedText)
        // feed from others
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.encouragements) { item ->
                EncouragementCard(item = item)
            }
        }
    }
}

@Composable
fun EncouragementCard(item: Encouragement) {
    val initial = item.authorName.take(1).uppercase()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, Hairline)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ForestDark),
                contentAlignment = Alignment.Center
            ) {
                Text(text = initial, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = item.authorName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Ink)
                Spacer(Modifier.height(2.dp))
                Text(text = item.text, fontSize = 14.sp, color = Ink)
            }
        }
    }
}
