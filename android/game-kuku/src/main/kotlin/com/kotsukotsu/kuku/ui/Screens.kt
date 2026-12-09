package com.kotsukotsu.kuku.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kotsukotsu.core.points.Modes
import com.kotsukotsu.core.sync.LocalView
import com.kotsukotsu.kuku.Banner
import com.kotsukotsu.kuku.GameViewModel
import com.kotsukotsu.kuku.Screen

/*
 * 九九の画面（docs/06 1.1〜1.4、1.8・1.9）。色・角の丸さ・文字は LocalPalette（ふつう／ゆるふわ）から取る。
 * 相棒（buddy）は ゆるふわで相棒を選んでいるときだけ渡される。null なら これまでと同じ画面。
 */

@Composable
fun KukuRoot(vm: GameViewModel) {
    val screen by vm.screen.collectAsState()
    val soundOn by vm.soundOn.collectAsState()
    val look by vm.look.collectAsState()
    KukuTheme(if (look.fancy) YurufuwaPalette else StandardPalette) {
        val p = LocalPalette.current
        Box(Modifier.fillMaxSize().background(p.background)) {
            if (p.fancy) SoftPattern()
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                when (val s = screen) {
                    Screen.Loading -> Center { CircularProgressIndicator(color = p.primary) }
                    is Screen.Setup -> SetupScreen(s, vm)
                    Screen.UpdateRequired -> Center {
                        Text("アプリを こうしんしてね", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = p.ink)
                        Text("「こつこつ」から ひらくと あたらしく なるよ", fontSize = 18.sp, color = p.ink)
                        Text("できない ときは おうちの ひとに たのんでね", fontSize = 16.sp, color = p.ink)
                    }
                    is Screen.Encourage -> EncourageScreen(s, vm, look.buddy)
                    is Screen.ModeSelect -> ModeSelectScreen(s, vm, soundOn, look.buddy)
                    is Screen.Quiz -> QuizScreen(s, vm, look.buddy)
                    is Screen.ModeResult -> ModeResultScreen(s, vm, look.buddy)
                    is Screen.SessionResult -> SessionResultScreen(s, vm, look.buddy)
                    is Screen.Wallet -> WalletScreen(s, vm)
                }
            }
        }
    }
}

@Composable
private fun Center(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        content()
    }
}

/** ボタンの色の種類（テーマごとの色は KukuPalette）。 */
private enum class Tone { PRIMARY, SECONDARY, GOOD, NEUTRAL, DONE }

@Composable
private fun toneColor(t: Tone): Color {
    val p = LocalPalette.current
    return when (t) {
        Tone.PRIMARY -> p.primaryBtn
        Tone.SECONDARY -> p.secondaryBtn
        Tone.GOOD -> p.goodBtn
        Tone.NEUTRAL -> p.neutralBtn
        Tone.DONE -> p.doneBtn
    }
}

@Composable
private fun BigButton(text: String, tone: Tone, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    val p = LocalPalette.current
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(p.corner),
        colors = ButtonDefaults.buttonColors(containerColor = toneColor(tone), contentColor = p.onButton),
        elevation = if (p.fancy) ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 0.dp) else ButtonDefaults.buttonElevation(),
    ) { Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
}

/** 白いカード（角の丸さはテーマに合わせる）。 */
@Composable
private fun cardModifier(radius: Int = 16): Modifier {
    val p = LocalPalette.current
    val r = if (p.fancy) p.corner else radius.dp
    return Modifier.clip(RoundedCornerShape(r)).background(p.card)
}

// ---------- 初回登録 ----------

