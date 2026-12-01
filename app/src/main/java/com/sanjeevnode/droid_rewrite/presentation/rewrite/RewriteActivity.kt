package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity

/** Entry point for PROCESS_TEXT, SEND and the clipboard shortcut. Implemented in the rewrite-flow step. */
class RewriteActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        finish()
    }
}
