package com.w4ndmr.app.browser.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationUrlsTest {

    @Test
    fun `builds an encoded endpoint url`() {
        val url = TranslationUrls.build("hola mundo", "en", "es")
        assertTrue(url.startsWith(TranslationUrls.ENDPOINT))
        assertTrue(url.contains("client=gtx"))
        assertTrue(url.contains("sl=es"))
        assertTrue(url.contains("tl=en"))
        assertTrue(url.contains("q=hola+mundo"))
        assertFalse(url.contains(" "))
    }

    @Test
    fun `joins the translated segments`() {
        val json = """[[["Hello ","hola ",null,null,10],["world","mundo",null,null,10]],null,"es"]"""
        assertEquals("Hello world", TranslationUrls.parse(json))
    }

    @Test
    fun `reports the detected language`() {
        val json = """[[["Hello","hola",null,null,10]],null,"es"]"""
        assertEquals("es", TranslationUrls.detectedLanguage(json))
    }

    @Test
    fun `returns null for unusable responses`() {
        assertNull(TranslationUrls.parse("not json"))
        assertNull(TranslationUrls.parse("[]"))
        assertNull(TranslationUrls.detectedLanguage("{}"))
    }

    @Test
    fun `rejects text over the request limit`() {
        assertTrue(TranslationUrls.fits("short"))
        assertFalse(TranslationUrls.fits("x".repeat(2_000)))
    }

}

class TranslationLanguagesTest {

    @Test
    fun `target falls back to english`() {
        assertEquals("en", TranslationLanguages.target(""))
        assertEquals("de", TranslationLanguages.target("de-AT"))
        assertEquals("pt", TranslationLanguages.target("pt_BR"))
    }

    @Test
    fun `normalize cleans page values`() {
        assertEquals("en", TranslationLanguages.normalize("\"en-US\""))
        assertEquals("fr", TranslationLanguages.normalize("FR"))
        assertNull(TranslationLanguages.normalize(""))
        assertNull(TranslationLanguages.normalize("12"))
    }

    @Test
    fun `label falls back to the raw code`() {
        assertEquals("German", TranslationLanguages.label("de"))
        assertEquals("XX", TranslationLanguages.label("xx"))
    }
}

class PageTranslateScriptTest {

    @Test
    fun `collect script targets visible text blocks`() {
        val script = PageTranslateScript.collect
        assertTrue(script.contains("querySelectorAll"))
        assertTrue(script.contains("JSON.stringify"))
        assertTrue(script.contains(PageTranslateScript.MAX_BLOCKS.toString()))
    }

    @Test
    fun `apply script embeds the translations as json`() {
        val script = PageTranslateScript.apply(listOf("Hallo", "Welt"))
        assertTrue(script.contains("[\"Hallo\",\"Welt\"]"))
        assertTrue(script.contains("textContent"))
    }
}
