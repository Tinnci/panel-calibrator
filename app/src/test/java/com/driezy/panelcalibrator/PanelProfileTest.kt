package com.driezy.panelcalibrator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelProfileTest {
    @Test
    fun g9650UsesGroupBProfile() {
        val profile = PanelProfile.forModel("SM-G9650")

        assertEquals(ProfileGroup.GroupB, profile.group)
        assertEquals(536_706, profile.vectorSize)
        assertEquals(120, profile.gridWidth)
        assertEquals(148, profile.gridHeight)
        assertEquals(1440, profile.screenWidth)
        assertEquals(2960, profile.screenHeight)
    }

    @Test
    fun eraseCommandUsesPanelPocWithKnownVectorSize() {
        val profile = PanelProfile.forModel("SM-G9650")

        assertEquals(
            "printf '%s' '7 0 536706' > /sys/class/lcd/panel/poc",
            PanelCommands.eraseVector(profile).command,
        )
    }

    @Test
    fun writeVectorCommandRejectsNonSdcardPaths() {
        val result = PanelCommands.writeVector("/data/local/tmp/poc.vec", PanelProfile.forModel("SM-G9650"))

        assertTrue(result is PreparedCommand.Rejected)
    }

    @Test
    fun backupCommandCapturesPanelSysfsAfcAndPocMetadataWithoutReadingPocDevice() {
        val command = PanelCommands.backupState()

        assertEquals(RiskLevel.ReadOnly, command.risk)
        assertTrue(command.command.contains("/sys/class/lcd/panel/poc*"))
        assertTrue(command.command.contains("/efs/afc"))
        assertTrue(command.command.contains("/dev/poc"))
        assertFalse(command.command.contains("cat \"/dev/poc\""))
        assertFalse(command.command.contains("dd if=/dev/poc"))
    }

    @Test
    fun allKnownPanelProfilesAreMapped() {
        val cases = listOf(
            ProfileCase("SM-N950F", ProfileGroup.GroupA, 546_008, 80, 80, 1440, 2960, true),
            ProfileCase("SC-01K", ProfileGroup.GroupA, 546_008, 80, 80, 1440, 2960, false),
            ProfileCase("SCV37", ProfileGroup.GroupA, 546_008, 80, 80, 1440, 2960, false),
            ProfileCase("SM-G950F", ProfileGroup.GroupA, 532_816, 120, 148, 1440, 2960, true),
            ProfileCase("SC-02J", ProfileGroup.GroupA, 532_816, 120, 148, 1440, 2960, false),
            ProfileCase("SCV36", ProfileGroup.GroupA, 532_816, 120, 148, 1440, 2960, false),
            ProfileCase("SM-G955N", ProfileGroup.GroupA, 532_816, 120, 148, 1440, 2960, true),
            ProfileCase("SC-03J", ProfileGroup.GroupA, 532_816, 120, 148, 1440, 2960, false),
            ProfileCase("SCV35", ProfileGroup.GroupA, 532_816, 120, 148, 1440, 2960, false),
            ProfileCase("SM-G9600", ProfileGroup.GroupB, 536_706, 120, 148, 1440, 2960, false),
            ProfileCase("SC-02K", ProfileGroup.GroupB, 536_706, 120, 148, 1440, 2960, false),
            ProfileCase("SCV38", ProfileGroup.GroupB, 536_706, 120, 148, 1440, 2960, false),
            ProfileCase("SM-G965W", ProfileGroup.GroupB, 536_706, 120, 148, 1440, 2960, false),
            ProfileCase("SC-03K", ProfileGroup.GroupB, 536_706, 120, 148, 1440, 2960, false),
            ProfileCase("SCV39", ProfileGroup.GroupB, 536_706, 120, 148, 1440, 2960, false),
            ProfileCase("SM-N960U", ProfileGroup.GroupB, 536_706, 80, 80, 1440, 2960, false),
            ProfileCase("SC-01L", ProfileGroup.GroupB, 536_706, 80, 80, 1440, 2960, false),
            ProfileCase("SCV40", ProfileGroup.GroupB, 536_706, 80, 80, 1440, 2960, false),
            ProfileCase("SM-G9700", ProfileGroup.GroupC, 310_846, 120, 120, 1080, 2280, false),
            ProfileCase("SM-G9730", ProfileGroup.GroupD, 551_186, 160, 160, 1440, 3040, false),
            ProfileCase("SC-03L", ProfileGroup.GroupD, 551_186, 160, 160, 1440, 3040, false),
            ProfileCase("SCV41", ProfileGroup.GroupD, 551_186, 160, 160, 1440, 3040, false),
            ProfileCase("SM-G9750", ProfileGroup.GroupD, 551_186, 160, 160, 1440, 3040, false),
            ProfileCase("SC-04L", ProfileGroup.GroupD, 551_186, 160, 160, 1440, 3040, false),
            ProfileCase("SC-05L", ProfileGroup.GroupD, 551_186, 160, 160, 1440, 3040, false),
            ProfileCase("SCV42", ProfileGroup.GroupD, 551_186, 160, 160, 1440, 3040, false),
            ProfileCase("SM-G977N", ProfileGroup.GroupD, 551_186, 160, 160, 1440, 3040, false),
            ProfileCase("SM-A6050", ProfileGroup.GroupE, 302_686, 60, 60, 1080, 2220, false),
            ProfileCase("SM-A750N", ProfileGroup.GroupE, 302_686, 60, 60, 1080, 2220, false),
            ProfileCase("SM-G8850", ProfileGroup.GroupE, 302_686, 60, 60, 1080, 2220, false),
        )

        cases.forEach { expected ->
            val profile = PanelProfile.forModel(expected.model)
            assertEquals(expected.model, expected.group, profile.group)
            assertEquals(expected.model, expected.vectorSize, profile.vectorSize)
            assertEquals(expected.model, expected.gridWidth, profile.gridWidth)
            assertEquals(expected.model, expected.gridHeight, profile.gridHeight)
            assertEquals(expected.model, expected.screenWidth, profile.screenWidth)
            assertEquals(expected.model, expected.screenHeight, profile.screenHeight)
            assertEquals(expected.model, expected.shortFirstWrite, profile.shortFirstWrite)
        }
    }

    @Test
    fun legacyShortFirstWriteProfilesPrimePocDeviceBeforeVectorWrite() {
        val command = PanelCommands.writeVector("/sdcard/poc.vec", PanelProfile.forModel("SM-G950F"))

        assertTrue(command.command.contains("printf '%s' '1' > /dev/poc"))
    }

    private data class ProfileCase(
        val model: String,
        val group: ProfileGroup,
        val vectorSize: Int,
        val gridWidth: Int,
        val gridHeight: Int,
        val screenWidth: Int,
        val screenHeight: Int,
        val shortFirstWrite: Boolean,
    )
}
