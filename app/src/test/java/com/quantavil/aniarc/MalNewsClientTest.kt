package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsBodyBlock
import com.quantavil.aniarc.core.network.mal.MalNewsClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MalNewsClientTest {
    private val fixedNowMs = Instant.parse("2026-12-30T06:00:00Z").toEpochMilli()

    private val sampleRss = """
        <?xml version="1.0" encoding="utf-8"?>
        <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
          <channel>
            <title>MyAnimeList.net News</title>
            <link>https://myanimelist.net/news</link>
            <description>Recent anime and manga news.</description>
            <item>
              <title>&amp;#039;Frieren: Beyond Journey&#039;s End&amp;#039; Season 2 Reveals &quot;New&quot; Visual</title>
              <description><![CDATA[Madhouse unveiled a teaser visual &amp; confirmed staff.&lt;br /&gt;Premieres &amp;#x27;next winter&amp;#x27;.]]></description>
              <media:thumbnail>https://cdn.myanimelist.net/s/common/uploaded_files/frieren.jpg</media:thumbnail>
              <link>https://myanimelist.net/news/71000001</link>
              <guid>https://myanimelist.net/news/71000001</guid>
              <pubDate>Wed, 30 Dec 2026 04:00:00 +0000</pubDate>
            </item>
            <item>
              <title>Original Sci-Fi Series Unveils Official Promo Trailer</title>
              <description>Watch the &lt;b&gt;first&lt;/b&gt; full preview featuring the opening song &amp;amp; cast.</description>
              <media:thumbnail url="https://cdn.myanimelist.net/s/common/uploaded_files/trailer.jpg" />
              <link>https://myanimelist.net/news/71000002</link>
              <guid>https://myanimelist.net/news/71000002</guid>
              <pubDate>Tue, 29 Dec 2026 05:00:00 +0000</pubDate>
            </item>
            <item>
              <title>Award-Winning Mystery Manga Announces TV Anime Adaptation</title>
              <description>Serialization continues with volume 12 &lt; 15 planned.</description>
              <link>https://myanimelist.net/news/71000003</link>
              <guid>https://myanimelist.net/news/71000003</guid>
              <pubDate>Sun, 20 Dec 2026 12:00:00 +0000</pubDate>
            </item>
            <item>
              <title>Theatrical Movie Sets Cinema Date</title>
              <description>Domestic release confirmed for spring.</description>
              <link>https://myanimelist.net/news/71000004</link>
              <pubDate>Wed, 30 Dec 2026 05:45:00 +0000</pubDate>
            </item>
          </channel>
        </rss>
    """.trimIndent()

    @Test
    fun fetchNews_parsesEntitiesThumbnailsCategoriesAndRelativeTimes() = runTest {
        var requests = 0
        val engine = MockEngine { request ->
            requests += 1
            assertEquals("https://myanimelist.net/rss/news.xml", request.url.toString())
            respond(
                content = sampleRss,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Xml.toString()),
            )
        }

        val client = MalNewsClient(
            httpClient = HttpClient(engine),
            feedUrl = MalNewsClient.DEFAULT_FEED_URL,
            clockMs = { fixedNowMs },
        )

        val result = client.fetchNews(limit = 10)
        assertTrue(result.isSuccess)
        val articles = result.getOrThrow()
        assertEquals(4, articles.size)
        assertEquals(1, requests)

        val first = articles[0]
        assertEquals("https://myanimelist.net/news/71000001", first.id)
        assertEquals("'Frieren: Beyond Journey's End' Season 2 Reveals \"New\" Visual", first.title)
        assertEquals("Madhouse unveiled a teaser visual & confirmed staff. Premieres 'next winter'.", first.summary)
        assertEquals("https://cdn.myanimelist.net/s/common/uploaded_files/frieren.jpg", first.imageUrl)
        assertEquals("2h ago", first.publishedAt)
        assertEquals("Sequel", first.category)
        assertEquals("MyAnimeList", first.source)

        val second = articles[1]
        assertEquals("Watch the first full preview featuring the opening song & cast.", second.summary)
        assertEquals("https://cdn.myanimelist.net/s/common/uploaded_files/trailer.jpg", second.imageUrl)
        assertEquals("1d ago", second.publishedAt)
        assertEquals("Trailer", second.category)

        val third = articles[2]
        assertEquals("Serialization continues with volume 12 < 15 planned.", third.summary)
        assertNull(third.imageUrl)
        assertEquals("Dec 20", third.publishedAt)
        assertEquals("Manga", third.category)

        val fourth = articles[3]
        assertEquals("15m ago", fourth.publishedAt)
        assertEquals("Movie", fourth.category)
    }

    @Test
    fun fetchNews_cachesResultsFor15MinutesAndRespectsLimit() = runTest {
        var nowMs = fixedNowMs
        var requests = 0
        val engine = MockEngine {
            requests += 1
            respond(
                content = sampleRss,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Xml.toString()),
            )
        }

        val client = MalNewsClient(
            httpClient = HttpClient(engine),
            feedUrl = MalNewsClient.DEFAULT_FEED_URL,
            clockMs = { nowMs },
        )

        val first = client.fetchNews(limit = 2).getOrThrow()
        assertEquals(2, first.size)
        assertEquals(1, requests)

        // Within 15-minute window: served from cache even with larger limit.
        nowMs += 10L * 60L * 1_000L
        val cached = client.fetchNews(limit = 15).getOrThrow()
        assertEquals(4, cached.size)
        assertEquals(1, requests)

        // After 15-minute TTL expires: refetches.
        nowMs += 6L * 60L * 1_000L
        val refreshed = client.fetchNews(limit = 15).getOrThrow()
        assertEquals(4, refreshed.size)
        assertEquals(2, requests)
    }

    @Test
    fun inferCategory_classifiesCommonKeywords() {
        assertEquals("Trailer", MalNewsClient.inferCategory("New PV Dropped for Upcoming Arc"))
        assertEquals("Movie", MalNewsClient.inferCategory("Feature Film Opens in July"))
        assertEquals("Sequel", MalNewsClient.inferCategory("Hit Comedy Announces 2nd Season"))
        assertEquals("Manga", MalNewsClient.inferCategory("Fantasy Light Novel Ends Next Month"))
        assertEquals("Anime", MalNewsClient.inferCategory("Original TV Anime Reveals Main Cast"))
        assertEquals("News", MalNewsClient.inferCategory("Winter Merch Collaboration Announced"))
    }

    @Test
    fun fetchArticleDetail_parsesMetadataParagraphsLinksMediaAndCaches() = runTest {
        var nowMs = fixedNowMs
        var requests = 0
        val articleHtml = """
            <html>
              <head><title>MAL News</title></head>
              <body>
                <div class="news-container pt8 pb12">
                  <h1 class="title">Frieren Season 2 Unveils New Trailer</h1>
                  <div class="information">
                    by <a href="/profile/NewsDesk">NewsDesk</a><br>Dec 30, 2026 4:00 AM | <a href="#forum" class="comment">1,234 Comments</a>
                  </div>
                  <div class="content clearfix">
                    <img src="https://cdn.myanimelist.net/s/common/uploaded_files/hero.jpg" alt="Season 2 Key Visual" />
                    <br /><br />
                    The official website for <a href="https://myanimelist.net/anime/52991/Sousou_no_Frieren">Frieren: Beyond Journey&#039;s End</a> revealed a new preview from <a href="https://myanimelist.net/anime/producer/11/Madhouse">Madhouse</a>.<br /><br />
                    Readers can also catch up on the <a href="https://myanimelist.net/manga/126287/Sousou_no_Frieren">original manga</a> serialized in <a href="https://myanimelist.net/manga/magazine/229/Shounen_Sunday">Shounen Sunday</a>.
                    <div class="video-wrapper">
                      <iframe src="https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?rel=0" frameborder="0"></iframe>
                    </div>
                    <img data-src="https://cdn.myanimelist.net/s/common/uploaded_files/second.jpg" />
                    <img src="https://cdn.myanimelist.net/images/icon_banned.png" width="16" height="16" />
                    <p>Follow the <a href="https://myanimelist.net/anime/52991/Sousou_no_Frieren">anime entry</a> for updates.</p>
                  </div>
                </div>
              </body>
            </html>
        """.trimIndent()

        val engine = MockEngine { request ->
            requests += 1
            assertEquals("https://myanimelist.net/news/71000001", request.url.toString())
            respond(
                content = articleHtml,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.Html.toString()),
            )
        }

        val client = MalNewsClient(
            httpClient = HttpClient(engine),
            feedUrl = MalNewsClient.DEFAULT_FEED_URL,
            clockMs = { nowMs },
        )

        val detail = client.fetchArticleDetail("https://myanimelist.net/news/71000001?_location=rss")
            .getOrThrow()

        assertEquals(1, requests)
        assertEquals("https://myanimelist.net/news/71000001", detail.url)
        assertEquals("Frieren Season 2 Unveils New Trailer", detail.title)
        assertEquals("NewsDesk", detail.author)
        assertEquals("Dec 30, 2026 4:00 AM", detail.publishedLabel)
        assertEquals(1234, detail.commentsCount)
        assertEquals("https://cdn.myanimelist.net/s/common/uploaded_files/hero.jpg", detail.heroImageUrl)

        // Blocks: hero image, p1, p2, youtube video, second image, p3 (tiny icon skipped).
        assertEquals(6, detail.blocks.size)
        val firstImage = detail.blocks[0] as NewsBodyBlock.Image
        assertEquals("https://cdn.myanimelist.net/s/common/uploaded_files/hero.jpg", firstImage.url)
        assertEquals("Season 2 Key Visual", firstImage.caption)

        val firstParagraph = detail.blocks[1] as NewsBodyBlock.Paragraph
        assertEquals(
            "The official website for Frieren: Beyond Journey's End revealed a new preview from Madhouse.",
            firstParagraph.text,
        )
        assertEquals(2, firstParagraph.links.size)
        val animeLink = firstParagraph.links[0]
        assertEquals(
            animeLink.label,
            firstParagraph.text.substring(animeLink.start, animeLink.end),
        )
        assertEquals(52991, animeLink.malId)
        assertEquals(MediaType.ANIME, animeLink.mediaType)
        val producerLink = firstParagraph.links[1]
        assertEquals(
            producerLink.label,
            firstParagraph.text.substring(producerLink.start, producerLink.end),
        )
        assertNull(producerLink.malId)
        assertNull(producerLink.mediaType)

        val secondParagraph = detail.blocks[2] as NewsBodyBlock.Paragraph
        assertEquals(2, secondParagraph.links.size)
        val mangaLink = secondParagraph.links[0]
        assertEquals(126287, mangaLink.malId)
        assertEquals(MediaType.MANGA, mangaLink.mediaType)
        val magazineLink = secondParagraph.links[1]
        assertNull(magazineLink.malId)
        assertNull(magazineLink.mediaType)

        val video = detail.blocks[3] as NewsBodyBlock.Video
        assertEquals("dQw4w9WgXcQ", video.youtubeId)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", video.watchUrl)

        val secondImage = detail.blocks[4] as NewsBodyBlock.Image
        assertEquals("https://cdn.myanimelist.net/s/common/uploaded_files/second.jpg", secondImage.url)

        val thirdParagraph = detail.blocks[5] as NewsBodyBlock.Paragraph
        assertEquals("Follow the anime entry for updates.", thirdParagraph.text)

        // Related media deduplicates Frieren anime (52991) and includes manga (126287).
        assertEquals(2, detail.relatedMedia.size)
        assertEquals(52991, detail.relatedMedia[0].malId)
        assertEquals(MediaType.ANIME, detail.relatedMedia[0].mediaType)
        assertEquals(126287, detail.relatedMedia[1].malId)
        assertEquals(MediaType.MANGA, detail.relatedMedia[1].mediaType)

        // Cached within 15 minutes even without ?_location=rss.
        nowMs += 5L * 60L * 1_000L
        val cached = client.fetchArticleDetail("https://myanimelist.net/news/71000001").getOrThrow()
        assertEquals(detail, cached)
        assertEquals(1, requests)

        // Refetches after 15 minutes.
        nowMs += 11L * 60L * 1_000L
        client.fetchArticleDetail("https://myanimelist.net/news/71000001").getOrThrow()
        assertEquals(2, requests)
    }

    @Test
    fun decodeEntities_decodesAccentedLatinAndSymbols() {
        assertEquals(
            "fhána · Pokéball · Niña · Über · Café & ©2026",
            MalNewsClient.cleanText(
                "fh&aacute;na &middot; Pok&eacute;ball &middot; Ni&ntilde;a &middot; &Uuml;ber &middot; Caf&eacute; &amp; &copy;2026",
            ),
        )
    }

    @Test
    fun malNewsClient_pinsArticleHostToMyAnimeList() {
        assertTrue(MalNewsClient.isPinnedMalNewsUrl("https://myanimelist.net/news/12345"))
        assertTrue(MalNewsClient.isPinnedMalNewsUrl("https://www.myanimelist.net/news/12345"))
        assertFalse(MalNewsClient.isPinnedMalNewsUrl("http://myanimelist.net/news/12345"))
        assertFalse(MalNewsClient.isPinnedMalNewsUrl("https://myanimelist.net.evil.example/news/12345"))
        assertFalse(MalNewsClient.isPinnedMalNewsUrl("https://evil.example/news/12345"))
    }
}
