package com.example.inputmapper.mapping.runtime

import com.example.inputmapper.domain.model.MappedInputEvent
import com.example.inputmapper.mapping.zones.KeyActionMode
import com.example.inputmapper.mapping.zones.KeymapDocument
import com.example.inputmapper.mapping.zones.MappingZone
import com.example.inputmapper.mapping.zones.NormRect
import com.example.inputmapper.mapping.zones.ZoneType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MappingRuntimeEngineTest {
    private fun key(down: Boolean) = MappedInputEvent.Key(29, 0, down, 0, 1, 100L)
    private fun document(mode: KeyActionMode = KeyActionMode.TAP) = KeymapDocument(
        zones = listOf(MappingZone(keyCodes = listOf(29), rect = NormRect(0.4f, 0.4f, 0.2f, 0.2f), actionMode = mode))
    )

    @Test fun keyDownMapsToZoneCenter() {
        val actions = MappingRuntimeEngine().process(key(true), document(), 1000, 2000)
        assertEquals(listOf(MappingRuntimeEngine.Action.Tap(500, 1000)), actions)
    }

    @Test fun repeatedKeyDownIsIgnoredUntilKeyUp() {
        val engine = MappingRuntimeEngine()
        assertEquals(1, engine.process(key(true), document(), 100, 100).size)
        assertTrue(engine.process(key(true), document(), 100, 100).isEmpty())
        engine.process(key(false), document(), 100, 100)
        assertEquals(1, engine.process(key(true), document(), 100, 100).size)
    }

    @Test fun disabledZoneDoesNotMap() {
        val doc = document().copy(zones = document().zones.map { it.copy(enabled = false) })
        assertTrue(MappingRuntimeEngine().process(key(true), doc, 100, 100).isEmpty())
    }

    @Test fun holdProducesTouchDownAndKeyUpProducesTouchUp() {
        val engine = MappingRuntimeEngine()
        val doc = document(KeyActionMode.HOLD)
        assertEquals(listOf(MappingRuntimeEngine.Action.TouchDown(50, 50)), engine.process(key(true), doc, 100, 100))
        assertEquals(listOf(MappingRuntimeEngine.Action.CancelScheduled(doc.zones.first().id), MappingRuntimeEngine.Action.TouchUp(50, 50)), engine.process(key(false), doc, 100, 100))
    }

    @Test fun togglePersistsAfterPhysicalKeyUpAndSecondPressReleases() {
        val engine = MappingRuntimeEngine()
        val doc = document(KeyActionMode.TOGGLE)
        assertEquals(listOf(MappingRuntimeEngine.Action.TouchDown(50, 50)), engine.process(key(true), doc, 100, 100))
        engine.process(key(false), doc, 100, 100)
        assertEquals(listOf(MappingRuntimeEngine.Action.TouchUp(50, 50)), engine.process(key(true), doc, 100, 100))
        assertEquals(listOf(MappingRuntimeEngine.Action.CancelScheduled(doc.zones.first().id)), engine.process(key(false), doc, 100, 100))
    }

    @Test fun longPressAndRepeatEmitScheduledActions() {
        val longPress = document(KeyActionMode.LONG_PRESS)
        val repeat = document(KeyActionMode.REPEAT)
        assertTrue(MappingRuntimeEngine().process(key(true), longPress, 100, 100).single() is MappingRuntimeEngine.Action.LongPressStart)
        assertTrue(MappingRuntimeEngine().process(key(true), repeat, 100, 100).single() is MappingRuntimeEngine.Action.RepeatStart)
    }

    @Test fun multipleZonesBoundToOneKeyAreAllDispatched() {
        val first = MappingZone(id = "a", keyCodes = listOf(29), rect = NormRect(0f, 0f, .2f, .2f), actionMode = KeyActionMode.TAP)
        val second = MappingZone(id = "b", keyCodes = listOf(29), rect = NormRect(.5f, .5f, .2f, .2f), actionMode = KeyActionMode.TAP)
        assertEquals(2, MappingRuntimeEngine().process(key(true), KeymapDocument(zones = listOf(first, second)), 100, 100).size)
    }

    @Test fun macroZoneEmitsRunMacroForBoundKey() {
        val zone = MappingZone(
            id = "macro-zone", type = ZoneType.MACRO, macroId = "42",
            keyCodes = listOf(29), rect = NormRect(.2f, .3f, .2f, .2f)
        )
        assertEquals(
            listOf(MappingRuntimeEngine.Action.RunMacro("macro-zone", "42")),
            MappingRuntimeEngine().process(key(true), KeymapDocument(zones = listOf(zone)), 100, 100)
        )
    }

    @Test fun macroZoneWithoutAssignmentDoesNothing() {
        val zone = MappingZone(id = "macro-zone", type = ZoneType.MACRO, keyCodes = listOf(29))
        assertTrue(MappingRuntimeEngine().process(key(true), KeymapDocument(zones = listOf(zone)), 100, 100).isEmpty())
    }

    @Test fun mouseButtonHoldMapsAndReleases() {
        val zone = MappingZone(id = "mouse-fire", mouseButtons = listOf(1), rect = NormRect(.2f, .2f, .2f, .2f), actionMode = KeyActionMode.HOLD)
        val engine = MappingRuntimeEngine()
        val doc = KeymapDocument(zones = listOf(zone))
        assertEquals(listOf(MappingRuntimeEngine.Action.TouchDown(30, 30)), engine.process(MappedInputEvent.MouseButton(1, true, 2, 10L), doc, 100, 100))
        assertEquals(listOf(MappingRuntimeEngine.Action.CancelScheduled("mouse-fire"), MappingRuntimeEngine.Action.TouchUp(30, 30)), engine.process(MappedInputEvent.MouseButton(1, false, 2, 20L), doc, 100, 100))
    }

    @Test fun scrollZoneConvertsWheelToBoundedSwipe() {
        val zone = MappingZone(id = "wheel", type = ZoneType.SCROLL, rect = NormRect(0f, 0f, 1f, 1f))
        val actions = MappingRuntimeEngine().process(MappedInputEvent.MouseScroll(1f, 0f, 2, 10L), KeymapDocument(zones = listOf(zone)), 100, 100)
        assertEquals(listOf(MappingRuntimeEngine.Action.Swipe(49, 49, 49, 29)), actions)
    }

    @Test fun analogStickMovesPointerAndReleasesAtCenter() {
        val zone = MappingZone(id = "stick", type = ZoneType.ANALOG, rect = NormRect(0f, 0f, .4f, .4f), deadZone = .1f)
        val engine = MappingRuntimeEngine()
        val doc = KeymapDocument(zones = listOf(zone))
        assertEquals(listOf(MappingRuntimeEngine.Action.TouchDown(39, 19)), engine.process(MappedInputEvent.StickMove(1f, 0f, 3, 10L), doc, 100, 100))
        assertEquals(listOf(MappingRuntimeEngine.Action.TouchUp(39, 19)), engine.process(MappedInputEvent.StickMove(0f, 0f, 3, 20L), doc, 100, 100))
    }


    @Test fun sameKeyFromTwoDevicesIsTrackedIndependentlyAndReleasedOnce() {
        val engine = MappingRuntimeEngine()
        val zone = MappingZone(id = "shared", keyCodes = listOf(29), rect = NormRect(.2f, .2f, .2f, .2f), actionMode = KeyActionMode.HOLD)
        val doc = KeymapDocument(zones = listOf(zone))
        val firstDown = MappedInputEvent.Key(29, 0, true, 0, 1, 1L)
        val secondDown = MappedInputEvent.Key(29, 0, true, 0, 2, 2L)
        val firstUp = MappedInputEvent.Key(29, 0, false, 0, 1, 3L)
        val secondUp = MappedInputEvent.Key(29, 0, false, 0, 2, 4L)
        assertEquals(listOf(MappingRuntimeEngine.Action.TouchDown(30, 30)), engine.process(firstDown, doc, 100, 100))
        assertTrue(engine.process(secondDown, doc, 100, 100).isEmpty())
        assertTrue(engine.process(firstUp, doc, 100, 100).isEmpty())
        assertEquals(listOf(MappingRuntimeEngine.Action.CancelScheduled("shared"), MappingRuntimeEngine.Action.TouchUp(30, 30)), engine.process(secondUp, doc, 100, 100))
    }

    @Test fun modifierCombinationRequiresAllConfiguredMetaFlags() {
        // Ctrl+Alt+C requires both Ctrl and Alt in this fixture. A key-down without
        // the full modifier set must be released before retrying the same key.
        val requiredModifiers = 0x1000 or 0x0002 // META_CTRL_ON | META_ALT_ON
        val zone = MappingZone(
            id = "ctrl-alt-c",
            keyCodes = listOf(31),
            requiredMetaState = requiredModifiers,
            actionMode = KeyActionMode.TAP
        )
        val engine = MappingRuntimeEngine()
        val doc = KeymapDocument(zones = listOf(zone))

        assertTrue(
            engine.process(MappedInputEvent.Key(31, 0, true, 0x1000, 1, 1L), doc, 100, 100).isEmpty()
        )
        engine.process(MappedInputEvent.Key(31, 0, false, 0x1000, 1, 2L), doc, 100, 100)
        assertEquals(
            listOf(MappingRuntimeEngine.Action.Tap(46, 46)),
            engine.process(MappedInputEvent.Key(31, 0, true, requiredModifiers, 1, 3L), doc, 100, 100)
        )
    }

    @Test fun deviceRemovalReleasesItsHeldInputsWithoutAKeyUpEvent() {
        val engine = MappingRuntimeEngine()
        val zone = MappingZone(id = "held", keyCodes = listOf(29), rect = NormRect(.2f, .2f, .2f, .2f), actionMode = KeyActionMode.HOLD)
        val doc = KeymapDocument(zones = listOf(zone))
        assertEquals(listOf(MappingRuntimeEngine.Action.TouchDown(30, 30)), engine.process(MappedInputEvent.Key(29, 0, true, 0, 7, 1L), doc, 100, 100))
        assertEquals(listOf(MappingRuntimeEngine.Action.CancelScheduled("held"), MappingRuntimeEngine.Action.TouchUp(30, 30)), engine.process(MappedInputEvent.DeviceRemoved(7, 2L), doc, 100, 100))
    }

    @Test fun invalidScreenSizeProducesNoAction() {
        assertTrue(MappingRuntimeEngine().process(key(true), document(), 0, 100).isEmpty())
    }

    @Test fun mouseMovementMapsToLookZoneSwipe() {
        val look = MappingZone(
            id = "look", type = ZoneType.LOOK,
            rect = NormRect(0.5f, 0.25f, 0.4f, 0.5f)
        )
        val doc = KeymapDocument(zones = listOf(look), lookZoneId = "look")
        val event = MappedInputEvent.MouseMove(10f, -5f, 2, 200L)
        assertEquals(
            listOf(
                MappingRuntimeEngine.Action.TouchDown(700, 500),
                MappingRuntimeEngine.Action.TouchMove(710, 495)
            ),
            MappingRuntimeEngine().process(event, doc, 1000, 1000)
        )
    }

    @Test fun persistentLookTouchReusesPointerUntilReleased() {
        val look = MappingZone(id = "look", type = ZoneType.LOOK, rect = NormRect(0.5f, 0.25f, 0.4f, 0.5f))
        val engine = MappingRuntimeEngine()
        val doc = KeymapDocument(zones = listOf(look), lookZoneId = "look")
        assertEquals(
            listOf(MappingRuntimeEngine.Action.TouchDown(700, 500), MappingRuntimeEngine.Action.TouchMove(705, 502)),
            engine.process(MappedInputEvent.MouseMove(5f, 2f, 2, 1L), doc, 1000, 1000)
        )
        assertEquals(
            listOf(MappingRuntimeEngine.Action.TouchMove(715, 502)),
            engine.process(MappedInputEvent.MouseMove(10f, 0f, 2, 2L), doc, 1000, 1000)
        )
        assertEquals(listOf(MappingRuntimeEngine.Action.TouchUp(715, 502)), engine.releaseLookTouch())
        assertTrue(engine.releaseLookTouch().isEmpty())
    }

    @Test fun persistentLookTouchClampsInsideZone() {
        val look = MappingZone(id = "look", type = ZoneType.LOOK, rect = NormRect(0.5f, 0.25f, 0.4f, 0.5f))
        val engine = MappingRuntimeEngine()
        val doc = KeymapDocument(zones = listOf(look), lookZoneId = "look")
        engine.process(MappedInputEvent.MouseMove(1f, 1f, 2, 1L), doc, 1000, 1000)
        val actions = engine.process(MappedInputEvent.MouseMove(10_000f, -10_000f, 2, 2L), doc, 1000, 1000)
        assertEquals(listOf(MappingRuntimeEngine.Action.TouchMove(899, 250)), actions)
    }

    @Test fun mouseMovementDoesNothingWithoutEnabledLookZone() {
        val event = MappedInputEvent.MouseMove(10f, 5f, 2, 200L)
        val disabledLook = MappingZone(type = ZoneType.LOOK, enabled = false)
        assertTrue(
            MappingRuntimeEngine().process(event, KeymapDocument(zones = listOf(disabledLook)), 1000, 1000).isEmpty()
        )
    }
}

