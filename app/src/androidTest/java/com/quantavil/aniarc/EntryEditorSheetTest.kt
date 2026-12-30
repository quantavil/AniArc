package com.quantavil.aniarc

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.quantavil.aniarc.core.designsystem.theme.AniArcTheme
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.feature.detail.EntryEditorSheet
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EntryEditorSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun backgroundSyncUpdate_doesNotOverwriteUnsavedEdits() {
        val media = MediaItem(
            malId = 52991,
            mediaType = MediaType.ANIME,
            titleRomaji = "Sousou no Frieren",
            totalUnits = 28,
        )
        val entryState = mutableStateOf(
            UserEntry(
                malId = 52991,
                mediaType = MediaType.ANIME,
                status = ListStatus.CURRENT,
                progress = 10,
                score = 8,
                notes = "Original note",
                updatedAtEpochMs = 1_000L,
                syncState = SyncState.SYNCED,
                mutationVersion = 1L,
            ),
        )
        var savedEntry: UserEntry? = null

        composeRule.setContent {
            AniArcTheme {
                EntryEditorSheet(
                    media = media,
                    entry = entryState.value,
                    displayTitle = "Frieren",
                    onSave = { savedEntry = it },
                    onRequestDelete = {},
                    onDismiss = {},
                )
            }
        }

        // Wait for bottom sheet and replace notes with unsaved edits.
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Original note")
            .performScrollTo()
            .performTextReplacement("My unsaved draft note")

        // Simulate a background sync delivering an updated UserEntry for the same (malId, mediaType).
        composeRule.runOnIdle {
            entryState.value = entryState.value.copy(
                progress = 12,
                score = 7,
                notes = "Remote note from sync",
                updatedAtEpochMs = 2_000L,
                mutationVersion = 2L,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("My unsaved draft note").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_save_btn").performClick()

        composeRule.runOnIdle {
            assertEquals("My unsaved draft note", savedEntry?.notes)
            assertEquals(10, savedEntry?.progress)
            assertEquals(8, savedEntry?.score)
        }
    }
}
