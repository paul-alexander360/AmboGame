package com.cpd360.ambulancerun

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Look 3, night shift: dark frosted glass over a night city, light text, green go buttons
// and a warm gold for anything picked.
val Glass = Color(0xE0161A22)
val GlassSolid = Color(0xFF1C2029)
val GlassLine = Color(0x1FFFFFFF)
val GlassMute = Color(0xFF9AA3B5)
val RouteRed = Color(0xFFE53935)
val ParkGreen = Color(0xFF2FBF5F)
val CallYellow = Color(0xFFFFD27A)
val PageBg = Color(0xFF111419)
val InkText = Color(0xFFE6EAF2)
val MuteText = Color(0xFF9AA3B5)
val CardLine = Color(0x1FFFFFFF)
val SoftFill = Color(0x14FFFFFF)
val DarkInk = Color(0xFF2B2F4A)
val Gold = Color(0xFFFFD27A)
val GoGreen = Brush.verticalGradient(listOf(Color(0xFF2FBF5F), Color(0xFF1B8A3F)))
val PageGlow = Brush.radialGradient(listOf(Color(0xFF2B3346), Color(0xFF111419)), center = Offset(540f, 0f), radius = 1400f)

// A frosted panel: a faint top-to-bottom sheen and a thin light edge
fun Modifier.glassCard(r: Int = 16): Modifier = this
    .background(Brush.verticalGradient(listOf(Color(0x17FFFFFF), Color(0x08FFFFFF))), RoundedCornerShape(r.dp))
    .border(1.dp, CardLine, RoundedCornerShape(r.dp))

// The big green button used across the game
@Composable
fun GreenButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(25.dp))
            .background(if (enabled) GoGreen else Brush.verticalGradient(listOf(SoftFill, SoftFill)))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(25.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 24.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (enabled) Color.White else MuteText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Coin(sizeDp: Int) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .background(Color(0xFFFFC94D), CircleShape)
            .border(1.5.dp, Color(0xFFE09B00), CircleShape)
    )
}

@Composable
fun ScreenHeader(title: String, credits: Int, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(18)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(GlassLine)
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Text("‹", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        CreditPill(credits)
    }
}

