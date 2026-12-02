package com.cpd360.ambulancerun

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Dot the dispatcher and Dr. Ray. Dot gives each call and explains the game the first time
// each step comes up. Dr. Ray explains the exam and each new test or treatment.

const val DR_NAME = "Dr. Ray"
private val Hi = Color(0xFFFFD27A)

// Which call card was answered. Lives above the screen switch so it survives page changes.
class GuideState {
    // The call (patient) the player has already answered. A new run brings a new patient, so a new call.
    var callFor by mutableStateOf<Patient?>(null)
    // True while the call card is open from the Dispatch Me button
    var showCall by mutableStateOf(false)
    var introPage by mutableIntStateOf(0)
}

// A call is waiting: the run hasn't started and the player hasn't answered this call yet
fun callWaiting(rs: RouteState, guide: GuideState): Boolean =
    rs.stage == 0 && !rs.done && !rs.started && rs.path.isEmpty() && guide.callFor !== rs.patient

// Dispatch Me can open the call card any time before the drive to the call is finished
fun canDispatch(rs: RouteState): Boolean = rs.stage == 0 && !rs.done

// ---------- Drawing ----------

// Small painted portrait of Dr. Ray for the menu
fun DrawScope.doctorIcon() {
    val c = Path()
    c.addOval(Rect(Offset.Zero, size))
    clipPath(c) { bustFramed(rayLook(), BG_OFFICE, FRAME_AVATAR) }
}

// Dot or Dr. Ray, painted, with what they say as a headline just under the picture.
// The headline sits below the picture, not on it, so it never covers their face.
@Composable
fun GuideScene(dr: Boolean, bubble: String, modifier: Modifier) {
    val look = remember(dr) { if (dr) rayLook() else dotLook() }
    Column(Modifier.fillMaxWidth()) {
        // Clip so the painted person stays inside the picture and never covers the text below
        Box(modifier.clipToBounds()) {
            Canvas(Modifier.fillMaxSize()) { bustFramed(look, if (dr) BG_OFFICE else BG_DISPATCH, FRAME_SHEET) }
        }
        if (bubble != "") {
            Text(
                bubble, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
            )
        }
    }
}

// Text with **words** in yellow
fun highlight(s: String): AnnotatedString = buildAnnotatedString {
    val parts = s.split("**")
    for (i in parts.indices) {
        if (i % 2 == 1) {
            pushStyle(SpanStyle(color = Hi))
            append(parts[i])
            pop()
        } else append(parts[i])
    }
}

// The card both guides use: scene, speech bubble, who is talking, message and one button.
@Composable
fun GuideCard(
    dr: Boolean,
    bubble: String,
    body: String,
    button: String,
    extra: @Composable ColumnScope.() -> Unit = {},
    onButton: () -> Unit
) {
    BackHandler { onButton() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x73141830))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(10.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xEB141820))
                .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(28.dp))
        ) {
            GuideScene(dr, bubble, Modifier.fillMaxWidth().height(290.dp))
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(9.dp)
                        .background(if (dr) Color(0xFF3FA2FF) else RouteRed, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (dr) "DR. RAY · MEDICAL" else "DISPATCH · DOT",
                    color = GlassMute, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(highlight(body), color = InkText, fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp)
            extra()
            Spacer(Modifier.height(14.dp))
            GreenButton(button, Modifier.fillMaxWidth()) { onButton() }
            }
        }
    }
}

