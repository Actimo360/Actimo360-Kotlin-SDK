package io.github.actimo360.helpcenter

import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.json.JSONObject
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Serves a loader that reports what the page gave it, instead of showing a real Help Center. */
class FakeHelpCenterServer(private val allowedWebsite: String) : Dispatcher(), AutoCloseable {
    private val server = MockWebServer()
    private val reports = LinkedBlockingQueue<JSONObject>()

    init {
        server.dispatcher = this
        server.start()
    }

    val address = "http://localhost:${server.port}"

    private val reportFunction = """
        const report = (value) =>
            fetch('$address/report', { method: 'POST', mode: 'no-cors', body: JSON.stringify(value) });
    """

    @Volatile
    var loader: MockResponse = loaderThat("report(options); becomeReady();")

    fun nextReport(): JSONObject =
        checkNotNull(reports.poll(10, TimeUnit.SECONDS)) { "The page reported nothing" }

    override fun dispatch(request: RecordedRequest): MockResponse = when (request.url.encodedPath) {
        "/sdk/loader.js" -> loader
        "/report" -> MockResponse().also { reports += JSONObject(request.body!!.utf8()) }
        "/frame" -> pageThat("Actimo360Native.postMessage('{\"type\":\"error\"}');")
        "/embed/ready" -> pageThat("becomeReady();")
        "/embed/first" -> pageThat("location.href = '/embed/second';")
        "/embed/second" -> pageThat("report({ path: location.pathname });")
        "/embed/storage" -> pageThat(
            """
            report({ local: localStorage.getItem('visited'), session: sessionStorage.getItem('visited') });
            localStorage.setItem('visited', 'yes');
            sessionStorage.setItem('visited', 'yes');
            becomeReady();
            """,
        )
        "/embed/missing", "/missing-image" -> MockResponse(code = 404)
        else -> MockResponse()
    }

    override fun close() = server.close()

    fun loaderThat(script: String) = MockResponse(
        body = """
            $reportFunction
            const addFrame = (src) => {
                const frame = document.createElement('iframe');
                frame.src = new URL(src, '$address');
                document.body.append(frame);
            };
            const becomeReady = () => addFrame('/embed/ready');
            window.HelpCenter = async (command, options) => { $script };
        """,
    )

    private fun pageThat(script: String) = MockResponse.Builder()
        .setHeader("Content-Type", "text/html")
        .setHeader("Content-Security-Policy", "frame-ancestors 'self' $allowedWebsite")
        .body(
            """
            <script>
                $reportFunction
                const becomeReady = () => parent.postMessage({ type: 'HC_EMBED_READY' }, '*');
                $script
            </script>
            """,
        )
        .build()
}
