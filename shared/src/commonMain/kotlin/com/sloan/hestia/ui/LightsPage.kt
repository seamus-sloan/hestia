package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sloan.hestia.gear.Entity
import com.sloan.hestia.gear.Lights
import com.sloan.hestia.gear.Scene
import com.sloan.hestia.gear.ServiceCall
import com.sloan.hestia.gear.activateScene
import com.sloan.hestia.gear.setBrightness
import com.sloan.hestia.gear.setLight
import kotlin.math.roundToInt

private val WellShape = RoundedCornerShape(30.dp)

/** One row for each of a room's [lights]: a slim slider on the left and its scenes, large, on the right. */
@Composable
internal fun LightsPage(lights: List<Lights>, entities: Map<String, Entity>, turnDial: (ServiceCall) -> Unit, press: (ServiceCall) -> Unit) {
    val space = LocalSpace.current
    val groups = lights.map { it to it.scenesIn(entities.keys) }
    val (only, itsScenes) = groups.singleOrNull() ?: (null to emptyList())
    if (only != null && itsScenes.isEmpty()) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            Brightness(only, entities, turnDial, press, Modifier.widthIn(max = 560.dp).fillMaxWidth().height(200.dp).clip(WellShape).background(Hearth.Well).padding(28.dp))
        }
    } else if (only != null && space != Space.Roomy) {
        Column(Modifier.fillMaxSize().clip(WellShape).background(Hearth.Well).padding(14.dp), Arrangement.spacedBy(12.dp)) {
            BrightnessLine(only, entities, turnDial, press)
            if (space == Space.Upright) itsScenes.forEach { Scenes(only, listOf(it), entities, press, Modifier.weight(1f)) }
            else Scenes(only, itsScenes, entities, press, Modifier.weight(1f))
        }
    } else if (space == Space.Roomy) {
        Column(Modifier.fillMaxSize(), Arrangement.spacedBy(space.gap)) {
            groups.forEach { (lights, scenes) ->
                if (scenes.isEmpty()) BareLights(lights, entities, turnDial, press)
                else {
                    Row(Modifier.weight(1f).fillMaxWidth().clip(WellShape).background(Hearth.Well).padding(16.dp)) {
                        Brightness(lights, entities, turnDial, press, Modifier.width(300.dp).fillMaxHeight().padding(start = 12.dp, end = 28.dp))
                        Scenes(lights, scenes, entities, press, Modifier.fillMaxHeight())
                    }
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(space.gap)) {
            groups.forEach { (lights, scenes) ->
                if (scenes.isEmpty()) BareLights(lights, entities, turnDial, press)
                else {
                    Column(Modifier.fillMaxWidth().clip(WellShape).background(Hearth.Well).padding(14.dp), Arrangement.spacedBy(8.dp)) {
                        BrightnessLine(lights, entities, turnDial, press)
                        Scenes(lights, scenes, entities, press, Modifier.height(96.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun brightnessDial(lights: Lights, entities: Map<String, Entity>, turnDial: (ServiceCall) -> Unit) =
    rememberDialState(entities[lights.id].brightness(), max = 100) { turnDial(setBrightness(lights.id, it)) }

private fun level(percent: Int) = if (percent == 0) "Off" else "$percent%"

@Composable
private fun Brightness(lights: Lights, entities: Map<String, Entity>, turnDial: (ServiceCall) -> Unit, press: (ServiceCall) -> Unit, modifier: Modifier) {
    val dial = brightnessDial(lights, entities, turnDial)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Heading(lights.name, 32.sp, maxLines = 1)
                Detail(level(dial.shown), size = 19.sp)
            }
            PowerButton(lights, entities, press)
        }
        Spacer(Modifier.weight(1f))
        Slider("${lights.name} lights", dial, max = 100)
    }
}

@Composable
private fun BrightnessLine(lights: Lights, entities: Map<String, Entity>, turnDial: (ServiceCall) -> Unit, press: (ServiceCall) -> Unit) {
    val dial = brightnessDial(lights, entities, turnDial)
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(92.dp).padding(start = 6.dp)) {
            Heading(lights.name, 22.sp, maxLines = 1)
            Detail(level(dial.shown), size = 15.sp)
        }
        Slider("${lights.name} lights", dial, max = 100, Modifier.weight(1f))
        PowerButton(lights, entities, press)
    }
}

/** Lights with no scenes need only their slider. */
@Composable
private fun BareLights(lights: Lights, entities: Map<String, Entity>, turnDial: (ServiceCall) -> Unit, press: (ServiceCall) -> Unit) =
    Box(Modifier.fillMaxWidth().clip(WellShape).background(Hearth.Well).padding(horizontal = 14.dp, vertical = 12.dp)) {
        BrightnessLine(lights, entities, turnDial, press)
    }

@Composable
private fun PowerButton(lights: Lights, entities: Map<String, Entity>, press: (ServiceCall) -> Unit) {
    val on = entities[lights.id]?.state == "on"
    Pressable({ press(setLight(lights.id, !on)) }, Modifier.size(54.dp), lit = on, rest = Hearth.Raised) {
        Glyph(Icons.Power, if (on) "Turn off ${lights.name} lights" else "Turn on ${lights.name} lights")
    }
}

@Composable
private fun Scenes(lights: Lights, scenes: List<Scene>, entities: Map<String, Entity>, press: (ServiceCall) -> Unit, modifier: Modifier) {
    val current = lights.sceneOn(entities)
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        scenes.forEach { scene ->
            SceneButton(scene, entities[scene.entityId].percent(), scene == current, Modifier.weight(1f).fillMaxHeight()) {
                press(activateScene(scene.entityId))
            }
        }
    }
}

/** Glows from below about as brightly as the scene lights the room, when that is known. */
@Composable
private fun SceneButton(scene: Scene, brightness: Int?, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val roomy = LocalSpace.current == Space.Roomy
    val glow = Color(0xFFFF8A3E).copy(alpha = 0.12f + (brightness ?: 45) / 100f * 0.7f)
    val back = if (selected) Modifier.background(Hearth.Ember) else Modifier.background(Hearth.Raised).drawBehind {
        drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(size.width / 2, size.height * 1.1f), size.width * 0.75f))
    }
    Column(
        modifier
            .heightIn(min = 80.dp)
            .clip(RoundedCornerShape(24.dp))
            .then(back)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = if (roomy) 18.dp else 12.dp, vertical = 14.dp),
        Arrangement.Bottom,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (selected) Hearth.Ink else Hearth.Cream) {
            Label(scene.label, size = if (roomy) 22.sp else 15.sp, maxLines = 2)
            brightness?.let { Label("$it% bright", size = 14.sp) }
        }
    }
}

private fun Entity?.percent(): Int? = this?.number("brightness")?.let { (it / 255 * 100).roundToInt() }

internal fun Entity?.brightness(): Int = if (this?.state != "on") 0 else percent() ?: 0
