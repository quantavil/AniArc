package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.capabilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerModelsTest {

    @Test
    fun trackerProviderFromId_parsesKnownValuesAndRejectsUnknown() {
        assertEquals(TrackerProvider.MAL, TrackerProvider.fromId("mal"))
        assertEquals(TrackerProvider.MAL, TrackerProvider.fromId(" MAL "))
        assertEquals(TrackerProvider.ANILIST, TrackerProvider.fromId("anilist"))
        assertEquals(TrackerProvider.ANILIST, TrackerProvider.fromId("AniList"))
        assertNull(TrackerProvider.fromId(null))
        assertNull(TrackerProvider.fromId(""))
        assertNull(TrackerProvider.fromId("   "))
        assertNull(TrackerProvider.fromId("kitsu"))
    }

    @Test
    fun mediaKey_separatesMalAndAniListNamespaces() {
        val malKey = MediaKey.forMal(5114)
        val anilistKey = MediaKey.forAniList(5114)

        assertEquals("mal:5114", malKey.value)
        assertEquals("mal", malKey.providerPrefix)
        assertEquals(5114, malKey.rawId)
        assertEquals(5114, malKey.malIdOrNull())
        assertNull(malKey.anilistIdOrNull())

        assertEquals("al:5114", anilistKey.value)
        assertEquals("al", anilistKey.providerPrefix)
        assertEquals(5114, anilistKey.rawId)
        assertEquals(5114, anilistKey.anilistIdOrNull())
        assertNull(anilistKey.malIdOrNull())

        assertTrue(malKey != anilistKey)
    }

    @Test
    fun mediaKey_forIds_prefersMalOverAniList() {
        assertEquals(MediaKey("mal:100"), MediaKey.forIds(malId = 100, anilistId = 200))
        assertEquals(MediaKey("al:200"), MediaKey.forIds(malId = null, anilistId = 200))
        assertEquals(MediaKey("al:200"), MediaKey.forIds(malId = 0, anilistId = 200))
    }

    @Test(expected = IllegalArgumentException::class)
    fun mediaKey_forMal_rejectsNonPositiveId() {
        MediaKey.forMal(0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mediaKey_forAniList_rejectsNegativeId() {
        MediaKey.forAniList(-5)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mediaKey_forIds_rejectsMissingIds() {
        MediaKey.forIds(malId = null, anilistId = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mediaKey_rejectsBlankValue() {
        MediaKey("   ")
    }

    @Test
    fun mediaKey_handlesMalformedValuesSafely() {
        val noColon = MediaKey("5114")
        assertNull(noColon.providerPrefix)
        assertNull(noColon.rawId)
        assertNull(noColon.malIdOrNull())
        assertNull(noColon.anilistIdOrNull())

        val emptyPrefix = MediaKey(":42")
        assertNull(emptyPrefix.providerPrefix)
        assertNull(emptyPrefix.rawId)

        val nonNumeric = MediaKey("mal:abc")
        assertEquals("mal", nonNumeric.providerPrefix)
        assertNull(nonNumeric.rawId)
        assertNull(nonNumeric.malIdOrNull())

        val zeroId = MediaKey("al:0")
        assertEquals("al", zeroId.providerPrefix)
        assertNull(zeroId.rawId)
        assertNull(zeroId.anilistIdOrNull())

        val otherPrefix = MediaKey("kitsu:99")
        assertEquals("kitsu", otherPrefix.providerPrefix)
        assertEquals(99, otherPrefix.rawId)
        assertNull(otherPrefix.malIdOrNull())
        assertNull(otherPrefix.anilistIdOrNull())
    }

    @Test
    fun externalIds_helpersAndPrimaryKey() {
        val both = ExternalIds(malId = 1, anilistId = 2)
        assertTrue(both.hasMalId())
        assertTrue(both.hasAniListId())
        assertEquals(MediaKey("mal:1"), both.primaryKey())

        val anilistOnly = ExternalIds(malId = null, anilistId = 20)
        assertFalse(anilistOnly.hasMalId())
        assertTrue(anilistOnly.hasAniListId())
        assertEquals(MediaKey("al:20"), anilistOnly.primaryKey())

        val empty = ExternalIds(malId = 0, anilistId = -1)
        assertFalse(empty.hasMalId())
        assertFalse(empty.hasAniListId())
    }

    @Test
    fun scoreFormat_formatsAllFiveFormatsAndEmptyScores() {
        ScoreFormat.entries.forEach { format ->
            assertEquals("", format.formatScore100(null))
            assertEquals("", format.formatScore100(0f))
            assertEquals("", format.formatScore100(-10f))
        }

        assertEquals("85", ScoreFormat.POINT_100.formatScore100(85f))
        assertEquals("100", ScoreFormat.POINT_100.formatScore100(120f))
        assertEquals("1", ScoreFormat.POINT_100.formatScore100(0.4f))

        assertEquals("8.5", ScoreFormat.POINT_10_DECIMAL.formatScore100(85f))
        assertEquals("9.0", ScoreFormat.POINT_10_DECIMAL.formatScore100(90f))
        assertEquals("10.0", ScoreFormat.POINT_10_DECIMAL.formatScore100(110f))
        assertEquals("0.1", ScoreFormat.POINT_10_DECIMAL.formatScore100(0.5f))

        assertEquals("9", ScoreFormat.POINT_10.formatScore100(85f))
        assertEquals("7", ScoreFormat.POINT_10.formatScore100(70f))
        assertEquals("1", ScoreFormat.POINT_10.formatScore100(1f))

        assertEquals("4", ScoreFormat.POINT_5.formatScore100(85f))
        assertEquals("5", ScoreFormat.POINT_5.formatScore100(95f))
        assertEquals("1", ScoreFormat.POINT_5.formatScore100(10f))

        assertEquals(":)", ScoreFormat.POINT_3.formatScore100(75f))
        assertEquals(":)", ScoreFormat.POINT_3.formatScore100(95f))
        assertEquals(":|", ScoreFormat.POINT_3.formatScore100(74f))
        assertEquals(":|", ScoreFormat.POINT_3.formatScore100(35f))
        assertEquals(":(", ScoreFormat.POINT_3.formatScore100(34f))
        assertEquals(":(", ScoreFormat.POINT_3.formatScore100(10f))
    }

    @Test
    fun scoreFormat_malInt10Conversions() {
        assertEquals(0, ScoreFormat.toMalInt10(null))
        assertEquals(0, ScoreFormat.toMalInt10(0f))
        assertEquals(0, ScoreFormat.toMalInt10(-5f))
        assertEquals(1, ScoreFormat.toMalInt10(1f))
        assertEquals(8, ScoreFormat.toMalInt10(84f))
        assertEquals(9, ScoreFormat.toMalInt10(85f))
        assertEquals(10, ScoreFormat.toMalInt10(120f))

        assertNull(ScoreFormat.fromMalInt10(0))
        assertNull(ScoreFormat.fromMalInt10(-3))
        assertEquals(10f, ScoreFormat.fromMalInt10(1))
        assertEquals(80f, ScoreFormat.fromMalInt10(8))
        assertEquals(100f, ScoreFormat.fromMalInt10(10))
        assertEquals(100f, ScoreFormat.fromMalInt10(15))
    }

    @Test
    fun trackerCapabilities_matchProviderFeatures() {
        val mal = TrackerProvider.MAL.capabilities
        assertTrue(mal.supportsAnime)
        assertTrue(mal.supportsManga)
        assertTrue(mal.supportsSuggestions)
        assertFalse(mal.supportsRepeatingStatus)
        assertFalse(mal.supportsPrivateEntries)
        assertTrue(mal.supportsRefreshToken)
        assertFalse(mal.supportsPublicCatalogWithoutAuth)
        assertFalse(mal.usesRemoteEntryIdForDelete)

        val anilist = TrackerProvider.ANILIST.capabilities
        assertTrue(anilist.supportsAnime)
        assertTrue(anilist.supportsManga)
        assertFalse(anilist.supportsSuggestions)
        assertTrue(anilist.supportsRepeatingStatus)
        assertTrue(anilist.supportsPrivateEntries)
        assertFalse(anilist.supportsRefreshToken)
        assertTrue(anilist.supportsPublicCatalogWithoutAuth)
        assertTrue(anilist.usesRemoteEntryIdForDelete)
    }
}