@Composable
fun CreditPill(credits: Int) {
    Row(
        modifier = Modifier.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Coin(18)
        Spacer(Modifier.width(6.dp))
        Text("%,d".format(credits), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun WhiteCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(16)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
fun SectionTitle(t: String) {
    Text(
        t.uppercase(), color = MuteText, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp)
    )
}

@Composable
fun Swatch(c: Color, selected: Boolean, locked: Boolean = false, lockLabel: String = "", onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .border(if (selected) 2.5.dp else 0.dp, if (selected) Gold else Color.Transparent, CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .background(if (locked) Brush.verticalGradient(listOf(SoftFill, SoftFill)) else ball(c))
                .border(1.dp, CardLine, CircleShape)
                .clickable(enabled = !locked) { onClick() },
            contentAlignment = Alignment.Center
        ) {
            if (locked) Text("🔒", fontSize = 13.sp)
            else if (selected) Text("✓", color = if (c.red + c.green + c.blue > 2.2f) DarkInk else Color.White, fontWeight = FontWeight.Bold)
        }
        if (lockLabel != "") Text(lockLabel, fontSize = 9.sp, color = MuteText, textAlign = TextAlign.Center)
    }
}

// A swatch looks like a little ball: lit at the top left, darker at the bottom
fun ball(c: Color): Brush = Brush.radialGradient(
    listOf(lerp(c, Color.White, 0.25f), c, lerp(c, Color.Black, 0.35f)),
    center = Offset(30f, 26f), radius = 90f
)

@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0x1FFFBE46) else SoftFill)
            .border(1.dp, if (selected) Gold else CardLine, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (selected) Gold else Color(0xFFCFD5E2))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabeledRow(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 12.sp, color = MuteText, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
fun UpgradeCard(
    glyph: String, name: String, desc: String, level: Int, credits: Int, extra: String = "", max: Int = MAX_UP,
    onBuy: () -> Unit
) {
    val maxed = level >= max
    val cost = upgradeCost(level)
    val canBuy = !maxed && credits >= cost
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(16)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(SoftFill, RoundedCornerShape(12.dp))
                .border(1.dp, CardLine, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(glyph, fontSize = if (glyph.length > 2) 13.sp else 20.sp, color = InkText, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkText, modifier = Modifier.weight(1f))
                Text("Lv $level/$max", fontSize = 11.sp, color = MuteText, fontWeight = FontWeight.Bold)
            }
            Text(desc, fontSize = 11.sp, color = MuteText)
            if (extra != "") Text(extra, fontSize = 11.sp, color = RouteRed, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 0 until max) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(5.dp)
                            .background(if (i < level) RouteRed else SoftFill, RoundedCornerShape(3.dp))
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        if (maxed) {
            Box(
                modifier = Modifier
                    .background(GoGreen, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text("MAX", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        } else {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (canBuy) GoGreen else Brush.verticalGradient(listOf(SoftFill, SoftFill)))
                    .clickable(enabled = canBuy) { onBuy() }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Coin(14)
                Spacer(Modifier.width(5.dp))
                Text("%,d".format(cost), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (canBuy) Color.White else MuteText)
            }
        }
    }
}

@Composable
private fun Page(title: String, player: PlayerData, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler { onBack() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBg)
            .background(PageGlow)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ScreenHeader(title, player.credits, onBack)
        content()
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun CharacterScreen(player: PlayerData, onBack: () -> Unit) {
    // The name, organization and unit are saved once, when you leave this page, not on every key
    DisposableEffect(Unit) { onDispose { player.save() } }
    Page("Character", player, onBack) {
        // Big painted portrait that updates as you pick
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, CardLine, RoundedCornerShape(24.dp))
        ) {
            val look = playerLook(player)
            Canvas(Modifier.fillMaxSize()) { bustFramed(look, BG_BAY, FRAME_HERO) }
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .background(Glass, RoundedCornerShape(14.dp))
                    .border(1.dp, CardLine, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(player.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = InkText)
                Text(player.orgLine, fontSize = 12.sp, color = Gold, fontWeight = FontWeight.Bold)
                Text(
                    "Rank " + player.rank + " · Rating " + "%.2f".format(player.drive),
                    fontSize = 11.sp, color = MuteText, fontWeight = FontWeight.Bold
                )
            }
        }
        SectionTitle("Look")
        WhiteCard {
            LabeledRow("Name") {
                BasicTextField(
                    value = player.name,
                    onValueChange = { player.name = it.take(16) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 16.sp, color = InkText, fontWeight = FontWeight.Bold),
                    cursorBrush = SolidColor(Gold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SoftFill, RoundedCornerShape(10.dp))
                        .border(1.dp, CardLine, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
            LabeledRow("Organization") {
                BasicTextField(
                    value = player.org,
                    onValueChange = { player.org = it.take(24) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 16.sp, color = InkText, fontWeight = FontWeight.Bold),
                    cursorBrush = SolidColor(Gold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SoftFill, RoundedCornerShape(10.dp))
                        .border(1.dp, CardLine, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
            LabeledRow("Unit number") {
                BasicTextField(
                    value = player.unit,
                    onValueChange = { t -> player.unit = t.filter { it.isDigit() }.take(4) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(fontSize = 16.sp, color = InkText, fontWeight = FontWeight.Bold),
                    cursorBrush = SolidColor(Gold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SoftFill, RoundedCornerShape(10.dp))
                        .border(1.dp, CardLine, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
            Text(
                "Certification: " + player.cert + ". Goes up to Aid when you learn Vitals, and Medic when you learn the Stroke test.",
                fontSize = 12.sp, color = MuteText, fontWeight = FontWeight.Bold
            )
            LabeledRow("Gender") {
                Choice("Male", !player.female) { player.female = false; player.save() }
                Choice("Female", player.female) { player.female = true; player.save() }
            }
            LabeledRow("Skin") {
                for (i in PaintSkin.indices) Swatch(PaintSkin[i].base, player.skin == i) { player.skin = i; player.save() }
            }
            LabeledRow("Hair") {
                for (i in HairStyleNames.indices) Choice(HairStyleNames[i], player.hairStyle == i) { player.hairStyle = i; player.save() }
            }
            LabeledRow("Hair color") {
                for (i in PaintHairNames.indices) Swatch(PaintHair[i].base, player.hairColor == i) { player.hairColor = i; player.save() }
            }
            LabeledRow("Uniform") {
                for (i in UniformCols.indices) Swatch(UniformCols[i], player.uniform == i) { player.uniform = i; player.save() }
            }
        }
        SectionTitle("Speed")
        SpeedCard(player)
        SectionTitle("Skills")
        UpgradeCard("🚑", "Driving skill", "Faster drive times on every road. About 1.3% faster per level.", player.charUp[SKILL_DRIVE], player.credits) {
            player.buyChar(SKILL_DRIVE)
        }
        UpgradeCard("🚶", "Pedestrian awareness", "Crash risk down 8% per level.", player.charUp[SKILL_PED], player.credits) {
            player.buyChar(SKILL_PED)
        }
        UpgradeCard("🚗", "Crash avoidance", "Crash risk down 8% per level.", player.charUp[SKILL_CRASH], player.credits) {
            player.buyChar(SKILL_CRASH)
        }
    }
}

private val ambParts = listOf(
    Triple("◎", "Tires", "Faster speed. About 1% faster per level."),
    Triple("⚙", "Engine", "Faster speed. About 1% faster per level."),
    Triple("▣", "Brakes", "Crash risk down 4% per level."),
    Triple("☀", "Lights", "Crash risk down 4% per level and quicker through intersections."),
    Triple("🔊", "Siren", "Crash risk down 4% per level and quicker through intersections."),
    Triple("🚚", "Cab", "Faster speed. About 1% faster per level."),
    Triple("✚", "Patient compartment", "Each new level needs one more step, to carry its gear. Also unlocks paint colors.")
)

@Composable
fun AmbulanceScreen(player: PlayerData, onHearts: () -> Unit, onBack: () -> Unit) {
    val t = rememberInfiniteTransition(label = "lights")
    val flash = t.animateFloat(0f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart), label = "f")
    // The picture is only drawn again when the lights switch, not on every frame
    val lit by remember { derivedStateOf { flash.value < 0.5f } }
    // The design being looked at. It goes on the ambulance once it's owned.
    var shown by remember { mutableStateOf(designById(player.design)) }
    var group by remember { mutableIntStateOf(shown.group) }
    val amb = ambLook(player, shown)
    Page("Ambulance", player, onBack) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glassCard(18)
                .padding(8.dp)
        ) {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                val w = size.width
                val h = size.height
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0B1424), Color(0xFF1D2A44)), endY = h * 0.72f), size = Size(w, h * 0.72f))
                for (i in 0..29) drawCircle(Color.White, if (i % 3 == 0) 2.2f else 1.3f, Offset(w * ((i * 53) % 318) / 318f, h * 0.4f * ((i * 29) % 50) / 50f), alpha = 0.7f)
                drawCircle(Color(0xFFF2EBD8), h * 0.07f, Offset(w * 0.82f, h * 0.18f))
                drawRect(Brush.verticalGradient(listOf(Color(0xFF3A3D42), Color(0xFF26282C)), startY = h * 0.72f, endY = h), Offset(0f, h * 0.72f), Size(w, h * 0.28f))
                drawRect(Color(0xFF8C8A84), Offset(0f, h * 0.72f), Size(w, h * 0.025f))
                for (i in 0..5) drawRect(Color(0xFFE8E2C8), Offset(w * (0.04f + i * 0.17f), h * 0.9f), Size(w * 0.08f, h * 0.012f), alpha = 0.7f)
                drawCircle(Color(0xFFFF3030), h * 0.5f, Offset(w * 0.2f, h * 0.6f), alpha = 0.10f)
                drawCircle(Color(0xFF3A6BFF), h * 0.5f, Offset(w * 0.8f, h * 0.6f), alpha = 0.10f)
                val s = w * 0.86f / 1780f
                translate(w * 0.07f, h * 0.74f - 875f * s) {
                    scale(s, Offset.Zero) { ambulanceSide(amb, lit) }
                }
            }
        }
        // The same ambulance from above, cab at the right
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glassCard(18)
                .padding(8.dp)
        ) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(1780f / 640f)) {
                val s = size.width * 0.86f / 1780f
                translate(size.width * 0.07f, (size.height - 700f * s) / 2f) {
                    scale(s, Offset.Zero) { ambulanceTop(amb) }
                }
            }
        }
        if (!player.ownsDesign(shown)) DesignBuyBar(player, shown, onHearts)
        SectionTitle("Emblem")
        WhiteCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (i in emblemNames.indices) EmblemTile(i, player.unitTag, amb.paint, player.emblem == i) {
                    player.emblem = i
                    player.save()
                }
            }
            if (player.emblem == EMBLEM_UNIT) Text(
                "Shows " + player.callSign + " as " + player.unitTag + ". Change your unit number in Character.",
                fontSize = 11.sp, color = MuteText
            )
        }
        SectionTitle("Designs")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (g in designGroups.indices) Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (group == g) Color(0x1FFFBE46) else SoftFill)
                    .border(1.dp, if (group == g) Gold else CardLine, RoundedCornerShape(10.dp))
                    .clickable { group = g }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(designGroups[g], fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (group == g) Gold else MuteText)
            }
        }
        WhiteCard {
            for (row in ambDesigns.filter { it.group == group }.chunked(3)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (d in row) DesignTile(d, ambLook(player, d), shown.id == d.id, player.ownsDesign(d), Modifier.weight(1f)) {
                        shown = d
                        if (player.ownsDesign(d)) {
                            player.design = d.id
                            player.save()
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        // Holiday and camo designs come in their own colors
        if (shown.second == null && shown.id != "plain") {
            SectionTitle("Design color")
            WhiteCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (i in DesignColors.indices) Swatch(DesignColors[i], player.designColor == i) {
                        player.designColor = i
                        player.save()
                    }
                }
            }
        }
        if (shown.paint == null) PaintCards(player)
        SectionTitle("Speed")
        SpeedCard(player)
        SectionTitle("Upgrades")
        for (k in ambParts.indices) {
            val (g, n, d) = ambParts[k]
            val nextLv = player.cityLevel + 1
            val extra = if (k == COMPARTMENT && nextLv <= MAX_LEVEL && player.ambUp[k] < player.compFor(nextLv))
                "Level $nextLv needs Lv " + player.compFor(nextLv) else ""
            UpgradeCard(g, n, d, player.ambUp[k], player.credits, extra, ambMax(k)) { player.buyAmb(k) }
        }
    }
}

