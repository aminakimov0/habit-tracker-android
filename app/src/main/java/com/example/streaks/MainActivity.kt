package com.example.streaks

import android.app.DatePickerDialog
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Brand = Color(0xFFFF7548)

enum class TrackKind { DAILY, ABSTINENCE, LIFE }

enum class TrackerCategory(val title: String, val emoji: String, val accent: Color, val tint: Color) {
    SPORT("Спорт", "🏋️", Color(0xFFB64DFF), Color(0xFFF4E3FF)),
    STUDY("Учёба", "📚", Color(0xFF397BFF), Color(0xFFE5EEFF)),
    HEALTH("Здоровье", "❤️", Color(0xFFFF496D), Color(0xFFFFE7EC)),
    WORK("Работа", "💼", Color(0xFFFF8A3D), Color(0xFFFFEEE1)),
    NUTRITION("Питание", "🥗", Color(0xFFE7B900), Color(0xFFFFF6CC)),
    HOBBY("Хобби", "🎨", Color(0xFF18BFA8), Color(0xFFDDF8F3)),
    FINANCE("Финансы", "💰", Color(0xFF31B95B), Color(0xFFE2F7E8)),
    LEISURE("Досуг", "🎮", Color(0xFFE94DAD), Color(0xFFFFE3F4)),
    LIFE("Жизнь", "✨", Color(0xFFFF9D3D), Color(0xFFFFF0DB));

    companion object {
        fun fromStored(value: String?): TrackerCategory = entries.firstOrNull { it.name == value } ?: HEALTH
        val selectable = entries.filterNot { it == LIFE }
    }
}

data class Tracker(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val kind: TrackKind,
    val startDate: LocalDate,
    val completedDates: Set<LocalDate> = emptySet(),
    val category: TrackerCategory = TrackerCategory.HEALTH,
    val goalEndDate: LocalDate? = null,
)

class TrackerStore(context: Context) {
    private val prefs = context.getSharedPreferences("streaks", Context.MODE_PRIVATE)

