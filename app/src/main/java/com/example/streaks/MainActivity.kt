package com.example.streaks

import android.app.DatePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

private val Ink = Color(0xFF332A27)
private val Muted = Color(0xFF8E817B)
private val Cream = Color(0xFFFFF8F0)
private val Orange = Color(0xFFFF7A36)
private val Peach = Color(0xFFFFE7D8)
private val Green = Color(0xFF55A978)

enum class TrackKind { DAILY, ABSTINENCE, LIFE }

data class Tracker(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val kind: TrackKind,
    val startDate: LocalDate,
    val completedDates: Set<LocalDate> = emptySet(),
)

class TrackerStore(context: android.content.Context) {
    private val prefs = context.getSharedPreferences("streaks", android.content.Context.MODE_PRIVATE)

    fun load(): List<Tracker> {
        val array = runCatching { JSONArray(prefs.getString("trackers", "[]")) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until array.length()) {
                runCatching {
                    val item = array.getJSONObject(i)
                    Tracker(
                        id = item.getString("id"),
                        name = item.getString("name"),
                        kind = TrackKind.valueOf(item.getString("kind")),
                        startDate = LocalDate.parse(item.getString("start")),
                        completedDates = item.optJSONArray("completed").toDates(),
                    )
                }.getOrNull()?.let(::add)
            }
        }
    }

    fun save(trackers: List<Tracker>, birthday: LocalDate?, onboardingDone: Boolean) {
        val array = JSONArray()
        trackers.forEach { tracker ->
            array.put(JSONObject().apply {
                put("id", tracker.id)
                put("name", tracker.name)
                put("kind", tracker.kind.name)
                put("start", tracker.startDate.toString())
                put("completed", JSONArray().apply { tracker.completedDates.sorted().forEach { put(it.toString()) } })
            })
        }
        prefs.edit()
            .putString("trackers", array.toString())
            .putString("birthday", birthday?.toString())
            .putBoolean("onboardingDone", onboardingDone)
            .apply()
    }

    fun birthday(): LocalDate? = prefs.getString("birthday", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    fun onboardingDone(): Boolean = prefs.getBoolean("onboardingDone", false)
}

