package com.bamboo_shoot_apps.easy_mine_sweeper

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.bamboo_shoot_apps.easy_mine_sweeper.audio.Sfx
import com.bamboo_shoot_apps.easy_mine_sweeper.audio.Sound
import com.bamboo_shoot_apps.easy_mine_sweeper.data.Prefs
import com.bamboo_shoot_apps.easy_mine_sweeper.game.AppSettings
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Board
import com.bamboo_shoot_apps.easy_mine_sweeper.game.CellAction
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ChordGesture
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ControlScheme
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Controls
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Difficulty
import com.bamboo_shoot_apps.easy_mine_sweeper.game.GestureTiming
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Outcome
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Phase
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.BoardSession

/** ゲーム全体の状態（進行中の盤面・タイマー・設定・画面の切り替え） */
class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = Prefs(application)
    private val sfx = Sfx(application)

    var settings: AppSettings by mutableStateOf(prefs.load())
        private set

    /** チュートリアルを一度でも終えたか */
    var tutorialDone: Boolean by mutableStateOf(prefs.tutorialDone)
        private set
    var showTutorial: Boolean by mutableStateOf(!prefs.tutorialDone)
        private set
    var showSettings: Boolean by mutableStateOf(false)
        private set

    /** 前回中断したゲーム（進行中のものだけ。なければ null） */
    private val resumed: Resumed? = loadResumed()

    /** いま遊んでいる盤面の難易度（設定を変えても、次のゲームが始まるまではこのまま） */
    var difficulty: Difficulty by mutableStateOf(resumed?.difficulty ?: settings.difficulty)
        private set

    val session = BoardSession(resumed?.board ?: createBoard(settings.difficulty))

    var hintsLeft: Int by mutableIntStateOf(resumed?.hintsLeft ?: settings.difficulty.hints)
        private set
    var elapsedMs: Long by mutableLongStateOf(resumed?.elapsedMs ?: 0L)
        private set

    /** この難易度のベストタイム（記録がなければ 0） */
    var bestMs: Long by mutableLongStateOf(prefs.bestTime(difficulty.key))
        private set
    var newRecord: Boolean by mutableStateOf(false)
        private set

    private var lastTick = SystemClock.elapsedRealtime()
    private var foreground = true

    private fun createBoard(d: Difficulty): Board = Board(d.cols, d.rows, d.mineCount)

    private class Resumed(
        val difficulty: Difficulty,
        val board: Board,
        val elapsedMs: Long,
        val hintsLeft: Int,
    )

    /** 保存してある中断ゲームを読む。壊れている・終了済みなら捨てる。 */
    private fun loadResumed(): Resumed? {
        val saved = prefs.loadGame() ?: return null
        val board = Board.restore(saved.board)
        val d = saved.difficulty
        if (board == null || board.phase != Phase.PLAYING ||
            board.cols != d.cols || board.rows != d.rows || board.mineCount != d.mineCount
        ) {
            prefs.clearGame()
            return null
        }
        return Resumed(d, board, saved.elapsedMs, saved.hintsLeft)
    }

    /**
     * 進行中のゲームを保存する（アプリが裏に回ったとき）。
     * 裏にいる間にタスクキルされても、次の起動で盤面・経過時間・お助け残り回数から再開できる。
     * 開始前・終了後のゲームは保存しない（次の起動は新しい盤面）。
     */
    private fun saveProgress() {
        val board = session.board
        if (board.phase == Phase.PLAYING) {
            prefs.saveGame(Prefs.SavedGame(difficulty, board.serialize(), elapsedMs, hintsLeft))
        } else {
            prefs.clearGame()
        }
    }

    // ---- ゲームの進行 ----

    fun newGame() {
        val d = settings.difficulty
        difficulty = d
        session.reset(createBoard(d))
        hintsLeft = d.hints
        elapsedMs = 0L
        newRecord = false
        bestMs = prefs.bestTime(d.key)
        resumeClock()
    }

    /** メイン盤面からの操作 */
    fun onCellAction(index: Int, action: CellAction): Outcome {
        val board = session.board
        if (board.isFinished) return Outcome.NONE
        tick()
        val outcome = board.perform(
            index,
            action,
            chordOpen = settings.chordOpen,
            chordFlag = settings.chordFlag,
        )
        if (outcome == Outcome.NONE) return outcome
        if (outcome == Outcome.UNDETERMINED) {
            // 盤面は変わっていないので同期は不要。NG の効果音だけ鳴らす
            playOutcome(outcome)
            return outcome
        }
        session.sync()
        playActionOutcome(outcome, action, settings.controls.scheme)
        if (outcome == Outcome.WON) recordWin()
        return outcome
    }

    /** お助け：開けると確定マスが増える安全マス（なければフロンティアの安全マス）を 1 つ開ける */
    fun useHint() {
        val board = session.board
        if (hintsLeft <= 0 || board.isFinished) return
        tick()
        val index = board.hint()
        if (index < 0) return
        hintsLeft--
        session.sync()
        session.highlight = index
        session.ensureVisible(index)
        if (board.phase == Phase.WON) {
            play(Sound.WIN)
            recordWin()
        } else {
            play(Sound.HINT)
        }
    }

    private fun recordWin() {
        val key = difficulty.key
        val previous = prefs.bestTime(key)
        if (previous == 0L || elapsedMs < previous) {
            prefs.setBestTime(key, elapsedMs)
            bestMs = elapsedMs
            newRecord = true
        }
    }

    // ---- タイマー ----

    /** 経過時間を進める。プレイ中かつ画面が見えている間だけ加算する。 */
    fun tick() {
        val now = SystemClock.elapsedRealtime()
        val delta = now - lastTick
        lastTick = now
        if (session.board.phase == Phase.PLAYING && foreground && !showSettings && !showTutorial) {
            elapsedMs += delta.coerceIn(0L, 1000L)
        }
    }

    /** 中断していた時間を数えないよう、タイマーの基準を今に合わせる */
    fun resumeClock() {
        lastTick = SystemClock.elapsedRealtime()
    }

    fun onForegroundChanged(isForeground: Boolean) {
        tick()
        foreground = isForeground
        resumeClock()
        if (!isForeground) saveProgress()
    }

    // ---- 設定・チュートリアル ----

    fun openSettings() {
        tick()
        showSettings = true
    }

    fun closeSettings() {
        showSettings = false
        // 難易度が変わっていたら新しいゲームを始める
        if (settings.difficulty != difficulty) newGame()
        resumeClock()
    }

    fun updateSettings(newSettings: AppSettings) {
        settings = newSettings
        prefs.save(newSettings)
    }

    /**
     * 画面下の「切り替え」ボタン：設定の「割り当てを逆にする」を反転する。
     * 逆にできない操作方法（タップとダブルタップ）では何もせず false を返す。
     */
    fun toggleReversed(): Boolean {
        val controls = settings.controls
        if (!controls.canReverse) return false
        updateSettings(settings.copy(controls = controls.copy(reversed = !controls.reversed)))
        return true
    }

    /** この難易度のベストタイム（設定画面の表示用） */
    fun bestTimeFor(d: Difficulty): Long = prefs.bestTime(d.key)

    fun openTutorial() {
        tick()
        showTutorial = true
    }

    /**
     * チュートリアル完了。選ばれた操作方法、数字を使った確定の設定（動きと 2 つの ON/OFF）、
     * 動きの判定時間を保存してゲームへ。
     */
    fun finishTutorial(
        controls: Controls,
        chordGesture: ChordGesture,
        chordOpen: Boolean,
        chordFlag: Boolean,
        timing: GestureTiming,
    ) {
        updateSettings(
            settings.copy(
                controls = controls,
                chordGesture = chordGesture,
                chordOpen = chordOpen,
                chordFlag = chordFlag,
                timing = timing,
            )
        )
        prefs.tutorialDone = true
        tutorialDone = true
        showTutorial = false
        resumeClock()
    }

    /** チュートリアルを途中で閉じる（設定から見直しているときのみ） */
    fun dismissTutorial() {
        if (!tutorialDone) return
        showTutorial = false
        resumeClock()
    }

    // ---- 効果音 ----

    private val soundHandler = Handler(Looper.getMainLooper())

    /** 遅らせて鳴らす予定の「旗を立てた音」（なければ null） */
    private var pendingFlagSound: Runnable? = null

    /**
     * マスへの操作の結果に合わせて音を鳴らす。
     *
     * 「タップとダブルタップ」方式では、タップで旗を立てた音だけ [FLAG_SOUND_DELAY_MS] 遅らせる。
     * 鳴る前に 2 回目のタップで開けた（ダブルタップだった）ときは、旗の音は鳴らさず、開けた音だけにする。
     */
    fun playActionOutcome(outcome: Outcome, action: CellAction, scheme: ControlScheme) {
        if (action == CellAction.OPEN_FLAGGED) cancelPendingFlagSound()
        if (scheme == ControlScheme.TAP_DOUBLE && action == CellAction.FLAG && outcome == Outcome.FLAGGED) {
            val task = Runnable {
                pendingFlagSound = null
                play(Sound.FLAG)
            }
            pendingFlagSound = task
            soundHandler.postDelayed(task, FLAG_SOUND_DELAY_MS)
        } else {
            playOutcome(outcome, chord = action == CellAction.CHORD)
        }
    }

    private fun cancelPendingFlagSound() {
        pendingFlagSound?.let { soundHandler.removeCallbacks(it) }
        pendingFlagSound = null
    }

    fun playOutcome(outcome: Outcome, chord: Boolean = false) {
        when (outcome) {
            Outcome.OPENED -> play(if (chord) Sound.CHORD else Sound.OPEN)
            Outcome.FLAGGED -> play(Sound.FLAG)
            Outcome.UNFLAGGED -> play(Sound.UNFLAG)
            Outcome.EXPLODED -> play(Sound.BOOM)
            Outcome.WON -> play(Sound.WIN)
            Outcome.UNDETERMINED -> play(Sound.NG)
            Outcome.NONE -> Unit
        }
    }

    private fun play(sound: Sound) {
        if (settings.sound) sfx.play(sound)
    }

    override fun onCleared() {
        soundHandler.removeCallbacksAndMessages(null)
        sfx.release()
        super.onCleared()
    }

    private companion object {
        /** 「タップとダブルタップ」方式で、タップで旗を立てた音を遅らせる時間 */
        const val FLAG_SOUND_DELAY_MS = 200L
    }
}
