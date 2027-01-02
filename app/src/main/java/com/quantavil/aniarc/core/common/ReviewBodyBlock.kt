package com.quantavil.aniarc.core.common

import androidx.compose.runtime.Immutable

@Immutable
sealed interface ReviewBodyBlock {
    @Immutable
    data class Paragraph(val text: String) : ReviewBodyBlock

    @Immutable
    data class Image(val url: String, val caption: String? = null) : ReviewBodyBlock
}

private val REVIEW_IMAGE_PATTERN = Regex(
    """!\[([^\]]*)\]\((https://[^)\s]+)\)|img\d*%?\((https://[^)\s]+)\)""",
    RegexOption.IGNORE_CASE,
)

private val ANILIST_CENTER_FENCE = Regex("""~~~""")

/**
 * Splits a review body (including AniList `img(...)` / `img220(...)` / `img50%(...)` and Markdown
 * `![alt](url)` directives) into ordered [ReviewBodyBlock] items so readers can render inline
 * images while previews strip raw image directives.
 */
fun parseReviewBodyBlocks(raw: String): List<ReviewBodyBlock> {
    if (raw.isBlank()) return emptyList()
    val blocks = mutableListOf<ReviewBodyBlock>()
    var cursor = 0

    for (match in REVIEW_IMAGE_PATTERN.findAll(raw)) {
        val textBefore = cleanReviewTextChunk(raw.substring(cursor, match.range.first))
        if (textBefore.isNotEmpty()) {
            blocks.add(ReviewBodyBlock.Paragraph(textBefore))
        }
        val markdownAlt = match.groupValues[1].trim().takeIf { it.isNotEmpty() }
        val imageUrl = match.groupValues[2].ifEmpty { match.groupValues[3] }.trim()
        if (isSafeHttpUrl(imageUrl)) {
            blocks.add(ReviewBodyBlock.Image(url = imageUrl, caption = markdownAlt))
        }
        cursor = match.range.last + 1
    }

    val trailing = cleanReviewTextChunk(raw.substring(cursor))
    if (trailing.isNotEmpty()) {
        blocks.add(ReviewBodyBlock.Paragraph(trailing))
    }

    return blocks
}

/**
 * Returns a plain-text preview with AniList/Markdown image directives removed so cards never leak
 * raw `img(...)` syntax.
 */
fun stripReviewImageTokens(raw: String): String {
    if (raw.isBlank()) return ""
    return cleanReviewTextChunk(REVIEW_IMAGE_PATTERN.replace(raw, " "))
}

private fun cleanReviewTextChunk(chunk: String): String = ANILIST_CENTER_FENCE.replace(chunk, "")
    .lines()
    .joinToString("\n") { it.trimEnd() }
    .replace(Regex("""\n{3,}"""), "\n\n")
    .trim()
