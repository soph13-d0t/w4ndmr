package com.w4ndmr.app.data.net

import org.junit.Assert.assertThrows
import org.junit.Test

class StreamProbeSecurityTest {

    @Test
    fun dashParserRejectsDoctype() {
        val xml = """
            <?xml version="1.0"?>
            <!DOCTYPE MPD [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <MPD mediaPresentationDuration="PT1S">
              <Period>
                <AdaptationSet mimeType="video/mp4">
                  <Representation id="video" bandwidth="1000">
                    <BaseURL>&xxe;</BaseURL>
                  </Representation>
                </AdaptationSet>
              </Period>
            </MPD>
        """.trimIndent()

        assertThrows(Exception::class.java) {
            StreamProbe.parseDashText(xml, "https://example.com/manifest.mpd")
        }
    }
}
