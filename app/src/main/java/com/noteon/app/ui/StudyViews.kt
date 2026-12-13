package com.noteon.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noteon.app.ai.StudyAi
import com.noteon.app.data.Material
import com.noteon.app.data.MindNode
import com.noteon.app.data.Store

private val Right = Color(0xFF12A594)
private val Wrong = Color(0xFFE5484D)

// ======================= 퀴즈 =======================

@Composable
fun QuizTab(m: Material) {
    val k = StudyAi.key(m, "quiz")
    val busy = Store.busy[k] == true
    val err = Store.errors[k]
    var count by rememberSaveable { mutableIntStateOf(10) }
    var wrongOnly by rememberSaveable { mutableStateOf(false) }
    val quiz = m.ai.quiz

    @Composable
    fun CountPicker() = Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("문제 수", fontSize = 14.sp)
        listOf(5, 10, 15, 20).forEach { n -> FilterChip(count == n, { count = n }, label = { Text("$n") }) }
    }

    if (quiz == null) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                EmptyAi("객관식 퀴즈", "자료 내용으로 시험 수준의 4지선다 문제를 만들고, 풀면 바로 채점과 해설을 보여 줍니다.", busy, err, "퀴즈 만들기") { StudyAi.makeQuiz(m, count) }
            }
            Box(Modifier.fillMaxWidth().padding(bottom = 32.dp), contentAlignment = Alignment.Center) { CountPicker() }
        }
        return
    }

    val answered = quiz.count { it.picked != null }
    val correct = quiz.count { it.picked == it.answer }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    if (answered == quiz.size) "${quiz.size}문제 중 ${correct}개 맞힘" else "${quiz.size}문제 중 ${answered}개 풀었음",
                    color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                )
                LinearProgressIndicator(
                    progress = { answered / quiz.size.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = Color.White, trackColor = Color.White.copy(alpha = 0.3f),
                )
                if (answered > 0) Text("정답률 ${correct * 100 / answered}%", color = Color.White.copy(alpha = 0.9f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(wrongOnly, { wrongOnly = !wrongOnly }, label = { Text("틀린 문제만") })
                TextButton(onClick = { Store.updateAi(m.id) { a -> a.copy(quiz = a.quiz?.map { it.copy(picked = null) }) }; wrongOnly = false }) { Text("다시 풀기") }
            }
        }
        val shown = quiz.withIndex().filter { !wrongOnly || (it.value.picked != null && it.value.picked != it.value.answer) }
        itemsIndexed(shown, key = { _, iv -> iv.index }) { _, (qi, q) ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("문제 ${qi + 1}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(q.question, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 25.sp)
                q.choices.forEachIndexed { ci, c ->
                    val done = q.picked != null
                    val border = when {
                        done && ci == q.answer -> Right
                        done && ci == q.picked -> Wrong
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (done && ci == q.answer) Right.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface)
                            .border(2.dp, border, RoundedCornerShape(12.dp))
                            .clickable(enabled = !done) { Store.updateAi(m.id) { a -> a.copy(quiz = a.quiz?.mapIndexed { i, x -> if (i == qi) x.copy(picked = ci) else x }) } }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${ci + 1}", fontWeight = FontWeight.Bold, color = border.takeIf { done && (ci == q.answer || ci == q.picked) } ?: MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("   $c", fontSize = 16.sp)
                    }
                }
                if (q.picked != null) {
                    Text(
                        if (q.picked == q.answer) "정답입니다" else "오답입니다 · 정답은 ${q.answer + 1}번",
                        color = if (q.picked == q.answer) Right else Wrong, fontWeight = FontWeight.Bold,
                    )
                    Text(q.explanation, fontSize = 15.sp, lineHeight = 23.sp)
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CountPicker()
                RegenRow(busy, err, "새 문제 만들기") { StudyAi.makeQuiz(m, count) }
            }
        }
    }
}

// ======================= 플래시카드 =======================

