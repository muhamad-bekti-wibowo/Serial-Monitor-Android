package com.example.serialmonitor.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.serialmonitor.data.model.MacroCommand
import com.example.serialmonitor.ui.theme.SerialMonitorTheme
import org.junit.Rule
import org.junit.Test

class TerminalComponentsTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun macroBar_displaysDefaultMacros() {
        composeTestRule.setContent {
            SerialMonitorTheme {
                MacroBar(
                    macros = MacroCommand.DEFAULT_MACROS,
                    enabled = true,
                    onRunMacro = {},
                    onEditMacro = {},
                    onAddMacro = {},
                )
            }
        }
        composeTestRule.onNodeWithText("AT").assertExists()
        composeTestRule.onNodeWithText("HELP").assertExists()
    }
}