@Composable
private fun SetupScreen(s: Screen.Setup, vm: GameViewModel) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("はじめの とうろく", fontSize = 30.sp, fontWeight = FontWeight.Black, color = p.ink)
        Text("おうちの ひとと いっしょに やってね", fontSize = 16.sp, color = p.ink)
        OutlinedTextField(
            value = s.address, onValueChange = vm::setAddress, singleLine = true, enabled = !s.busy,
            label = { Text("サーバの アドレス（れい 192.168.1.10:8000）") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth(),
        )
        if (s.children == null) BigButton("つぎへ", Tone.PRIMARY, enabled = !s.busy) { vm.loadChildren() }
        if (s.busy) CircularProgressIndicator(color = p.primary)
        s.error?.let { Text(it, color = p.bad, fontSize = 18.sp) }
        s.children?.let { kids ->
            if (kids.isNotEmpty()) Text("じぶんの なまえを えらんでね", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink)
            kids.forEach { c -> BigButton(c.displayName, Tone.SECONDARY, enabled = !s.busy) { vm.register(c) } }
            TextButton(onClick = { vm.setAddress(s.address) }) { Text("アドレスを なおす") }
        }
    }
}

// ---------- 励まし ----------

@Composable
private fun EncourageScreen(s: Screen.Encourage, vm: GameViewModel, buddy: BuddyLook?) {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxSize().clickable { vm.skipEncourage() }.padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (buddy != null) {
            Buddy(buddy, Mood.HAPPY, 150.dp)
            Spacer(Modifier.height(12.dp))
            BuddySays(null, s.message, fontSize = 26.sp)
        } else {
            Text(s.message, fontSize = 30.sp, fontWeight = FontWeight.Black, color = p.primary, textAlign = TextAlign.Center, lineHeight = 42.sp)
        }
        Spacer(Modifier.height(32.dp))
        Text("れんぞく ${s.view.streakDays} にち", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = p.ink)
        Text("せいかいりつ ${(s.view.cumulativeAccuracy * 100).toInt()}%", fontSize = 24.sp, color = p.ink)
        if (s.pointsUpdated) {
            Spacer(Modifier.height(24.dp))
            Text("ポイントが こうしん されました", fontSize = 20.sp, color = p.secondary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
        Text("タップで すすむ", fontSize = 14.sp, color = p.muted)
    }
}

// ---------- モード選択 ----------

@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier.then(cardModifier()).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 13.sp, color = p.muted)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun StatsRow(v: LocalView) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Stat("きょう のこり", "${v.questionsLeft}もん", p.secondary, Modifier.weight(1f))
        Stat("きょうの ポイント", "あと${v.todayPointsLeft}", p.primary, Modifier.weight(1f))
        Stat("こんげつ", "あと${v.monthLeft}", p.good, Modifier.weight(1f))
    }
}

