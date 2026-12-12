package com.example.inputmapper.mapping.runtime

import com.example.inputmapper.domain.model.MappedInputEvent
import com.example.inputmapper.mapping.zones.KeyActionMode
import com.example.inputmapper.mapping.zones.KeymapDocument
import com.example.inputmapper.mapping.zones.MappingZone
import com.example.inputmapper.mapping.zones.ZoneType
import kotlin.math.roundToInt

/** Converts captured keyboard, mouse and joystick events into bounded screen actions. */
class MappingRuntimeEngine {
    sealed interface Action {
        data class Tap(val x: Int, val y: Int) : Action
        data class Swipe(val startX: Int, val startY: Int, val endX: Int, val endY: Int) : Action
        data class TouchDown(val x: Int, val y: Int) : Action
        data class TouchMove(val x: Int, val y: Int) : Action
        data class TouchUp(val x: Int, val y: Int) : Action
        data class LongPressStart(val zoneId: String, val x: Int, val y: Int) : Action
        data class RepeatStart(val zoneId: String, val x: Int, val y: Int) : Action
        data class CancelScheduled(val zoneId: String) : Action
        data class RunMacro(val zoneId: String, val macroId: String) : Action
    }

    private data class PhysicalInput(val deviceId: Int, val code: Int)
    private val pressedKeys = mutableSetOf<PhysicalInput>()
    private val zonesByPressedKey = mutableMapOf<PhysicalInput, List<MappingZone>>()
    private val pressedMouseButtons = mutableSetOf<PhysicalInput>()
    private val zonesByPressedMouseButton = mutableMapOf<PhysicalInput, List<MappingZone>>()
    private val toggledZones = mutableMapOf<String, Pair<Int, Int>>()
    private val heldZones = mutableMapOf<String, Pair<Int, Int>>()
    private val activeMomentaryZones = mutableSetOf<String>()
    private val activeAnalog = mutableMapOf<String, Pair<Int, Int>>()
    private var activeLookZoneId: String? = null
    private var lookX: Int? = null
    private var lookY: Int? = null

    @Synchronized
    fun process(event: MappedInputEvent, document: KeymapDocument, width: Int, height: Int): List<Action> {
        if (event is MappedInputEvent.DeviceRemoved) return releaseDevice(event.deviceId)
        if (width <= 0 || height <= 0) return emptyList()
        return when (event) {
            is MappedInputEvent.MouseMove -> processLookMove(event.dx, event.dy, document, width, height)
            is MappedInputEvent.Key -> processKey(event, document, width, height)
            is MappedInputEvent.MouseButton -> processMouseButton(event, document, width, height)
            is MappedInputEvent.MouseScroll -> processMouseScroll(event, document, width, height)
            is MappedInputEvent.StickMove -> processStickMove(event, document, width, height)
            is MappedInputEvent.DeviceRemoved -> releaseDevice(event.deviceId)
        }
    }

    private fun processKey(event: MappedInputEvent.Key, document: KeymapDocument, width: Int, height: Int): List<Action> {
        val physical = PhysicalInput(event.deviceId, event.keyCode)
        if (event.down) {
            if (!pressedKeys.add(physical)) return emptyList()
            val matches = document.zones.filter { candidate ->
                candidate.enabled && (candidate.type == ZoneType.KEY || candidate.type == ZoneType.MACRO) &&
                    event.keyCode in candidate.keyCodes &&
                    (event.metaState and candidate.requiredMetaState) == candidate.requiredMetaState
            }
            zonesByPressedKey[physical] = matches
            return activate(matches, width, height)
        }
        if (!pressedKeys.remove(physical)) return emptyList()
        return release(zonesByPressedKey.remove(physical).orEmpty())
    }

    private fun processMouseButton(event: MappedInputEvent.MouseButton, document: KeymapDocument, width: Int, height: Int): List<Action> {
        val physical = PhysicalInput(event.deviceId, event.button)
        if (event.down) {
            if (!pressedMouseButtons.add(physical)) return emptyList()
            val matches = document.zones.filter { it.enabled && it.type == ZoneType.KEY && event.button in it.mouseButtons }
            zonesByPressedMouseButton[physical] = matches
            return activate(matches, width, height)
        }
        if (!pressedMouseButtons.remove(physical)) return emptyList()
        return release(zonesByPressedMouseButton.remove(physical).orEmpty())
    }

