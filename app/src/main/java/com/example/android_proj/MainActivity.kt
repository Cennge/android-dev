package com.example.android_proj

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel
import com.example.android_proj.paint.EditorState
import com.example.android_proj.paint.PaintApp
import com.example.android_proj.paint.Storage

/** Стан редактора живе у ViewModel, тож малюнок переживає поворот екрана. */
class PaintViewModel(app: Application) : AndroidViewModel(app) {
    val editor = EditorState().apply {
        val saved = Storage.load(app)
        if (saved != null) restore(saved) else loadDemo()
    }

    fun save() = Storage.save(getApplication(), editor.toJson().toString())
}

class MainActivity : ComponentActivity() {
    private val vm: PaintViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PaintApp(vm.editor) }
    }

    override fun onStop() {
        super.onStop()
        vm.editor.stopEditing()
        vm.save() // камера, тема і сітка теж зберігаються
    }
}
