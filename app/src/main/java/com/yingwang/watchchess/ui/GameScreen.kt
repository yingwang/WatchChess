package com.yingwang.watchchess.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.util.Log
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyColumnDefaults
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import com.yingwang.watchchess.R
import com.yingwang.watchchess.ai.ChessAI
import com.yingwang.watchchess.ai.FairyEngine
import com.yingwang.watchchess.ai.GameVerdict
import com.yingwang.watchchess.ai.localVerdict
import com.yingwang.watchchess.ai.settleVerdict
import com.yingwang.watchchess.ai.toFen
import com.yingwang.watchchess.ai.toUci
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import com.yingwang.watchchess.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import kotlin.math.atan2
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

// ── Colors ─────────────────────────────────────────────────────────────────

private val BoardBg = Color(0xFFF1EDE3)
// 格线用中性的暖灰，不再带青绿：界面换成「甲 · 纯黑清简」之后，青绿只会跟蓝色的光标打架。
private val GridColor = Color(0xFF6F6A60)
// 两方棋子照象棋的老规矩：同一种浅色子面，红方朱砂字，黑方墨字，字外各勾一道同色圈。
// 1.0.6 曾把两方改成墨青浅子与深蓝深子，殿下 2026-09-26 看了说不像象棋，要「白底黑字、
// 白底红字」。子面比棋盘略暖一些，再垫一圈很淡的影子，免得浅子融进象牙白的盘里。
private val PieceFace = Color(0xFFFFF8E8)
private val PieceShadow = Color(0x2A000000)
private val RedPiece = Color(0xFFB8322A)
private val BlackPiece = Color(0xFF1E2326)
// 手表一系用蓝（2026-12-06 定的设计语言，界面选了「甲 · 纯黑清简」）：光标、选中、落点、
// 自己那一步都是同一种蓝；对方刚走的那一步换成琥珀，跟蓝色一眼分得开。
private val Accent = Color(0xFF5B8AF8)
private val SelectedRing = Accent
private val LegalDot = Color(0xB35B8AF8)
private val OpponentMoveColor = Color(0xFFE0A33A)
private val OwnMoveColor = Accent
private val CursorRing = Accent

// 菜单一套青瓷色。殿下 2026-09-20 选的方向：底色是很深的墨青，按钮同色系里稍亮一档，
// 描一道极细的浅线，当前选中的那一个填汝窑那种偏灰的蓝绿。
// 红方黑方不再各配红黑两色，她说了「不用特意用红色黑色，都按钮就是同一」，所以整套
// 界面里按钮只有两副长相：寻常的和选中的。棋盘本身不动，木色照旧。
//
// 2026-12-06 换成「甲 · 纯黑清简」：底色纯黑，菜单后面不再透出棋盘；按钮是深蓝灰的圆角卡片，
// 不描边，名字靠左、当前的值靠右；要紧的那一个（继续、继续下、再来一局、知道了、当前难度）
// 填蓝色渐变。殿下从三种样稿里挑的这一种，样稿在 .work/design-language-1206/watch-ui-v1.png。
private val MenuBg = Color(0xFF000000)
private val BtnFill = Color(0xFF1C2230)
private val BtnText = Color(0xFFE9EDF5)
private val BtnTextOff = Color(0xFF5C6475)
private val BtnValue = Color(0xFF8EA9F5)
private val PrimaryTop = Color(0xFF5B8AF8)
private val PrimaryBottom = Color(0xFF2B42B5)
private val PrimaryText = Color(0xFFFFFFFF)
private val MenuHeading = Color(0xFFB4BED6)
private val MenuDim = Color(0xFF8B93A7)

// 按钮占屏宽的比例。表是圆的，越往上下两端可用的宽度越窄，通栏的按钮排到最下面
// 左右两角就被圆边切掉，殿下 2026-09-20 看见的正是这个。收到这个比例再配上药丸形的
// 圆角，最下面那一个也进得来。
private const val BTN_WIDTH = 0.76f
private val BTN_HEIGHT = 36.dp
// 文字行的宽度上限。铺满屏宽的那几行在圆屏上端会被切掉首尾字符，见 CenteredLine。
private const val CONTENT_WIDTH = 0.86f

// 表冠：累计到这个像素量算走一格。数值越大越钝，转同样的角度走的格子越少。
// 2026-09-20 殿下试了两轮都说偏快，先从 45 调到 68，仍嫌敏感，再调到 105。
private const val ROTARY_STEP = 105f

/**
 * 可滚动那几屏的内边距。
 *
 * 2026-09-22 Play 以「Watch shapes」与「Wear font size」两条退回 vc10，说的是内容会被
 * 屏幕边缘切掉。圆屏上越靠近上下两端可用的宽度越窄，首尾两项若紧贴着边就会被切；系统
 * 字号调大之后更明显。这里按屏幕自身的尺寸留边，不写死数值，因为表的直径从 320 到 454
 * 都有。右侧那条位置指示条也占地方，横向这一份同时把它让开。
 */
/**
 * 列表边缘的缩放与淡出。
 *
 * 默认参数在贴到上下两端时仍留着一半的不透明度，条目那时已经探到圆外，看上去就是被切了
 * 一刀。这里把边缘处的不透明度压到零、比例压到四成，条目在走到会被切的位置之前就已经
 * 完全隐去。测下来滚动过程中落在圆外的内容像素从一千多降到个位数。
 */
@Composable
private fun edgeFadeParams() = ScalingLazyColumnDefaults.scalingParams(
    edgeScale = 0.35f,
    edgeAlpha = 0f,
    minTransitionArea = 0.4f,
    maxTransitionArea = 0.8f,
)

@Composable
private fun scrollPadding(): PaddingValues {
    val cfg = LocalConfiguration.current
    val w = cfg.screenWidthDp.dp
    val h = cfg.screenHeightDp.dp
    return if (cfg.isScreenRound) PaddingValues(horizontal = w * 0.09f, vertical = h * 0.12f)
    else PaddingValues(horizontal = w * 0.06f, vertical = h * 0.06f)
}

// 上手提示只在装上之后的第一局出现一次，看过就记下来，之后不再打扰。
private const val PREFS_NAME = "watchchess"
private const val PREF_HELP_SEEN = "help_seen"
/** 对局用时，秒。随棋谱一起存，离开应用那段不算。 */
private const val PREF_ELAPSED = "elapsed_sec"
/** 棋盘底下那行记谱停留多久，之后换回用时。 */
private const val MOVE_BANNER_MS = 4000L
/**
 * 最后一着落下之后，终局页晚这么久才盖上来。原先同一刻就盖住棋盘，被将死的人看不到对方
 * 走的是哪一步；先让那一步的圈和底下的记谱露一会儿。
 */
private const val GAME_OVER_SHEET_DELAY_MS = 1500L
/**
 * 选中一枚子之后，这么久之内再点屏幕不算数。第二段的第一个落点一进来就亮着，连点两下
 * 或者转表冠时手掌擦一下屏幕，这一步就直接走出去了。
 */
private const val PICK_TAP_GUARD_MS = 300L
private val ClockColor = Color(0xFF8B93A7)
private const val PREF_BGM_ON = "bgm_on"
private const val PREF_SFX_ON = "sfx_on"

// ── Difficulty ─────────────────────────────────────────────────────────────

/**
 * 一档难度要同时配两套参数，因为下棋的可能是两个引擎。
 *
 * Fairy-Stockfish 那边用结点数封顶。结点数与机器快慢无关，同一档在哪台机器上都是同样
 * 的棋力，时间上限只是兜底，免得一步棋想太久把表烤热。内置那个 Kotlin 引擎则仍按深度与
 * 时限走，它只在外部引擎起不来的时候顶上。
 */
private data class Difficulty(
    /** 档位名要跟着系统语言走，所以存资源 id 不存字面量。 */
    val nameRes: Int,
    val depth: Int,
    val timeMs: Long,
    val nodes: Long,
    /**
     * 挑着法时容许比最优着差多少（百分兵）。
     * 主要是给「同一局面换一着」留出候选，不是拿来削弱棋力的，所以给得很窄。
     * 真要让入门那档更好赢，往上调这个数就是，那是现成的旋钮。
     */
    val spreadCp: Int,
)

// 这四组数字是在表上量出来的，不是估的。中局局面下实测：
//   五万结点  用时 1.4 秒  搜到第 11 层
//   二十万结点 用时 5.9 秒  搜到第 16 层
//   四十二万   用时 11.9 秒 仍是第 16 层
// 可见两件事。一是原先给高级设的三百万结点从来没跑到过，十二秒只够四十二万，封顶的
// 一直是时间不是结点；二是中级与高级都停在第 16 层，多花的六秒一层都没多搜，这两档
// 其实一样强。2026-09-20 殿下也说偏慢。
// 所以改成让结点数真正生效，时间只当兜底，四档按大约三到四倍递进，每档差两层上下。
//
// 2026-09-20 一度把高级提到六十万结点、十五秒，实测能到第 15 层（二十五万是第 13 层，
// 一百二十万仍是第 15 层，多花十秒白花）。但当天殿下试过之后说十五秒等得太久，遂调回
// 二十五万、七秒。这一档的上限不是算力，是人愿意在表上等多久。
private val DIFFICULTIES = listOf(
    Difficulty(R.string.level_beginner, depth = 3, timeMs = 800, nodes = 2_000, spreadCp = 60),
    Difficulty(R.string.level_easy, depth = 5, timeMs = 1500, nodes = 20_000, spreadCp = 30),
    Difficulty(R.string.level_medium, depth = 6, timeMs = 3000, nodes = 80_000, spreadCp = 15),
    Difficulty(R.string.level_hard, depth = 8, timeMs = 7000, nodes = 250_000, spreadCp = 8),
)

private data class Snapshot(val board: Board, val move: Move)
/** 结局文案带的是资源 id 不是成品字串，好让它跟着系统语言走。 */
private data class TurnResult(val move: Move?, val messageRes: Int?)

// ── Helpers ────────────────────────────────────────────────────────────────

/**
 * 一格多大。
 *
 * 圆屏上真正的限制不是棋盘的外框，而是四个角上的车会不会被圆边切掉。角上棋子的中心
 * 离盘心是 sqrt(4^2 + 4.5^2) 约 6.02 格，棋子本身半径 0.43 格，所以只要
 * (6.02 + 0.43) * 格宽 不超过半径，就一个子都不会缺。426 像素的屏幕半径 213，
 * 算下来格宽上限约 33 像素，对应除数 12.9。取 13.0 留一点余量。
 * 原先是 14.2，盘子偏小，四周空了一圈，殿下 2026-09-20 说「边上还有一点点空隙，
 * 再铺满一点」。现在一格从 30 像素涨到约 32.8，整盘大了一成。
 */
/**
 * 一格多大。
 *
 * 原先一律取短边的十三分之一。2026-09-22 Play 以「Watch shapes」退回 vc10，附的截图里
 * 木底的四个角明显探到圆外去了，角上那两个車也压在边缘上。原因是圆屏能显示的是内切圆
 * 而不是整块方形：画出来的木底连边是 8.96 格宽、9.96 格高，它的半对角线约 6.70 格，
 * 按短边十三分之一算出来是 219 像素，而半径只有 213，正好差这一点。
 *
 * 所以圆屏上改由半对角线定尺寸，再留 3% 余量。方屏维持原样，那里整块方形都能用。
 */