    private fun activate(matches: List<MappingZone>, width: Int, height: Int): List<Action> {
        val actions = mutableListOf<Action>()
        matches.forEach { zone ->
            val point = zoneCenter(zone, width, height) ?: return@forEach
            val (x, y) = point
            if (zone.type == ZoneType.MACRO) {
                zone.macroId?.takeIf { it.isNotBlank() }?.let { actions += Action.RunMacro(zone.id, it) }
                return@forEach
            }
            when (zone.actionMode) {
                KeyActionMode.TAP -> actions += Action.Tap(x, y)
                KeyActionMode.DOUBLE_TAP -> { actions += Action.Tap(x, y); actions += Action.Tap(x, y) }
                KeyActionMode.HOLD -> {
                    if (activeMomentaryZones.add(zone.id)) { heldZones[zone.id] = point; actions += Action.TouchDown(x, y) }
                }
                KeyActionMode.TOGGLE -> {
                    if (toggledZones.remove(zone.id) != null) actions += Action.TouchUp(x, y)
                    else { toggledZones[zone.id] = point; actions += Action.TouchDown(x, y) }
                }
                KeyActionMode.LONG_PRESS -> if (activeMomentaryZones.add(zone.id)) actions += Action.LongPressStart(zone.id, x, y)
                KeyActionMode.REPEAT -> if (activeMomentaryZones.add(zone.id)) actions += Action.RepeatStart(zone.id, x, y)
            }
        }
        return actions
    }

    /** Release a zone only after every physical source holding it has been released. */
    private fun release(zones: List<MappingZone>): List<Action> {
        val stillPressed = (zonesByPressedKey.values.asSequence() + zonesByPressedMouseButton.values.asSequence())
            .flatten().mapTo(HashSet()) { it.id }
        val actions = mutableListOf<Action>()
        zones.distinctBy { it.id }.filterNot { it.id in stillPressed }.forEach { zone ->
            activeMomentaryZones.remove(zone.id)
            actions += Action.CancelScheduled(zone.id)
            heldZones.remove(zone.id)?.let { actions += Action.TouchUp(it.first, it.second) }
        }
        return actions
    }

    @Synchronized
    private fun releaseDevice(deviceId: Int): List<Action> {
        val affected = mutableListOf<MappingZone>()
        val keyIds = zonesByPressedKey.keys.filter { it.deviceId == deviceId }
        keyIds.forEach { key ->
            pressedKeys.remove(key)
            affected += zonesByPressedKey.remove(key).orEmpty()
        }
        val mouseIds = zonesByPressedMouseButton.keys.filter { it.deviceId == deviceId }
        mouseIds.forEach { button ->
            pressedMouseButtons.remove(button)
            affected += zonesByPressedMouseButton.remove(button).orEmpty()
        }
        return release(affected)
    }

    private fun processMouseScroll(event: MappedInputEvent.MouseScroll, document: KeymapDocument, width: Int, height: Int): List<Action> {
        if (!event.vScroll.isFinite() || !event.hScroll.isFinite()) return emptyList()
        val actions = mutableListOf<Action>()
        document.zones.filter { it.enabled && it.type == ZoneType.SCROLL }.forEach { zone ->
            val bounds = zoneBounds(zone, width, height) ?: return@forEach
            val cx = (bounds.left + bounds.right) / 2
            val cy = (bounds.top + bounds.bottom) / 2
            val dx = (event.hScroll * zone.sensitivityX * (bounds.right - bounds.left) * 0.2f).roundToInt()
            val dy = (-event.vScroll * zone.sensitivityY * (bounds.bottom - bounds.top) * 0.2f).roundToInt()
            if (dx != 0 || dy != 0) actions += Action.Swipe(
                cx, cy,
                (cx + dx).coerceIn(bounds.left, bounds.right),
                (cy + dy).coerceIn(bounds.top, bounds.bottom)
            )
        }
        return actions
    }

    private fun processStickMove(event: MappedInputEvent.StickMove, document: KeymapDocument, width: Int, height: Int): List<Action> {
        val actions = mutableListOf<Action>()
        document.zones.filter { it.enabled && it.type == ZoneType.ANALOG }.forEach { zone ->
            val vector = AnalogStickMath.calculate(event.x, event.y, zone.deadZone)
            val bounds = zoneBounds(zone, width, height) ?: return@forEach
            if (vector.magnitude <= 0f) {
                activeAnalog.remove(zone.id)?.let { actions += Action.TouchUp(it.first, it.second) }
                return@forEach
            }
            val cx = (bounds.left + bounds.right) / 2
            val cy = (bounds.top + bounds.bottom) / 2
            val maxX = ((bounds.right - bounds.left) / 2f * zone.sensitivityX.coerceIn(0.1f, 10f)).roundToInt()
            val maxY = ((bounds.bottom - bounds.top) / 2f * zone.sensitivityY.coerceIn(0.1f, 10f)).roundToInt()
            val point = (cx + vector.x * maxX).roundToInt().coerceIn(bounds.left, bounds.right) to
                (cy + vector.y * maxY).roundToInt().coerceIn(bounds.top, bounds.bottom)
            val previous = activeAnalog[zone.id]
            if (previous == null) {
                activeAnalog[zone.id] = point
                actions += Action.TouchDown(point.first, point.second)
            } else if (previous != point) {
                activeAnalog[zone.id] = point
                actions += Action.TouchMove(point.first, point.second)
            }
        }
        return actions
    }

