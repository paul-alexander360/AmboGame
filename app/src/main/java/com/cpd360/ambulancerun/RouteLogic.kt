package com.cpd360.ambulancerun

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlin.random.Random

fun fmt(s: Double): String {
    val t = Math.round(s).toInt()
    return "%d:%02d".format(t / 60, t % 60)
}

// Grade a drive against its Target. A: up to 10% slower, B: up to 25%, C: up to 60%, F: slower than that.
// On a short drive (Target under 1:30) C goes up to 100% slower, so F starts at twice the Target.
fun rating(user: Double, target: Double): Int {
    val r = user / target
    return if (r <= 1.10) 0 else if (r <= 1.25) 1 else if (r <= failAt(target)) 2 else 3
}

// Short drives: a Target under this many seconds gets the wider C band
const val SHORT_TARGET = 90.0

// How many times the Target a drive can take before it is an F (Too slow)
fun failAt(target: Double): Double = if (target < SHORT_TARGET) 2.0 else 1.6

// The Target is the fastest route's time plus this much (10%)
const val TARGET_PAD = 1.10
// Extra XP for a drive that beats its Target
const val FAST_BONUS_XP = 10

// Pedestrian and car accidents. Each road piece gets one small roll set by its traffic.
// Set to false to turn them off.
const val ACCIDENTS_ON = true
// Crash odds on top of the city's base: 2x makes a normal run (both legs) about 10% before upgrades
const val CRASH_ODDS = 2.0
// Crash calls with more than one patient: from this level, this percent of calls
const val CRASH_LEVEL = 5
const val CRASH_CHANCE = 15

// Grades: 0 A, 1 B, 2 C, 3 F, -1 N/A
val gradeNames = listOf("A", "B", "C", "F")

fun gradeName(g: Int): String = if (g < 0) "N/A" else gradeNames[g.coerceIn(0, 3)]

// Experience (and credits) for one section of the run. F and N/A give nothing.
fun xpFor(grade: Int): Int = when (grade) {
    0 -> 50
    1 -> 35
    2 -> 20
    else -> 0
}

class RouteState(val player: PlayerData) {
    var level by mutableIntStateOf(player.cityLevel)
    var idx by mutableIntStateOf(player.cityIdx)
    var city by mutableStateOf(makeCity(player.cityLevel, player.cityIdx))
    var version by mutableIntStateOf(0)
    var stage by mutableIntStateOf(0)
    val path = mutableStateListOf<Int>()
    // Route check after the drive to the call: the target's best route, and true while the map pauses to show it
    val fastPath = mutableStateListOf<Int>()
    var checking by mutableStateOf(false)
    var done by mutableStateOf(false)
    var driveShown by mutableStateOf(false)
    var started by mutableStateOf(false)
    var leg1User by mutableStateOf(0.0)
    var leg1Fast by mutableStateOf(0.0)
    var leg1Grade by mutableIntStateOf(0)
    var reached by mutableStateOf<Hospital?>(null)
    var popup by mutableStateOf<Hospital?>(null)
    var accSeg by mutableIntStateOf(-1)
    var accType by mutableStateOf("")
    var runOver by mutableStateOf(false)
    var failReason by mutableStateOf("")
    var earned by mutableIntStateOf(0)
    // Hearts earned this run: straight A's and new Ranks
    var heartsEarned by mutableIntStateOf(0)
    var gTo by mutableIntStateOf(-1)
    var gExam by mutableIntStateOf(-1)
    var gHosp by mutableIntStateOf(-1)
    var nTo by mutableStateOf("")
    // True when that drive beat its Target: +10 XP and a stamp on the grade card
    var bonusTo by mutableStateOf(false)
    var bonusHosp by mutableStateOf(false)
    var nExam by mutableStateOf("")
    var nHosp by mutableStateOf("")
    // Ride to the hospital (Ride.kt): the chat in the back, a patient who may get worse on the way,
    // and the handoff report at the hospital
    var chat by mutableStateOf<List<ChatLine>>(emptyList())
    // The treatment that fixes the patient when they get worse on the way, or -1 when they stay stable
    var worse by mutableIntStateOf(-1)
    var worseStarted by mutableStateOf(false)
    var worseDone by mutableStateOf(false)
    var worseOk by mutableStateOf(false)
    // True once the player has seen how the treatment in the back went
    var worseAck by mutableStateOf(false)
    val worseWas = IntArray(5)
    var worseLeft by mutableIntStateOf(BACK_SECONDS)
    // The treatment picked in the back, or -1 for none
    var worsePick by mutableIntStateOf(-1)
    // True after a good drive to the hospital, until the handoff report is given
    var handoff by mutableStateOf(false)
    var gHand by mutableIntStateOf(-1)
    var nHand by mutableStateOf("")
    var handBonus by mutableIntStateOf(0)
    // Crash calls: everyone hurt in the crash (empty on a normal call), and the triage grade
    var victims by mutableStateOf<List<Patient>>(emptyList())
    var triaged by mutableStateOf(false)
    var gTri by mutableIntStateOf(-1)
    var nTri by mutableStateOf("")
    private var awarded = false
    // True once a leg was driven with the Siren boost. The boost is used up when the next run starts.
    private var boostUsed = false
    // True when this run drives with the Siren boost. Set when the first drive starts, so a boost bought mid-run waits for the next run.
    private var boostRun = player.boost
    // True when the last finished run had no F and filled a dot
    var counted by mutableStateOf(false)
    var focusTick by mutableIntStateOf(0)
    var focusPt by mutableStateOf(Offset.Zero)
    private var hospCycle = -1
    // The patient is made from a seed so a Hearts retry can bring back the same patient
    private var patientSeed = Random.nextLong()
    // The call picked on the Test tools page (index into testCalls), kept for a Hearts retry, or -1
    private var forcedCall = -1
    var patient by mutableStateOf(Patient(player.cityLevel, Random(patientSeed)))