private fun cellForRound(w: Float, h: Float, round: Boolean): Float {
    val plain = min(w, h) / 13.0f
    if (!round) return plain
    val r = min(w, h) / 2f * 0.97f
    val halfDiag = sqrt(8.96f * 8.96f + 9.96f * 9.96f) / 2f
    return min(plain, r / halfDiag)
}

private fun vibrate(context: Context, ms: Long = 30) {
    val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
    else @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
}

private fun vibrateDouble(context: Context) {
    val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
    else @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 40, 60, 40), -1))
}

// ── Sound ──────────────────────────────────────────────────────────────────

private class GameSounds(private val context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val moveId = pool.load(context, R.raw.move_piece, 1)
    private val captureId = pool.load(context, R.raw.capture_piece, 1)
    // 报子音。单字「将」在普通话里有两读，合成出来听着含糊，所以报的是「将军」，
    // 也是棋盘上真正会喊的那一句。
    private val sayCaptureId = pool.load(context, R.raw.say_capture, 1)
    private val sayCheckId = pool.load(context, R.raw.say_check, 1)

    // 背景音乐按游戏声音标注，开始放之前先向系统要音频焦点。原先不要焦点，表上别的应用
    // 正通过耳机放着音乐或播客时，一打开象棋两路声音就叠在一起，对方既不暂停也不压低。
    private val appContext = context.applicationContext
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val bgmAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(bgmAttributes)
        .setOnAudioFocusChangeListener({ onFocusChange(it) }, Handler(Looper.getMainLooper()))
        .build()
    private var focusHeld = false
    // 此刻界面要不要背景音乐：startBgm 置真，stopBgm 置假。焦点被短暂拿走又还回来时，
    // 据此决定接不接着放，免得已经退出对局了它又自己响起来。
    private var bgmWanted = false
    // 耳机拔掉或蓝牙断开时系统发这条广播，音乐若不停就会改从表的扬声器外放。
    private var noisyRegistered = false
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) stopBgm()
        }
    }

    // 背景音乐播放器。MediaPlayer 有个脾气：还没 start 过就 pause，它会报错进入 Error
    // 状态，之后再 start 也不出声。1.0.5 加了「退到后台就停音乐」，停在菜单页（音乐
    // 本来就没开始）时抬腕放腕一下就踩中这条，此后整局都没音乐，殿下 2026-09-26 发现
    // 「音乐打开之后好像没有音乐了」。所以只在真在放的时候才 pause；万一还是进了 Error，
    // 就把它丢掉，下次要放时重建一个。
    private var bgm: android.media.MediaPlayer? = createBgm()

    // 带上 bgmAttributes 建播放器，焦点请求与实际出声才是同一种用途。会话号取不到时（返回 -1）
    // 按 0 传，由系统自己生成，跟不带属性的那个 create 一样处理。
    private fun createBgm(): android.media.MediaPlayer? =
        android.media.MediaPlayer.create(
            context, R.raw.background_music, bgmAttributes, audioManager.generateAudioSessionId().coerceAtLeast(0),
        )?.apply {
            isLooping = true; setVolume(BGM_VOLUME, BGM_VOLUME)
            setOnErrorListener { mp, what, extra ->
                Log.w("WatchChess", "bgm error $what/$extra, recreating")
                mp.release()
                if (bgm === mp) bgm = null
                true
            }
        }

    // 这两个开关要记住。2026-09-22 殿下说调试的时候把音乐音效关了，翻出来才发现关了
    // 也白关：它们只存在内存里，应用一重启就又回到开着。菜单里明明有这个开关，关掉之后
    // 下次打开还响，那这个开关等于没有。存进跟存档、帮助提示同一个 SharedPreferences。
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var sfxOn = prefs.getBoolean(PREF_SFX_ON, true)

    // 背景音乐默认开着。2026-09-20 先按殿下的话关成默认不开，当天她改了主意说还是
    // 默认开，所以改回来。菜单里开关仍在，随时可关。
    var bgmOn = prefs.getBoolean(PREF_BGM_ON, true)

    fun startBgm() {
        bgmWanted = true
        if (!bgmOn) return
        // 先拿到焦点再出声；拿不到（比如正在通话）就不放。
        if (!focusHeld) {
            focusHeld = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (focusHeld) playBgm()
    }
    /** 停音乐，同时交还焦点、撤掉耳机断开的监听。离开对局、退到后台、关掉开关都走这里。 */
    fun stopBgm() {
        bgmWanted = false
        pauseBgm()
        if (noisyRegistered) {
            runCatching { appContext.unregisterReceiver(noisyReceiver) }
            noisyRegistered = false
        }
        if (focusHeld) {
            audioManager.abandonAudioFocusRequest(focusRequest)
            focusHeld = false
        }
    }
    private fun playBgm() {
        if (bgm == null) bgm = createBgm()
        // 音量每次都设回原值：压低过一次之后，焦点回来时要恢复。
        bgm?.setVolume(BGM_VOLUME, BGM_VOLUME)
        bgm?.start()
        if (!noisyRegistered) {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            // 安卓 13 起动态注册要写明导不导出。这是系统广播，不导出照样收得到。
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                appContext.registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            else appContext.registerReceiver(noisyReceiver, filter)
            noisyRegistered = true
        }
    }
    private fun pauseBgm() { bgm?.let { if (it.isPlaying) it.pause() } }
    private fun onFocusChange(change: Int) {
        when (change) {
            // 焦点还回来了：只在界面仍要音乐、开关也开着的时候接着放，音量回到原值。
            AudioManager.AUDIOFOCUS_GAIN -> if (bgmWanted && bgmOn) playBgm()
            // 导航播报这类短暂插话：压低就够，不必停。
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> bgm?.setVolume(BGM_DUCK_VOLUME, BGM_DUCK_VOLUME)
            // 来电、语音助手这类短暂占用：先停，焦点回来再接着放。
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pauseBgm()
            // 别的应用开始放自己的音乐，长期拿走了焦点：停下并交还，不再自己接着放，
            // 下次回到对局或重新打开音乐时再去要。
            AudioManager.AUDIOFOCUS_LOSS -> stopBgm()
        }
    }
    fun toggleBgm(): Boolean {
        bgmOn = !bgmOn
        if (bgmOn) startBgm() else stopBgm()
        prefs.edit().putBoolean(PREF_BGM_ON, bgmOn).apply()
        return bgmOn
    }
    fun toggleSfx(): Boolean {
        sfxOn = !sfxOn
        prefs.edit().putBoolean(PREF_SFX_ON, sfxOn).apply()
        return sfxOn
    }
    fun playMove() { if (sfxOn) pool.play(moveId, 0.6f, 0.6f, 1, 0, 1f) }
    fun playCapture() { if (sfxOn) pool.play(captureId, 0.8f, 0.8f, 1, 0, 1f) }
    fun sayCapture() { if (sfxOn) pool.play(sayCaptureId, SAY_CAPTURE_VOLUME, SAY_CAPTURE_VOLUME, 2, 0, 1f) }
    fun sayCheck() { if (sfxOn) pool.play(sayCheckId, SAY_CHECK_VOLUME, SAY_CHECK_VOLUME, 2, 0, 1f) }
    fun release() { stopBgm(); bgm?.release(); bgm = null; pool.release() }

    private companion object {
        const val BGM_VOLUME = 0.15f
        const val BGM_DUCK_VOLUME = 0.05f
        // 人声报子原先按 1.0 放，而两段录音的峰值本就接近满幅，比落子声响出十几分贝，
        // 在手腕的扬声器上最扎耳。量过四个文件出声部分的均方根：落子 0.096，吃子 0.168，
        // 「吃」0.324，「将军」0.265。落子声按 0.6 放，出来约 0.058；两句人声各按下面的
        // 系数放，出来也落在 0.058 上下，跟落子声同一档。
        const val SAY_CAPTURE_VOLUME = 0.18f
        const val SAY_CHECK_VOLUME = 0.22f
    }
}

// ── Root ───────────────────────────────────────────────────────────────────

