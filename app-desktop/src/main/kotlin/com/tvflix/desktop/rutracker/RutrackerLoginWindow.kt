package com.tvflix.desktop.rutracker

import com.tvflix.desktop.DesktopPaths
import me.friwi.jcefmaven.CefAppBuilder
import me.friwi.jcefmaven.EnumProgress
import org.cef.CefApp
import org.cef.callback.CefCookieVisitor
import org.cef.network.CefCookie
import org.cef.network.CefCookieManager
import java.awt.BorderLayout
import java.awt.Dimension
import java.io.File
import javax.swing.JDialog
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JProgressBar
import javax.swing.SwingConstants
import javax.swing.SwingUtilities
import javax.swing.Timer
import kotlin.concurrent.thread

fun browserUserAgent(osName: String = System.getProperty("os.name")): String {
    val platform = if (osName.lowercase().contains("windows")) {
        "Windows NT 10.0; Win64; x64"
    } else {
        "X11; Linux x86_64"
    }
    return "Mozilla/5.0 ($platform) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/152.0.0.0 Safari/537.36"
}

data class RutrackerLoginResult(
    val bbData: String,
    val bbSession: String,
    val cfClearance: String,
    val userAgent: String
)

/** Maps collected rutracker.org cookies to a login result; null when no auth cookie is present. */
fun cookiesToLoginResult(cookies: Map<String, String>): RutrackerLoginResult? {
    val bbData = cookies["bb_data"]?.takeIf { it.isNotBlank() }.orEmpty()
    val bbSession = cookies["bb_session"]?.takeIf { it.isNotBlank() }.orEmpty()
    if (bbData.isEmpty() && bbSession.isEmpty()) return null
    return RutrackerLoginResult(
        bbData = bbData,
        bbSession = bbSession,
        cfClearance = cookies["cf_clearance"].orEmpty(),
        userAgent = RutrackerLoginWindow.USER_AGENT
    )
}

/**
 * Opens an embedded Chromium (JCEF) window on the rutracker.org login page,
 * lets the user log in manually (including Cloudflare Turnstile), then polls
 * the cookie store until bb_data/bb_session appears and reports the result.
 */
