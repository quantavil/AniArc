package com.quantavil.aniarc

import com.quantavil.aniarc.core.common.ReviewBodyBlock
import com.quantavil.aniarc.core.common.parseReviewBodyBlocks
import com.quantavil.aniarc.core.common.stripReviewImageTokens
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewBodyParserTest {

    @Test
    fun parseReviewBodyBlocks_extractsAniListImgDirectivesAndSurroundingText() {
        val raw = """
            Great opening arc.
            ~~~img220(https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx1.png)~~~
            img50%(https://cdn.example.com/scene.jpg)
            Final thoughts here.
        """.trimIndent()

        val blocks = parseReviewBodyBlocks(raw)

        assertEquals(
            listOf(
                ReviewBodyBlock.Paragraph("Great opening arc."),
                ReviewBodyBlock.Image("https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx1.png"),
                ReviewBodyBlock.Image("https://cdn.example.com/scene.jpg"),
                ReviewBodyBlock.Paragraph("Final thoughts here."),
            ),
            blocks,
        )
    }

    @Test
    fun parseReviewBodyBlocks_extractsMarkdownImagesAndCaption() {
        val raw = "Intro\n![Key Visual](https://img.example.com/kv.webp)\nOutro"

        val blocks = parseReviewBodyBlocks(raw)

        assertEquals(
            listOf(
                ReviewBodyBlock.Paragraph("Intro"),
                ReviewBodyBlock.Image("https://img.example.com/kv.webp", caption = "Key Visual"),
                ReviewBodyBlock.Paragraph("Outro"),
            ),
            blocks,
        )
    }

    @Test
    fun stripReviewImageTokens_removesDirectivesWithoutDroppingText() {
        val raw = "First line\nimg220(https://cdn.example.com/a.png)\nSecond line"
        assertEquals("First line\n\nSecond line", stripReviewImageTokens(raw))
    }

    @Test
    fun parseReviewBodyBlocks_ignoresUnsafeOrHttpUrls() {
        val raw = "Before img(http://insecure.example.com/a.png) After"
        val blocks = parseReviewBodyBlocks(raw)
        assertEquals(listOf(ReviewBodyBlock.Paragraph(raw)), blocks)
    }
}