@Composable
fun GameScreen() {
    var screen by remember { mutableStateOf("menu") } // menu | game
    var diffIdx by remember { mutableIntStateOf(1) }
    // 人执哪一方。象棋红先，所以执黑就是后手，开局要先让引擎走一步。
    var playerColor by remember { mutableStateOf(PieceColor.RED) }
    // startGame 里没法直接叫 aiMove（它定义在后面），用一个计数触发。
    var aiMoveTrigger by remember { mutableIntStateOf(0) }

    var board by remember { mutableStateOf(Board.createInitialBoard()) }
    var selectedPos by remember { mutableStateOf<Position?>(null) }
    var legalMoves by remember { mutableStateOf<List<Move>>(emptyList()) }
    var lastMove by remember { mutableStateOf<Move?>(null) }
    var moveHistory by remember { mutableStateOf(listOf<Move>()) }
    var undoStack by remember { mutableStateOf(listOf<Snapshot>()) }
    var aiThinking by remember { mutableStateOf(false) }
    // 存资源 id，画的时候才解析成当前语言的字。
    var gameOverMsg by remember { mutableStateOf<Int?>(null) }
    // 终局的缘由：将死、困毙，或是引擎按规则裁定（长将、长捉、重复）。
    var gameOverReason by remember { mutableStateOf<Int?>(null) }
    // 终局页点了「查看棋盘」就收起；再点一下棋盘它又回来。
    var resultDismissed by remember { mutableStateOf(false) }
    // 终局之后过了 GAME_OVER_SHEET_DELAY_MS，终局页才出来。
    var sheetDelayDone by remember { mutableStateOf(false) }
    // 刚走的那一着的记谱。走完在棋盘底下停几秒，回到前台时再显示一次，抬腕就知道局面。
    var lastMoveText by remember { mutableStateOf<String?>(null) }
    var moveBanner by remember { mutableStateOf<String?>(null) }
    var bannerTick by remember { mutableIntStateOf(0) }
    var retryNeeded by remember { mutableStateOf(false) }
    var gameStartTime by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var moveCount by remember { mutableIntStateOf(0) }
    var showMenu by remember { mutableStateOf(false) }
    // 上手提示。第一次开局时自动压在棋盘上，点掉之后再也不自己出现，想回看走长按菜单。
    var showHelp by remember { mutableStateOf(false) }
    var cursorIdx by remember { mutableIntStateOf(0) }
    var cancelledPiece by remember { mutableStateOf<Position?>(null) }
    // 上一次选中棋子的时刻（uptime 毫秒），见 PICK_TAP_GUARD_MS。
    var pickedAtMs by remember { mutableLongStateOf(0L) }
    // 这一局里每个局面走过哪些着法。键是局面本身，值是从这个局面走出去过的着法。
    // 引擎是死的，同一个局面会照原样再走一遍，两边来回推就卡住了，所以记下来让它换一着。
    // 只在本局有效，开新局清空。
    val playedFrom = remember { mutableMapOf<String, MutableSet<String>>() }
    // 每走一步之后的局面，跟着法历史一一对应，所以悔棋时一起回退，不会数错。
    // 仅记录盘面；裁决用引擎收到的完整 moveHistory，不以重复次数直接判和。
    var positionHistory by remember { mutableStateOf(listOf<String>()) }
    var rotaryAcc by remember { mutableFloatStateOf(0f) }

    val context = LocalContext.current
    // 记谱按表的系统语言：中文用纵线记谱，其余用 WXF 字母。
    val chineseNotation = remember { context.resources.configuration.locales[0].language == "zh" }
    val lifecycleOwner = LocalLifecycleOwner.current
    var foreground by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    val scope = rememberCoroutineScope()
    val searches = remember { GameSearchSession() }
    val sounds = remember { GameSounds(context) }
    // 初值取自 GameSounds，它已经从 SharedPreferences 读过了；这里再写死 true 的话，
    // 菜单上显示的开关状态会跟实际响不响对不上。声明要排在 sounds 之后才读得到。
    var bgmOn by remember { mutableStateOf(sounds.bgmOn) }
    var sfxOn by remember { mutableStateOf(sounds.sfxOn) }
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    var saveReady by remember { mutableStateOf(false) }
    var lastSaved by remember { mutableStateOf(prefs.getString("saved_game_v1", null)) }
    var ai by remember { mutableStateOf(ChessAI(maxDepth = 3, timeLimit = 2000, quiescenceDepth = 2)) }

    // 引擎跑在一个外部进程里。它起不来的情形是有的（包里没带、系统不让执行），
    // 这时由内置那个 Kotlin 引擎接着下，将死与困毙在本地判，长将、长捉与重复在这条路上
    // 不判。引擎在跑却裁决失败时先暂停让人重试，重试仍失败也同样改由本地接着下，见 aiMove。
    //
    // 菜单中保留预热进程；取消正在进行的搜索时回收进程，下次求着自动重启。
    val engine = remember { FairyEngine(context) }
    var engineReady by remember { mutableStateOf(false) }
    // 应用一打开就先把引擎热起来，别等到开局才启动。它启动加握手要一秒七，摆在开局
    // 那一刻就正好压在第一步棋上，殿下 2026-09-20 说的「感觉有点偏慢」多半是这一下。
    // 挑难度那几秒足够它准备好。现在它常驻也就八十多兆，表上还有五百多兆余量，扛得住。
    LaunchedEffect(foreground) {
        if (!foreground) {
            searches.invalidate()
            aiThinking = false
            sounds.stopBgm()
            withContext(NonCancellable + Dispatchers.IO) {
                searches.withEngine { engine.stop() }
            }
            engineReady = false
            return@LaunchedEffect
        }
        searches.withEngine { engineReady = engine.start() }
        if (screen == "game") {
            sounds.startBgm()
            if (gameOverMsg == null) aiMoveTrigger++
        }
        if (!engineReady) Log.w("WatchChess", "engine unavailable: ${engine.lastError}")
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (!foreground) {
                searches.invalidate(); aiThinking = false; sounds.stopBgm()
                // 离开时记下用时，回来接着算，中间那段不计。存档还没恢复完时 elapsedSec 仍是 0，
                // 这时写进去会把存着的用时盖掉，恢复那边随后读到的就是 0。
                if (saveReady) prefs.edit().putInt(PREF_ELAPSED, elapsedSec).apply()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            searches.invalidate()
            sounds.release()
            scope.launch(NonCancellable + Dispatchers.IO) { searches.withEngine { engine.stop() } }
        }
    }

    // 用时只在前台、对局进行中走动。原先是「现在减开局时刻」，离开应用十分钟再回来，
    // 那十分钟也算进去了；现在离开就停，用时随棋谱存起来，回来接着数。
    LaunchedEffect(screen, gameOverMsg, foreground) {
        if (screen == "game" && gameOverMsg == null && foreground) {
            while (true) { delay(1000); elapsedSec++ }
        }
    }
    LaunchedEffect(bannerTick) {
        if (bannerTick > 0) { delay(MOVE_BANNER_MS); moveBanner = null }
    }
    // 回到前台时把刚才那一着再亮几秒，抬腕回来就看得懂局面。
    LaunchedEffect(foreground) {
        if (foreground && screen == "game" && lastMoveText != null) { moveBanner = lastMoveText; bannerTick++ }
    }
    // 终局页晚一点出来，先让最后那一着的圈和底下的记谱被看见。这段时间里棋已经下完，
    // 点和转本来就不动棋（见 onConfirm、onRotary），点棋盘也只是叫终局页回来。
    // 结局一清空（再来一局、悔棋）就复位，下一次终局重新等。
    LaunchedEffect(gameOverMsg) {
        sheetDelayDone = false
        if (gameOverMsg != null) { delay(GAME_OVER_SHEET_DELAY_MS); sheetDelayDone = true }
    }

    fun startGame(difficulty: Int, side: PieceColor) {
        searches.invalidate()
        diffIdx = difficulty
        playerColor = side
        val d = DIFFICULTIES[difficulty]
        val qDepth = if (d.depth >= 6) 3 else 2
        ai = ChessAI(maxDepth = d.depth, timeLimit = d.timeMs, quiescenceDepth = qDepth)
        board = Board.createInitialBoard()
        selectedPos = null; legalMoves = emptyList(); lastMove = null
        moveHistory = emptyList(); undoStack = emptyList()
        aiThinking = false; gameOverMsg = null; retryNeeded = false; showMenu = false
        playedFrom.clear(); positionHistory = listOf(board.toFen())
        gameStartTime = System.currentTimeMillis(); elapsedSec = 0; moveCount = 0
        gameOverReason = null; resultDismissed = false; lastMoveText = null; moveBanner = null
        screen = "game"; sounds.startBgm()
        // 第一次开局时把操作说明摆出来，就在人正要动手的那一刻，不必他自己去找。
        if (!prefs.getBoolean(PREF_HELP_SEEN, false)) {
            showHelp = true
            prefs.edit().putBoolean(PREF_HELP_SEEN, true).apply()
        }
        // 象棋红先。人执黑就是后手，开局得先让引擎替红走一步。
        if (side == PieceColor.BLACK) aiMoveTrigger++
    }

    /** 将死和困毙可立即判断；重复须交给引擎检查完整棋谱及长将、长捉责任。 */
    fun checkGameOver(b: Board): Int? {
        b.noLegalMoveWinner()?.let {
            return if (it == PieceColor.RED) R.string.result_red_wins else R.string.result_black_wins
        }
        return null
    }

    /** 无子可走的一方，被将着就是将死，否则是困毙。 */
    fun matedReason(b: Board): Int =
        if (b.isInCheck(b.currentPlayer)) R.string.reason_checkmate else R.string.reason_no_moves

    fun aiMove() {
        if (gameOverMsg != null || aiThinking || screen != "game" || !foreground) return
        // 轮到玩家时这一次只是补一次裁决（恢复存档、回到前台、轻点重试），电脑并不在想棋。
        // 原先照样置 aiThinking，冷启动那一两秒顶上写「思考中」，光标不出现，点和转都不理。
        // 现在让它在后台静默跑完，不改状态行，也不挡输入；人若抢先走了一步，新的那次求着会
        // 把它作废，结果不会落到新局面上。已经有一次在跑就不再起第二次：冷启动时恢复存档与
        // 引擎热好会各触发一次，后一次若把前一次取消，正在答话的引擎会被杀掉再重启一遍。
        val verdictOnly = board.currentPlayer == playerColor
        if (verdictOnly && searches.busy) return
        // 这一次是不是在重试。重试时引擎仍裁决不了，就改由本地判，见 settleVerdict。
        val retrying = retryNeeded
        retryNeeded = false
        if (!verdictOnly) aiThinking = true
        val searchBoard = board
        val searchHistory = moveHistory.toList()
        val fallbackAi = ai
        val d = DIFFICULTIES[diffIdx]
        val positionKey = searchBoard.toFen()
        val alreadyPlayed = playedFrom[positionKey].orEmpty().toSet()
        searches.search(scope, compute = {
            // 取消旧搜索会关闭旧进程；下一次调用在同一把锁内重新启动，避免协议串线。
            // 一步棋里最多重启一次：起不来的引擎每试一回都可能等满握手时限，不值得试两遍。
            var startTried = false
            suspend fun judge(history: List<Move>, position: () -> Board): GameVerdict {
                if (!engine.isRunning && !startTried) { startTried = true; engineReady = engine.start() }
                val answer = if (engine.isRunning) engine.adjudicate(history) else null
                return settleVerdict(answer, retrying) { position().localVerdict() }
            }
            val before = judge(searchHistory) { searchBoard }
            if (before != GameVerdict.ONGOING) return@search TurnResult(null, before.messageRes)
            // Returning from the background may only require retrying adjudication after an AI move.
            if (searchBoard.currentPlayer == playerColor) return@search TurnResult(null, null)
            // 引擎没在跑时 findBestMove 直接返回 null；中途死了也一样。两种情形都由内置的接着下。
            val move = engine.findBestMove(
                searchBoard, searchHistory, d.nodes, d.timeMs,
                d.spreadCp,
                alreadyPlayed,
            ) ?: withContext(Dispatchers.Default) { fallbackAi.findBestMove(searchBoard, searchHistory) }
            if (move == null) return@search TurnResult(null, R.string.engine_no_move)
            val after = judge(searchHistory + move) {
                searchBoard.makeMove(move).also { it.currentPlayer = searchBoard.currentPlayer.opposite() }
            }
            TurnResult(move, after.messageRes)
        }, applyResult = { result ->
            val move = result.move
            val transientFailure = result.messageRes == R.string.result_unavailable || result.messageRes == R.string.engine_no_move
            if (screen == "game" && board === searchBoard) retryNeeded = transientFailure
            if (move == null && screen == "game" && board === searchBoard) {
                gameOverMsg = result.messageRes.takeUnless { transientFailure }
                // 引擎不在时这一路的结局来自本地判，那就是将死或困毙，不是规则裁定。
                if (gameOverMsg != null) gameOverReason = if (checkGameOver(board) != null) matedReason(board) else R.string.reason_rules
            }
            if (move != null && screen == "game" && board === searchBoard) {
                playedFrom.getOrPut(positionKey) { mutableSetOf() }.add(move.toUci())
                undoStack = undoStack + Snapshot(board, move)
                val text = moveNotation(board, move, chineseNotation)
                val nb = board.makeMove(move); nb.currentPlayer = board.currentPlayer.opposite()
                board = nb; lastMove = move; moveHistory = moveHistory + move
                lastMoveText = text; moveBanner = text; bannerTick++
                positionHistory = positionHistory + nb.toFen()
                val mated = checkGameOver(board)
                gameOverMsg = mated ?: result.messageRes.takeUnless { transientFailure }
                val callCheck = gameOverMsg == null && board.isInCheck(board.currentPlayer)
                // 吃子又将军时只报「将军」，两句一起报会叠在一处听不清，见 onTap。
                if (move.isCapture()) { sounds.playCapture(); if (!callCheck) sounds.sayCapture(); vibrateDouble(context) }
                else { sounds.playMove(); vibrate(context) }
                if (gameOverMsg != null) {
                    gameOverReason = if (mated != null) matedReason(board) else R.string.reason_rules
                    // 棋已经下完，不能再挂着「轻点重试」：那一下只会叫 aiMove，而它见终局就直接返回。
                    retryNeeded = false
                    vibrate(context, 100)
                } else if (callCheck) { sounds.sayCheck(); vibrateDouble(context) }
            }
        }, finished = { aiThinking = false })
    }

    fun returnToMenu() {
        searches.invalidate()
        aiThinking = false
        showMenu = false
        sounds.stopBgm()
        screen = "menu"
    }

    fun undo() {
        if (aiThinking) return
        val keep = undoHistorySize(moveHistory, playerColor) ?: return
        searches.invalidate()
        board = undoStack[keep].board
        undoStack = undoStack.take(keep); moveHistory = moveHistory.take(keep)
        positionHistory = positionHistory.take(keep + 1)
        gameOverMsg = null; gameOverReason = null; resultDismissed = false
        retryNeeded = false
        playedFrom.clear()
        undoStack.filter { it.move.piece.color != playerColor }.forEach {
            playedFrom.getOrPut(it.board.toFen()) { mutableSetOf() }.add(it.move.toUci())
        }
        lastMove = moveHistory.lastOrNull(); selectedPos = null; legalMoves = emptyList()
        lastMoveText = undoStack.lastOrNull()?.let { moveNotation(it.board, it.move, chineseNotation) }
        moveBanner = null
        moveCount = moveHistory.count { it.piece.color == playerColor }
        vibrate(context, 20); showMenu = false
    }

    fun onTap(pos: Position) {
        if (aiThinking || gameOverMsg != null || retryNeeded || !foreground) return
        val moveToMake = legalMoves.find { it.to == pos }
        if (moveToMake != null) {
            undoStack = undoStack + Snapshot(board, moveToMake)
            val text = moveNotation(board, moveToMake, chineseNotation)
            val nb = board.makeMove(moveToMake); nb.currentPlayer = board.currentPlayer.opposite()
            board = nb; lastMove = moveToMake; moveHistory = moveHistory + moveToMake
            lastMoveText = text; moveBanner = text; bannerTick++
            positionHistory = positionHistory + nb.toFen()
            selectedPos = null; legalMoves = emptyList(); moveCount++
            gameOverMsg = checkGameOver(board)
            // 吃子又将军时只报「将军」。音效池只有两路，落子声、「吃」、「将军」三样一齐响，
            // 落子声被挤掉，剩下两句人声叠在一处听不清。将军是更要紧的那一句。
            val callCheck = gameOverMsg == null && board.isInCheck(board.currentPlayer)
            if (moveToMake.isCapture()) { sounds.playCapture(); if (!callCheck) sounds.sayCapture(); vibrateDouble(context) }
            else { sounds.playMove(); vibrate(context) }
            if (gameOverMsg != null) { gameOverReason = matedReason(board); vibrate(context, 100) } else {
                if (callCheck) sounds.sayCheck()
                aiMove()
            }
            return
        }
        val piece = board.getPiece(pos)
        if (piece != null && piece.color == board.currentPlayer) {
            selectedPos = pos; legalMoves = board.getAllLegalMoves().filter { it.from == pos }; vibrate(context, 15)
            pickedAtMs = SystemClock.uptimeMillis()
        } else { selectedPos = null; legalMoves = emptyList() }
    }

    // 执黑开局时让引擎先走一步。startGame 里叫不到 aiMove（它定义在后面），
    // 所以那边只把计数加一，由这个效应接住。
    LaunchedEffect(aiMoveTrigger) {
        if (aiMoveTrigger > 0 && screen == "game") aiMove()
    }

    LaunchedEffect(Unit) {
        val saved = prefs.getString("saved_game_v1", null)?.let(SavedGame::decode)
        if (saved != null) runCatching {
            val replay = withContext(Dispatchers.Default) { saved.replay() }
            diffIdx = saved.difficulty; playerColor = saved.side
            val d = DIFFICULTIES[diffIdx]
            ai = ChessAI(maxDepth = d.depth, timeLimit = d.timeMs, quiescenceDepth = if (d.depth >= 6) 3 else 2)
            undoStack = replay.map { Snapshot(it.first, it.second) }
            moveHistory = replay.map { it.second }
            board = replay.lastOrNull()?.let { (before, move) ->
                before.makeMove(move).also { it.currentPlayer = before.currentPlayer.opposite() }
            } ?: Board.createInitialBoard()
            positionHistory = replay.map { it.first.toFen() } + board.toFen()
            lastMove = moveHistory.lastOrNull()
            moveCount = moveHistory.count { it.piece.color == playerColor }
            gameStartTime = saved.startedAt
            gameOverMsg = saved.terminalResultName()?.let {
                context.resources.getIdentifier(it, "string", context.packageName).takeIf { id -> id != 0 }
            }
            gameOverReason = gameOverMsg?.let { if (checkGameOver(board) != null) matedReason(board) else R.string.reason_rules }
            lastMoveText = replay.lastOrNull()?.let { (before, move) -> moveNotation(before, move, chineseNotation) }
            // 新存档带着用时；老存档没有，照从前那样按开局时刻算这一次。
            elapsedSec = prefs.getInt(PREF_ELAPSED, -1).takeIf { it >= 0 }
                ?: ((System.currentTimeMillis() - saved.startedAt) / 1000).toInt().coerceAtLeast(0)
            replay.filter { it.second.piece.color != playerColor }.forEach { (before, move) ->
                playedFrom.getOrPut(before.toFen()) { mutableSetOf() }.add(move.toUci())
            }
            screen = "game"
            if (foreground) sounds.startBgm()
            if (gameOverMsg == null) aiMoveTrigger++
        }.onFailure { Log.w("WatchChess", "Saved game could not be restored", it) }
        saveReady = true
    }

    SideEffect {
        if (saveReady) {
            val encoded = if (screen == "game") SavedGame(diffIdx, playerColor, gameStartTime,
                gameOverMsg?.let { context.resources.getResourceEntryName(it) }.orEmpty(),
                moveHistory.map { it.toUci() }).encode() else null
            if (encoded != lastSaved) {
                // apply immediately updates memory and queues ordered disk writes off the UI thread.
                prefs.edit().putString("saved_game_v1", encoded).putInt(PREF_ELAPSED, elapsedSec).apply()
                lastSaved = encoded
            }
        }
    }

    // ── 表冠光标 ───────────────────────────────────────────────────────────
    // 走一步棋分两段，两段都靠转表冠挑、点屏幕定。
    // 第一段在「有合法着法的己方棋子」之间跳，用棋盘从上到下、从左到右的固定顺序，
    // 固定顺序手才记得住要转多远。第二段在选中那只子的合法落点之间跳，按绕着它
    // 转一圈的角度排，转起来像围着它看一遍。
    // 因为两段的候选都只含合法项，这套操作里走不出一步违规的棋，也就不需要报错。
    val movablePieces = remember(board, gameOverMsg, aiThinking, playerColor) {
        if (gameOverMsg != null || aiThinking || board.currentPlayer != playerColor) emptyList()
        else board.getAllLegalMoves().map { it.from }.distinct()
            // 按屏幕上看到的顺序排，不是按棋盘内部坐标排。执黑时整盘是翻过来画的，
            // 若仍按内部坐标排，转表冠会觉得光标在乱跳。
            .sortedWith(
                compareBy(
                    { flipRow(it.row, playerColor == PieceColor.BLACK) },
                    { flipCol(it.col, playerColor == PieceColor.BLACK) },
                ),
            )
    }
    val destinations = remember(selectedPos, legalMoves) {
        val from = selectedPos
        if (from == null) emptyList()
        else legalMoves.map { it.to }
            .sortedBy { atan2((it.row - from.row).toFloat(), (it.col - from.col).toFloat()) }
    }
    // 被吃的子直接从着法历史里推，不另存一份状态，这样悔棋的时候它自然跟着回退，
    // 不会出现棋子回到盘上、侧边却还挂着的情形。
    val capturedPieces = remember(moveHistory) { moveHistory.mapNotNull { it.capturedPiece } }

    val candidates = if (selectedPos == null) movablePieces else destinations
    val cursorPos = candidates.getOrNull(cursorIdx.coerceIn(0, maxOf(0, candidates.size - 1)))

    // 取消选子时回到刚才那颗子；落子、悔棋和新选子仍从新列表起点开始。
    LaunchedEffect(selectedPos, board) {
        cursorIdx = if (selectedPos == null) restoredCursorIndex(movablePieces, cancelledPiece) else 0
        cancelledPiece = null
        rotaryAcc = 0f
    }

    fun onRotary(px: Float): Boolean {
        if (aiThinking || gameOverMsg != null || showMenu || showHelp) return false
        val n = candidates.size
        if (n == 0) return false
        rotaryAcc += px
        var stepped = false
        while (rotaryAcc >= ROTARY_STEP) { rotaryAcc -= ROTARY_STEP; cursorIdx = (cursorIdx + 1) % n; stepped = true }
        while (rotaryAcc <= -ROTARY_STEP) { rotaryAcc += ROTARY_STEP; cursorIdx = (cursorIdx - 1 + n) % n; stepped = true }
        if (stepped) vibrate(context, 10)
        return true
    }

    // 点屏幕任意一处等于确认当前亮着的那个。两段共用这一条规矩，不必记两套。
    fun onConfirm() {
        if (aiThinking || gameOverMsg != null || showHelp) return
        if (retryNeeded) { aiMove(); return }
        // 刚选中棋子的那一小会儿里再点不算数：第一个落点一进来就亮着，连点两下会直接落子。
        if (selectedPos != null && SystemClock.uptimeMillis() - pickedAtMs < PICK_TAP_GUARD_MS) return
        onTap(cursorPos ?: return)
    }

    // 右滑返回等于取消选中，退回挑子那一段
    BackHandler(enabled = screen == "game" && (showHelp || showMenu || selectedPos != null)) {
        if (showHelp) showHelp = false
        else if (showMenu) showMenu = false
        else {
            cancelledPiece = selectedPos
            cursorIdx = restoredCursorIndex(movablePieces, selectedPos)
            selectedPos = null; legalMoves = emptyList(); rotaryAcc = 0f
            vibrate(context, 15)
        }
    }

    if (!saveReady) {
        Box(Modifier.fillMaxSize().background(MenuBg), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.restoring_game), color = BtnText)
        }
    } else if (screen == "menu") {
        MainMenu(onPick = { idx -> diffIdx = idx; screen = "side" }, selectedIdx = diffIdx)
    } else if (screen == "side") {
        SideMenu(
            onPick = { side -> startGame(diffIdx, side) },
            onBack = { screen = "menu" },
        )
    } else {
        val over = gameOverMsg
        // 这一行只跟实际轮到谁走。轮到电脑而 aiThinking 还没置上的那一两秒（抬腕回来引擎
        // 正在冷启动）也按电脑在想写，原先会落到下面写成「轮到你」。引擎裁决失败、停在电脑
        // 回合时留空：棋盘中间的暂停提示已经说清楚了，这里再写「轮到你」就跟实际相反。
        val computerTurn = over == null && board.currentPlayer != playerColor
        val computerThinking = aiThinking || (computerTurn && !retryNeeded)
        // 棋盘顶上那行随操作变：轮到你、选择落点、对手思考中、将军，终局后是结果。
        val statusLabel = when {
            over != null -> stringResource(over)
            computerThinking -> stringResource(R.string.thinking, stringResource(DIFFICULTIES[diffIdx].nameRes))
            computerTurn -> ""
            selectedPos != null -> stringResource(R.string.status_pick_square)
            board.isInCheck(board.currentPlayer) -> stringResource(R.string.status_check)
            else -> stringResource(R.string.status_your_move)
        }
        // 终局页该不该出来。菜单或帮助开着时它让开：不接管右滑，也不进入组合去抢表冠焦点。
        // 原先这里只看菜单，帮助层底下的终局页照样组合进来把焦点拿走，右滑也先被它截去。
        val sheetDue = over != null && !resultDismissed && !showMenu && !showHelp
        // 真正画出来还要等终局后那一小段延时；延时里右滑同样当「查看棋盘」，不至于直接退出应用。
        val sheetShowing = sheetDue && sheetDelayDone
        BackHandler(enabled = sheetDue) { resultDismissed = true }
        Box(Modifier.fillMaxSize()) {
            // Board layer
            BoardCanvas(
                board = board, selectedPos = selectedPos, legalMoves = legalMoves,
                lastMove = lastMove, aiThinking = aiThinking,
                pauseMsg = if (retryNeeded) stringResource(R.string.engine_retry) else null,
                gameOver = over != null,
                cursorPos = cursorPos, pickingDestination = selectedPos != null,
                overlayShowing = showMenu || showHelp || sheetShowing,
                captured = capturedPieces,
                flipped = playerColor == PieceColor.BLACK,
                playerColor = playerColor,
                topLabel = statusLabel,
                topHighlight = computerThinking,
                // 底下那行平时是用时，刚走完一着的几秒里换成记谱，颜色跟棋盘上的圈一样：自己绿，对方蓝。
                bottomLabel = moveBanner ?: "%d:%02d".format(elapsedSec / 60, elapsedSec % 60),
                bottomColor = when {
                    moveBanner == null -> ClockColor
                    lastMove?.piece?.color == playerColor -> OwnMoveColor
                    else -> OpponentMoveColor
                }.toArgb(),
                tapToRetry = stringResource(R.string.tap_to_retry),
                onConfirm = { onConfirm() },
                onRotary = { onRotary(it) },
                onLongPress = { showMenu = !showMenu },
                onGameOverTap = { if (retryNeeded) aiMove() else resultDismissed = false },
            )
            // Menu overlay
            if (showMenu) {
                InGameMenu(
                    diffName = stringResource(DIFFICULTIES[diffIdx].nameRes),
                    elapsedSec = elapsedSec,
                    moveCount = moveCount,
                    canUndo = !aiThinking && undoHistorySize(moveHistory, playerColor) != null,
                    gameOver = over != null,
                    bgmOn = bgmOn,
                    sfxOn = sfxOn,
                    onToggleBgm = { bgmOn = sounds.toggleBgm() },
                    onToggleSfx = { sfxOn = sounds.toggleSfx() },
                    onUndo = { undo() },
                    onNewGame = { returnToMenu() },
                    onHelp = { showMenu = false; showHelp = true },
                    onDismiss = { showMenu = false },
                )
            }
            // 终局页：谁赢了、为什么，再来一局或者看棋盘。看棋盘之后点一下棋盘它又回来。
            if (over != null && sheetShowing) {
                val youWon = (over == R.string.result_red_wins && playerColor == PieceColor.RED) ||
                    (over == R.string.result_black_wins && playerColor == PieceColor.BLACK)
                GameOverSheet(
                    title = stringResource(when {
                        over == R.string.result_draw -> R.string.result_draw
                        youWon -> R.string.result_you_won
                        else -> R.string.result_you_lost
                    }),
                    detail = listOfNotNull(
                        stringResource(over).takeIf { over != R.string.result_draw },
                        gameOverReason?.let { stringResource(it) },
                    ).joinToString(" · "),
                    onPlayAgain = { startGame(diffIdx, playerColor) },
                    onViewBoard = { resultDismissed = true },
                )
            }
            // 说明层压在菜单之上，这样从菜单点进来时盖得住它。
            if (showHelp) HelpOverlay(onDismiss = { showHelp = false })
        }
    }
}

