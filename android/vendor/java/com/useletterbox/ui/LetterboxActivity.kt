package com.useletterbox.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.useletterbox.Letterbox
import com.useletterbox.LetterboxChat

/** The chat over the app, as `Letterbox.show()` opens it. */
public class LetterboxActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A new chat screen: at the chat asked for (else their latest, once it opens).
        if (savedInstanceState == null) Letterbox.store?.requestConversation(intent?.getStringExtra(EXTRA_CONVERSATION))
        setContent {
            LetterboxChat(onClose = ::finish, systemBars = true)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Already open: straight to the chat asked for (an alert was tapped), else back to the first screen.
        Letterbox.store?.showConversation(intent.getStringExtra(EXTRA_CONVERSATION))
    }

    public companion object {
        /** The chat to open (from an alert). */
        public const val EXTRA_CONVERSATION: String = "com.useletterbox.CONVERSATION"
    }
}
