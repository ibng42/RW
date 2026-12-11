package com.example.inputmapper.domain.model

enum class AppSection(val label: String, val stageNotes: String) {
    HOME(
        label = "Home",
        stageNotes = "Stage 1 active: Room database, DataStore preferences, Foreground Service, and privilege checks."
    ),
    GAMES(
        label = "Games",
        stageNotes = "Planned in Stage 2: Installed game list, search, and per-game keymap binding."
    ),
    EDITOR(
        label = "Mapping Editor",
        stageNotes = "Planned in Stages 3-4: Visual layout editor for KeyZone, LookZone, AnalogZone, FreeLookZone, MacroZone, and PassthroughZone."
    ),
    KEYMAPS(
        label = "Keymaps",
        stageNotes = "Planned in Stage 5: Create, rename, duplicate, delete, import/export, and validate versioned JSON keymaps."
    ),
    MACROS(
        label = "Macros",
        stageNotes = "Planned in Stage 6: Sequential macro actions, intervals, profiles, and import/export."
    ),
    DEVICES(
        label = "Devices",
        stageNotes = "Planned in Stage 2: Physical keyboard, USB/Bluetooth mouse, wheel, and input device diagnostics."
    ),
    SETTINGS(
        label = "Settings",
        stageNotes = "Stage 1 active: Persistent settings backed by Jetpack DataStore."
    )
}

data class PrivilegeStatus(
    val suFound: Boolean,
    val shizukuAppInstalled: Boolean,
    val details: String
)
