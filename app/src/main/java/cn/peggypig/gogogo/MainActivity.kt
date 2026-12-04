package cn.peggypig.gogogo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import cn.peggypig.gogogo.ui.MainScreen
import cn.peggypig.gogogo.ui.MainViewModel
import cn.peggypig.gogogo.ui.theme.GogogoTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GogogoTheme {
                MainScreen(viewModel)
            }
        }
    }
}