@Composable
fun CardsTab(m: Material) {
    val k = StudyAi.key(m, "cards")
    val busy = Store.busy[k] == true
    val err = Store.errors[k]
    val cards = m.ai.cards
    if (cards == null) {
        EmptyAi("플래시카드", "용어와 개념을 앞뒤 카드로 만들어 외우기 쉽게 합니다. '알아요/몰라요'로 모르는 카드만 다시 볼 수 있어요.", busy, err, "카드 만들기") { StudyAi.makeCards(m) }
        return
    }
    var unknownOnly by rememberSaveable { mutableStateOf(false) }
    var pos by rememberSaveable { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    val deck = cards.withIndex().filter { !unknownOnly || it.value.known != true }
    val known = cards.count { it.known == true }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("외운 카드 $known / ${cards.size}", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
            FilterChip(unknownOnly, { unknownOnly = !unknownOnly; pos = 0; flipped = false }, label = { Text("모르는 카드만") })
        }
        LinearProgressIndicator(progress = { known / cards.size.toFloat() }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = Right)

        if (deck.isEmpty()) {
            Text("모든 카드를 외웠어요!", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 40.dp).fillMaxWidth(), textAlign = TextAlign.Center)
            OutlinedButton(onClick = { Store.updateAi(m.id) { a -> a.copy(cards = a.cards?.map { it.copy(known = null) }) }; pos = 0 }) { Text("처음부터 다시") }
        } else {
            val i = pos.coerceIn(0, deck.size - 1)
            val (ci, card) = deck[i]
            val angle by animateFloatAsState(if (flipped) 180f else 0f, label = "flip")
            Box(
                Modifier.fillMaxWidth().height(300.dp)
                    .graphicsLayer { rotationY = angle; cameraDistance = 12 * density }
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (angle <= 90f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { flipped = !flipped }
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(Modifier.graphicsLayer { rotationY = if (angle > 90f) 180f else 0f }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (angle <= 90f) "앞면" else "뒷면", fontSize = 13.sp, color = if (angle <= 90f) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (angle <= 90f) card.front else card.back,
                        fontSize = if (angle <= 90f) 26.sp else 19.sp,
                        fontWeight = if (angle <= 90f) FontWeight.Bold else FontWeight.Normal,
                        color = if (angle <= 90f) Color.White else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center, lineHeight = 30.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("눌러서 뒤집기", fontSize = 13.sp, color = if (angle <= 90f) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("${i + 1} / ${deck.size}", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            fun mark(knownNow: Boolean) {
                Store.updateAi(m.id) { a -> a.copy(cards = a.cards?.mapIndexed { j, c -> if (j == ci) c.copy(known = knownNow) else c }) }
                flipped = false
                if (!(unknownOnly && knownNow)) pos = (i + 1) % deck.size
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { mark(false) }, modifier = Modifier.weight(1f).height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Wrong)) { Text("몰라요", fontSize = 17.sp) }
                Button(onClick = { mark(true) }, modifier = Modifier.weight(1f).height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Right)) { Text("알아요", fontSize = 17.sp) }
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { pos = (i - 1 + deck.size) % deck.size; flipped = false }) { Text("← 이전") }
                TextButton(onClick = { pos = (i + 1) % deck.size; flipped = false }) { Text("다음 →") }
            }
        }
        Spacer(Modifier.height(8.dp))
        RegenRow(busy, err, "카드 새로 만들기") { StudyAi.makeCards(m) }
        Spacer(Modifier.height(30.dp))
    }
}

// ======================= 마인드맵 =======================

private val Levels = listOf(Color(0xFF1F5AE0), Color(0xFF12A594), Color(0xFFF5A524), Color(0xFF8E4EC6), Color(0xFFE5484D))

@Composable
fun MindmapTab(m: Material) {
    val k = StudyAi.key(m, "mindmap")
    val busy = Store.busy[k] == true
    val err = Store.errors[k]
    val nodes = m.ai.mindmap
    if (nodes == null) {
        EmptyAi("마인드맵", "자료의 큰 줄기와 세부 개념을 가지처럼 펼쳐 한눈에 구조를 봅니다. 가지를 눌러 접고 펼 수 있어요.", busy, err, "마인드맵 만들기") { StudyAi.makeMindmap(m) }
        return
    }
    val children = remember(nodes) { nodes.groupBy { it.parent } }
    val ids = remember(nodes) { nodes.map { it.id }.toSet() }
    // 부모가 없는 노드(잘못된 parent 포함)를 뿌리로 본다.
    val roots = remember(nodes) { nodes.filter { it.parent.isEmpty() || it.parent !in ids } }
    var collapsed by remember(nodes) { mutableStateOf(setOf<String>()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        RegenRow(busy, err, onClick = { StudyAi.makeMindmap(m) })
        Spacer(Modifier.height(10.dp))
        roots.forEach { r ->
            Text(
                r.label, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Levels[0]).padding(horizontal = 18.dp, vertical = 12.dp),
            )
            Branches(r.id, 1, children, collapsed) { id -> collapsed = if (id in collapsed) collapsed - id else collapsed + id }
            Spacer(Modifier.height(16.dp))
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun Branches(parent: String, depth: Int, children: Map<String, List<MindNode>>, collapsed: Set<String>, toggle: (String) -> Unit) {
    val kids = children[parent].orEmpty()
    val color = Levels[depth % Levels.size]
    Column(Modifier.padding(start = 14.dp)) {
        kids.forEach { n ->
            val hasKids = !children[n.id].isNullOrEmpty()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Box(Modifier.width(16.dp).height(3.dp).background(color.copy(alpha = 0.6f)))
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp))
                        .background(if (depth == 1) color else color.copy(alpha = 0.14f))
                        .border(1.5.dp, color, RoundedCornerShape(12.dp))
                        .clickable(enabled = hasKids) { toggle(n.id) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        n.label, fontSize = if (depth == 1) 17.sp else 15.sp,
                        fontWeight = if (depth <= 2) FontWeight.Bold else FontWeight.Medium,
                        color = if (depth == 1) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                    if (hasKids) {
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.size(20.dp).clip(CircleShape).background(if (depth == 1) Color.White.copy(alpha = 0.3f) else color.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                            Text(if (n.id in collapsed) "+" else "−", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (depth == 1) Color.White else color)
                        }
                    }
                }
            }
            if (hasKids && n.id !in collapsed) {
                Row {
                    Box(Modifier.padding(start = 0.dp).width(3.dp).heightIn(min = 0.dp))
                    Branches(n.id, depth + 1, children, collapsed, toggle)
                }
            }
        }
    }
}