// Shown while you try on a design you don't own yet
@Composable
private fun DesignBuyBar(player: PlayerData, d: AmbDesign, onHearts: () -> Unit) {
    val enough = player.hearts >= d.cost
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0x29E53935), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0x80E53935), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(d.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = InkText)
            Text(
                "Trying it on. You have " + "%,d".format(player.hearts) + (if (player.hearts == 1) " Heart." else " Hearts."),
                fontSize = 11.sp, color = MuteText
            )
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(HeartRed)
                .clickable { if (enough) player.buyDesign(d) else onHearts() }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (enough) "Buy " else "Get Hearts ", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            HeartAmount(d.cost, Color.White, 14, 14, Color.White)
        }
    }
}

@Composable
private fun DesignTile(d: AmbDesign, look: AmbLook, selected: Boolean, owned: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SoftFill)
            .border(if (selected) 2.dp else 1.dp, if (selected) Gold else CardLine, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1780f / 880f)) {
            scale(size.width / 1780f, Offset.Zero) { ambulanceSide(look) }
        }
        Text(d.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = InkText, maxLines = 1)
        if (owned) Text(if (d.cost == 0) "Free" else "Owned", fontSize = 10.sp, color = MuteText)
        else HeartAmount(d.cost, MuteText, 10, 10)
    }
}

