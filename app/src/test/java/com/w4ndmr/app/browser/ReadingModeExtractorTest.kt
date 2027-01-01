package com.w4ndmr.app.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingModeExtractorTest {

    private val longParagraph =
        "The download manager keeps every piece of a transfer on disk, so a paused task resumes " +
            "from the last byte that was written instead of starting over. Segments are retried " +
            "piece by piece, and a finished file is hashed before it is published to the " +
            "downloads folder with the rest of the queue."

    private fun page(body: String, title: String = "Sample article") = """
        <html><head>
        <title>$title</title>
        <style>.ad { display: none }</style>
        <script>window.tracker = "alert(1)"</script>
        </head><body>
        <nav><a href="/">Home</a><a href="/world">World</a></nav>
        <header>Site header text that should never show up</header>
        <div class="wrapper">
        <article>
        <h1>Article heading</h1>
        $body
        </article>
        </div>
        <footer>Copyright notice that should never show up</footer>
        </body></html>
    """.trimIndent()

    @Test
    fun `keeps article paragraphs and drops page chrome`() {
        val html = page("<p>$longParagraph</p><p>Second paragraph with enough text to survive the length filter.</p>")

        val article = ReadingModeExtractor.extract(html)!!

        assertTrue(article.text.contains("download manager keeps every piece"))
        assertTrue(article.text.contains("Second paragraph"))
        assertFalse(article.text.contains("Home"))
        assertFalse(article.text.contains("Site header"))
        assertFalse(article.text.contains("Copyright notice"))
        assertFalse(article.text.contains("alert(1)"))
        assertFalse(article.text.contains("<p>"))
        assertTrue(article.wordCount > 20)
        assertEquals(3, article.paragraphCount)
    }

    @Test
    fun `title comes from the document title then the first heading`() {
        val withTitle = page("<p>$longParagraph</p>", title = "News &amp; views")
        assertEquals("News & views", ReadingModeExtractor.extract(withTitle)?.title)

        val withoutTitle = "<html><body><h1>Only a heading</h1><p>$longParagraph</p></body></html>"
        assertEquals("Only a heading", ReadingModeExtractor.extract(withoutTitle)?.title)

        val fallback = "<html><body><p>$longParagraph</p></body></html>"
        assertEquals("Fallback name", ReadingModeExtractor.extract(fallback, "Fallback name")?.title)
    }

    @Test
    fun `nested wrappers do not duplicate paragraph text`() {
        val html = page("<div><div><p>$longParagraph</p></div></div>")

        val article = ReadingModeExtractor.extract(html)!!
        val occurrences = article.text.split("download manager keeps every piece").size - 1

        assertEquals(1, occurrences)
    }

    @Test
    fun `decodes named and numeric entities`() {
        val text = "Caf&eacute; menu &mdash; it&#8217;s 5&nbsp;&quot;items&quot; &#x2014; done. " +
            "This paragraph is long enough to pass the minimum length filter for paragraphs."
        val article = ReadingModeExtractor.extract("<html><body><p>$text</p><p>$longParagraph</p></body></html>")!!

        assertTrue(article.text.contains("Café menu — it’s 5 \"items\" — done."))
    }

    @Test
    fun `short navigation style blocks are filtered out`() {
        val html = page("<ul><li>Buy milk</li><li>Walk the dog</li></ul><p>$longParagraph</p>")

        val article = ReadingModeExtractor.extract(html)!!

        assertFalse(article.text.contains("Buy milk"))
        assertTrue(article.text.contains("download manager"))
    }

    @Test
    fun `headings are kept as their own block`() {
        val article = ReadingModeExtractor.extract(page("<p>$longParagraph</p>"))!!

        assertTrue(article.text.startsWith("Article heading"))
    }

    @Test
    fun `returns null when there is not enough text`() {
        assertNull(ReadingModeExtractor.extract(null))
        assertNull(ReadingModeExtractor.extract(""))
        assertNull(ReadingModeExtractor.extract("   "))
        assertNull(ReadingModeExtractor.extract("<html><body><p>Too short.</p></body></html>"))
        assertNull(ReadingModeExtractor.extract(page("<p>One short line only.</p>")))
    }

    @Test
    fun `text is whitespace collapsed and tag free`() {
        val messy = "<p>Line one\n\n   line two\tend. $longParagraph</p>"
        val article = ReadingModeExtractor.extract("<html><body>$messy</body></html>")!!

        assertFalse(article.text.contains("  "))
        assertFalse(article.text.contains("\n\n\n"))
        assertTrue(article.text.startsWith("Line one line two end."))
    }
}
