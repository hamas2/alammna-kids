package com.example

import com.example.data.model.AlphabetFilters
import com.example.data.model.ContentType
import com.example.data.parser.ArabicToonsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicToonsParserTest {

    @Test
    fun parseHome_extractsHeroEpisodesSeriesAndMovies() {
        val sampleHtml = """
            <html><body>
              <div class="carousel-inner">
                <div class="item">
                  <a href="conan-anime-streaming.html" title="المحقق كونان">
                    <img src="images/conan.jpg" />
                  </a>
                </div>
              </div>
              <section>
                <h2>أحدث الحلقات</h2>
                <div class="movie-box">
                  <a href="conan-1050.html" title="المحقق كونان الحلقة 1050">
                    <img data-src="/images/ep1050.jpg" />
                  </a>
                </div>
              </section>
              <section>
                <h2>مسلسلات جديدة</h2>
                <div class="movie-box">
                  <a href="gumball-anime-streaming.html" title="عالم غامبول المدهش">
                    <img src="images/gumball.jpg" />
                  </a>
                </div>
              </section>
              <section>
                <h2>أفلام جديدة</h2>
                <div class="movie-box">
                  <a href="toy-story-movies-streaming.html" title="حكاية لعبة">
                    <img src="images/toystory.jpg" />
                  </a>
                </div>
              </section>
            </body></html>
        """.trimIndent()

        val feed = ArabicToonsParser.parseHome(sampleHtml)
        assertTrue(feed.heroItems.isNotEmpty())
        assertEquals(1, feed.newEpisodes.size)
        assertEquals(ContentType.EPISODE, feed.newEpisodes.first().type)
        assertEquals(1050, feed.newEpisodes.first().episodeNumber)
        assertTrue(feed.newSeries.any { it.title.contains("غامبول") })
        assertEquals(1, feed.newMovies.size)
        assertEquals(ContentType.MOVIE, feed.newMovies.first().type)
    }

    @Test
    fun extractVideoUrl_findsFoupixMp4() {
        val html = """
            <html><body>
              <video controls>
                <source src="https://stream.foupix.com:8443/v/cartoon/ep1.mp4?token=abc" type="video/mp4" />
              </video>
            </body></html>
        """.trimIndent()

        val mp4 = ArabicToonsParser.extractVideoUrl(html)
        assertNotNull(mp4)
        assertTrue(mp4!!.contains("stream.foupix.com:8443"))
        assertTrue(mp4.contains(".mp4"))
    }

    @Test
    fun alphabetFilters_coverAllAndArabicTriPaths() {
        assertEquals("all-tri.html", AlphabetFilters.ALL.path)
        assertTrue(AlphabetFilters.items.any { it.path == "0-tri.html" && it.label == "ا" })
        assertTrue(AlphabetFilters.items.any { it.path == "26-tri.html" && it.label == "ي" })
    }
}