@Composable
private fun EmblemTile(k: Int, tag: String, paint: Color, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier
                .size(46.dp)
                .border(if (selected) 2.5.dp else 1.dp, if (selected) Gold else CardLine, RoundedCornerShape(12.dp))
                .padding(3.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(paint)
                .clickable { onClick() }
        ) {
            translate(size.width / 2f, size.height / 2f) {
                scale(size.width / 430f, Offset.Zero) { emblem(k, tag) }
            }
        }
        Text(emblemNames[k], fontSize = 9.sp, color = MuteText, textAlign = TextAlign.Center)
    }
}

// Paint colors, for designs that go over any paint
@Composable
private fun PaintCards(player: PlayerData) {
    SectionTitle("Paint")
    WhiteCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (i in 0 until FIRST_HEART_PAINT) {
                val locked = player.ambUp[COMPARTMENT] < i
                Swatch(
                    AmbColors[i], player.ambColor == i, locked,
                    if (locked) "Comp. Lv $i" else AmbColorNames[i]
                ) { player.ambColor = i; player.save() }
            }
        }
    }
    SectionTitle("Hearts paints")
    WhiteCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (i in FIRST_HEART_PAINT until AmbColors.size) {
                val owned = player.ownsPaint(i)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Swatch(AmbColors[i], player.ambColor == i, false, AmbColorNames[i]) {
                        if (owned) {
                            player.ambColor = i
                            player.save()
                        } else if (player.spendHearts(PAINT_COST)) {
                            player.paintsOwned.add(i)
                            player.ambColor = i
                            player.save()
                        }
                    }
                    if (!owned) HeartAmount(PAINT_COST, if (player.hearts >= PAINT_COST) HeartRed else MuteText, 11, 11)
                }
            }
        }
        Text("Tap a color to buy it with Hearts. You have " + "%,d".format(player.hearts) + ".", fontSize = 11.sp, color = MuteText)
    }
}