// ── Main Menu ──────────────────────────────────────────────────────────────

/**
 * 开局分两屏：先挑难度，再挑执哪一方，挑完就开局。
 *
 * 一开始我把两样并在一屏，难度按钮按下去直接开局，红黑只是个不起眼的开关。
 * 殿下 2026-09-20 指出那样不对：人点了红或黑，屏幕上什么也没发生，会以为没点上。
 * 一屏之内有的按钮开局、有的只是切换，这件事本身就说不清楚。
 * 拆成两屏之后规矩只有一条：每点一下都往前走一步，最后那一下开局。
 * 顺序是难度在前，因为难度是每局都可能换的，执哪一方多半定下来就不动。
 */
@Composable
private fun MainMenu(onPick: (Int) -> Unit, selectedIdx: Int) {
    MenuScaffold {
        DIFFICULTIES.forEachIndexed { idx, diff ->
            item {
                WatchButton(
                    label = stringResource(diff.nameRes),
                    selected = idx == selectedIdx,
                    onClick = { onPick(idx) },
                )
            }
        }
    }
}

/**
 * 第二屏：执红还是执黑。右滑退回去改难度。
 *
 * 列表默认让第二项居中，这一屏只有两项，于是「执黑」被放大摆在正中，像是默认选项，
 * 「执红」反倒缩在上方。改成从第一项「执红」居中起步，两项都完整可见。
 */