@Composable
private fun ModeSelectScreen(s: Screen.ModeSelect, vm: GameViewModel, soundOn: Boolean, buddy: BuddyLook?) {
    val p = LocalPalette.current
    val v = s.view
    val open = v.questionsLeft > 0
    NotifyPermissionDialog(vm)
    Column(Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (buddy != null) {
                Buddy(buddy, Mood.NORMAL, 56.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text("れんぞく ${v.streakDays}にち", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.weight(1f))
            TextButton(onClick = vm::toggleSound) { Text(if (soundOn) "🔊 おと オン" else "🔇 おと オフ", fontSize = 16.sp, color = p.ink) }
        }
        StatsRow(v)
        WalletChip(v.balance, onClick = vm::openWallet)
        if (v.pendingCount > 0) Text("まだ おくっていない きろく：${v.pendingCount}こ（いえの Wi-Fi で おくるよ）", fontSize = 13.sp, color = p.muted)
        s.notice?.let { Text(it, fontSize = 26.sp, fontWeight = FontWeight.Black, color = p.bad, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        if (s.choosingDan) {
            Text("どの だんに する？", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = p.ink)
            val graduated = v.graduatedDans(Modes.SELECT)
            for (row in 0 until 3) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (c in 1..3) {
                    val dan = row * 3 + c
                    val done = dan in graduated
                    BigButton(if (done) "🎓${dan}" else "${dan}のだん", if (done) Tone.DONE else Tone.SECONDARY, enabled = open,
                        modifier = Modifier.weight(1f)) { vm.startMode(Modes.SELECT, dan) }
                }
            }
            v.rules.graduation?.let { g ->
                if (graduated.isNotEmpty()) {
                    Text("🎓 は そつぎょうした だん。れんしゅう できるけど ポイントは 1もん ${g.pointsPerCorrect}だよ。" +
                        "まだの だんで ポイントを ためよう！", fontSize = 15.sp, color = p.ink)
                } else {
                    Text("${g.rate}% できた だんは そつぎょう！（そのあと えらんでも ポイントは ${g.pointsPerCorrect}）", fontSize = 15.sp, color = p.muted)
                }
            }
            TextButton(onClick = { vm.chooseDan(false) }) { Text("もどる", fontSize = 18.sp, color = p.ink) }
        } else {
            BigButton("じゅんばん（${v.nextSequentialDan}のだん）", Tone.GOOD, enabled = open) { vm.startMode(Modes.SEQUENTIAL) }
            BigButton("だんを えらぶ", Tone.SECONDARY, enabled = open) { vm.chooseDan(true) }
            BigButton("チャレンジ（ランダム）", Tone.PRIMARY, enabled = open) { vm.startMode(Modes.CHALLENGE) }
            Text("チャレンジは 1もん ${v.rules.pointsPerCorrect[Modes.CHALLENGE]}ポイント！", fontSize = 15.sp, color = p.muted)
            Spacer(Modifier.height(8.dp))
            BigButton("おわる", Tone.NEUTRAL) { vm.finishSession() }
        }
    }
}

/** はじめての モード選択で一度だけ：おしらせ通知の許可を尋ねる（Android 13 以上、docs/06 1.7）。 */
@Composable
private fun NotifyPermissionDialog(vm: GameViewModel) {
    val ask by vm.askNotify.collectAsState()
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.notifyAsked() }
    if (!ask || Build.VERSION.SDK_INT < 33) return
    AlertDialog(
        onDismissRequest = vm::notifyAsked,
        title = { Text("🔔 おしらせ", fontWeight = FontWeight.Bold) },
        text = { Text("九九を やって いない ひに、「きょうも やってみよう！」と おしらせしても いい？", fontSize = 18.sp) },
        confirmButton = { TextButton(onClick = { request.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("いいよ", fontSize = 18.sp) } },
        dismissButton = { TextButton(onClick = vm::notifyAsked) { Text("いらない", fontSize = 18.sp) } },
    )
}

// ---------- おさいふ ----------

/** モード選択の「おさいふ」ボタン。タップで おさいふ画面へ。 */
@Composable
private fun WalletChip(balance: Int, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().then(cardModifier()).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("💰 おさいふ", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.weight(1f))
        Text("${yen(balance)}えん", fontSize = 26.sp, fontWeight = FontWeight.Black, color = if (balance < 0) p.bad else p.good)
        Text("  ＞", fontSize = 20.sp, color = p.muted)
    }
}

private fun yen(v: Int) = "%,d".format(v)

@Composable
private fun Meter(label: String, value: Int, cap: Int, color: Color) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().then(cardModifier()).padding(14.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, fontSize = 18.sp, color = p.ink, modifier = Modifier.weight(1f))
            Text("$value", fontSize = 28.sp, fontWeight = FontWeight.Black, color = color)
            Text(" / $cap", fontSize = 16.sp, color = p.muted)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { if (cap > 0) (value.toFloat() / cap).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)), color = color, trackColor = color.copy(alpha = 0.15f),
        )
    }
}

/** いまの ポイント（おさいふ）と、きょう・こんげつ ためた ポイント（docs/06 1.3.2）。 */
@Composable
private fun WalletScreen(s: Screen.Wallet, vm: GameViewModel) {
    val p = LocalPalette.current
    val v = s.view
    BackHandler { vm.closeWallet() }
    Column(Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("💰 おさいふ", fontSize = 30.sp, fontWeight = FontWeight.Black, color = p.ink)
        Column(Modifier.fillMaxWidth().then(cardModifier(24)).padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("いまの ポイント", fontSize = 18.sp, color = p.muted)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(yen(v.balance), fontSize = 64.sp, fontWeight = FontWeight.Black, color = if (v.balance < 0) p.bad else p.good)
                Text(" えん", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.padding(bottom = 10.dp))
            }
            Text("1ポイント ＝ 1えん", fontSize = 14.sp, color = p.muted)
        }
        Meter("きょう ためた ポイント", v.todayStudyPoints, v.rules.dailyPointCap, p.primary)
        Meter("こんげつ ためた ポイント", v.monthEarned, v.rules.monthlyCap, p.secondary)
        Text("🔥 れんぞく ${v.streakDays}にち", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink)
        Text("おうちの ひとと おかいものに つかうと、おさいふの ポイントが へるよ", fontSize = 14.sp, color = p.muted, textAlign = TextAlign.Center)
        if (v.pendingCount > 0) {
            Text("まだ おくっていない きろくの ぶんも たしているよ。いえの Wi-Fi で おくると かくていするよ", fontSize = 13.sp, color = p.muted, textAlign = TextAlign.Center)
        }
        if (s.notifyOff) {
            Text("🔕 おしらせが オフに なっているよ（おうちの ひとに きいてね）", fontSize = 14.sp, color = p.bad, textAlign = TextAlign.Center)
        }
        BigButton("もどる", Tone.SECONDARY) { vm.closeWallet() }
    }
}