@Composable
private fun SettingRow(title: String, desc: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkText)
            Text(desc, fontSize = 11.sp, color = MuteText)
        }
        Switch(
            checked = on, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Color(0xFF2FBF5F), checkedThumbColor = Color.White,
                uncheckedTrackColor = SoftFill, uncheckedThumbColor = MuteText, uncheckedBorderColor = CardLine
            )
        )
    }
}

@Composable
fun SettingsScreen(player: PlayerData, version: String, onBack: () -> Unit) {
    Page("Settings", player, onBack) {
        WhiteCard {
            SettingRow("Siren sound", "Play the siren during drive scenes.", player.sirenSound) {
                player.sirenSound = it
                player.save()
            }
            SettingRow("Drive scenes", "Show the drive after you trace a route, from the cab or the drone.", player.driveScenes) {
                player.driveScenes = it
                player.save()
            }
        }
        WhiteCard {
            Text("Tips", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkText)
            Text("Dot and $DR_NAME explain each step the first time it comes up.", fontSize = 11.sp, color = MuteText)
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (player.tipsSeen.isEmpty()) Brush.verticalGradient(listOf(SoftFill, SoftFill)) else GoGreen)
                    .clickable(enabled = player.tipsSeen.isNotEmpty()) { player.replayTips() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Replay tips",
                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    color = if (player.tipsSeen.isEmpty()) MuteText else Color.White
                )
            }
        }
        WhiteCard {
            Text("Player", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkText)
            Text("Rank " + player.rank + "   XP " + player.totalXp + "   Credits " + "%,d".format(player.credits), fontSize = 13.sp, color = MuteText)
        }
        Text("Version $version", color = MuteText, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

// One item on Dr. Ray's page. state: 0 owned, 1 for sale (buyable when canBuy), 2 locked
@Composable
private fun DrCard(glyph: String, name: String, desc: String, state: Int, cost: Int, canBuy: Boolean, note: String, onBuy: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (state == 2) Color(0x08FFFFFF) else Color(0x12FFFFFF), RoundedCornerShape(16.dp))
            .border(1.dp, CardLine, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(SoftFill, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(glyph, fontSize = 20.sp, color = if (state == 2) MuteText else InkText)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (state == 2) MuteText else InkText)
            Text(desc, fontSize = 11.sp, color = MuteText)
            if (note != "") Text(note, fontSize = 11.sp, color = Gold, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        if (state == 0) {
            Box(
                modifier = Modifier
                    .background(Color(0x2E2FBF5F), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0x802FBF5F), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text("OWNED", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7CF29A))
            }
        } else {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (canBuy) GoGreen else Brush.verticalGradient(listOf(SoftFill, SoftFill)))
                    .clickable(enabled = canBuy) { onBuy() }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state == 1) {
                    Coin(14)
                    Spacer(Modifier.width(5.dp))
                } else {
                    Text("🔒 ", fontSize = 12.sp)
                }
                Text(
                    "%,d".format(cost), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    color = if (canBuy) Color.White else MuteText
                )
            }
        }
    }
}

