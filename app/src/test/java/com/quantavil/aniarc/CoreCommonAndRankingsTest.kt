package com.quantavil.aniarc

import app.cash.turbine.test
import com.quantavil.aniarc.core.common.DateFormatters
import com.quantavil.aniarc.core.common.formatCompactCount
import com.quantavil.aniarc.core.common.isSafeGithubReleaseUrl
import com.quantavil.aniarc.core.common.isSafeHttpUrl
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.feature.explore.RankingCategories
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoreCommonAndRankingsTest {

    @Test
    fun formatCompactCount_formatsThresholdsCorrectly() {
        assertEquals("0", formatCompactCount(0))
        assertEquals("842", formatCompactCount(842))
        assertEquals("1.0K", formatCompactCount(1_000))
        assertEquals("45.3K", formatCompactCount(45_321))
        assertEquals("1.2M", formatCompactCount(1_234_567))
    }

    @Test
    fun strictIsoDate_rejectsInvalidDates() {
        val valid = LocalDate.parse("2026-12-30", DateFormatters.STRICT_ISO_DATE)
        assertEquals(2026, valid.year)
        val invalid = runCatching {
            LocalDate.parse("2026-02-30", DateFormatters.STRICT_ISO_DATE)
        }
        assertTrue(invalid.isFailure)
    }

    @Test
    fun rankingCategories_includesOnaForAnimeAndLightNovelsForManga() {
        val animeIds = RankingCategories.rankingIdsFor(MediaType.ANIME)
        val mangaIds = RankingCategories.rankingIdsFor(MediaType.MANGA)

        assertTrue(RankingCategories.RANKING_ONA in animeIds)
        assertEquals(10, animeIds.size)
        assertTrue(RankingCategories.RANKING_LIGHTNOVELS in mangaIds)
        assertEquals(10, mangaIds.size)
    }

    @Test
    fun resolvedHomeSectionOrder_appendsMissingAndDeduplicates() {
        val prefs = AppPreferences(
            homeSectionOrder = listOf(
                HomeSection.NEWS.name,
                HomeSection.NEWS.name,
                "UNKNOWN_LEGACY_SECTION",
                HomeSection.HERO.name,
            ),
        )
        val resolved = prefs.resolvedHomeSectionOrder()
        assertEquals(HomeSection.NEWS, resolved[0])
        assertEquals(HomeSection.HERO, resolved[1])
        assertTrue(HomeSection.SUGGESTED_ANIME in resolved)
        assertEquals(HomeSection.entries.size, resolved.size)
        assertEquals(resolved.size, resolved.distinct().size)
    }

    @Test
    fun runCatchingNonCancel_wrapsExceptionAndRethrowsCancellation() = runTest {
        val ok = runCatchingNonCancel { 42 }
        assertEquals(42, ok.getOrNull())

        val failed = runCatchingNonCancel<Int> { error("boom") }
        assertTrue(failed.isFailure)
        assertEquals("boom", failed.exceptionOrNull()?.message)

        var caughtCancel = false
        try {
            runCatchingNonCancel { throw CancellationException("stop") }
        } catch (_: CancellationException) {
            caughtCancel = true
        }
        assertTrue(caughtCancel)
    }

    @Test
    fun turbine_verifiesSectionOrderUpdates() = runTest {
        val orderFlow = MutableStateFlow(AppPreferences().resolvedHomeSectionOrder())
        orderFlow.test {
            val initial = awaitItem()
            assertEquals(HomeSection.HERO, initial.first())
            assertFalse(initial.isEmpty())
            assertNull(initial.firstOrNull { it.name == "MISSING" })

            val moved = listOf(HomeSection.NEWS) + initial.filterNot { it == HomeSection.NEWS }
            orderFlow.value = moved
            assertEquals(HomeSection.NEWS, awaitItem().first())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun externalLinks_validatesHttpAndGithubReleaseUrls() {
        assertTrue(isSafeHttpUrl("https://myanimelist.net/anime/52991"))
        assertFalse(isSafeHttpUrl("http://example.com/path"))
        assertFalse(isSafeHttpUrl("https://user:pass@example.com/path"))
        assertFalse(isSafeHttpUrl("https://example.com:8443/path"))
        assertFalse(isSafeHttpUrl(""))
        assertFalse(isSafeHttpUrl("   "))
        assertFalse(isSafeHttpUrl("intent://evil/#Intent;end"))
        assertFalse(isSafeHttpUrl("file:///etc/passwd"))
        assertFalse(isSafeHttpUrl("javascript:alert(1)"))
        assertFalse(isSafeHttpUrl("tel:+1234567890"))
        assertFalse(isSafeHttpUrl("https://"))

        assertTrue(isSafeGithubReleaseUrl("https://github.com/quantavil/AniArc/releases/latest"))
        assertTrue(isSafeGithubReleaseUrl("https://github.com/quantavil/AniArc/releases/download/v1.1.1/AniArc.apk"))
        assertFalse(isSafeGithubReleaseUrl("https://objects.githubusercontent.com/file"))
        assertFalse(isSafeGithubReleaseUrl("https://github.com/other/AniArc/releases/latest"))
        assertFalse(isSafeGithubReleaseUrl("https://github.com/quantavil/AniArc/releases-evil/asset"))
        assertFalse(isSafeGithubReleaseUrl("http://github.com/quantavil/AniArc/releases/latest"))
        assertFalse(isSafeGithubReleaseUrl("https://github.com.evil.example/app.apk"))
        assertFalse(isSafeGithubReleaseUrl("https://evil.example/app.apk"))
    }
}