class RutrackerLoginWindow(
    private val installDir: File = File(DesktopPaths.current().cacheDir, "jcef"),
    private val onSuccess: (RutrackerLoginResult) -> Unit,
    private val onError: (String) -> Unit
) {
    fun open() {
        val dialog = JDialog(null as JFrame?, "Вход RuTracker", false)
        dialog.defaultCloseOperation = JDialog.DISPOSE_ON_CLOSE
        dialog.layout = BorderLayout()
        dialog.preferredSize = Dimension(1100, 800)
        dialog.isAlwaysOnTop = true

        val progressLabel = JLabel("Загрузка браузера…", SwingConstants.CENTER)
        val progressBar = JProgressBar(0, 100).apply {
            isIndeterminate = true
            preferredSize = Dimension(400, 20)
        }
        val progressPanel = javax.swing.JPanel().apply {
            layout = BorderLayout(0, 12)
            border = javax.swing.BorderFactory.createEmptyBorder(40, 40, 40, 40)
            add(progressLabel, BorderLayout.NORTH)
            add(progressBar, BorderLayout.CENTER)
        }
        dialog.contentPane.add(progressPanel, BorderLayout.CENTER)
        dialog.pack()
        dialog.setSize(1100, 800)
        dialog.setLocationRelativeTo(null)
        dialog.isVisible = true

        thread(name = "rutracker-login-jcef", isDaemon = true) {
            val app = try {
                sharedCefApp(installDir) { state, percent ->
                    SwingUtilities.invokeLater {
                        progressBar.isIndeterminate = percent < 0
                        if (percent >= 0) progressBar.value = percent.toInt()
                        progressLabel.text = "Загрузка браузера: ${state.name}…"
                    }
                }
            } catch (error: Throwable) {
                SwingUtilities.invokeLater {
                    dialog.dispose()
                    onError("Не удалось запустить встроенный браузер: ${error.message ?: error}")
                }
                return@thread
            }
            SwingUtilities.invokeLater {
                if (!dialog.isDisplayable) return@invokeLater
                showBrowser(dialog, app)
            }
        }
    }

    private fun showBrowser(dialog: JDialog, app: CefApp) {
        val client = app.createClient()
        val browser = client.createBrowser(LOGIN_URL, false, false)
        dialog.contentPane.removeAll()
        dialog.contentPane.add(browser.uiComponent, BorderLayout.CENTER)
        dialog.revalidate()
        dialog.repaint()
        dialog.toFront()

        val timer = Timer(1000, null)
        val polling = java.util.concurrent.atomic.AtomicBoolean(false)
        timer.addActionListener {
            if (!dialog.isDisplayable) {
                timer.stop()
                return@addActionListener
            }
            // Cookie callbacks are delivered on the AWT thread: awaiting them on
            // the EDT deadlocks, so the poll itself runs on a background thread.
            if (polling.compareAndSet(false, true)) {
                thread(name = "rutracker-login-poll", isDaemon = true) {
                    val cookies = fetchCookies()
                    System.err.println("RutrackerLogin poll: " + cookies.entries.joinToString { "${it.key}(${it.value.length})" })
                    val result = cookiesToLoginResult(cookies)
                    SwingUtilities.invokeLater {
                        polling.set(false)
                        if (result != null) {
                            timer.stop()
                            dialog.dispose()
                            onSuccess(result)
                        }
                    }
                }
            }
        }
        timer.start()

        dialog.addWindowListener(object : java.awt.event.WindowAdapter() {
            override fun windowClosed(event: java.awt.event.WindowEvent?) {
                timer.stop()
                runCatching { browser.close(true) }
                runCatching { client.dispose() }
            }
        })
    }

    private fun fetchCookies(): Map<String, String> {
        val manager = CefCookieManager.getGlobalManager() ?: return emptyMap()
        val cookies = java.util.concurrent.ConcurrentHashMap<String, String>()
        val done = java.util.concurrent.CountDownLatch(1)
        val visitor = object : CefCookieVisitor {
            override fun visit(cookie: CefCookie, count: Int, total: Int, delete: org.cef.misc.BoolRef): Boolean {
                if (cookie.domain.orEmpty().contains("rutracker")) {
                    cookies[cookie.name] = cookie.value
                }
                if (count == total - 1) done.countDown()
                return true
            }
        }
        // visitAllCookies is more reliable than visitUrlCookies right after a
        // redirect chain (login.php -> index.php), domain filter keeps it scoped.
        if (!manager.visitAllCookies(visitor)) return emptyMap()
        runCatching { done.await(2, java.util.concurrent.TimeUnit.SECONDS) }
        return cookies
    }

    companion object {
        private const val LOGIN_URL = "https://rutracker.org/forum/login.php"

        // Must match the UA set on the embedded Chromium (cf_clearance is bound to it).
        val USER_AGENT = browserUserAgent()

        // CefApp cannot be re-initialized after dispose() in the same JVM,
        // so the instance is shared across login windows for the app lifetime.
        @Volatile
        private var sharedApp: CefApp? = null

        @Synchronized
        private fun sharedCefApp(
            installDir: File,
            onProgress: (EnumProgress, Float) -> Unit
        ): CefApp {
            sharedApp?.let { return it }
            val builder = CefAppBuilder()
            builder.setInstallDir(installDir)
            builder.setProgressHandler { state, percent -> onProgress(state, percent) }
            builder.cefSettings.windowless_rendering_enabled = false
            builder.cefSettings.user_agent = USER_AGENT
            // Alloy runtime instead of the default chrome runtime: the chrome runtime
            // shows a "Chromium terms of service" (EULA) window that blocks the login page.
            builder.addJcefArgs("--runtime-style=alloy", "--no-first-run")
            val app = builder.build()
            sharedApp = app
            return app
        }
    }
}