    private fun makeCity(l: Int, i: Int): CityData {
        val c = CityData(l, i, Random.nextLong(), TestNext.road, TestNext.weather)
        TestNext.road = -1
        TestNext.weather = -1
        c.drv = player.drive
        c.cross = player.crossK
        return c
    }

    // Call after upgrades so the current city uses the new values
    fun applyPlayer() {
        city.drv = player.drive
        city.cross = player.crossK
        version++
    }

    private fun focus(x: Float, y: Float) {
        focusPt = Offset(x, y)
        focusTick++
    }

    fun focusStation() {
        focus(city.slotX(city.station), city.slotY(city.station))
    }

    fun focusCall() {
        focus(city.slotX(city.call), city.slotY(city.call))
    }

    fun focusHospital() {
        val hs = city.hospitals
        if (hs.isEmpty()) return
        hospCycle = (hospCycle + 1) % hs.size
        focus(city.slotX(hs[hospCycle].slot), city.slotY(hs[hospCycle].slot))
    }

    fun showHospital(h: Hospital) {
        popup = h
    }

    fun startSlot(): Slot = if (stage == 0) city.station else city.call

    fun startPt(): Offset {
        val s = startSlot()
        return Offset(city.accX(s), city.accY(s))
    }

    fun endPt(): Offset {
        if (stage == 0) return Offset(city.accX(city.call), city.accY(city.call))
        val h = reached ?: return Offset(0f, 0f)
        return Offset(city.accX(h.slot), city.accY(h.slot))
    }

    // Key of the building the current leg drives to, for the drive scene marker
    fun destKey(): Int {
        if (stage == 0) return city.key(city.call)
        val h = reached ?: return -1
        return city.key(h.slot)
    }

    // Where the drive scene ends: the end of the leg, or the middle of the crash block
    fun driveEnd(): Offset {
        if (accSeg >= 1 && accSeg < path.size) {
            val a = path[accSeg - 1]
            val b = path[accSeg]
            val m = city.m
            return Offset(
                (city.nodeX(a % m) + city.nodeX(b % m)) / 2f,
                (city.nodeY(a / m) + city.nodeY(b / m)) / 2f
            )
        }
        return endPt()
    }

    fun driveNodes(): List<Int> = if (accSeg >= 1 && accSeg < path.size) path.subList(0, accSeg).toList() else path.toList()

    fun correct(): List<Hospital> = city.hospitals.filter { patient.okAt(it.level) }

    fun starts(): IntArray = city.startNodes(startSlot())

    fun goals(): IntArray {
        if (stage == 0) return city.goalNodes(city.call)
        val l = ArrayList<Int>()
        for (h in correct()) for (g in city.goalNodes(h.slot)) l.add(g)
        return l.toIntArray()
    }

    // Road corners beside a wrong hospital. Driving through one ends the leg there, so the target route avoids them.
    fun avoid(): IntArray {
        if (stage == 0) return IntArray(0)
        val l = ArrayList<Int>()
        for (h in city.hospitals) if (!patient.okAt(h.level)) for (g in city.goalNodes(h.slot)) l.add(g)
        return l.toIntArray()
    }