@Composable
private fun SideMenu(onPick: (PieceColor) -> Unit, onBack: () -> Unit) {
    BackHandler(enabled = true) { onBack() }
    MenuScaffold(initialCenterItem = 0) {
        item { WatchButton(stringResource(R.string.side_red), onClick = { onPick(PieceColor.RED) }) }
        item { WatchButton(stringResource(R.string.side_black), onClick = { onPick(PieceColor.BLACK) }) }
    }
}

/**
 * 可滚的那几屏共用的外框。
 *
 * 2026-09-22 Play 一次退回三条，其中两条落在这里，原先那个「Column 加 verticalScroll」
 * 的写法两条都挡不住：
 *
 * 一是没有滚动条。Wear 要求可滚的界面在滚动时显示右侧那条位置指示条，自己写的滚动容器
 * 不带它，得由 Scaffold 配 PositionIndicator 来画。
 *
 * 二是滚到中途时内容被圆边切掉。审核员附的截图里，对局菜单滚到一半，最上面那个按钮的
 * 左右两端探到圆外；帮助那屏每行字的头一个和末一个字符也被切了。这不是留边不够的问题：
 * 一个等宽的纵列在滚动过程中必然要经过屏幕上下两端，而圆屏在那里可用的宽度只有中间的
 * 一半左右，切是一定会切的。ScalingLazyColumn 正是为这件事存在的，它会把靠近上下两端
 * 的条目按比例缩小并淡出，条目还没走到会被切的地方就已经收进去了，同时首尾两项都能滚
 * 到正中，不会卡在边上。
 *
 * 表冠仍旧自己接：ScalingLazyListState 也是一个 ScrollableState，scrollBy 照用。
 *
 * [initialCenterItem] 是打开时居中的那一项。列表默认只能往回滚到第二项居中，要让第一项
 * 居中，自动居中的留白也得按第一项来留，所以两处一起设。
 */
@Composable
private fun MenuScaffold(initialCenterItem: Int = 1, content: ScalingLazyListScope.() -> Unit) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = initialCenterItem)
    val focus = remember { FocusRequester() }
    val rotaryEvents = remember { Channel<Float>(Channel.UNLIMITED) }
    LaunchedEffect(listState) {
        for (delta in rotaryEvents) {
            var total = delta
            while (true) total += rotaryEvents.tryReceive().getOrNull() ?: break
            listState.scrollBy(total)
        }
    }
    DisposableEffect(rotaryEvents) { onDispose { rotaryEvents.close() } }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Scaffold(positionIndicator = { PositionIndicator(scalingLazyListState = listState) }) {
        ScalingLazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = scrollPadding(),
            scalingParams = edgeFadeParams(),
            autoCentering = AutoCenteringParams(itemIndex = minOf(initialCenterItem, 1)),
            modifier = Modifier
                .fillMaxSize()
                .background(MenuBg)
                .onRotaryScrollEvent {
                    rotaryEvents.trySend(it.verticalScrollPixels)
                    true
                }
                .focusRequester(focus)
                .focusable(),
            content = content,
        )
    }
}

/**
 * 全应用唯一的按钮。
 *
 * 之前三处各写各的：难度那一屏高 38，对局菜单里高 34，帮助里的「知道了」高 30；颜色上
 * 多数是深褐，「继续」却是灰的，执黑那一项又近乎纯黑。殿下 2026-09-20 说「所有按钮风格
 * 好像不是特别的统一」，指的就是这个。现在只留这一个函数，尺寸圆角描边字号都在这里，
 * 想改一处就改这里，不会再各走各的。
 *
 * selected 为真时填青瓷色，用来标当前选中的那一项，别的语义一概不用这个颜色。
 *
 * 高度本来写死 34dp。2026-09-22 Play 以「Wear font size」退回 vc10：系统设置里把字号
 * 调大之后，字撑不开这个高度，上下就被切掉了。现在 34dp 只作下限，字多高按钮就多高，
 * 实在放不下还能折成两行。
 */
