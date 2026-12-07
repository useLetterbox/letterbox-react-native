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
        if (savedInstanceState == null) openFrom(intent)
        setContent {
            LetterboxChat(onClose = ::finish, systemBars = true)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openFrom(intent)
    }

    /** Straight to a chat when an alert was tapped. */
    private fun openFrom(intent: Intent?) {
        val id = intent?.getStringExtra(EXTRA_CONVERSATION) ?: return
        Letterbox.store?.showConversation(id)
    }

    public companion object {
        /** The chat to open (from an alert). */
        public const val EXTRA_CONVERSATION: String = "com.useletterbox.CONVERSATION"
    }
}