// ---------- 出題 ----------

@Composable
private fun QuizScreen(s: Screen.Quiz, vm: GameViewModel, buddy: BuddyLook?) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize()) {
    // 苦手クリアのときだけ 小さな紙ふぶき（相棒がいなくても）
    if (s.weakClear) key(s.index) { Confetti(count = 28) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${s.index + 1} / ${s.questions.size}", fontSize = 20.sp, color = p.muted, modifier = Modifier.weight(1f))
            if (buddy != null) {
                // 正解で ぴょん、まちがいで ありゃ（テンキーの じゃまに ならない 右上）
                val mood = when (s.lastCorrect) { true -> Mood.HAPPY; false -> Mood.OOPS; null -> Mood.NORMAL }
                Buddy(buddy, mood, 64.dp, bounceKey = Triple(s.index, s.lastCorrect, s.weakClear), cheer = s.weakClear)
            }
            TextButton(onClick = vm::quitQuiz) { Text("やめる", color = p.muted) }
        }
        // 画面上部：問題（アニメーションは 200ms 以内）
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            AnimatedContent(targetState = s.index, transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(80)) }, label = "q") { idx ->
                val q = s.questions[idx]
                val isCurrent = idx == s.index
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${q.a} × ${q.b} =", fontSize = 56.sp, fontWeight = FontWeight.Black, color = p.ink)
                        Spacer(Modifier.width(12.dp))
                        Box(
                            Modifier.width(110.dp).clip(RoundedCornerShape(if (p.fancy) 24.dp else 16.dp))
                                .background(when (if (isCurrent) s.lastCorrect else null) { true -> p.good.copy(alpha = 0.25f); false -> p.bad.copy(alpha = 0.2f); null -> p.card })
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(if (isCurrent) s.input.ifEmpty { " " } else " ", fontSize = 56.sp, fontWeight = FontWeight.Black, color = p.ink) }
                    }
                    when {
                        !isCurrent -> Text(" ", fontSize = 28.sp)
                        s.weakClear -> WeakClearBadge()
                        s.lastCorrect == true -> Text("せいかい！", fontSize = 28.sp, color = p.good, fontWeight = FontWeight.Bold)
                        s.showingAnswer -> Text("こたえは ${q.answer}", fontSize = 32.sp, color = p.bad, fontWeight = FontWeight.Bold)
                        else -> Text(" ", fontSize = 28.sp)
                    }
                }
            }
        }
        // 画面中央〜下部：テンキー
        Keypad(vm)
    }
    }
}