@Composable
private fun WatchButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
    /** 靠右显示的当前值，例如声音开着哪几样；没有就只写名字。 */
    value: String? = null,
) {
    // 不再用 Wear 的 Button：它把高度撑到 52dp，一屏只放得下两个半，殿下 2026-12-06 看了新样子说
    // 「按钮可以紧凑一点」。改成自己画的卡片，高度以 BTN_HEIGHT 为下限，字号调大时仍随字长高。
    val shape = RoundedCornerShape(50)
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth(BTN_WIDTH)
            .heightIn(min = BTN_HEIGHT)
            .clip(shape)
            .then(
                if (selected) Modifier.background(Brush.verticalGradient(listOf(PrimaryTop, PrimaryBottom)), shape)
                else Modifier.background(BtnFill, shape)
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        val textColor = when {
            !enabled -> BtnTextOff
            selected -> PrimaryText
            else -> BtnText
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            Text(
                label,
                color = textColor,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (value != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    value,
                    color = if (selected) Color(0xFFDCE6FF) else if (enabled) BtnValue else BtnTextOff,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ── In-Game Menu Overlay ───────────────────────────────────────────────────

/**
 * 长按棋盘出来的菜单。
 *
 * 原先六个按钮平铺：悔棋、音乐、音效、新局、帮助、继续，常用的「继续」排在最末，要滚到底
 * 才按得到，音乐音效这种一局调一次的占着中间。现在第一屏只放常用的：继续、悔棋在最前，
 * 新局要先确认一下（一按就丢掉当前这盘太容易误触），音乐音效收进「声音」里，帮助留在最后。
 */
@Composable
private fun InGameMenu(
    diffName: String,
    elapsedSec: Int,
    moveCount: Int,
    canUndo: Boolean,
    /** 棋已经下完。这时「新局」不再问「这盘棋会丢掉」，直接去挑难度。 */
    gameOver: Boolean,
    bgmOn: Boolean,
    sfxOn: Boolean,
    onToggleBgm: () -> Unit,
    onToggleSfx: () -> Unit,
    onUndo: () -> Unit,
    onNewGame: () -> Unit,
    onHelp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val menuFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(MenuPage.MAIN) }
    // 主页上「新局」被点下时，它的中心离屏幕中线多远（像素，向下为正）。确认页把安全的
    // 「继续下」摆到同一处，手指原地误连点落在它上面，这盘棋不会丢。
    var newGameAt by remember { mutableIntStateOf(0) }
    // 每换一页，下面那一整块连同可获焦的列表都重建，焦点要重新要一次，否则表冠滚不动。
    LaunchedEffect(page) { menuFocus.requestFocus() }
    // 右滑从子页回主页，再滑才关菜单。
    BackHandler(enabled = page != MenuPage.MAIN) { page = MenuPage.MAIN }

    // 每一页各用一份滚动状态，换页就复位。原先三页共用一份，进子页时仍按主页的下标居中：
    // 在主页滚到「新局」再点进去，确认页的问句和「这盘棋会丢掉」被挤到圆屏上缘淡没了，
    // 声音页的标题和「音乐」开关也一样。现在每页都从标题在上、第一个按钮居中的位置起步。
    key(page) {
        // 两行字加按钮竖着排，比这块圆屏高，所以让它能滚，并且把表冠接上去滚，跟棋盘那边
        // 同一套手势。上下各留一段空白，好让首尾两项都能滚到屏幕中间，不至于卡在圆边上。
        //
        // 确认页的「继续下」照「新局」刚才的位置摆，但不高于正中，免得标题被顶出去；
        // 「新局」排在它下面一格，也就不会落在手指刚按过的地方。
        val confirm = page == MenuPage.CONFIRM_NEW
        val listState = rememberScalingLazyListState(
            initialCenterItemIndex = 1,
            initialCenterItemScrollOffset = if (confirm) -newGameAt.coerceAtLeast(0) else 0,
        )
        Scaffold(positionIndicator = { PositionIndicator(scalingLazyListState = listState) }) {
            Box(
                Modifier.fillMaxSize().background(MenuBg).clickable { onDismiss() },
                contentAlignment = Alignment.Center,
            ) {
                ScalingLazyColumn(
                    state = listState,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = scrollPadding(),
                    scalingParams = edgeFadeParams(),
                    // 确认页要能往回滚到标题居中，「继续下」才挪得到正中以下。
                    autoCentering = AutoCenteringParams(itemIndex = if (confirm) 0 else 1),
                    modifier = Modifier
                        .fillMaxSize()
                        .onRotaryScrollEvent {
                            scope.launch { listState.scrollBy(it.verticalScrollPixels) }
                            true
                        }
                        .focusRequester(menuFocus)
                        .focusable(),
                ) {
                    when (page) {
                        MenuPage.MAIN -> {
                            item {
                                val min = elapsedSec / 60; val sec = elapsedSec % 60
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CenteredLine(diffName, MenuHeading, 13.sp)
                                    CenteredLine(
                                        stringResource(R.string.clock_moves, min, sec, moveCount + 1),
                                        MenuDim, 11.sp,
                                    )
                                }
                            }
                            item { WatchButton(stringResource(R.string.menu_resume), onDismiss, selected = true) }
                            item { WatchButton(stringResource(R.string.menu_undo), onUndo, enabled = canUndo) }
                            item(key = NEW_GAME_KEY) {
                                WatchButton(stringResource(R.string.menu_new_game), {
                                    if (gameOver) onNewGame()
                                    else {
                                        newGameAt = listState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.key == NEW_GAME_KEY }?.offset ?: 0
                                        page = MenuPage.CONFIRM_NEW
                                    }
                                })
                            }
                            item {
                                // 声音这一项靠右写着现在开着哪几样，不必点进去才知道。
                                val soundValue = stringResource(
                                    when {
                                        bgmOn && sfxOn -> R.string.state_on
                                        bgmOn -> R.string.sound_music
                                        sfxOn -> R.string.sound_effects
                                        else -> R.string.state_off
                                    }
                                )
                                WatchButton(stringResource(R.string.menu_sound_settings), { page = MenuPage.SOUND }, value = soundValue)
                            }
                            item { WatchButton(stringResource(R.string.menu_help), onHelp) }
                        }
                        MenuPage.SOUND -> {
                            item { CenteredLine(stringResource(R.string.menu_sound_settings), MenuHeading, 13.sp) }
                            item { WatchButton(stringResource(R.string.sound_music), onToggleBgm, value = stringResource(if (bgmOn) R.string.state_on else R.string.state_off)) }
                            item { WatchButton(stringResource(R.string.sound_effects), onToggleSfx, value = stringResource(if (sfxOn) R.string.state_on else R.string.state_off)) }
                            item { WatchButton(stringResource(R.string.menu_back), { page = MenuPage.MAIN }) }
                        }
                        MenuPage.CONFIRM_NEW -> {
                            // 问句和后果并成一项，跟主页头上那两行一样，整块落在「继续下」上方。
                            item {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CenteredLine(stringResource(R.string.new_game_confirm), MenuHeading, 13.sp)
                                    CenteredLine(stringResource(R.string.new_game_lost), MenuDim, 11.sp)
                                }
                            }
                            item { WatchButton(stringResource(R.string.new_game_keep), onDismiss, selected = true) }
                            item { WatchButton(stringResource(R.string.menu_new_game), onNewGame) }
                        }
                    }
                }
            }
        }
    }
}

private enum class MenuPage { MAIN, SOUND, CONFIRM_NEW }
private const val NEW_GAME_KEY = "new_game"

// ── Game Over ──────────────────────────────────────────────────────────────

/**
 * 终局页，盖在棋盘上。
 *
 * 原先只在棋盘上盖一层「红胜」，点一下就回到难度菜单，看不到为什么输、也看不到最后的
 * 盘面。现在头一行写你赢了还是输了，第二行写哪方胜、因何而终（将死、困毙、按规则判定），
 * 再给两个去处：再来一局（照原来的难度和执子方直接开），或者看棋盘。看过棋盘再点一下
 * 棋盘，这一页就回来；右滑等于看棋盘。
 */
@Composable
private fun GameOverSheet(title: String, detail: String, onPlayAgain: () -> Unit, onViewBoard: () -> Unit) {
    // 打开时让「再来一局」居中。结果与缘由并成它上方的一项，整块落在上半屏；「查看棋盘」
    // 紧挨在下面。原先第二项（缘由那行）居中，两个按钮都压在下半屏，「查看棋盘」几乎
    // 淡没在下缘。
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 1)
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { focus.requestFocus() }

    Scaffold(positionIndicator = { PositionIndicator(scalingLazyListState = listState) }) {
        Box(Modifier.fillMaxSize().background(Color(0xF2000000)), contentAlignment = Alignment.Center) {
            ScalingLazyColumn(
                state = listState,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = scrollPadding(),
                scalingParams = edgeFadeParams(),
                modifier = Modifier
                    .fillMaxSize()
                    .onRotaryScrollEvent {
                        scope.launch { listState.scrollBy(it.verticalScrollPixels) }
                        true
                    }
                    .focusRequester(focus)
                    .focusable(),
            ) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CenteredLine(title, Color.White, 18.sp)
                        if (detail.isNotEmpty()) CenteredLine(detail, MenuDim, 11.sp)
                    }
                }
                item { WatchButton(stringResource(R.string.gameover_play_again), onPlayAgain, selected = true) }
                item { WatchButton(stringResource(R.string.gameover_view_board), onViewBoard) }
            }
        }
    }
}

/**
 * 菜单与帮助里的一行字。
 *
 * 宽度只给屏幕的 CONTENT_WIDTH，不铺满。审核员附的截图里帮助那几行正是因为铺满了宽度，
 * 滚到屏幕上端时每行的头尾各被圆边切掉一个字符。收窄之后折行点提前，行首行尾都落在
 * 圆里，字号调到最大也一样。
 */
@Composable
private fun CenteredLine(text: String, color: Color, fontSize: TextUnit) {
    Text(
        text,
        color = color,
        fontSize = fontSize,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(CONTENT_WIDTH),
    )
}

/**
 * 上手提示。
 *
 * 殿下 2026-09-20 说操作「并不是特别直白」，问说明该放哪。放进商店文案只解决装之前的
 * 事，放一个 about 页则没人会去翻：表上的设置页是人乱按过一通之后才会到的地方。所以
 * 提示出现在第一次开局的那一刻，直接压在棋盘上，四行字各是一个动作，点一下就消失，
 * 以后都不再出现。想回看的从长按菜单里那一项进来，位置跟悔棋、音乐、新局并排。
 */
@Composable
private fun HelpOverlay(onDismiss: () -> Unit) {
    // 四条说明改成完整短句之后比原来长，窄的那几款表上会折行，折完就顶到圆边外头去了。
    // 所以跟对局菜单一样让它能滚，表冠也接上，手势前后一致。
    //
    // 打开时让第三条居中。原先默认第一条居中，标题以上三分之一是空的，讲右滑和长按的那两行
    // 连同「知道了」都淡没在下缘，而整张卡点一下就关，第一次开局的人多半看不到长按菜单。
    // 现在标题落在上半屏，四条步骤和那两行提示开屏就都看得见。
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 3)
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { focus.requestFocus() }

    Scaffold(positionIndicator = { PositionIndicator(scalingLazyListState = listState) }) {
        Box(
            Modifier.fillMaxSize().background(MenuBg).clickable { onDismiss() },
            contentAlignment = Alignment.Center,
        ) {
            ScalingLazyColumn(
                state = listState,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = scrollPadding(),
                scalingParams = edgeFadeParams(),
                modifier = Modifier
                    .fillMaxSize()
                    .onRotaryScrollEvent {
                        scope.launch { listState.scrollBy(it.verticalScrollPixels) }
                        true
                    }
                    .focusRequester(focus)
                    .focusable(),
            ) {
                item { CenteredLine(stringResource(R.string.help_title), MenuHeading, 13.sp) }
                item { HelpLine(stringResource(R.string.help_step1)) }
                item { HelpLine(stringResource(R.string.help_step2)) }
                item { HelpLine(stringResource(R.string.help_step3)) }
                item { HelpLine(stringResource(R.string.help_step4)) }
                // 两行提示并成一项：列表按每一项靠近中线的那条边决定缩放淡出，分开放时
                // 后一行总比前一行淡一截，长按菜单那一行偏偏是最要紧的。
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        HelpLine(stringResource(R.string.help_cancel), MenuDim, 11.sp)
                        HelpLine(stringResource(R.string.help_menu), MenuDim, 11.sp)
                    }
                }
                item { WatchButton(stringResource(R.string.help_got_it), onDismiss, selected = true) }
            }
        }
    }
}

@Composable
private fun HelpLine(text: String, color: Color = Color(0xEEFFFFFF), fontSize: TextUnit = 12.sp) =
    CenteredLine(text, color, fontSize)