// Dr. Ray's page: the tests, treatments and Compartment step the next level needs, then what you've learned.
// level is the level you are on. onBought runs after each purchase.
@Composable
fun DrScreen(player: PlayerData, level: Int, onBought: () -> Unit, onBack: () -> Unit) {
    Page(DR_NAME, player, onBack) {
        val next = level + 1
        val items = if (next <= MAX_LEVEL) itemsFor(next) else emptyList()
        val compNeed = player.compFor(next)
        val compHave = player.ambUp[COMPARTMENT]
        val total = items.size + 1
        val have = items.count { player.owns(it) } + (if (compHave >= compNeed) 1 else 0)
        val waiting = items.firstOrNull { !player.owns(it) && player.itemOpen(it) }
        val bubble = if (level >= MAX_LEVEL) "You've learned everything I know. Great work!"
            else if (have == total) "You're all set for Level $next. Clear City 5 to move up!"
            else if (waiting != null && have > 0) itemName(waiting) + " is ready for you now."
            else "Level $next patients need a more detailed exam. Here's what to get."
        GuideScene(true, bubble, Modifier.fillMaxWidth().height(220.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .background(Color(0x26FFD27A), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0x66FFD27A), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text("★ Rank " + player.rank, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            Text(player.orgLine, color = MuteText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        if (next <= MAX_LEVEL) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SectionTitle("Needed for Level $next") }
                Text("$have of $total", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            for (d in items) {
                val owned = player.owns(d)
                val open = player.itemOpen(d)
                val need = itemNeeds(d)
                val note = if (!owned && !open && need != null) "Opens after " + itemName(need) else ""
                DrCard(
                    itemGlyph(d), itemName(d), itemDesc(d), if (owned) 0 else if (open) 1 else 2,
                    itemCost(d), open && player.credits >= itemCost(d), note
                ) { if (player.buyItem(d)) onBought() }
            }
            val compOk = compHave >= compNeed
            val compCost = upgradeCost(compHave)
            DrCard(
                "🚑", "Compartment Lv $compNeed", compRoom[next], if (compOk) 0 else 1, compCost,
                !compOk && player.credits >= compCost,
                if (!compOk && compNeed - compHave > 1) "You're at Lv $compHave. Each step is bought one at a time." else ""
            ) { if (player.buyAmb(COMPARTMENT)) onBought() }
        }
        SectionTitle("You've learned")
        DrCard("🩺", "Basics", "Talk to the patient, pick the hospital", 0, 0, false, "") { }
        for (lv in 2..MAX_LEVEL) for (d in itemsFor(lv)) {
            if (player.owns(d)) DrCard(itemGlyph(d), itemName(d), itemDesc(d), 0, 0, false, "") { }
        }
        if (next < MAX_LEVEL) {
            SectionTitle("Later")
            for (lv in next + 1..MAX_LEVEL) {
                val l = itemsFor(lv)
                val name = l.joinToString(", then ") { itemName(it) }
                val cost = l.sumOf { itemCost(it) }
                DrCard(itemGlyph(l[0]), name, "Opens in Level " + (lv - 1), 2, cost, false, "") { }
            }
        }
    }
}

// How your speed compares with the standard medic of your current level
@Composable
fun SpeedCard(player: PlayerData) {
    val lvl = player.cityLevel
    val d = player.speedVsTarget(lvl)
    val pct = Math.round(kotlin.math.abs(d) * 100.0).toInt()
    val label = if (pct == 0) "On target" else if (d > 0) "$pct% slower than target" else "$pct% faster than target"
    val col = if (pct == 0 || d < 0) Color(0xFF7CF29A) else if (d < 0.1) Color(0xFFFFB74D) else Color(0xFFFF6B6B)
    // The bar fills to the target line at 60% when you match it
    val fill = (0.6f / (1f + d.toFloat())).coerceIn(0.05f, 1f)
    WhiteCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Your speed", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkText, modifier = Modifier.weight(1f))
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = col)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(SoftFill, RoundedCornerShape(5.dp))
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(fill)
                    .height(10.dp)
                    .background(col, RoundedCornerShape(5.dp))
            )
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(0.6f))
                Box(
                    Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .background(InkText, RoundedCornerShape(2.dp))
                )
                Spacer(Modifier.weight(0.4f))
            }
        }
        Text(
            "The line is the Level $lvl target. Driving skill, Tires, Engine and Cab move you toward it.",
            fontSize = 11.sp, color = MuteText
        )
    }
}