/** 苦手な問題に正解したときの「にがて クリア！」（REQ-GAME-27）。ぽんと ふくらんで出る。 */
@Composable
private fun WeakClearBadge() {
    val p = LocalPalette.current
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { pop.animateTo(1.15f, tween(130)); pop.animateTo(1f, tween(90)) }
    Box(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }
        .clip(RoundedCornerShape(50)).background(p.accent).padding(horizontal = 18.dp, vertical = 4.dp)) {
        Text("にがて クリア！", fontSize = 28.sp, color = Color.White, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun Keypad(vm: GameViewModel) {
    val p = LocalPalette.current
    val rows = listOf(listOf("7", "8", "9"), listOf("4", "5", "6"), listOf("1", "2", "3"), listOf("けす", "0", "けってい"))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (r in rows) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (k in r) {
                val color = when (k) { "けってい" -> p.primaryBtn; "けす" -> p.neutralBtn; else -> p.secondaryBtn }
                Button(
                    onClick = { when (k) { "けす" -> vm.clear(); "けってい" -> vm.decide(); else -> vm.key(k.toInt()) } },
                    modifier = Modifier.weight(1f).aspectRatio(1.6f), shape = RoundedCornerShape(if (p.fancy) 26.dp else 18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = p.onButton), contentPadding = PaddingValues(0.dp),
                ) { Text(k, fontSize = if (k.length > 1) 22.sp else 36.sp, fontWeight = FontWeight.Black) }
            }
        }
    }
}

// ---------- モード結果 ----------

@Composable
private fun ModeResultScreen(s: Screen.ModeResult, vm: GameViewModel, buddy: BuddyLook?) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize()) {
        Confetti()
        Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(16.dp))
            if (buddy != null) Buddy(buddy, Mood.HAPPY, 110.dp, bounceKey = s)
            Text("${s.correct} / ${s.total} もん せいかい", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = p.ink)
            CountUpText(s.points, p.primary, suffix = "pt")
            Text("ゲット！", fontSize = 32.sp, fontWeight = FontWeight.Black, color = p.primary)
            s.selfBest.forEach {
                Text("🏆 ${it.dan}のだん ${it.threshold}% たっせい！ +${it.bonus}", fontSize = 22.sp, fontWeight = FontWeight.Black, color = p.accent)
            }
            s.graduatedNow.forEach {
                Text("🎓 ${it}のだん そつぎょう！ つぎの だんに チャレンジしよう", fontSize = 22.sp, fontWeight = FontWeight.Black,
                    color = p.good, textAlign = TextAlign.Center)
            }
            if (s.playedGraduated) Text("そつぎょうした だんの れんしゅう だよ", fontSize = 16.sp, color = p.muted)
            s.banners.forEach { b ->
                Text(b.text, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                    color = when (b) { Banner.DAY_DONE -> p.bad; Banner.MONTH_DONE -> p.good; else -> p.secondary })
            }
            Spacer(Modifier.weight(1f))
            if (s.canContinue) BigButton("つづける", Tone.GOOD) { vm.continuePlaying() }
            BigButton("おわる", Tone.NEUTRAL) { vm.finishSession() }
        }
    }
}

// ---------- プレイ結果（「おわる」のあと） ----------

@Composable
private fun SessionResultScreen(s: Screen.SessionResult, vm: GameViewModel, buddy: BuddyLook?) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize()) {
        Confetti(120)
        Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(24.dp))
            Text("きょうの けっか", fontSize = 28.sp, fontWeight = FontWeight.Black, color = p.ink)
            CountUpText(s.studyPoints + s.selfBestBonus + s.streakBonus, p.primary, size = 88, suffix = "pt")
            Text("せいかい ${s.studyPoints}pt" + if (s.selfBestBonus > 0) "  じこベスト ${s.selfBestBonus}pt" else "", fontSize = 18.sp, color = p.ink)
            if (s.streakBonus > 0) {
                Text("🔥 れんぞく ${s.streakDays}にち ボーナス +${s.streakBonus}", fontSize = 24.sp, fontWeight = FontWeight.Black, color = p.bad)
            }
            Text("おさいふ ${s.view.balance}えん", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.good)
            // 褒め言葉（docs/06 1.9）：相棒がいれば吹き出しで、いなければ文だけ
            if (s.praise.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                if (buddy != null) {
                    BuddySays(buddy, s.praise, Mood.HAPPY, buddySize = 110.dp)
                } else {
                    Text(s.praise, fontSize = 24.sp, fontWeight = FontWeight.Black, color = p.accent, textAlign = TextAlign.Center, lineHeight = 34.sp)
                }
            }
            Spacer(Modifier.weight(1f))
            BigButton("さいしょに もどる", Tone.PRIMARY) { vm.backToTop() }
            Spacer(Modifier.size(8.dp))
        }
    }
}