    // Target time: the standard medic's best route for this level, plus 10%.
    // If avoiding wrong hospitals leaves no way through, fall back to the plain best route.
    fun fastest(): Double {
        val t = city.fastest(starts(), goals(), true, avoid())
        return (if (t < Double.MAX_VALUE) t else city.fastest(starts(), goals(), true)) * TARGET_PAD
    }

    // Chance of an accident on the route drawn so far, after skills and upgrades
    fun routeRisk(): Double {
        var safe = 1.0
        for (k in 1 until path.size) safe *= 1.0 - city.segCrash(path[k - 1], path[k]) * player.riskMult * CRASH_ODDS
        return 1.0 - safe
    }

    fun wrongHospital(): Boolean {
        val h = reached
        return stage == 1 && done && h != null && !patient.okAt(h.level)
    }

    fun load(l: Int, i: Int) {
        level = l
        idx = i
        player.cityLevel = l
        player.cityIdx = i
        player.goodRuns = 0
        player.save()
        city = makeCity(l, i)
        hospCycle = -1
        resetRun()
        version++
    }

    private fun resetRun(samePatient: Boolean = false) {
        popup = null
        if (!samePatient) {
            patientSeed = Random.nextLong()
            forcedCall = TestNext.call
            TestNext.call = -1
        }
        if (boostUsed) {
            boostUsed = false
            player.boost = false
            player.save()
        }
        boostRun = player.boost
        val fc = testCalls.getOrNull(forcedCall)
        patient = Patient(level, Random(patientSeed), force = fc?.kind ?: -1, sub = fc?.sub ?: -1)
        victims = makeVictims()
        if (victims.isNotEmpty()) patient = victims[0]
        triaged = false
        gTri = -1
        nTri = ""
        stage = 0
        path.clear()
        fastPath.clear()
        checking = false
        done = false
        driveShown = false
        started = false
        reached = null
        accSeg = -1
        accType = ""
        runOver = false
        failReason = ""
        earned = 0
        heartsEarned = 0
        awarded = false
        counted = false
        gTo = -1
        bonusTo = false
        bonusHosp = false
        gExam = -1
        gHosp = -1
        nTo = ""
        nExam = ""
        nHosp = ""
        chat = emptyList()
        worse = -1
        worseStarted = false
        worseDone = false
        worseOk = false
        worseAck = false
        worseLeft = BACK_SECONDS
        worsePick = -1
        handoff = false
        gHand = -1
        nHand = ""
        handBonus = 0
    }

    // From Level 5, some calls are car crashes with 2 or 3 people hurt. Built from the patient seed,
    // so a retry with Hearts brings back the same people.
    private fun makeVictims(): List<Patient> {
        val fc = testCalls.getOrNull(forcedCall)
        if (fc != null && fc.kind != CRASH_CALL) return emptyList()
        if (fc == null && level < CRASH_LEVEL) return emptyList()
        val r = Random(patientSeed xor 0xC4A5)
        if (r.nextInt(100) >= CRASH_CHANCE && fc == null) return emptyList()
        val sev = (if (r.nextBoolean()) listOf(2, 1, 0) else listOf(2, 1)).shuffled(r)
        val first = Patient(level, Random(r.nextLong()), sev[0])
        val all = listOf(first) + sev.drop(1).map { Patient(level, Random(r.nextLong()), it, first.address) }
        // Same order as the roles on the pick screen: driver, passenger, other driver
        all[1].passenger = true
        return all
    }

    fun needsTriage(): Boolean = victims.size > 1 && !triaged

    // Take patient i. The sickest is an A, the next a B, the one who could walk a C. It never fails the run.
    fun pickVictim(i: Int) {
        if (triaged) return
        triaged = true
        patient = victims[i]
        gTri = 2 - victims[i].severity
        nTri = when (gTri) {
            0 -> "took the sickest first"
            1 -> "someone else was sicker"
            else -> "took the one who could walk"
        }
        version++
    }

    fun passed(): Boolean = gTo != 3 && gExam != 3 && gHosp != 3

    fun reset() {
        resetRun()
        awarded = true
        version++
    }

    // City 5 is cleared: 5 good runs there
    fun cityCleared(): Boolean = idx == 4 && player.goodRuns >= RUNS_PER_CITY

    // City 5 is cleared but something for the next level still needs buying
    fun kitNeeded(): Boolean = cityCleared() && level < MAX_LEVEL && !player.readyFor(level + 1)

    // City 5 is cleared and everything for the next level is bought
    fun canMoveUp(): Boolean = cityCleared() && level < MAX_LEVEL && player.readyFor(level + 1)

    // After the last purchase: move up now if no run has started yet. Otherwise Next run does it.
    fun moveUpIfIdle(): Boolean {
        if (!canMoveUp() || stage != 0 || started || done || path.isNotEmpty()) return false
        load(level + 1, 0)
        return true
    }

