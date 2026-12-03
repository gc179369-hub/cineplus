package com.example.data.remote

import com.example.data.model.DirectStream
import com.example.ui.viewmodel.AudioFilter
import com.example.ui.viewmodel.DetailsUiState
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StreamServiceTest {

    private val streamService = StreamService(CatalogRepository())

    @Test
    fun sortAndDeduplicate_prioritizesDubbedOverSubbed() {
        val subbed = DirectStream(
            id = "sub-1",
            provider = "Pleiades",
            label = "1080p Legendado",
            url = "https://cdn.example.com/carrie-s01e01-sub.mp4",
            isHls = false,
            quality = "1080p",
            qualityRank = 3,
            isDubbed = false,
            proxied = false,
        )
        val dubbedHls = DirectStream(
            id = "dub-1",
            provider = "ZunderFlix",
            label = "Dublado PT-BR · Opção 1",
            url = "https://cdn.example.com/carrie-s01e01-dub.m3u8",
            isHls = true,
            quality = "1080p",
            qualityRank = 3,
            isDubbed = true,
            proxied = false,
        )

        val sorted = streamService.sortAndDeduplicate(listOf(subbed, dubbedHls))
        assertEquals(2, sorted.size)
        assertEquals("dub-1", sorted.first().id)
        assertEquals("sub-1", sorted[1].id)
    }

    @Test
    fun sortAndDeduplicate_keepsSubbedAndMkvPlayableWhenNoDubbedExists() {
        val mkvStream = DirectStream(
            id = "mkv-1",
            provider = "FenixFlix",
            label = "1080p Original",
            url = "https://cdn.example.com/carrie.2026.s01e01.mkv",
            isHls = false,
            quality = "1080p",
            qualityRank = 3,
            isDubbed = false,
            proxied = false,
        )
        val lowTrustStream = DirectStream(
            id = "low-1",
            provider = "BsCine",
            label = "720p Backup",
            url = "https://relay.koyeb.app/stream/carrie.mp4",
            isHls = false,
            quality = "720p",
            qualityRank = 4,
            isDubbed = false,
            proxied = false,
        )

        assertFalse(streamService.isRejected(mkvStream.url))
        assertFalse(streamService.isRejected(lowTrustStream.url))
        assertTrue(streamService.isRejected("https://example.com/trailer.torrent"))
        assertTrue(streamService.isRejected("https://example.com/index.html"))
        assertTrue(streamService.isRejected("https://www.youtube.com/watch?v=123"))

        val sorted = streamService.sortAndDeduplicate(listOf(lowTrustStream, mkvStream))
        assertEquals(listOf("mkv-1", "low-1"), sorted.map { it.id })
    }

    @Test
    fun playableActiveStream_autoFallsBackToSubbedOrNullWhileSearching() {
        val subStream = DirectStream(
            id = "sub-only",
            provider = "ZunderFlix",
            label = "Legendado · Opção 1",
            url = "https://cdn.example.com/sub.m3u8",
            isHls = true,
            quality = "1080p",
            qualityRank = 3,
            isDubbed = false,
            proxied = false,
        )

        val uiWithSubOnly = DetailsUiState(
            streams = listOf(subStream),
            audioFilter = AudioFilter.DUBBED_PT_BR,
            selectedStreamIndex = 0,
            isSearchingStreams = false,
        )
        assertNotNull(uiWithSubOnly.playableActiveStream)
        assertEquals("sub-only", uiWithSubOnly.playableActiveStream?.id)

        val uiSearchingAfterFailure = DetailsUiState(
            streams = listOf(subStream),
            audioFilter = AudioFilter.ALL,
            selectedStreamIndex = 0,
            isSearchingStreams = true,
            failedUrlsSnapshot = setOf(subStream.url),
        )
        assertNull(uiSearchingAfterFailure.playableActiveStream)
    }

    @Test
    fun parseKairouJson_parsesDexterSourcesSchemaWithDubbedHlsDashAndSubtitles() {
        val payload = JSONObject(
            """
            {
              "ok": true,
              "cached": false,
              "sources": [
                {
                  "id": "iara-1405-1-1",
                  "provider": "iara",
                  "serverLabel": "Iara · PT-BR Dub",
                  "title": "Iara PT-BR Dub HLS",
                  "url": "/api/proxy?url=https%3A%2F%2Fvid7102402.hclod.qzz.io%2Fst%2F_s3_%2Ft10%2F1405%2Fs1e1%2Fplaylist.m3u8&referer=https%3A%2F%2Fv2.watchplay.shop%2F",
                  "proxiedUrl": "/api/proxy?url=https%3A%2F%2Fvid7102402.hclod.qzz.io%2Fst%2F_s3_%2Ft10%2F1405%2Fs1e1%2Fplaylist.m3u8",
                  "kind": "hls",
                  "resolution": "1080p",
                  "height": 1080,
                  "audioTracks": [
                    { "label": "Português (Brasil)", "language": "pt-BR" }
                  ],
                  "subtitles": []
                },
                {
                  "id": "solstice-1405-1-1",
                  "provider": "solstice",
                  "serverLabel": "Solstice (1080p)",
                  "title": "Solstice HLS",
                  "url": "/api/proxy?url=https%3A%2F%2Flookup.insidethisplaceiswarm.cc%2Fm3u8-proxy.m3u8%3Fdata%3Dabc",
                  "kind": "hls",
                  "resolution": "1080p",
                  "height": 1080,
                  "audioTracks": [
                    { "label": "Original", "language": "en" }
                  ],
                  "subtitles": [
                    { "id": "sub-src", "url": "/api/sub?id=1", "language": "pt-BR", "label": "Português" }
                  ]
                },
                {
                  "id": "zephyr-1405-1-1",
                  "provider": "zephyr",
                  "serverLabel": "Zephyr (1080p)",
                  "title": "Zephyr DASH",
                  "url": "/api/proxy?url=https%3A%2F%2Fproxy.yenime.net%2Fmanifest.mpd%3Furl%3Dxyz",
                  "kind": "dash",
                  "resolution": "1080p",
                  "height": 1080,
                  "audioTracks": [
                    { "label": "Original", "language": "en" }
                  ],
                  "subtitles": []
                }
              ],
              "subtitles": [
                { "id": "sub-root", "url": "https://subs.example.com/dexter-pt.vtt", "lang": "pt", "label": "PT-BR" }
              ]
            }
            """.trimIndent(),
        )

        val (streams, rootSubs) = streamService.parseKairouJson(payload)
        assertEquals(1, rootSubs.size)
        assertEquals(3, streams.size)

        val sorted = streamService.sortAndDeduplicate(streams)
        val iara = sorted[0]
        val solstice = sorted[1]
        val zephyr = sorted[2]

        assertEquals("iara-1405-1-1-direct", iara.id)
        assertTrue(iara.isDubbed)
        assertTrue(iara.isHls)
        assertFalse(iara.isDash)
        assertTrue(iara.proxied)
        assertNull(iara.referer)
        assertEquals("1080p", iara.quality)
        assertEquals("https://www.kairou.space/api/proxy?url=https%3A%2F%2Fvid7102402.hclod.qzz.io%2Fst%2F_s3_%2Ft10%2F1405%2Fs1e1%2Fplaylist.m3u8&referer=https%3A%2F%2Fv2.watchplay.shop%2F", iara.url)
        assertEquals(1, iara.subtitles.size)

        assertEquals("solstice-1405-1-1-direct", solstice.id)
        assertFalse(solstice.isDubbed)
        assertTrue(solstice.isHls)
        assertEquals(2, solstice.subtitles.size)
        assertEquals("https://www.kairou.space/api/sub?id=1", solstice.subtitles.first().url)

        assertEquals("zephyr-1405-1-1-direct", zephyr.id)
        assertTrue(zephyr.isDash)
        assertFalse(zephyr.isHls)
    }

    @Test
    fun parseAddonStreamsJson_omitsRefererForFenixFlixExternalCdnToPrevent403() {
        val fenixJson = JSONObject(
            """
            {
              "streams": [
                {
                  "name": "FenixFlix 1080p",
                  "title": "Dexter T01 EP01 Dublado Zeus",
                  "url": "https://hubfenixflix.duckdns.org/r/hf_token123",
                  "behaviorHints": { "notWebReady": false, "bingeGroup": "fenixflix-zeus" }
                },
                {
                  "name": "FenixFlix 1080p",
                  "title": "Dexter T01 EP01 Dublado Atlas",
                  "url": "http://130.250.189.69:80/vauth/14929.mp4?token=abc",
                  "behaviorHints": { "notWebReady": false, "bingeGroup": "fenixflix-atlas" }
                }
              ]
            }
            """.trimIndent(),
        )

        val streams = streamService.parseAddonStreamsJson("FenixFlix", "tt0773262", fenixJson)
        assertEquals(4, streams.size)

        val directZeus = streams.first { it.id == "FenixFlix-tt0773262-0-direct" }
        assertNull(directZeus.referer)
        assertTrue(directZeus.isDubbed)
        assertFalse(directZeus.isHls)
        assertFalse(directZeus.proxied)

        val relayZeus = streams.first { it.id == "FenixFlix-tt0773262-0-worker" }
        assertFalse(relayZeus.url.contains("referer="))
        assertNull(relayZeus.referer)

        assertEquals("https://zunderflix.lat/", streamService.providerReferer("https://zunderflix.lat/stream/123.m3u8"))
        assertNull(streamService.providerReferer("https://hubfenixflix.duckdns.org/r/hf_token123"))
    }
}