private fun JSONArray?.toDates(): Set<LocalDate> = buildSet {
    if (this@toDates == null) return@buildSet
    for (i in 0 until length()) runCatching { LocalDate.parse(getString(i)) }.getOrNull()?.let(::add)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = TrackerStore(applicationContext)
        setContent {
            MaterialTheme {
                Surface(color = Cream) {
                    TrackerHome(
                        initialTrackers = store.load(),
                        initialBirthday = store.birthday(),
                        initialOnboardingDone = store.onboardingDone(),
                        onPersist = store::save,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackerHome(
    initialTrackers: List<Tracker>,
    initialBirthday: LocalDate?,
    initialOnboardingDone: Boolean,
    onPersist: (List<Tracker>, LocalDate?, Boolean) -> Unit,
) {
    val context = LocalContext.current
    var trackers by remember { mutableStateOf(initialTrackers) }
    var birthday by remember { mutableStateOf(initialBirthday) }
    var onboardingDone by remember { mutableStateOf(initialOnboardingDone) }
    var showAdd by remember { mutableStateOf(false) }
    var selectedTracker by remember { mutableStateOf<Tracker?>(null) }
    var showBirthday by remember { mutableStateOf(!initialOnboardingDone) }

    fun persist() = onPersist(trackers, birthday, onboardingDone)
    fun chooseDate(initial: LocalDate?, onChosen: (LocalDate) -> Unit) {
        val date = initial ?: LocalDate.now().minusYears(25)
        DatePickerDialog(context, { _, year, month, day -> onChosen(LocalDate.of(year, month + 1, day)) }, date.year, date.monthValue - 1, date.dayOfMonth)
            .apply { datePicker.maxDate = System.currentTimeMillis() }
            .show()
    }

    Column(Modifier.fillMaxSize().background(Cream)) {
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 12.dp)) {
            Text("ТВОЙ ПРОГРЕСС", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Orange, letterSpacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            Text("Твои треки", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            Text("Каждый день — маленькая победа", fontSize = 14.sp, color = Muted)
        }

        if (trackers.isEmpty() && birthday == null) {
            Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🌱", fontSize = 54.sp)
                Spacer(Modifier.height(12.dp))
                Text("Начни свою серию", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text("Создай первый трек — и отмечай маленькие победы каждый день.", color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
                AddButton { showAdd = true }
                TextButton(onClick = { showBirthday = true }) { Text("Добавить трек «Жизнь»", color = Muted) }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                birthday?.let { dob ->
                    item(key = "life") {
                        TrackerCard(
                            tracker = Tracker(id = "life", name = "Жизнь", kind = TrackKind.LIFE, startDate = dob),
                            onClick = { selectedTracker = Tracker(id = "life", name = "Жизнь", kind = TrackKind.LIFE, startDate = dob) },
                            onCheck = {},
                        )
                    }
                }
                items(trackers, key = { it.id }) { tracker ->
                    TrackerCard(
                        tracker = tracker,
                        onClick = { selectedTracker = tracker },
                        onCheck = {
                            if (tracker.kind == TrackKind.DAILY) {
                                val today = LocalDate.now()
                                trackers = trackers.map { current ->
                                    if (current.id == tracker.id) current.copy(completedDates = if (today in current.completedDates) current.completedDates - today else current.completedDates + today) else current
                                }
                                persist()
                            } else {
                                trackers = trackers.map { if (it.id == tracker.id) it.copy(startDate = LocalDate.now()) else it }
                                persist()
                            }
                        },
                    )
                }
                item { AddButton { showAdd = true } }
            }
        }
    }

    if (showAdd) AddTrackerDialog(
        onDismiss = { showAdd = false },
        onCreate = { name, kind ->
            trackers = trackers + Tracker(name = name, kind = kind, startDate = LocalDate.now())
            persist()
            showAdd = false
        },
    )

    selectedTracker?.let { tracker ->
        TrackerDetailsDialog(
            tracker = tracker,
            onDismiss = { selectedTracker = null },
            onDelete = {
                if (tracker.kind == TrackKind.LIFE) birthday = null else trackers = trackers.filterNot { it.id == tracker.id }
                persist()
                selectedTracker = null
            },
            onReset = {
                trackers = trackers.map { if (it.id == tracker.id) it.copy(startDate = LocalDate.now()) else it }
                persist()
                selectedTracker = null
            },
            onPickBirthday = { chooseDate(birthday) { birthday = it; persist(); selectedTracker = null } },
        )
    }

    if (showBirthday) BirthdayDialog(
        onDismiss = { showBirthday = false; onboardingDone = true; persist() },
        onChoose = { chooseDate(null) { birthday = it; showBirthday = false; onboardingDone = true; persist() } },
    )
}

@Composable
private fun TrackerCard(tracker: Tracker, onClick: () -> Unit, onCheck: () -> Unit) {
    val count = when (tracker.kind) {
        TrackKind.DAILY -> dailyStreak(tracker.completedDates)
        TrackKind.ABSTINENCE, TrackKind.LIFE -> ChronoUnit.DAYS.between(tracker.startDate, LocalDate.now()).coerceAtLeast(0).toInt()
    }
    val isTodayDone = LocalDate.now() in tracker.completedDates
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tracker.name, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(when (tracker.kind) { TrackKind.DAILY -> "Ежедневная привычка"; TrackKind.ABSTINENCE -> "Без этого уже"; TrackKind.LIFE -> "И каждый день — твой" }, color = Muted, fontSize = 12.sp)
                }
                Text("🔥", fontSize = 24.sp)
                Spacer(Modifier.width(5.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(count.toString(), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Orange)
                    Text(if (count == 1) "день" else "дней", color = Muted, fontSize = 10.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            MilestoneRow(count)
            Spacer(Modifier.height(13.dp))
            when (tracker.kind) {
                TrackKind.DAILY -> OutlinedButton(onClick = onCheck, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Text(if (isTodayDone) "✓ Отмечено сегодня" else "Отметить сегодня", color = if (isTodayDone) Green else Ink)
                }
                TrackKind.ABSTINENCE -> Text("Нажми на карточку, чтобы посмотреть или сбросить трек", color = Muted, fontSize = 11.sp)
                TrackKind.LIFE -> Text("Трек можно скрыть или удалить нажатием на карточку", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun MilestoneRow(days: Int) {
    val marks = listOf(1, 2, 3, 7, 14, 30, 60)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        marks.forEachIndexed { index, mark ->
            val passed = days >= mark
            val isNext = !passed && marks.take(index).all { days >= it }
            Box(
                modifier = Modifier.size(if (isNext) 28.dp else 25.dp).background(if (passed) Orange else if (isNext) Peach else Color(0xFFF3EEEA), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(mark.toString(), fontSize = if (mark >= 60) 9.sp else 10.sp, fontWeight = FontWeight.Bold, color = if (passed) Color.White else if (isNext) Orange else Muted)
            }
        }
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(58.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Orange),
    ) {
        Text("＋", fontSize = 24.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.width(9.dp))
        Text("Добавить трек", fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun AddTrackerDialog(onDismiss: () -> Unit, onCreate: (String, TrackKind) -> Unit) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(TrackKind.ABSTINENCE) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый трек", color = Ink, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it.take(32) }, label = { Text("Название") }, singleLine = true)
                Spacer(Modifier.height(12.dp))
                Text("Что будем отслеживать?", color = Muted, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    KindChoice("Каждый день", kind == TrackKind.DAILY) { kind = TrackKind.DAILY }
                    KindChoice("Без этого", kind == TrackKind.ABSTINENCE) { kind = TrackKind.ABSTINENCE }
                }
                Text(if (kind == TrackKind.DAILY) "Отмечай выполнение. Пропуск дня прервёт серию." else "Счётчик растёт с сегодняшнего дня. Сброс можно сделать в карточке.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onCreate(name.trim(), kind) }) { Text("Создать", color = Orange) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = Muted) } },
        containerColor = Cream,
    )
}

@Composable
private fun KindChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) Button(onClick = onClick, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Orange)) { Text(label, fontSize = 12.sp) }
    else OutlinedButton(onClick = onClick, shape = RoundedCornerShape(12.dp)) { Text(label, fontSize = 12.sp, color = Muted) }
}

@Composable
private fun BirthdayDialog(onDismiss: () -> Unit, onChoose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить «Жизнь»?", color = Ink, fontWeight = FontWeight.Bold) },
        text = { Text("Укажи дату рождения — покажем, сколько дней ты уже живёшь. Дату можно не добавлять, а трек удалить в любой момент.", color = Muted) },
        confirmButton = { TextButton(onClick = onChoose) { Text("Указать дату", color = Orange) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Пропустить", color = Muted) } },
        containerColor = Cream,
    )
}

@Composable
private fun TrackerDetailsDialog(
    tracker: Tracker,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onReset: () -> Unit,
    onPickBirthday: () -> Unit,
) {
    val count = when (tracker.kind) {
        TrackKind.DAILY -> dailyStreak(tracker.completedDates)
        else -> ChronoUnit.DAYS.between(tracker.startDate, LocalDate.now()).coerceAtLeast(0).toInt()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tracker.name, color = Ink, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("🔥  $count дней", color = Orange, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                Text(when (tracker.kind) {
                    TrackKind.DAILY -> "Отметь сегодняшний день на главном экране. В этой версии календарная история хранится на устройстве."
                    TrackKind.ABSTINENCE -> "Начало текущей серии: ${tracker.startDate}. При сбросе счётчик начнётся заново, трек останется на главном экране."
                    TrackKind.LIFE -> "Дата рождения: ${tracker.startDate}. Этот блок можно удалить."
                }, color = Muted)
            }
        },
        confirmButton = {
            when (tracker.kind) {
                TrackKind.ABSTINENCE -> TextButton(onClick = onReset) { Text("Сбросить серию", color = Orange) }
                TrackKind.LIFE -> TextButton(onClick = onPickBirthday) { Text("Изменить дату", color = Orange) }
                TrackKind.DAILY -> TextButton(onClick = onDismiss) { Text("Готово", color = Orange) }
            }
        },
        dismissButton = { TextButton(onClick = onDelete) { Text(if (tracker.kind == TrackKind.LIFE) "Удалить блок" else "Удалить трек", color = Muted) } },
        containerColor = Cream,
    )
}

private fun dailyStreak(completed: Set<LocalDate>): Int {
    if (completed.isEmpty()) return 0
    val today = LocalDate.now()
    var date = if (today in completed) today else today.minusDays(1)
    if (date !in completed) return 0
    var streak = 0
    while (date in completed) {
        streak++
        date = date.minusDays(1)
    }
    return streak
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F0)
@Composable
private fun TrackerHomePreview() {
    TrackerHome(
        initialTrackers = listOf(
            Tracker(name = "Без курения", kind = TrackKind.ABSTINENCE, startDate = LocalDate.now().minusDays(3)),
            Tracker(name = "Чистить зубы", kind = TrackKind.DAILY, startDate = LocalDate.now().minusDays(4), completedDates = setOf(LocalDate.now().minusDays(2), LocalDate.now().minusDays(1))),
        ),
        initialBirthday = LocalDate.now().minusYears(25),
        initialOnboardingDone = true,
        onPersist = { _, _, _ -> },
    )
}