    // What the next level still needs, by name
    fun missingForNext(): List<String> {
        val next = level + 1
        val l = itemsFor(next).filter { !player.owns(it) }.map { itemName(it) }.toMutableList()
        if (player.ambUp[COMPARTMENT] < player.compFor(next)) l.add("Compartment Lv " + player.compFor(next))
        return l
    }

    // Testing button: moves to the next city. In City 5 it fills the runs so the kit can be bought.
    fun nextCity() {
        if (idx < 4) {
            load(level, idx + 1)
        } else {
            player.goodRuns = RUNS_PER_CITY
            player.save()
            city.newCall()
            resetRun()
            version++
        }
    }

    // Testing page: go straight to a level and city with some runs already done
    // It also gives the tests, treatments and Compartment step that level needs.
    fun jumpTo(l: Int, i: Int, runs: Int) {
        val lv = l.coerceIn(1, MAX_LEVEL)
        player.grantUpTo(lv)
        if (player.ambUp[COMPARTMENT] < player.compFor(lv)) player.ambUp[COMPARTMENT] = player.compFor(lv)
        load(lv, i.coerceIn(0, 4))
        player.goodRuns = runs.coerceIn(0, RUNS_PER_CITY)
        player.save()
    }

    // Your time on a route. The Siren boost makes it 15% faster.
    fun userTime(p: List<Int>): Double = city.pathTime(p) * (if (boostRun) 1.0 - BOOST_SPEEDUP else 1.0)

    // A failed run can be redone with Hearts: same city, same call, same patient
    fun canRetry(): Boolean = runOver && !passed()

    fun retry(): Boolean {
        if (!canRetry()) return false
        if (!player.spendHearts(RETRY_COST)) return false
        resetRun(true)
        version++
        return true
    }

    fun nextRun() {
        if (player.goodRuns >= RUNS_PER_CITY && idx < 4) {
            load(level, idx + 1)
        } else if (canMoveUp()) {
            // City 5 is cleared and everything is bought: on to City 1 of the next level
            load(level + 1, 0)
        } else {
            city.newCall()
            resetRun()
            version++
        }
    }

    fun begin() {
        if (!done) started = true
    }

    fun examDone() {
        val p = patient
        if (p.dead || (p.kind == ARREST && !p.treated[3])) {
            gExam = 3
            nExam = if (p.dead) "patient died" else "needed CPR"
            runOver = true
            failReason = if (p.dead) "Patient did not survive" else "Patient needed CPR"
            award()
            version++
            return
        }
        val mt = p.missedTests()
        val mx = p.missedTreats()
        val wr = p.wrong.toList()
        gExam = minOf(3, mt.size + mx.size + wr.size)
        val names = mt.map { testNames[it] } + mx.map { treatNames[it] }
        val parts = ArrayList<String>()
        if (names.isNotEmpty()) parts.add("missed: " + names.joinToString(", "))
        if (wr.isNotEmpty()) parts.add("wrong: " + wr.joinToString(", ") { treatNames[it] })
        nExam = if (parts.isEmpty()) "nothing missed" else parts.joinToString("; ")
        startHospital()
    }

    fun startHospital() {
        val rnd = Random(patientSeed xor 0x5EED)
        chat = rideChat(patient, rnd)
        worse = pickWorse(patient, player, rnd, TestNext.worse, TestNext.worseWay)
        TestNext.worse = 0
        TestNext.worseWay = -1
        stage = 1
        path.clear()
        fastPath.clear()
        checking = false
        done = false
        driveShown = false
        started = false
        reached = null
        version++
    }

    private fun award() {
        if (awarded) return
        awarded = true
        val c = xpFor(gTo) + xpFor(gTri) + xpFor(gExam) + xpFor(gHosp) + handBonus +
            (if (bonusTo) FAST_BONUS_XP else 0) + (if (bonusHosp) FAST_BONUS_XP else 0)
        earned = c
        val lvBefore = player.rank
        player.credits += c
        player.totalXp += c
        var h = (player.rank - lvBefore) * HEARTS_PER_LEVEL
        if (gTo == 0 && gExam == 0 && gHosp == 0 && gHand <= 0 && gTri <= 0) h += HEARTS_STRAIGHT_A
        heartsEarned = h
        player.hearts += h
        if (passed() && player.goodRuns < RUNS_PER_CITY) {
            player.goodRuns++
            counted = true
        }
        player.save()
    }

