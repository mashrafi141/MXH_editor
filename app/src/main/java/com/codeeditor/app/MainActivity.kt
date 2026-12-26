package com.codeeditor.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.codeeditor.app.ui.CodeEditorApp
import com.codeeditor.app.ui.theme.CodeEditorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CodeEditorTheme {
                CodeEditorApp()
            }
        }
    }
}
