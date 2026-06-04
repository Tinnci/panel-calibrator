package com.driezy.panelcalibrator

enum class ProfileGroup {
    GroupA,
    GroupB,
    GroupC,
    GroupD,
    GroupE,
    Unsupported,
}

data class PanelProfile(
    val model: String,
    val group: ProfileGroup,
    val vectorSize: Int,
    val gridWidth: Int,
    val gridHeight: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val shortFirstWrite: Boolean,
) {
    val supported: Boolean
        get() = group != ProfileGroup.Unsupported && vectorSize > 0

    companion object {
        val supportedProfiles: List<PanelProfileSpec> = listOf(
            PanelProfileSpec(
                prefixes = listOf("SM-N950", "SC-01K", "SCV37"),
                group = ProfileGroup.GroupA,
                vectorSize = 546_008,
                gridWidth = 80,
                gridHeight = 80,
                screenWidth = 1440,
                screenHeight = 2960,
                shortFirstWritePrefixes = listOf("SM-N950F", "SM-N950N"),
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-G950", "SC-02J", "SCV36"),
                group = ProfileGroup.GroupA,
                vectorSize = 532_816,
                gridWidth = 120,
                gridHeight = 148,
                screenWidth = 1440,
                screenHeight = 2960,
                shortFirstWritePrefixes = listOf("SM-G950F", "SM-G950N"),
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-G955", "SC-03J", "SCV35"),
                group = ProfileGroup.GroupA,
                vectorSize = 532_816,
                gridWidth = 120,
                gridHeight = 148,
                screenWidth = 1440,
                screenHeight = 2960,
                shortFirstWritePrefixes = listOf("SM-G955F", "SM-G955N"),
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-G960", "SC-02K", "SCV38"),
                group = ProfileGroup.GroupB,
                vectorSize = 536_706,
                gridWidth = 120,
                gridHeight = 148,
                screenWidth = 1440,
                screenHeight = 2960,
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-G965", "SC-03K", "SCV39"),
                group = ProfileGroup.GroupB,
                vectorSize = 536_706,
                gridWidth = 120,
                gridHeight = 148,
                screenWidth = 1440,
                screenHeight = 2960,
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-N960", "SC-01L", "SCV40"),
                group = ProfileGroup.GroupB,
                vectorSize = 536_706,
                gridWidth = 80,
                gridHeight = 80,
                screenWidth = 1440,
                screenHeight = 2960,
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-G970"),
                group = ProfileGroup.GroupC,
                vectorSize = 310_846,
                gridWidth = 120,
                gridHeight = 120,
                screenWidth = 1080,
                screenHeight = 2280,
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-G973", "SC-03L", "SCV41"),
                group = ProfileGroup.GroupD,
                vectorSize = 551_186,
                gridWidth = 160,
                gridHeight = 160,
                screenWidth = 1440,
                screenHeight = 3040,
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-G975", "SC-04L", "SC-05L", "SCV42"),
                group = ProfileGroup.GroupD,
                vectorSize = 551_186,
                gridWidth = 160,
                gridHeight = 160,
                screenWidth = 1440,
                screenHeight = 3040,
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-G977"),
                group = ProfileGroup.GroupD,
                vectorSize = 551_186,
                gridWidth = 160,
                gridHeight = 160,
                screenWidth = 1440,
                screenHeight = 3040,
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-A605"),
                group = ProfileGroup.GroupE,
                vectorSize = 302_686,
                gridWidth = 60,
                gridHeight = 60,
                screenWidth = 1080,
                screenHeight = 2220,
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-A750"),
                group = ProfileGroup.GroupE,
                vectorSize = 302_686,
                gridWidth = 60,
                gridHeight = 60,
                screenWidth = 1080,
                screenHeight = 2220,
            ),
            PanelProfileSpec(
                prefixes = listOf("SM-G885"),
                group = ProfileGroup.GroupE,
                vectorSize = 302_686,
                gridWidth = 60,
                gridHeight = 60,
                screenWidth = 1080,
                screenHeight = 2220,
            ),
        )

        fun forModel(model: String): PanelProfile {
            val normalized = model.trim().uppercase()
            val spec = supportedProfiles.firstOrNull { it.matches(normalized) }
            return spec?.toProfile(normalized) ?: PanelProfile(
                model = normalized.ifEmpty { "UNKNOWN" },
                group = ProfileGroup.Unsupported,
                vectorSize = -1,
                gridWidth = 0,
                gridHeight = 0,
                screenWidth = 0,
                screenHeight = 0,
                shortFirstWrite = false,
            )
        }
    }
}

data class PanelProfileSpec(
    val prefixes: List<String>,
    val group: ProfileGroup,
    val vectorSize: Int,
    val gridWidth: Int,
    val gridHeight: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val shortFirstWritePrefixes: List<String> = emptyList(),
) {
    fun matches(model: String): Boolean = prefixes.any { model.startsWith(it) }

    fun toProfile(model: String): PanelProfile {
        return PanelProfile(
            model = model,
            group = group,
            vectorSize = vectorSize,
            gridWidth = gridWidth,
            gridHeight = gridHeight,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            shortFirstWrite = shortFirstWritePrefixes.any { model.startsWith(it) },
        )
    }
}