    private fun finalizeLeg() {
        val user = userTime(path.toList())
        val fast = fastest()
        if (boostRun) boostUsed = true
        accSeg = -1
        accType = ""
        // Test tools can force a crash halfway along this drive, or keep crashes off
        val force = TestNext.crash
        if (force >= 2 && path.size > 1) {
            accSeg = maxOf(1, path.size / 2)
            accType = if (force == 2) "pedestrian" else "car crash"
            TestNext.crash = 0
        }
        loop@ for (k in 1 until path.size) {
            if (!ACCIDENTS_ON || force != 0) break
            val a = path[k - 1]
            val b = path[k]
            if (Random.nextDouble() < city.segCrash(a, b) * player.riskMult * CRASH_ODDS) {
                // Pedestrian or car crash, weighted by what this block is like
                val pr = city.segRisk(a, b, true)
                val cr = city.segRisk(a, b, false)
                val ped = Random.nextDouble() * (pr + cr) < pr
                accSeg = k
                accType = if (ped) "pedestrian" else "car crash"
                break@loop
            }
        }
        val grade = rating(user, fast)
        if (stage == 0) {
            leg1User = user
            leg1Fast = fast
            leg1Grade = grade
            fastPath.clear()
            fastPath.addAll(city.fastestPath(starts(), goals(), true, avoid()))
            checking = fastPath.isNotEmpty()
        }
        var fail = ""
        if (accSeg >= 0) fail = "Accident with a " + accType
        else if (wrongHospital()) fail = "Wrong hospital"
        else if (user > fast * failAt(fast)) fail = "Too slow"
        val g = if (fail != "") 3 else grade
        val note = if (accSeg >= 0) "accident" else if (wrongHospital()) "wrong hospital"
            else fmt(user) + " (target " + fmt(fast) + ")"
        val beat = fail == "" && user < fast
        if (stage == 0) {
            gTo = g
            nTo = note
            bonusTo = beat
        } else {
            gHosp = g
            nHosp = note
            bonusHosp = beat
        }
        if (fail != "") {
            runOver = true
            failReason = fail
            award()
            return
        }
        // A good drive to the hospital: the handoff report comes next, then the grade card
        if (stage == 1) handoff = true
    }

    // The patient gets worse in the back: their numbers change, and "was" keeps the old ones
    fun startWorse() {
        if (worseStarted || worse < 0) return
        worseStarted = true
        val p = patient
        worseWas[0] = p.hr
        worseWas[1] = p.ox
        worseWas[2] = p.sys
        worseWas[3] = p.dia
        worseWas[4] = p.glu
        makeWorse(p, worse, Random(patientSeed xor 0x0BAD))
    }

    // ok = the right treatment in time. The numbers come back; otherwise the Patient grade drops one step.
    fun finishWorse(ok: Boolean) {
        if (worseDone) return
        worseDone = true
        worseOk = ok
        val p = patient
        if (ok) {
            p.hr = worseWas[0]
            p.ox = worseWas[1]
            p.sys = worseWas[2]
            p.dia = worseWas[3]
            p.glu = worseWas[4]
            nExam = nExam + ", treated in the back"
        } else {
            if (gExam in 0..1) gExam++
            nExam = nExam + ", not treated in the back"
        }
        version++
    }

    // right = how many of the important findings were picked, out of need (3, or 2 before Vitals)
    fun finishHandoff(right: Int, need: Int = 3) {
        if (!handoff) return
        handoff = false
        gHand = when (need - right) {
            0 -> 0
            1 -> 1
            else -> 2
        }
        nHand = "$right of $need findings right"
        handBonus = right * HANDOFF_BONUS
        runOver = true
        award()
    }

    private fun arrive(n: Int) {
        if (stage == 0) {
            if (goals().contains(n)) {
                done = true
                finalizeLeg()
            }
            return
        }
        var found: Hospital? = null
        for (h in city.hospitals) {
            if (city.goalNodes(h.slot).contains(n)) {
                if (found == null || (patient.okAt(h.level) && !patient.okAt(found.level))) found = h
            }
        }
        if (found != null) {
            reached = found
            done = true
            finalizeLeg()
        }
    }

    fun move(n: Int) {
        if (done) return
        if (path.isEmpty()) {
            if (starts().contains(n)) {
                // The run starts with the first drive: a boost bought before this counts for it
                if (stage == 0) boostRun = player.boost
                path.add(n)
                started = true
                arrive(n)
            }
            return
        }
        val last = path.last()
        if (n == last) return
        if (path.size > 1 && n == path[path.size - 2]) {
            path.removeAt(path.size - 1)
            return
        }
        if (city.open(last, n) && !path.contains(n)) {
            path.add(n)
            arrive(n)
        }
    }
}
