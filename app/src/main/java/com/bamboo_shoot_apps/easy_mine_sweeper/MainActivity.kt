package com.bamboo_shoot_apps.easy_mine_sweeper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.GameScreen
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.SettingsScreen
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.TutorialScreen
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.theme.Easy_mine_sweeperTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Easy_mine_sweeperTheme {
                App(viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForegroundChanged(true)
    }

    override fun onStop() {
        // アプリが裏に回っている間はタイマーを止める
        viewModel.onForegroundChanged(false)
        super.onStop()
    }
}

/** 画面の切り替え：チュートリアル → 設定 → ゲーム の優先順で 1 つだけ表示する */
@Composable
fun App(vm: GameViewModel) {
    when {
        vm.showTutorial -> TutorialScreen(vm)
        vm.showSettings -> SettingsScreen(vm)
        else -> GameScreen(vm)
    }
}