// ── Board Canvas ───────────────────────────────────────────────────────────

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun BoardCanvas(
    board: Board,
    selectedPos: Position?,
    legalMoves: List<Move>,
    lastMove: Move?,
    aiThinking: Boolean,
    /** 引擎停摆时盖在棋盘上的那句，点一下重试；终局不再走这里。 */
    pauseMsg: String?,
    gameOver: Boolean,
    cursorPos: Position?,
    pickingDestination: Boolean,
    /** 菜单、说明、终局页任一盖在棋盘上。它们各自会把焦点抢走。 */
    overlayShowing: Boolean,
    captured: List<Piece>,
    flipped: Boolean,
    playerColor: PieceColor,
    topLabel: String,
    topHighlight: Boolean,
    bottomLabel: String,
    bottomColor: Int,
    tapToRetry: String,
    onConfirm: () -> Unit,
    onRotary: (Float) -> Boolean,
    onLongPress: () -> Unit,
    onGameOverTap: () -> Unit,
) {
    // 表冠事件要有焦点才收得到。菜单打开时焦点会被菜单抢走，关掉之后必须抢回来，
    // 否则棋盘上的表冠就此失灵，而且只有开过一次菜单的人才会碰到，最难查。
    // 说明和终局页也一样会抢：带焦点的那一层一撤掉，焦点就落空了，不会自己回到棋盘上。
    // 原先只盯着菜单，于是第一局自动弹出的说明一点掉、终局页点「再来一局」，表冠都转不动。
    // 所以盯的是「有没有任何一层盖着」，三层轮换（从菜单点进说明、开着菜单时终局）不算撤掉。
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(overlayShowing) { if (!overlayShowing) focusRequester.requestFocus() }

    // 棋盘上的字是直接画在画布上的，不是 Compose 的 Text，所以不会自己跟随系统字号，
    // 也不会自己换行。2026-09-22 Play 以「Wear font size」退回 vc10 指的就是这件事。
    // 这里把系统设置里的字号倍率取出来，交给下面每一处画字的地方去乘。
    val fontScale = LocalDensity.current.fontScale
    val round = LocalConfiguration.current.isScreenRound
    val paints = remember { BoardPaints() }
    val pieces = remember(board) { board.getAllPieces() }
    val inCheck = remember(board) { board.isInCheck(board.currentPlayer) }

    // pointerInput 的手势块只在 key 变化时重建，闭包会一直抓着旧的回调不放。
    // 光标每转一下都在变，若把它当 key，手势检测器就得跟着反复重建。这里改用
    // rememberUpdatedState 让手势块始终读到最新的回调，key 保持为 Unit。
    val confirm by rememberUpdatedState(onConfirm)
    val longPress by rememberUpdatedState(onLongPress)
    val gameOverTap by rememberUpdatedState(onGameOverTap)
    val overMsg by rememberUpdatedState(pauseMsg)
    val over by rememberUpdatedState(gameOver)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(MenuBg)
            .onRotaryScrollEvent { onRotary(it.verticalScrollPixels) }
            .focusRequester(focusRequester)
            .focusable()
            .pointerInput(Unit) {
                detectTapGestures(
                    // 点屏幕任意一处就是确认当前亮着的那个，位置不参与判断，
                    // 所以不存在「点到了别的子」这种事，也不需要瞄准。
                    onTap = { if (overMsg != null || over) gameOverTap() else confirm() },
                    onLongPress = { longPress() },
                )
            },
    ) {
        val cell = cellForRound(size.width, size.height, round)
        val bw = cell * 8f; val bh = cell * 9f
        val ox = (size.width - bw) / 2f; val oy = (size.height - bh) / 2f

        drawBoard(ox, oy, cell, paints.board)
        drawLegalMoves(ox, oy, cell, legalMoves, flipped)
        drawPieces(ox, oy, cell, pieces, flipped, paints.piece)
        drawCaptured(ox, cell, captured, paints.captured)
        // 标出刚走的那一步，画在棋子上面才看得见。对方是蓝的，自己是绿的。
        lastMove?.let {
            drawMoveMarker(ox, oy, cell, it,
                if (it.piece.color == playerColor) OwnMoveColor else OpponentMoveColor, flipped)
        }
        // 选中圈和可吃的子都压在棋子与上一步的蓝圈之后画：对方刚走过来的那枚子往往正是能吃的，
        // 不能被盖住；选中的子此时光标已移到落点上，不会跟光标叠在一起。
        drawSelection(ox, oy, cell, selectedPos, flipped)
        drawCaptureTargets(ox, oy, cell, legalMoves, flipped)
        drawCursor(ox, oy, cell, cursorPos, pickingDestination, cursorPos?.let { board.getPiece(it) } != null, flipped)

        if (inCheck && !gameOver && pauseMsg == null)
            drawCheckGlow(ox, oy, cell, board, flipped)

        drawStatusLines(cell, oy, bh, topLabel, topHighlight, bottomLabel, bottomColor, fontScale, round, paints.status)

        if (pauseMsg != null) drawGameOver(pauseMsg, tapToRetry, cell, fontScale, round, paints.result, paints.hint)
    }
}

// ── Drawing helpers ────────────────────────────────────────────────────────

private class BoardPaints {
    private fun paint(bold: Boolean = false) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = if (bold) Typeface.create(Typeface.SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
    }
    val board = paint()
    val piece = paint(true)
    val captured = paint(true)
    val status = paint()
    val result = paint(true)
    val hint = paint()
}

private fun DrawScope.drawBoard(ox: Float, oy: Float, c: Float, p: android.graphics.Paint) {
    drawRoundRect(BoardBg, Offset(ox - c * 0.48f, oy - c * 0.48f), Size(c * 8 + c * 0.96f, c * 9 + c * 0.96f), CornerRadius(c * 0.22f))
    for (r in 0..9) drawLine(GridColor, Offset(ox, oy + r * c), Offset(ox + 8 * c, oy + r * c), 1.2f)
    for (col in 0..8) {
        val x = ox + col * c
        if (col == 0 || col == 8) drawLine(GridColor, Offset(x, oy), Offset(x, oy + 9 * c), 1.2f)
        else { drawLine(GridColor, Offset(x, oy), Offset(x, oy + 4 * c), 1.2f); drawLine(GridColor, Offset(x, oy + 5 * c), Offset(x, oy + 9 * c), 1.2f) }
    }
    drawLine(GridColor, Offset(ox + 3 * c, oy), Offset(ox + 5 * c, oy + 2 * c), 1f)
    drawLine(GridColor, Offset(ox + 5 * c, oy), Offset(ox + 3 * c, oy + 2 * c), 1f)
    drawLine(GridColor, Offset(ox + 3 * c, oy + 7 * c), Offset(ox + 5 * c, oy + 9 * c), 1f)
    drawLine(GridColor, Offset(ox + 5 * c, oy + 7 * c), Offset(ox + 3 * c, oy + 9 * c), 1f)
    p.color = GridColor.toArgb(); p.textSize = c * 0.34f
    val ry = oy + 4.5f * c + c * 0.12f
    drawContext.canvas.nativeCanvas.drawText("楚河", ox + 2 * c, ry, p)
    drawContext.canvas.nativeCanvas.drawText("漢界", ox + 6 * c, ry, p)
}

/**
 * 执黑时整盘上下左右翻过来，好让自己的子落在靠近手腕的那一侧，跟真在桌边坐着一样。
 * 只翻画面，不翻棋盘本身：操作是转表冠挑、点任意处确认，跟坐标无关，所以不必跟着翻。
 */
private fun flipRow(row: Int, flipped: Boolean) = if (flipped) 9 - row else row
private fun flipCol(col: Int, flipped: Boolean) = if (flipped) 8 - col else col

private fun DrawScope.drawPieces(ox: Float, oy: Float, c: Float, pieces: List<Piece>, flipped: Boolean, tp: android.graphics.Paint) {
    val r = c * 0.43f
    tp.textSize = c * 0.50f
    for (piece in pieces) {
        val cx = ox + flipCol(piece.position.col, flipped) * c
        val cy = oy + flipRow(piece.position.row, flipped) * c
        val ctr = Offset(cx, cy); val red = piece.color == PieceColor.RED
        val ink = if (red) RedPiece else BlackPiece
        drawCircle(PieceShadow, r, ctr + Offset(0f, c * 0.05f))
        drawCircle(PieceFace, r, ctr)
        drawCircle(ink, r, ctr, style = Stroke(1.8f))
        drawCircle(ink, r * 0.80f, ctr, style = Stroke(0.8f))
        tp.color = ink.toArgb()
        val fm = tp.fontMetrics
        drawContext.canvas.nativeCanvas.drawText(piece.type.getDisplayName(piece.color), cx, cy - (fm.ascent + fm.descent) / 2, tp)
    }
}

/**
 * 已选中的那枚子，外面描一道绿圈。
 *
 * 原先画在棋子底下、线宽 2.5 像素，被棋子盖得只在外缘露出一两像素。现在跟可吃圈一样
 * 画在棋子之上，线宽也一并加到 3。
 */
private fun DrawScope.drawSelection(ox: Float, oy: Float, c: Float, pos: Position?, flipped: Boolean) {
    if (pos == null) return
    drawCircle(SelectedRing, c * 0.47f, Offset(ox + flipCol(pos.col, flipped) * c, oy + flipRow(pos.row, flipped) * c), style = Stroke(3f))
}

/** 空着的合法落点：一个小绿点。可吃的子另由 drawCaptureTargets 在棋子之上画圈。 */
private fun DrawScope.drawLegalMoves(ox: Float, oy: Float, c: Float, moves: List<Move>, flipped: Boolean) {
    for (m in moves) {
        if (m.capturedPiece != null) continue
        val ctr = Offset(ox + flipCol(m.to.col, flipped) * c, oy + flipRow(m.to.row, flipped) * c)
        drawCircle(LegalDot, c * 0.14f, ctr)
    }
}

/**
 * 选落点时能吃的子，外面描一道绿圈。
 *
 * 原先这道圈画在棋子底下、线宽 2 像素，被棋子盖得只露出一像素多，贴在黑子的墨圈外面
 * 基本分辨不出，转表冠之前看不出哪几枚子能吃。现在画在棋子之上，线也加粗到跟光标相近。
 */
private fun DrawScope.drawCaptureTargets(ox: Float, oy: Float, c: Float, moves: List<Move>, flipped: Boolean) {
    for (m in moves) {
        if (m.capturedPiece == null) continue
        val ctr = Offset(ox + flipCol(m.to.col, flipped) * c, oy + flipRow(m.to.row, flipped) * c)
        drawCircle(SelectedRing, c * 0.47f, ctr, style = Stroke(3f))
    }
}

/**
 * 表冠光标。画在棋子之上，好让被亮的那个子一眼看得出来。
 * 挑子那一段画一圈粗环；挑落点那一段在绿点上再叠一个实心点，与旁边没被选中的
 * 落点区分开。
 *
 * 落点上有子（要吃的那枚）时不画实心点：那个点正好盖住整个字，看不清要吃的是車还是卒。
 * 改为把棋子的内圈描成绿色，字露在里面，外面那道可吃的绿圈照旧，跟别的可吃子分得开。
 */
private fun DrawScope.drawCursor(
    ox: Float, oy: Float, c: Float, pos: Position?, pickingDestination: Boolean, onPiece: Boolean, flipped: Boolean,
) {
    if (pos == null) return
    val ctr = Offset(ox + flipCol(pos.col, flipped) * c, oy + flipRow(pos.row, flipped) * c)
    if (pickingDestination && onPiece) {
        // 0.43 是棋子半径，0.80 是 drawPieces 里内圈的比例，两者相乘正落在字外、内圈上。
        drawCircle(CursorRing, c * 0.43f * 0.80f, ctr, style = Stroke(2.5f))
    } else if (pickingDestination) {
        drawCircle(CursorRing, c * 0.20f, ctr)
        drawCircle(CursorRing, c * 0.40f, ctr, style = Stroke(2.5f))
    } else {
        drawCircle(CursorRing, c * 0.52f, ctr, style = Stroke(3.5f))
    }
}

