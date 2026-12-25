package com.nowshowing.tv.library

import android.app.Application
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class LibraryProvidersTest {
    private val web = MockWebServer()
    private val routes = mutableMapOf<String, String>()
    private val movie = TitleRequest("tt0111161", "The Shawshank Redemption", 1994)

    @Before fun start() {
        web.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = routes.entries.firstOrNull { request.path.orEmpty().startsWith(it.key) }?.value
                return if (body == null) MockResponse().setResponseCode(404) else MockResponse().setBody(body)
            }
        }
        web.start()
    }

    @After fun stop() = web.shutdown()

    private val url get() = web.url("/").toString().trimEnd('/')
    private fun jellyfin() = JellyfinProvider(LibraryServer("s1", "Home", url, "u1", "secret"), "tv", OkHttpClient())
    private fun source(id: String) = """"MediaSources":[{"Id":"$id","MediaStreams":[{"Type":"Video","Height":1080}]}]"""

    @Test fun matchesByImdbIdAndKeepsTheTokenOutOfUrls() = runBlocking<Unit> {
        routes["/Users/u1/Items"] = """{"Items":[
            {"Id":"wrong","Name":"The Shawshank Redemption","ProductionYear":1994,"ProviderIds":{"Imdb":"tt9999999"},${source("x")}},
            {"Id":"right","Name":"Shawshank","ProductionYear":1994,"ProviderIds":{"Imdb":"tt0111161"},${source("m1")}}]}"""
        val found = jellyfin().find(movie)
        assertEquals(listOf(false, true), found.map { it.isTranscode })
        assertEquals("Home · 1080p", found.first().label)
        assertTrue(found.all { "/Videos/right/" in it.url && "secret" !in it.url && "secret" in it.headers.getValue("Authorization") })
    }

    @Test fun remakeWithoutImdbIdIsNotMistakenForTheOriginal() = runBlocking<Unit> {
        routes["/Users/u1/Items"] = """{"Items":[{"Id":"a","Name":"The Shawshank Redemption","ProductionYear":2030,${source("x")}}]}"""
        assertTrue(jellyfin().find(movie).isEmpty())
    }

    @Test fun findsTheRequestedEpisodeAndSkipsMissingOnes() = runBlocking<Unit> {
        routes["/Users/u1/Items"] = """{"Items":[{"Id":"show","ProviderIds":{"Imdb":"tt0903747"}}]}"""
        routes["/Shows/show/Episodes"] = """{"Items":[
            {"Id":"special","IndexNumber":2,"ParentIndexNumber":0,${source("s")}},
            {"Id":"e2","IndexNumber":2,"ParentIndexNumber":1,${source("e")}},
            {"Id":"e3","IndexNumber":3,"ParentIndexNumber":1,"LocationType":"Virtual"}]}"""
        val request = TitleRequest("tt0903747", "Breaking Bad", 2008, true, 1, 2)
        assertTrue("/Videos/e2/" in jellyfin().find(request).first().url)
        assertTrue(jellyfin().find(request.copy(episode = 3)).isEmpty())
    }

    @Test fun signInStoresATokenAndNotThePassword() = runBlocking<Unit> {
        routes["/Users/AuthenticateByName"] = """{"AccessToken":"tok","ServerId":"srv","User":{"Id":"u9"}}"""
        routes["/System/Info/Public"] = """{"ServerName":"Den"}"""
        val server = JellyfinLogin.signIn(url, "sam", "hunter2", "tv", OkHttpClient())
        assertEquals(LibraryServer("srv", "Den", url, "u9", "tok"), server)
        assertFalse("tok" in server.toString())
        val store = LibraryServerStore(RuntimeEnvironment.getApplication())
        store.save(server); store.save(server.copy(name = "Renamed"))
        assertEquals(listOf("Renamed"), store.servers().map { it.name })
    }

    private fun archive() = ArchiveProvider(OkHttpClient(), web.url("/")) { 2026 }

    @Test fun archiveOffersOnlyFilmsOldEnoughToBePublicDomain() {
        assertTrue(archive().mayHave(TitleRequest("tt0009937", "Blind Husbands", 1919, runtimeMinutes = 93)))
        assertTrue(archive().mayHave(TitleRequest("tt0000001", "Edge", 1930, runtimeMinutes = 60)))
        assertFalse(archive().mayHave(TitleRequest("tt0000002", "Too new", 1931, runtimeMinutes = 60)))
        assertFalse(archive().mayHave(movie))
        assertFalse(archive().mayHave(TitleRequest("tt0000003", "Unknown year", 0, runtimeMinutes = 60)))
    }

    @Test fun archiveSkipsCopiesTakenFromDiscs() = runBlocking<Unit> {
        routes["/advancedsearch.php"] = """{"response":{"docs":[
            {"identifier":"ptp_blind-husbands","title":"Blind Husbands"},
            {"identifier":"husbands2","title":"Blind Husbands / Blu-ray / x264"},
            {"identifier":"silent-blind-husbands","title":"Blind Husbands"}]}}"""
        routes["/metadata/silent-blind-husbands"] = """{"files":[{"name":"Blind Husbands.avi"},{"name":"Blind Husbands.mp4","height":"480","length":"5400.5"}]}"""
        val found = archive().find(TitleRequest("tt0009937", "Blind Husbands", 1919, runtimeMinutes = 93))
        assertEquals(1, found.size)
        assertTrue(found.single().url.endsWith("/download/silent-blind-husbands/Blind%20Husbands.mp4"))
    }

    @Test fun archiveSkipsUploadsWithOnlyTheFirstReel() = runBlocking<Unit> {
        routes["/advancedsearch.php"] = """{"response":{"docs":[{"identifier":"silent-battleship-potemkin","title":"Battleship Potemkin"}]}}"""
        routes["/metadata/silent-battleship-potemkin"] = """{"files":[{"name":"Battleship Potemkin.mp4","height":"480","length":"1046.91"}]}"""
        assertTrue(archive().find(TitleRequest("tt0015648", "Battleship Potemkin", 1925, runtimeMinutes = 66)).isEmpty())
        assertEquals(66, runtimeMinutes("66 min"))
        assertEquals(0, runtimeMinutes("N/A"))
    }

    @Test fun oneServerFailingDoesNotHideAnother() = runBlocking<Unit> {
        routes["/Users/u1/Items"] = """{"Items":[{"Id":"right","ProviderIds":{"Imdb":"tt0111161"},${source("m1")}}]}"""
        val broken = object : PlaybackProvider {
            override val id = "broken"
            override val name = "Attic"
            override suspend fun find(request: TitleRequest): List<PlaybackCandidate> = throw java.io.IOException("down")
        }
        val resolved = LibraryResolver({ listOf(broken, jellyfin()) }, SourceHealth()) { 0L }.resolve(movie)
        assertEquals("Home", resolved.candidates.first().providerName)
        assertEquals(listOf("Attic"), resolved.unreachable)
    }

    @Test fun addressesAreCompletedAndUnsafeOnesRefused() {
        assertEquals("http://192.168.1.20:8096", ServerAddress.normalize("192.168.1.20"))
        assertEquals("http://nas.local:8096", ServerAddress.normalize(" nas.local/ "))
        assertEquals("https://media.example.com", ServerAddress.normalize("media.example.com"))
        assertEquals("https://example.com/jellyfin", ServerAddress.normalize("https://example.com/jellyfin/"))
        assertEquals("http://10.0.0.5:9000", ServerAddress.normalize("http://10.0.0.5:9000"))
        listOf("", "http://example.com", "ftp://192.168.1.2", "http://192.168.1.2.evil.com", "http://user:pw@192.168.1.2")
            .forEach { assertNull(it, ServerAddress.normalize(it)) }
    }
}