    fun load(): List<Tracker> {
        val array = runCatching { JSONArray(prefs.getString("trackers", "[]")) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until array.length()) {
                runCatching {
                    val item = array.getJSONObject(i)
                    Tracker(
                        id = item.getString("id"),
                        name = item.getString("name"),
                        kind = runCatching { TrackKind.valueOf(item.optString("kind", "DAILY")) }.getOrDefault(TrackKind.DAILY),
                        startDate = LocalDate.parse(item.getString("start")),
                        completedDates = item.optJSONArray("completed").toDates(),
                        category = TrackerCategory.fromStored(item.optString("category", "HEALTH")),
                        goalEndDate = item.optString("goalEndDate").takeIf { it.isNotBlank() && it != "null" }
                            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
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
                put("category", tracker.category.name)
                put("goalEndDate", tracker.goalEndDate?.toString() ?: JSONObject.NULL)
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
    fun darkTheme(): Boolean = prefs.getBoolean("darkTheme", false)
    fun saveDarkTheme(enabled: Boolean) { prefs.edit().putBoolean("darkTheme", enabled).apply() }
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
            var darkTheme by remember { mutableStateOf(store.darkTheme()) }
            MaterialTheme(colorScheme = if (darkTheme) darkColorScheme(
                background = Color(0xFF111019), surface = Color(0xFF1C1925), onBackground = Color(0xFFF5F1FA),
                onSurface = Color(0xFFF5F1FA), onSurfaceVariant = Color(0xFFB8B1C4),
            ) else lightColorScheme(
                background = Color(0xFFFFFAF5), surface = Color.White, onBackground = Color(0xFF272135),
                onSurface = Color(0xFF272135), onSurfaceVariant = Color(0xFF81798D),
            )) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    TrackerHome(
                        initialTrackers = store.load(),
                        initialBirthday = store.birthday(),
                        initialOnboardingDone = store.onboardingDone(),
                        onPersist = store::save,
                        darkTheme = darkTheme,
                        onToggleTheme = { darkTheme = !darkTheme; store.saveDarkTheme(darkTheme) },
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
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
) {
    val context = LocalContext.current
    var trackers by remember { mutableStateOf(initialTrackers) }
    var birthday by remember { mutableStateOf(initialBirthday) }
    var onboardingDone by remember { mutableStateOf(initialOnboardingDone) }
    var showAdd by remember { mutableStateOf(false) }
    var selectedTracker by remember { mutableStateOf<Tracker?>(null) }
    var animatingTrackerId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(animatingTrackerId) {
        if (animatingTrackerId != null) {
            delay(1450)
            animatingTrackerId = null
        }
    }

    fun persist() = onPersist(trackers, birthday, onboardingDone)
    fun chooseDate(initial: LocalDate?, onChosen: (LocalDate) -> Unit) {
        val date = initial ?: LocalDate.now().minusYears(25)
        DatePickerDialog(
            context,
            { _, year, month, day -> onChosen(LocalDate.of(year, month + 1, day)) },
            date.year,
            date.monthValue - 1,
            date.dayOfMonth,
        ).apply { datePicker.maxDate = System.currentTimeMillis() }.show()
    }

    if (birthday == null) {
        BirthdayOnboarding(
            onChooseBirthday = {
                chooseDate(null) {
                    birthday = it
                    onboardingDone = true
                    persist()
                }
            },
        )
    } else {
        val screenBackground by animateColorAsState(MaterialTheme.colorScheme.background, tween(1050, easing = FastOutSlowInEasing), label = "screen theme background")
        val screenSurface by animateColorAsState(MaterialTheme.colorScheme.surface, tween(1050, easing = FastOutSlowInEasing), label = "screen theme surface")
        val iconTurn by animateFloatAsState(if (darkTheme) 1f else 0f, tween(900, easing = FastOutSlowInEasing), label = "theme icon turn")
        Column(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(screenBackground, screenSurface, screenBackground))).statusBarsPadding().navigationBarsPadding(),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Твои треки", fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
                    Text("Маленькие шаги складываются в большое", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Canvas(Modifier.size(44.dp).graphicsLayer { rotationZ = iconTurn * 180f; scaleX = .88f + .12f * kotlin.math.abs(iconTurn - .5f) * 2f; scaleY = scaleX }.clickable(onClick = onToggleTheme)) {
                    val c = center
                    val sunAlpha = 1f - iconTurn
                    val moonAlpha = iconTurn
                    val sunColor = Color(0xFFFFBF4A).copy(alpha = sunAlpha)
                    drawCircle(sunColor, radius = size.minDimension * .25f, center = c)
                    for (ray in 0 until 8) {
                        val angle = ray * (PI.toFloat() / 4f)
                        val start = androidx.compose.ui.geometry.Offset(c.x + cos(angle) * size.minDimension * .34f, c.y + sin(angle) * size.minDimension * .34f)
                        val end = androidx.compose.ui.geometry.Offset(c.x + cos(angle) * size.minDimension * .43f, c.y + sin(angle) * size.minDimension * .43f)
                        drawLine(sunColor, start, end, strokeWidth = size.minDimension * .055f, cap = StrokeCap.Round)
                    }
                    drawCircle(Color(0xFFD9D6E4).copy(alpha = moonAlpha), radius = size.minDimension * .35f, center = c)
                    drawCircle(Color(0xFFAAA5B8).copy(alpha = moonAlpha), radius = size.minDimension * .075f, center = androidx.compose.ui.geometry.Offset(c.x - size.width * .10f, c.y - size.height * .08f))
                    drawCircle(Color(0xFFAAA5B8).copy(alpha = moonAlpha), radius = size.minDimension * .055f, center = androidx.compose.ui.geometry.Offset(c.x + size.width * .12f, c.y + size.height * .08f))
                    drawCircle(Color(0xFFAAA5B8).copy(alpha = moonAlpha), radius = size.minDimension * .04f, center = androidx.compose.ui.geometry.Offset(c.x - size.width * .02f, c.y + size.height * .18f))
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "life") {
                    val dob = birthday!!
                    TrackerCard(
                        tracker = Tracker(
                            id = "life",
                            name = "Жизнь",
                            kind = TrackKind.LIFE,
                            startDate = dob,
                            category = TrackerCategory.LIFE,
                        ),
                        onOpen = { selectedTracker = Tracker(id = "life", name = "Жизнь", kind = TrackKind.LIFE, startDate = dob, category = TrackerCategory.LIFE) },
                        onCompleteToday = {},
                        animateToday = false,
                    )
                }
                items(trackers, key = { it.id }) { tracker ->
                    TrackerCard(
                        tracker = tracker,
                        onOpen = { selectedTracker = tracker },
                        animateToday = animatingTrackerId == tracker.id,
                        onCompleteToday = {
                            if (tracker.kind == TrackKind.DAILY) {
                                val today = LocalDate.now()
                                val wasDone = today in tracker.completedDates
                                trackers = trackers.map { current ->
                                    if (current.id == tracker.id) {
                                        val completed = if (wasDone) current.completedDates - today else current.completedDates + today
                                        current.copy(completedDates = completed)
                                    } else current
                                }
                                persist()
                                if (!wasDone) {
                                    animatingTrackerId = tracker.id
                                }
                            } else {
                                trackers = trackers.map { if (it.id == tracker.id) it.copy(startDate = LocalDate.now()) else it }
                                persist()
                            }
                        },
                    )
                }
            }

            AddButton(onClick = { showAdd = true }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        }

        if (showAdd) AddTrackerDialog(
            onDismiss = { showAdd = false },
            onCreate = { name, category, goalEndDate ->
                trackers = trackers + Tracker(
                    name = name,
                    kind = TrackKind.DAILY,
                    startDate = LocalDate.now(),
                    category = category,
                    goalEndDate = goalEndDate,
                )
                persist()
                showAdd = false
            },
        )

        selectedTracker?.let { tracker ->
            TrackerDetailsDialog(
                tracker = tracker,
                onDismiss = { selectedTracker = null },
                onDelete = {
                    trackers = trackers.filterNot { it.id == tracker.id }
                    persist()
                    selectedTracker = null
                },
                onReset = {
                    trackers = trackers.map { if (it.id == tracker.id) it.copy(startDate = LocalDate.now()) else it }
                    persist()
                    selectedTracker = null
                },
                onPickBirthday = {
                    chooseDate(birthday) {
                        birthday = it
                        persist()
                        selectedTracker = null
                    }
                },
            )
        }

    }
}

@Composable
private fun BirthdayOnboarding(onChooseBirthday: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(horizontal = 26.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(126.dp).shadow(18.dp, CircleShape, ambientColor = TrackerCategory.LIFE.accent.copy(alpha = .22f), spotColor = TrackerCategory.LIFE.accent.copy(alpha = .22f))
                .background(MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CartoonFlame(TrackerCategory.LIFE.accent, Modifier.size(70.dp))
        }
        Spacer(Modifier.height(26.dp))
        Text("Твоя жизнь — первый трек", color = MaterialTheme.colorScheme.onBackground, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            "Укажи дату рождения. Мы посчитаем, сколько дней ты уже живёшь, и добавим «Жизнь» на главный экран.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp,
        )
        Spacer(Modifier.height(25.dp))
        Button(
            onClick = onChooseBirthday,
            modifier = Modifier.fillMaxWidth().height(58.dp).background(Brush.horizontalGradient(listOf(mixColor(TrackerCategory.LIFE.accent, Color.White, .12f), TrackerCategory.LIFE.accent)), RoundedCornerShape(19.dp)),
            shape = RoundedCornerShape(19.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        ) {
            Text("Указать дату рождения", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text("Этот шаг обязателен для создания трека «Жизнь»", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun TrackerCard(tracker: Tracker, onOpen: () -> Unit, onCompleteToday: () -> Unit, animateToday: Boolean) {
    val category = tracker.category
    val isLife = tracker.kind == TrackKind.LIFE
    val isAbstinence = tracker.kind == TrackKind.ABSTINENCE
    val isTodayDone = LocalDate.now() in tracker.completedDates
    val count = when {
        isLife -> ChronoUnit.DAYS.between(tracker.startDate, LocalDate.now()).coerceAtLeast(0).toInt() + 1
        isAbstinence -> ChronoUnit.DAYS.between(tracker.startDate, LocalDate.now()).coerceAtLeast(0).toInt()
        else -> dailyStreak(tracker.completedDates)
    }
    val cardSurface = MaterialTheme.colorScheme.surface
    val darkPalette = MaterialTheme.colorScheme.background == Color(0xFF111019)
    val cardStart by animateColorAsState(
        targetValue = if (isTodayDone) mixColor(cardSurface, if (darkPalette) category.accent else category.tint, .18f) else mixColor(cardSurface, MaterialTheme.colorScheme.background, .12f),
        animationSpec = tween(1050, easing = FastOutSlowInEasing), label = "category card gradient start",
    )
    val cardEnd by animateColorAsState(
        targetValue = if (isTodayDone) mixColor(cardSurface, if (darkPalette) category.tint else category.accent, .09f) else cardSurface,
        animationSpec = tween(1050, easing = FastOutSlowInEasing), label = "category card gradient end",
    )

    Card(
        modifier = Modifier.fillMaxWidth().shadow(if (isTodayDone) 7.dp else 1.dp, RoundedCornerShape(20.dp), ambientColor = category.accent.copy(alpha = if (isTodayDone) .16f else .025f), spotColor = category.accent.copy(alpha = if (isTodayDone) .12f else .02f)).animateContentSize(spring(stiffness = 420f)).clickable(onClick = onOpen),
        shape = RoundedCornerShape(23.dp),
        border = BorderStroke(1.dp, category.accent.copy(alpha = if (isTodayDone) .34f else .19f)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(cardStart, cardEnd)), RoundedCornerShape(23.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tracker.name, color = category.accent, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CartoonFlame(
                        if (count > 0) category.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .5f),
                        Modifier.size(35.dp),
                        lit = count > 0,
                        animated = animateToday,
                    )
                    Spacer(Modifier.width(4.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        val targetDays = tracker.goalEndDate?.let { ChronoUnit.DAYS.between(tracker.startDate, it).coerceAtLeast(1).toInt() }
                        AnimatedContent(
                            targetState = count,
                            transitionSpec = { (slideInVertically(tween(950, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(500))).togetherWith(slideOutVertically(tween(800)) { -it / 2 } + fadeOut(tween(450))) },
                            label = "rolling streak count",
                        ) { shownCount ->
                            Text(if (targetDays != null) "$shownCount/$targetDays" else shownCount.toString(), fontSize = if (targetDays != null) 22.sp else 27.sp, fontWeight = FontWeight.Black, color = category.accent, lineHeight = 29.sp)
                        }
                        Text(if (targetDays != null) "дней цели" else if (count == 1) "день" else "дней", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (tracker.goalEndDate != null) {
                Spacer(Modifier.height(5.dp))
                Text("Цель до ${tracker.goalEndDate.formatRu()}", color = category.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(8.dp))
            if (!isLife && !isAbstinence) {
                DayStrip(completedDates = tracker.completedDates, accent = category.accent, todayDone = isTodayDone, animateToday = animateToday)
                Spacer(Modifier.height(7.dp))
                AnimatedContent(
                    targetState = isTodayDone,
                    transitionSpec = { (fadeIn(tween(220)) + scaleIn(initialScale = .92f)).togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = .96f)) },
                    label = "daily completion action",
                ) { done ->
                    if (done) {
                        Row(
                            Modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(12.dp)).background(Brush.horizontalGradient(listOf(mixColor(category.tint, Color.White, .35f).copy(alpha = .3f), category.tint.copy(alpha = .09f)))),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("✓", color = category.accent, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            Spacer(Modifier.width(5.dp))
                            Text("Сегодня выполнено", color = category.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else {
                        Button(
                            onClick = onCompleteToday,
                            modifier = Modifier.fillMaxWidth().height(40.dp).background(Brush.horizontalGradient(listOf(mixColor(category.accent, Color.White, .2f), category.accent, mixColor(category.accent, Color.Black, .12f))), RoundedCornerShape(15.dp)),
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        ) {
                            Text("✓", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Text("Отметить сегодня", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            } else if (isLife) {
                Spacer(Modifier.height(6.dp))
                Text("Каждый день — часть твоей истории", color = category.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            } else {
                Spacer(Modifier.height(10.dp))
                Text("Нажми на карточку, чтобы посмотреть трек или сбросить серию", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun DayStrip(completedDates: Set<LocalDate>, accent: Color, todayDone: Boolean, animateToday: Boolean) {
    val today = LocalDate.now()
    val todayIndex = today.dayOfWeek.value - 1
    val weekStart = today.minusDays(todayIndex.toLong())
    val weekDays = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")
    val completedThisWeek = (0..todayIndex).count { weekStart.plusDays(it.toLong()) in completedDates }
    val targetProgress = (completedThisWeek / 7f).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (animateToday) tween(1050, easing = FastOutSlowInEasing) else snap(),
        label = "weekly habit progress",
    )

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            weekDays.forEachIndexed { index, label ->
                val date = weekStart.plusDays(index.toLong())
                val done = date in completedDates
                Text(
                    label,
                    color = when { index == todayIndex -> accent; done -> accent.copy(alpha = .82f); else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .58f) },
                    fontSize = 10.sp,
                    fontWeight = if (index == todayIndex || done) FontWeight.ExtraBold else FontWeight.SemiBold,
                )
            }
        }

        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.CenterStart) {
            val width = maxWidth
            Box(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFB6B4BB).copy(alpha = .26f), Color(0xFF8E8B96).copy(alpha = .16f)))))
            if (progress > 0f) {
                Box(Modifier.fillMaxWidth(progress).height(14.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(mixColor(accent, Color.White, .23f), accent, mixColor(accent, Color.Black, .13f)))))
                if (animateToday && progress < targetProgress) {
                    Canvas(Modifier.fillMaxWidth(progress).height(14.dp).clip(CircleShape)) {
                        val x = size.width
                        val beam = 8.dp.toPx()
                        drawRect(
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .9f), Color.Transparent), startX = x - beam, endX = x + beam),
                            topLeft = androidx.compose.ui.geometry.Offset(x - beam, 0f),
                            size = androidx.compose.ui.geometry.Size(beam * 2f, size.height),
                        )
                    }
                }
            }
            if (todayDone && targetProgress > 0f) {
                val markerOffset = (width * progress - 9.dp).coerceAtLeast(0.dp)
                Canvas(Modifier.offset(x = markerOffset, y = 0.dp).size(18.dp)) {
                    val glowAlpha = if (animateToday) .5f else .18f
                    drawCircle(accent.copy(alpha = glowAlpha), radius = size.minDimension * .48f)
                    val sparkle = Path().apply {
                        moveTo(center.x, 0f)
                        cubicTo(center.x + size.width * .12f, center.y - size.height * .12f, center.x + size.width * .12f, center.y - size.height * .12f, size.width, center.y)
                        cubicTo(center.x + size.width * .12f, center.y + size.height * .12f, center.x + size.width * .12f, center.y + size.height * .12f, center.x, size.height)
                        cubicTo(center.x - size.width * .12f, center.y + size.height * .12f, center.x - size.width * .12f, center.y + size.height * .12f, 0f, center.y)
                        cubicTo(center.x - size.width * .12f, center.y - size.height * .12f, center.x - size.width * .12f, center.y - size.height * .12f, center.x, 0f)
                        close()
                    }
                    drawPath(sparkle, Brush.radialGradient(listOf(Color.White, accent), center = center, radius = size.minDimension * .5f))
                }
            }
        }
    }
}

@Composable
private fun CartoonFlame(color: Color, modifier: Modifier = Modifier, lit: Boolean = true, animated: Boolean = false) {
    val ignition = remember { Animatable(if (lit) 1f else 0f) }
    LaunchedEffect(lit, animated) {
        if (lit && animated) {
            ignition.snapTo(0f)
            ignition.animateTo(1f, animationSpec = tween(760, easing = FastOutSlowInEasing))
        } else {
            ignition.snapTo(if (lit) 1f else 0f)
        }
    }
    Canvas(modifier.graphicsLayer {
        val scale = if (animated) .72f + .28f * ignition.value else 1f
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin(.5f, .92f)
    }) {
        val w = size.width
        val h = size.height
        val innerColor = if (lit) Color(0xFFFFD21F) else Color(0xFFD0CDD4)
        val outer = Path().apply {
            moveTo(w * .48f, h * .10f)
            cubicTo(w * .56f, h * .18f, w * .59f, h * .24f, w * .62f, h * .31f)
            cubicTo(w * .70f, h * .22f, w * .66f, h * .15f, w * .64f, h * .11f)
            cubicTo(w * .82f, h * .28f, w * .98f, h * .48f, w * .96f, h * .65f)
            cubicTo(w * .94f, h * .86f, w * .76f, h * .98f, w * .53f, h * .98f)
            cubicTo(w * .29f, h * .98f, w * .08f, h * .85f, w * .07f, h * .62f)
            cubicTo(w * .05f, h * .48f, w * .11f, h * .42f, w * .17f, h * .39f)
            cubicTo(w * .22f, h * .36f, w * .28f, h * .40f, w * .34f, h * .44f)
            cubicTo(w * .37f, h * .30f, w * .43f, h * .20f, w * .48f, h * .10f)
            close()
        }
        drawPath(outer, Brush.verticalGradient(listOf(mixColor(color, Color.White, .16f), color, mixColor(color, Color.Black, .12f))))
        val inner = Path().apply {
            moveTo(w * .50f, h * .42f)
            cubicTo(w * .42f, h * .53f, w * .31f, h * .65f, w * .34f, h * .77f)
            cubicTo(w * .36f, h * .90f, w * .46f, h * .94f, w * .53f, h * .94f)
            cubicTo(w * .67f, h * .93f, w * .76f, h * .82f, w * .72f, h * .68f)
            cubicTo(w * .69f, h * .57f, w * .58f, h * .48f, w * .50f, h * .42f)
            close()
        }
        drawPath(inner, Brush.verticalGradient(listOf(mixColor(innerColor, Color.White, .12f), innerColor, mixColor(innerColor, Color.Black, .06f))))
        if (lit) {
            val sparkleAlpha = if (animated) ignition.value else 1f
            drawCircle(Color(0xFFFFD21F).copy(alpha = sparkleAlpha), radius = w * .052f, center = androidx.compose.ui.geometry.Offset(w * .91f, h * .06f))
            val diamond = Path().apply {
                moveTo(w * .30f, h * .18f)
                cubicTo(w * .33f, h * .22f, w * .36f, h * .25f, w * .40f, h * .29f)
                cubicTo(w * .36f, h * .32f, w * .33f, h * .35f, w * .30f, h * .39f)
                cubicTo(w * .27f, h * .35f, w * .24f, h * .32f, w * .20f, h * .29f)
                cubicTo(w * .24f, h * .25f, w * .27f, h * .22f, w * .30f, h * .18f)
                close()
            }
            drawPath(diamond, Color(0xFFFFD21F).copy(alpha = sparkleAlpha))
        }
    }
}

private fun mixColor(base: Color, tint: Color, amount: Float): Color = Color(
    red = base.red + (tint.red - base.red) * amount,
    green = base.green + (tint.green - base.green) * amount,
    blue = base.blue + (tint.blue - base.blue) * amount,
    alpha = 1f,
)

@Composable
private fun AddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(58.dp).background(Brush.horizontalGradient(listOf(Color(0xFFFF875F), Brand)), RoundedCornerShape(19.dp)),
        shape = RoundedCornerShape(19.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp, pressedElevation = 1.dp),
    ) {
        Text("＋", fontSize = 25.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.width(8.dp))
        Text("Добавить трек", fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun AddTrackerDialog(onDismiss: () -> Unit, onCreate: (String, TrackerCategory, LocalDate?) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var hasGoal by remember { mutableStateOf(false) }
    var goalDate by remember { mutableStateOf<LocalDate?>(null) }
    var category by remember { mutableStateOf(TrackerCategory.HEALTH) }
    val canCreate = name.isNotBlank() && (!hasGoal || goalDate != null)

    fun chooseGoalDate() {
        val initial = goalDate ?: LocalDate.now().plusDays(30)
        DatePickerDialog(
            context,
            { _, year, month, day -> goalDate = LocalDate.of(year, month + 1, day) },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth,
        ).apply { datePicker.minDate = System.currentTimeMillis() }.show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый трек", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState())) {
            Text("Название блока", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(32) },
                    placeholder = { Text("Например, зарядка") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(15.dp))
            Text("Цель", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GoalChoice("Есть цель", hasGoal, Modifier.weight(1f)) {
                        hasGoal = true
                        if (goalDate == null) chooseGoalDate()
                    }
                    GoalChoice("Без срока", !hasGoal, Modifier.weight(1f)) { hasGoal = false }
                }
                if (hasGoal) {
                    Spacer(Modifier.height(5.dp))
                    OutlinedButton(onClick = ::chooseGoalDate, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                        Text(goalDate?.let { "До ${it.formatRu()}" } ?: "Выбрать дату завершения", color = category.accent)
                    }
                }
                Spacer(Modifier.height(14.dp))
            Text("Категория", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(5.dp))
                TrackerCategory.selectable.chunked(4).forEach { rowCategories ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        rowCategories.forEach { option ->
                            CategoryTile(option, selected = category == option, modifier = Modifier.weight(1f)) { category = option }
                        }
                        repeat(4 - rowCategories.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (canCreate) onCreate(name.trim(), category, goalDate.takeIf { hasGoal }) }, enabled = canCreate) {
                Text("Создать блок", color = if (canCreate) category.accent else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
private fun GoalChoice(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier.height(42.dp).background(Brush.horizontalGradient(listOf(Color(0xFFFF875F), Brand)), RoundedCornerShape(13.dp)), shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent), contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier.height(42.dp), shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CategoryTile(category: TrackerCategory, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val darkPalette = MaterialTheme.colorScheme.background == Color(0xFF111019)
    val tileColor by animateColorAsState(
        if (selected) mixColor(MaterialTheme.colorScheme.surface, if (darkPalette) category.accent else category.tint, if (darkPalette) .19f else .72f)
        else MaterialTheme.colorScheme.surface,
        tween(900, easing = FastOutSlowInEasing), label = "category tile",
    )
    Column(
        modifier.padding(vertical = 3.dp).aspectRatio(1f).clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(tileColor, mixColor(tileColor, if (selected) category.accent else MaterialTheme.colorScheme.background, .08f))), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(category.emoji, fontSize = 21.sp)
        Spacer(Modifier.height(2.dp))
        Text(category.title, color = if (selected) category.accent else MaterialTheme.colorScheme.onSurface, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
    }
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
        TrackKind.ABSTINENCE -> ChronoUnit.DAYS.between(tracker.startDate, LocalDate.now()).coerceAtLeast(0).toInt()
        TrackKind.LIFE -> ChronoUnit.DAYS.between(tracker.startDate, LocalDate.now()).coerceAtLeast(0).toInt() + 1
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tracker.name, color = tracker.category.accent, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CartoonFlame(tracker.category.accent, Modifier.size(34.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("$count дней", color = tracker.category.accent, fontSize = 21.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(10.dp))
            Text("Категория: ${tracker.category.title}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (tracker.goalEndDate != null) Text("Цель до ${tracker.goalEndDate.formatRu()}", color = tracker.category.accent, modifier = Modifier.padding(top = 5.dp))
            if (tracker.kind == TrackKind.LIFE) Text("Дата рождения: ${tracker.startDate.formatRu()}", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 5.dp))
            if (tracker.kind == TrackKind.ABSTINENCE) Text("Начало текущей серии: ${tracker.startDate.formatRu()}", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 5.dp))
            }
        },
        confirmButton = {
            when (tracker.kind) {
                TrackKind.ABSTINENCE -> TextButton(onClick = onReset) { Text("Сбросить серию", color = tracker.category.accent) }
                TrackKind.LIFE -> TextButton(onClick = onPickBirthday) { Text("Изменить дату", color = tracker.category.accent) }
                TrackKind.DAILY -> TextButton(onClick = onDismiss) { Text("Готово", color = tracker.category.accent) }
            }
        },
        dismissButton = {
            if (tracker.kind != TrackKind.LIFE) TextButton(onClick = onDelete) { Text("Удалить трек", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
        containerColor = MaterialTheme.colorScheme.surface,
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

private fun LocalDate.formatRu(): String = "%02d.%02d.%04d".format(dayOfMonth, monthValue, year)

@Preview(showBackground = true, backgroundColor = 0xFFFFFAF5)
@Composable
private fun TrackerHomePreview() {
    MaterialTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
            TrackerHome(
                initialTrackers = listOf(
                    Tracker(name = "Без курения", kind = TrackKind.DAILY, startDate = LocalDate.now().minusDays(5), completedDates = (0L..4L).map { LocalDate.now().minusDays(it) }.toSet(), category = TrackerCategory.HEALTH),
                    Tracker(name = "Зарядка", kind = TrackKind.DAILY, startDate = LocalDate.now().minusDays(3), completedDates = setOf(LocalDate.now().minusDays(3), LocalDate.now().minusDays(2)), category = TrackerCategory.SPORT, goalEndDate = LocalDate.now().plusDays(21)),
                ),
                initialBirthday = LocalDate.now().minusYears(25),
                initialOnboardingDone = true,
                onPersist = { _, _, _ -> },
                darkTheme = false,
                onToggleTheme = {},
            )
        }
    }
}