    private fun processLookMove(dx: Float, dy: Float, document: KeymapDocument, width: Int, height: Int): List<Action> {
        if (!dx.isFinite() || !dy.isFinite() || (dx == 0f && dy == 0f)) return emptyList()
        val zone = document.zones.firstOrNull {
            it.enabled && (it.type == ZoneType.LOOK || it.type == ZoneType.FREE_LOOK) &&
                (document.lookZoneId == null || it.id == document.lookZoneId)
        } ?: return releaseLookTouch()
        val bounds = zoneBounds(zone, width, height) ?: return releaseLookTouch()
        val sx = (document.mouseSensitivityX * zone.sensitivityX).coerceIn(0.05f, 10f)
        val sy = (document.mouseSensitivityY * zone.sensitivityY).coerceIn(0.05f, 10f)
        val actions = mutableListOf<Action>()
        if (activeLookZoneId != zone.id || lookX == null || lookY == null) {
            actions += releaseLookTouch()
            val cx = (bounds.left + (bounds.right - bounds.left) / 2f).roundToInt().coerceIn(bounds.left, bounds.right)
            val cy = (bounds.top + (bounds.bottom - bounds.top) / 2f).roundToInt().coerceIn(bounds.top, bounds.bottom)
            activeLookZoneId = zone.id; lookX = cx; lookY = cy
            actions += Action.TouchDown(cx, cy)
        }
        val oldX = lookX ?: return actions
        val oldY = lookY ?: return actions
        val nx = (oldX + dx * sx).roundToInt().coerceIn(bounds.left, bounds.right)
        val ny = (oldY + dy * sy).roundToInt().coerceIn(bounds.top, bounds.bottom)
        if (nx != oldX || ny != oldY) { lookX = nx; lookY = ny; actions += Action.TouchMove(nx, ny) }
        return actions
    }

    @Synchronized fun releaseLookTouch(): List<Action> {
        val x = lookX; val y = lookY
        val hadTouch = activeLookZoneId != null && x != null && y != null
        activeLookZoneId = null; lookX = null; lookY = null
        return if (hadTouch) listOf(Action.TouchUp(x!!, y!!)) else emptyList()
    }

    @Synchronized fun reset(): List<Action> {
        val actions = mutableListOf<Action>()
        (zonesByPressedKey.values.flatten() + zonesByPressedMouseButton.values.flatten())
            .distinctBy { it.id }.forEach { actions += Action.CancelScheduled(it.id) }
        heldZones.values.forEach { actions += Action.TouchUp(it.first, it.second) }
        toggledZones.values.forEach { actions += Action.TouchUp(it.first, it.second) }
        activeAnalog.values.forEach { actions += Action.TouchUp(it.first, it.second) }
        pressedKeys.clear(); zonesByPressedKey.clear(); pressedMouseButtons.clear(); zonesByPressedMouseButton.clear()
        heldZones.clear(); activeMomentaryZones.clear(); toggledZones.clear(); activeAnalog.clear()
        actions += releaseLookTouch()
        return actions
    }

    private fun zoneCenter(zone: MappingZone, width: Int, height: Int): Pair<Int, Int>? {
        val x = (zone.rect.centerX() * width).roundToInt().coerceIn(0, width - 1)
        val y = (zone.rect.centerY() * height).roundToInt().coerceIn(0, height - 1)
        return x to y
    }

    private data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int)
    private fun zoneBounds(zone: MappingZone, width: Int, height: Int): Bounds? {
        val left = (zone.rect.x.coerceIn(0f, 1f) * width).roundToInt().coerceIn(0, width - 1)
        val top = (zone.rect.y.coerceIn(0f, 1f) * height).roundToInt().coerceIn(0, height - 1)
        val right = (((zone.rect.x + zone.rect.w).coerceIn(0f, 1f) * width).roundToInt() - 1).coerceIn(left, width - 1)
        val bottom = (((zone.rect.y + zone.rect.h).coerceIn(0f, 1f) * height).roundToInt() - 1).coerceIn(top, height - 1)
        return Bounds(left, top, right, bottom)
    }
}