/**
 * 把已经被吃掉的子排在棋盘两侧。
 *
 * 殿下 2026-09-20 要的：按被吃的先后排，红黑分列左右，好一眼看出双方损失了什么。
 * 左边一列是黑方被吃掉的（都是黑子），右边一列是红方被吃掉的。
 *
 * 位置上得迁就圆屏。棋盘已经铺到贴边，两侧各只剩六十几像素，而且越往上下越窄：在
 * 列心那个横坐标上，圆屏只在中间那一段有高度，所以这一列从屏幕竖直中点往两头长，
 * 长到装不下就不再画，宁可少画几个也不要把子甩到圆外面去。
 */
private fun DrawScope.drawCaptured(ox: Float, c: Float, captured: List<Piece>, tp: android.graphics.Paint) {
    if (captured.isEmpty()) return
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = c * 0.30f                       // 小一号，够看清字就行
    val step = r * 2.1f
    // 2026-12-06 改成「甲」：吃掉的子不再竖成一列，而是贴着圆屏的边排成一道弧，离表圈一样远。
    // 圆是 radius，子的圆心走在 rr 上；棋盘木底外缘在 boardLeft、boardRight。
    val radius = size.width / 2f
    // 离表圈再让出几像素：贴得太紧，表圈的金属边会吃掉子的外缘。
    val rr = radius - r - c * 0.22f
    val boardLeft = ox - c * 0.48f
    val boardRight = ox + 8 * c + c * 0.48f

    for ((side, colour) in listOf(PieceColor.BLACK to BlackPiece, PieceColor.RED to RedPiece)) {
        val list = captured.filter { it.color == side }
        if (list.isEmpty()) continue
        // 弧上能用的竖直范围：子的内缘不能压到棋盘上
        val gap = if (side == PieceColor.BLACK) cx - boardLeft + r + 1f else boardRight - cx + r + 1f
        val halfSpan = kotlin.math.sqrt((rr * rr - gap * gap).coerceAtLeast(0f))
        if (halfSpan <= 0f && rr < gap) continue
        val fits = ((halfSpan * 2f) / step).toInt().plus(1).coerceAtLeast(1)
        val shown = list.takeLast(fits)     // 装不下就留最近被吃的那些
        val top = cy - (shown.size - 1) * step / 2f

        tp.apply {
            textSize = r * 1.15f
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
            color = colour.toArgb()
        }
        val fm = tp.fontMetrics
        for ((i, piece) in shown.withIndex()) {
            val y = top + i * step
            val dx = kotlin.math.sqrt((rr * rr - (y - cy) * (y - cy)).coerceAtLeast(0f))
            val x = if (side == PieceColor.BLACK) cx - dx else cx + dx
            drawCircle(PieceFace, r, Offset(x, y))
            drawCircle(colour, r, Offset(x, y), style = Stroke(1.2f))
            drawContext.canvas.nativeCanvas.drawText(
                piece.type.getDisplayName(piece.color), x, y - (fm.ascent + fm.descent) / 2, tp,
            )
        }
    }
}

/**
 * 棋盘上下那两道月牙里，上面写档位，下面写用时。
 *
 * 殿下 2026-09-20 问要不要把时间、步数、档位摆到盘外，问我挑哪两样。挑的是档位和时间。
 * 档位是因为她那天下到一半问过「不知道是选的什么水平」，那说明这个信息本来就缺；
 * 时间是她自己说最想看的。步数留在长按的菜单里，它不像前两样那样随时需要瞄一眼。
 *
 * 圆屏上下各只剩四十来像素，而且越往两边越窄，所以只写一行、居中，长了就按弦长收字。
 * 引擎思考时顺手把状态并进档位那一行，原先那个右上角的小黄点就不必了。
 */
/**
 * 把一行字画进圆屏里，保证不被边缘切掉。
 *
 * 画布上的字跟 Compose 的 Text 不一样，它既不会换行也不会省略，超出去的部分直接被屏幕
 * 切掉。而圆屏越靠近上下两端可用的宽度越窄：一行字画在离中心 dy 远的地方，能用的宽度
 * 是那个高度上的弦长，不是整个屏宽。所以这里先算出这一行实际能占多宽，再按需要把字号
 * 收下来。收到 minScale 仍放不下的才截断，那种情形只会出现在极窄的表加极大的字号上。
 *
 * band 给的是这一行可以落在的上下范围（棋盘之外那一条），字先在里头居中，字号大到
 * 塞不下时连带着一起缩，这样它永远不会压到棋盘上去。
 */
private fun DrawScope.drawTextFitted(
    text: String,
    bandTop: Float,
    bandBottom: Float,
    paint: android.graphics.Paint,
    round: Boolean,
    minScale: Float = 0.6f,
) {
    if (text.isEmpty()) return
    val bandH = bandBottom - bandTop
    if (bandH <= 0f) return

    // 竖向：字高不能超过这条带子
    val maxByBand = bandH * 0.78f
    if (paint.textSize > maxByBand) paint.textSize = maxByBand

    val baseline = (bandTop + bandBottom) / 2f + paint.textSize * 0.36f

    // 横向：取这一行上下两缘里更靠近屏幕端点的那一条来算弦长，才不会有半个字探出去
    val cy = size.height / 2f
    val glyphTop = baseline - paint.textSize * 0.82f
    val glyphBottom = baseline + paint.textSize * 0.22f
    val dy = maxOf(abs(glyphTop - cy), abs(glyphBottom - cy))
    val ry = size.height / 2f
    val avail = if (!round) size.width * 0.92f
        else if (dy >= ry) 0f
        else size.width * sqrt((1f - (dy / ry) * (dy / ry)).coerceAtLeast(0f)) - size.width * 0.05f
    if (avail <= 0f) return

    val want = paint.measureText(text)
    if (want > avail) paint.textSize = paint.textSize * (avail / want).coerceAtLeast(minScale)

    drawContext.canvas.nativeCanvas.drawText(text, size.width / 2f, baseline, paint)
}

/**
 * 棋盘上下两行字：上面是操作状态（轮到你、选择落点、思考中、将军，终局后是结果），
 * 下面平时是用时，刚走完一着的几秒里是那一着的记谱。
 *
 * 字号乘上系统设置里的倍率，再交给 drawTextFitted 按所在高度的弦长收一收。两件事缺一
 * 不可：只跟随字号不收，调大之后英文那句「Beginner · thinking」会从圆边两侧探出去；
 * 只收不跟随，等于没听系统设置。棋盘本身的位置不动，这两行各自落在棋盘之外的空当里。
 */
private fun DrawScope.drawStatusLines(
    c: Float,
    boardTop: Float,
    boardHeight: Float,
    topLabel: String,
    topHighlight: Boolean,
    bottomLabel: String,
    bottomColor: Int,
    fontScale: Float,
    round: Boolean,
    statusPaint: android.graphics.Paint,
) {
    fun paint(color: Int) = statusPaint.apply {
        // 原先是 0.46 格，在表上折合约 7dp，而棋盘上下的空当还有一倍以上的余量，抬腕一瞥
        // 读不清「轮到你」「选择落点」。提到 0.7 格；过长的英文由 drawTextFitted 按弦长收回去。
        textSize = c * 0.70f * fontScale
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = Typeface.SANS_SERIF
        isAntiAlias = true
        this.color = color
    }

    // 棋盘的木底比格线本身还各外扩半格，所以这里以它的外缘为界
    val boardPad = c * 0.48f
    // 基准字号提高之后，收字的下限相应放低，最小能收到的绝对字号仍跟原先一样
    // （0.7 × 0.4 约等于 0.46 × 0.6）。不放低的话，系统字号调到最大时「Beginner · thinking」
    // 收到下限仍比弦长宽，两头会探到圆外。
    val minScale = 0.4f
    drawTextFitted(topLabel, 0f, boardTop - boardPad, paint(if (topHighlight) 0xFFE5C07B.toInt() else 0xFFF2F4F8.toInt()), round, minScale)
    drawTextFitted(bottomLabel, boardTop + boardHeight + boardPad, size.height, paint(bottomColor), round, minScale)
}

/**
 * 刚走的那一步，起讫各画一个圈。
 *
 * 原先只在起讫两格底下铺一层淡黄，太轻了，殿下 2026-09-20 说「对方下什么子现在不是
 * 特别清楚显示」。表上格子只有三毫米，底色的深浅根本分辨不出来，得画出来。
 * 起初连起讫两点画了一根杆子，同日她说杆子多余，两个圈就够，遂去掉。
 * 同日她又说自己走的那一步也该标出来，用绿圈，跟对方的蓝圈对称。原先自己那一步是在
 * 两格底下铺一层半透明的黄色方块，她说「不太明显，而且不对称」，那层方块已经去掉。
 *
 * 绿色跟光标是同一族，但两者不会同时出现：轮到自己时盘上标的是对方刚走的那一步，
 * 是蓝的；自己这一步的绿圈只在对方思考的那几秒里看得见，那时候光标是隐着的。
 */
private fun DrawScope.drawMoveMarker(ox: Float, oy: Float, c: Float, move: Move?, color: Color, flipped: Boolean) {
    if (move == null) return
    val a = Offset(ox + flipCol(move.from.col, flipped) * c, oy + flipRow(move.from.row, flipped) * c)
    val b = Offset(ox + flipCol(move.to.col, flipped) * c, oy + flipRow(move.to.row, flipped) * c)

    // 起点一个细圈，标明它原先在哪儿
    drawCircle(color, c * 0.30f, a, style = Stroke(2.5f))
    // 终点一个粗圈，这是它现在所在的位置
    drawCircle(color, c * 0.50f, b, style = Stroke(3.5f))
}

private fun DrawScope.drawCheckGlow(ox: Float, oy: Float, c: Float, board: Board, flipped: Boolean) {
    val g = board.getAllPieces().find { it.type == PieceType.GENERAL && it.color == board.currentPlayer } ?: return
    drawCircle(Color(0xCCE5484D), c * 0.52f, Offset(ox + flipCol(g.position.col, flipped) * c, oy + flipRow(g.position.row, flipped) * c), style = Stroke(3f))
}

/**
 * 终局盖在棋盘上的那两行。
 *
 * 结果那句多数时候很短（红胜、和棋），可「裁决失败，请重开」的英文是三十三个字符，
 * 按原先的字号画出去有屏宽的一倍半，两头全被切掉。现在同样先跟随系统字号，再按弦长收。
 */
private fun DrawScope.drawGameOver(msg: String, tapToReturn: String, c: Float, fontScale: Float, round: Boolean, p: android.graphics.Paint, s: android.graphics.Paint) {
    drawRect(Color(0x99000000))
    val cy = size.height / 2f
    p.apply {
        color = 0xFFFFFFFF.toInt(); textSize = c * 0.9f * fontScale
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
    }
    drawTextFitted(msg, cy - c * 1.3f, cy + c * 0.2f, p, round)

    s.apply {
        color = 0xAAFFFFFF.toInt(); textSize = c * 0.38f * fontScale
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = Typeface.SANS_SERIF; isAntiAlias = true
    }
    drawTextFitted(tapToReturn, cy + c * 0.35f, cy + c * 1.05f, s, round)
}
