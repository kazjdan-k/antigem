package ai.alba

import androidx.compose.runtime.Composable
import ai.alba.ui.chat.ChatScreen
import ai.alba.ui.chat.ChatViewModel

@Composable
fun MainNavigation(viewModel: ChatViewModel? = null) {
    if (viewModel != null) {
        ChatScreen(viewModel = viewModel)
    } else {
        ChatScreen()
    }
}
