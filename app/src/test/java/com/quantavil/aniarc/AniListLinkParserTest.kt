package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.network.anilist.AniListLinkTarget
import com.quantavil.aniarc.core.network.anilist.parseAniListLinkTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class AniListLinkParserTest {

    @Test
    fun parsesAllEntityKinds() {
        assertEquals(
            AniListLinkTarget.Anime(anilistId = 21, mediaKey = MediaKey.forAniList(21)),
            parseAniListLinkTarget("https://anilist.co/anime/21"),
        )
        assertEquals(
            AniListLinkTarget.Manga(anilistId = 30013, mediaKey = MediaKey.forAniList(30013)),
            parseAniListLinkTarget("https://anilist.co/manga/30013"),
        )
        assertEquals(
            AniListLinkTarget.Character(anilistId = 40),
            parseAniListLinkTarget("https://anilist.co/character/40"),
        )
        assertEquals(
            AniListLinkTarget.Staff(anilistId = 95001),
            parseAniListLinkTarget("https://anilist.co/staff/95001"),
        )
        assertEquals(
            AniListLinkTarget.Studio(anilistId = 18),
            parseAniListLinkTarget("https://anilist.co/studio/18"),
        )
    }

    @Test
    fun supportsSlugsTrailingSlashesQueryStringsWwwAndHttp() {
        assertEquals(
            AniListLinkTarget.Anime(anilistId = 154587),
            parseAniListLinkTarget("https://anilist.co/anime/154587/Sousou-no-Frieren"),
        )
        assertEquals(
            AniListLinkTarget.Anime(anilistId = 154587),
            parseAniListLinkTarget("https://www.anilist.co/anime/154587/Sousou-no-Frieren/"),
        )
        assertEquals(
            AniListLinkTarget.Manga(anilistId = 105778),
            parseAniListLinkTarget("http://anilist.co/manga/105778/Chainsaw-Man?tab=overview"),
        )
        assertEquals(
            AniListLinkTarget.Character(anilistId = 176754),
            parseAniListLinkTarget("  http://www.anilist.co/character/176754/Frieren/#bio  "),
        )
        assertEquals(
            AniListLinkTarget.Staff(anilistId = 95185),
            parseAniListLinkTarget("HTTPS://ANILIST.CO/STAFF/95185/Keiichiro-Saito?ref=share"),
        )
        assertEquals(
            AniListLinkTarget.Studio(anilistId = 11),
            parseAniListLinkTarget("https://anilist.co/studio/11/MADHOUSE/"),
        )
    }

    @Test
    fun rejectsNonAniListHostsAndUnsupportedSchemes() {
        val urls = listOf(
            "https://myanimelist.net/anime/52991",
            "https://evil.com/anilist.co/anime/21",
            "https://notanilist.co/anime/21",
            "https://anilist.co.evil.com/anime/21",
            "ftp://anilist.co/anime/21",
        )
        urls.forEach { url ->
            assertEquals(AniListLinkTarget.External(url), parseAniListLinkTarget(url))
        }
    }

    @Test
    fun rejectsNonPositiveIdsAndUnknownPaths() {
        val urls = listOf(
            "https://anilist.co/anime/0",
            "https://anilist.co/anime/-5",
            "https://anilist.co/manga/0/Zero",
            "https://anilist.co/anime/99999999999999999999",
            "https://anilist.co/anime/21abc",
            "https://anilist.co/search/anime",
            "https://anilist.co/user/someuser",
            "https://anilist.co/home",
            "https://anilist.co/anime/",
        )
        urls.forEach { url ->
            assertEquals(AniListLinkTarget.External(url), parseAniListLinkTarget(url))
        }
    }
}