@Composable
private fun Chip(t: String) {
    Box(
        Modifier
            .background(Color(0x12FFFFFF), RoundedCornerShape(10.dp))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(t, color = Color(0xFFCFD5E2), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RedChip(t: String) {
    Box(
        Modifier
            .background(Color(0x38E53935), RoundedCornerShape(10.dp))
            .border(1.dp, Color(0x8CE53935), RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(t, color = Color(0xFFFF9A96), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

private val loopSteps = listOf(
    "I send you a call", "Drag a route to the patient", "Check them and help them",
    "Pick the right hospital", "Get graded, earn credits", "Five good runs clear a city"
)

// ---------- Dot on the map ----------

// Dot's tip for the map right now, or "" for none. The call card is handled separately.
fun mapTip(rs: RouteState, p: PlayerData, guide: GuideState): String {
    if (callWaiting(rs, guide)) {
        // Dr. Ray's list for the next level, once per level (after the very first run on Level 1)
        if (rs.level < MAX_LEVEL && p.seen("intro") && !p.seen("start" + rs.level)) return "start" + rs.level
        if (rs.kitNeeded() && !p.seen("dr")) return "dr"
        // Street colours, at the second call (the first call already has a lot to take in)
        if (p.seen("intro") && !p.seen("traffic")) return "traffic"
        if ((rs.idx > 0 || rs.level > 1) && !p.seen("city") && p.seen("intro")) return "city"
        // Each kind of road event is explained once, the first time it shows up
        if (p.seen("intro")) for (e in rs.city.events) if (!p.seen("ev$e")) return "ev$e"
    }
    if (rs.stage == 1 && !rs.done && rs.path.isEmpty() && !p.seen("hosp")) return "hosp"
    if (ACCIDENTS_ON && rs.stage == 0 && rs.done && !rs.checking && rs.accSeg < 0 && rs.driveShown && !p.seen("risk")) return "risk"
    if (rs.runOver && rs.driveShown && rs.gTo >= 0 && !p.seen("grade")) return "grade"
    return ""
}

@Composable
fun DotTip(key: String, rs: RouteState, onDone: () -> Unit) {
    if (key.startsWith("ev")) {
        val e = key.drop(2).toIntOrNull() ?: 0
        GuideCard(false, eventGlyphs[e] + " " + eventNames[e] + " in this city!", eventTips[e], "Got it", onButton = onDone)
        return
    }
    when (key) {
        "dr" -> GuideCard(
            false, "City 5 cleared! Nice job.",
            "To reach Level " + (rs.level + 1) + " you still need **" + rs.missingForNext().joinToString(", ") +
                "**. Open the menu and see **$DR_NAME**. Keep running calls here to earn the credits.",
            "Got it", onButton = onDone
        )
        "start" + rs.level -> LevelStartCard(rs.player, rs.level, onDone)
        "city" -> GuideCard(
            false, "Welcome to a new city!",
            "Each city has its own streets and hospitals. Get **5 runs with no F** here to open the next city. " +
                "After City 5, buy what $DR_NAME lists to reach the next level.",
            "Got it", onButton = onDone
        )
        "hosp" -> GuideCard(
            false, "Nice work! Now the hospital.",
            "Drag from the **ambulance** to a hospital that treats this patient. **Double tap** a hospital to see " +
                "what it treats. The wrong one means a bad grade.",
            "Got it", onButton = onDone
        )
        "risk" -> GuideCard(
            false, "Watch the traffic.",
            "Busy streets raise your **crash risk**, and a crash can end the run. Quieter roads, better brakes " +
                "and driving skills keep it low.",
            "Got it", onButton = onDone
        )
        "grade" -> GuideCard(
            false, "Here's how you did!",
            "Each drive has a **Target**: the fastest route plus 10%. Your drive grade shows how close you got:",
            "Got it",
            extra = { GradeBands() },
            onButton = onDone
        )
        "traffic" -> GuideCard(
            false, "Read the traffic.",
            "Each street's colour shows its **traffic**. More cars mean a **slower drive**, so the shortest way isn't always the fastest.",
            "Got it",
            extra = { TrafficBands() },
            onButton = onDone
        )
        "crash" -> GuideCard(
            false, "A crash! More than one patient.",
            "You can only take **one**. Unit 2 takes the rest. Look at each patient and take the **sickest**. " +
                "The sickest gets an A, the one who could walk gets a C.",
            "Got it", onButton = onDone
        )
    }
}

// Two columns of small rows, used by the grade and traffic tips
@Composable
private fun TwoByTwo(cell: @Composable (Int) -> Unit) {
    Spacer(Modifier.height(10.dp))
    for (r in 0..1) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (c in 0..1) {
                Row(
                    Modifier
                        .weight(1f)
                        .background(Color(0x0FFFFFFF), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) { cell(r * 2 + c) }
            }
        }
    }
}

@Composable
private fun TwoLines(top: String, bottom: String) {
    Column {
        Text(top, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(bottom, color = GlassMute, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

private val bandGradeCols = listOf(Color(0xFF2FBF5F), Color(0xFF7CB342), Color(0xFFF5A623), Color(0xFFE53935))
private val bandGradeText = listOf("Up to 10% over", "10 to 25% over", "25 to 60% over", "Over 60% over")
private val trafficNames = listOf("Quiet", "Traffic", "Busy", "Packed")
private val trafficNotes = listOf("No cars", "A few cars", "Slower", "Long queue")

// A to F against the Target, and the Faster than Target stamp
@Composable
private fun GradeBands() {
    TwoByTwo { i ->
        Box(Modifier.size(26.dp).background(bandGradeCols[i], RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
            Text(gradeNames[i], color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(8.dp))
        TwoLines(bandGradeText[i], "the Target")
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .graphicsLayer { rotationZ = -6f }
                .border(2.dp, Color(0xFF2FBF5F), RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Text(
                "FASTER THAN\nTARGET\n+10 XP", color = Color(0xFF7CF29A), fontSize = 10.sp, lineHeight = 11.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.width(10.dp))
        Text("Beat the Target for a bonus stamp.", color = Color(0xFFCFD5E2), fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

// The four street colours on the map
@Composable
private fun TrafficBands() {
    TwoByTwo { i ->
        Box(Modifier.width(26.dp).height(8.dp).background(BandCol[i], RoundedCornerShape(4.dp)))
        Spacer(Modifier.width(8.dp))
        TwoLines(trafficNames[i], trafficNotes[i])
    }
}

// Dr. Ray at the start of a level: what to buy before you can move on to the next one
@Composable
private fun LevelStartCard(p: PlayerData, level: Int, onDone: () -> Unit) {
    val next = level + 1
    val items = itemsFor(next)
    val what = if (items.any { it.treat } && items.any { !it.treat }) "a **more detailed exam** and **treatment**"
        else if (items.any { it.treat }) "**treatment**" else "a **more detailed exam**"
    GuideCard(
        true, "Welcome to Level $level!",
        "Patients in Level $next will need $what. Before you can move on, buy these:",
        "Got it",
        extra = {
            Spacer(Modifier.height(4.dp))
            for (d in items) {
                val need = itemNeeds(d)
                val note = if (need != null && !p.owns(need)) "Opens after " + itemName(need) else itemDesc(d)
                NeedRow(itemGlyph(d), itemName(d), note, itemCost(d), p.owns(d), need != null && !p.owns(need))
            }
            val comp = p.compFor(next)
            NeedRow("🚑", "Compartment Lv $comp", compRoom[next], upgradeCost(maxOf(0, comp - 1)), p.ambUp[COMPARTMENT] >= comp, false)
        },
        onButton = onDone
    )
}

@Composable
private fun NeedRow(glyph: String, name: String, note: String, cost: Int, owned: Boolean, locked: Boolean) {
    Spacer(Modifier.height(6.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0x0FFFFFFF), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(Color(0x14FFFFFF), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(glyph, fontSize = 17.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(note, color = GlassMute, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        if (owned) {
            Text("OWNED", color = Color(0xFF7CF29A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (locked) Text("🔒 ", fontSize = 11.sp) else {
                    Coin(12)
                    Spacer(Modifier.width(4.dp))
                }
                Text("%,d".format(cost), color = GlassMute, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// The call card at the start of every run. On your very first run it starts with the game loop.
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CallCard(rs: RouteState, p: PlayerData, guide: GuideState, target: Double, onRespond: () -> Unit) {
    val first = !p.seen("intro")
    if (first && guide.introPage == 0) {
        GuideCard(
            false, "Hi " + p.name + "! I'm Dot, your dispatcher.", "Here's how a run works:", "Next",
            extra = {
                Spacer(Modifier.height(8.dp))
                for (r in 0..2) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (c in 0..1) {
                            val i = r * 2 + c
                            Row(
                                Modifier
                                    .weight(1f)
                                    .background(Color(0x12FFFFFF), RoundedCornerShape(10.dp))
                                    .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("" + (i + 1) + " ", color = Hi, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(loopSteps[i], color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text("1 of 2", color = GlassMute, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.End))
            }
        ) { guide.introPage = 1 }
        return
    }
    val pt = rs.patient
    val who = (if (pt.female) "Woman, " else "Man, ") + pt.age
    val crash = rs.victims.size
    var body = if (crash > 1) "Respond to **" + pt.address + "**. Two cars crashed and **" + crash + " people** are hurt. Unit 2 is on the way to help."
        else (if (first) "First call: " else "Respond to ") + "**" + pt.address + "**. " + who + ", **" +
        pt.title.lowercase() + "**."
    if (first) body += " Drag a route from your station to the glowing house. Pinch to zoom, two fingers to move."
    GuideCard(
        false,
        if (first) "Your first call! Let's go." else p.callSign + ", you've got a call!",
        body, "Respond",
        extra = {
            if (!first) {
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RedChip(pt.title)
                    if (crash > 1) Chip("" + crash + " patients")
                    // After 5 good runs the city is cleared, so there's no "Run 6 of 5"
                    Chip(if (p.goodRuns >= RUNS_PER_CITY) "City cleared" else "Run " + (p.goodRuns + 1) + " of " + RUNS_PER_CITY)
                    Chip("Target " + fmt(target))
                    for (e in rs.city.events) Chip(eventGlyphs[e] + " " + eventNames[e])
                }
            } else {
                Text("2 of 2", color = GlassMute, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.End))
            }
        }
    ) {
        if (first) p.markSeen("intro")
        guide.introPage = 0
        onRespond()
    }
}

// ---------- Dr. Ray on the exam screen ----------

fun examTip(level: Int, p: PlayerData): String {
    if (!p.seen("exam")) return "exam"
    if (level >= 2 && !p.seen("lv$level")) return "lv$level"
    return ""
}

private fun skillTip(level: Int): Pair<String, String> = when (level) {
    2 -> "New skill: Vitals!" to "Tap **Vitals** on every patient who is awake. It checks blood pressure and pulse. Numbers in red mean trouble."
    3 -> "New skill: Oxygen!" to "Trouble breathing? Run **Pulse ox**. Under 93% is low and under 90% is dangerous, so give **Oxygen** before you leave. " +
        "Wheezing from **asthma**? Give the **Inhaler** too."
    4 -> "New skill: Glucose!" to "Weak or shaky? Run the **Glucose** test. Low sugar, give **Glucose**. High sugar needs the hospital, not glucose. " +
        "Swelling or a tight throat from an **allergy**? Give the **EpiPen**."
    5 -> "New skill: Trauma exam!" to "Hurt? Run the **Trauma** exam. Bleeding or a broken bone needs **Splint / Stop bleeding** before you go. A sore bump on the head doesn't. " +
        "A **burn** needs a **Burn dressing**. Car crashes can have more than one patient: take the sickest."
    6 -> "New skill: CPR!" to "Not breathing and no pulse? Start **CPR** right away. It doesn't always work, but without it they have no chance. " +
        "Hard to wake after too much medicine? Give **Narcan**. Hot and confused? **Cooling**."
    7 -> "New skill: Stroke test!" to "Dizzy or feeling strange? Run the **Stroke** test and **Glucose**. A stroke needs a bigger hospital. " +
        "After a **seizure**, give **Seizure care** and check **Glucose**."
    else -> "New skill: ECG and Shock!" to "Chest pain? Run the **ECG**. If the pulse is under 80 or over 120, a **Shock** brings it back to normal. " +
        "Very cold and shivering? **Warm blankets**."
}

@Composable
fun DrTip(key: String, level: Int, onDone: () -> Unit) {
    if (key == "exam") {
        GuideCard(
            true, "I'm $DR_NAME. Let's look after your patient.",
            if (level <= 1) "Your patient tells you what's wrong. As you move up, I'll teach you **tests** that show what's wrong " +
                "and **treatments** that help. When you're ready, tap **To hospital!**"
            else "**Tests** show what's wrong. **Treatments** help, but a treatment they don't need counts as a miss. " +
                "Read the numbers: red means trouble. When you're done, tap **To hospital!**",
            "Start exam", onButton = onDone
        )
    } else if (key == "worse") {
        GuideCard(
            true, "Patients can get worse on the way.",
            "When **$PARTNER** calls you back, read what changed and pick the **right treatment** before the " +
                "**$BACK_SECONDS-second** timer runs out. Miss it and your Patient grade drops one step.",
            "Go to the back", onButton = onDone
        )
    } else if (key == "handoff") {
        GuideCard(
            true, "Time for your handoff.",
            "Tell **Nurse Kim** what matters. Pick the **findings that matter most** for this patient and skip the rest. " +
                "Each right one earns **+$HANDOFF_BONUS credits**.",
            "Got it", onButton = onDone
        )
    } else {
        val t = skillTip(level)
        GuideCard(true, t.first, t.second, "Got it", onButton = onDone)
    }
}
