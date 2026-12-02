package dev.adam.grokbotglyphs.glyph

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.nothing.ketchum.Common
import com.nothing.ketchum.Glyph
import com.nothing.ketchum.GlyphMatrixManager
import java.util.ArrayDeque

/**
 * One Glyph Matrix session for the whole process.
 *
 * [GlyphMatrixManager] is a process-wide singleton whose [GlyphMatrixManager.init]
 * always calls [Context.bindService] and whose [GlyphMatrixManager.unInit] always
 * calls [Context.unbindService]. The official toy example therefore does a
 * strict pair of init (on bind) and turnOff + unInit (on unbind), and it never
 * touches the app-matrix API from a toy.
 *
 * Toys use [GlyphMatrixManager.setMatrixFrame]. Notification and in-app playback
 * use [GlyphMatrixManager.setAppMatrixFrame], then [GlyphMatrixManager.closeAppMatrix]
 * when they finish, so a selected toy can keep the session. The last holder to
 * leave calls turnOff and unInit. The next init waits until the previous
 * unbind has disconnected, because a stale [Callback.onServiceDisconnected]
 * would otherwise clear the singleton's service pointer and silently drop frames.
 */
object GlyphController {
    private const val TAG = "GrokBotGlyph"
    private const val CONNECT_TIMEOUT_MS = 3_500L
    private const val RELEASE_SETTLE_MS = 400L

    private val main = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var manager: GlyphMatrixManager? = null
    private var connected = false
    private var connecting = false
    /** True between init() and the matching unInit(). */
    private var bound = false
    /** True after unInit() until the service disconnects (or the settle timer). */
    private var releasing = false
    /** True after a successful setAppMatrixFrame until closeAppMatrix. */
    private var appLayerOpen = false
    private var generation = 0
    private var matrixLength = 0
    private val holders = LinkedHashSet<String>()
    private val pending = ArrayDeque<Request>()

    fun appPlaybackActive(): Boolean = holders.any { it.startsWith("app:") }

    fun acquire(
        context: Context,
        holder: String,
        onReady: (GlyphMatrixManager, Int) -> Unit,
        onError: (String) -> Unit,
    ) {
        val appContext = context.applicationContext
        runOnMain {
            this.appContext = appContext
            holders.add(holder)
            if (connected) {
                val active = manager
                if (active != null) {
                    onReady(active, matrixLength)
                    return@runOnMain
                }
            }
            pending.add(Request(holder, onReady, onError))
            startConnect(appContext)
            main.postDelayed({
                if (holder in holders && !connected) {
                    onError("Glyph service did not connect. Nothing's matrix service only exists on a Phone (3) or Phone (4a) Pro.")
                    release(holder)
                }
            }, CONNECT_TIMEOUT_MS)
        }
    }

    fun release(holder: String) {
        runOnMain { releaseOnMain(holder) }
    }

    private fun releaseOnMain(holder: String) {
        holders.remove(holder)
        pending.removeAll { it.holder == holder }
        if (holders.isEmpty()) {
            shutdown()
        } else if (holder.startsWith("app:")) {
            closeAppLayer()
        }
    }

    private fun startConnect(context: Context) {
        if (connecting || connected) return
        if (releasing || bound) {
            // A previous unInit is still settling. onServiceDisconnected or the
            // settle timer will call startConnect again.
            return
        }
        val session = GlyphMatrixManager.getInstance(context)
        if (session == null) {
            failPending("GlyphMatrixManager.getInstance returned null")
            return
        }
        connecting = true
        bound = true
        manager = session
        val startedAt = generation
        try {
            session.init(connectCallback(session, startedAt))
        } catch (error: Exception) {
            connecting = false
            bound = false
            failPending("GlyphMatrixManager.init failed: ${error.message}")
        }
    }

    private fun connectCallback(session: GlyphMatrixManager, startedAt: Int) =
        object : GlyphMatrixManager.Callback {
            override fun onServiceConnected(name: ComponentName?) {
                main.post {
                    if (startedAt != generation) return@post
                    val length = Common.getDeviceMatrixLength()
                    val target = when (length) {
                        Glyph.DEVICE_23112_MATRIX_LENGTH -> Glyph.DEVICE_23112
                        Glyph.DEVICE_25111p_MATRIX_LENGTH -> Glyph.DEVICE_25111p
                        else -> null
                    }
                    if (target == null) {
                        val detail = "Common.getDeviceMatrixLength() returned $length. " +
                            "Phone (3) reports 25 and registers as Glyph.DEVICE_23112."
                        failPending(detail)
                        shutdown()
                        return@post
                    }
                    val registered = try {
                        session.register(target)
                    } catch (error: Exception) {
                        Log.e(TAG, "register failed", error)
                        false
                    }
                    matrixLength = length
                    connected = true
                    connecting = false
                    GlyphStatus.report("Connected to $target, matrix $length (register=$registered).")
                    Log.i(TAG, "registered $target length=$length ok=$registered")
                    val waiters = pending.toList()
                    pending.clear()
                    waiters.forEach { request ->
                        if (request.holder in holders) request.onReady(session, length)
                    }
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                main.post {
                    if (startedAt != generation) return@post
                    onSessionEnded("Glyph service disconnected.")
                }
            }
        }

    private fun onSessionEnded(message: String) {
        connected = false
        connecting = false
        releasing = false
        bound = false
        manager = null
        matrixLength = 0
        appLayerOpen = false
        GlyphStatus.report(message)
        Log.i(TAG, message)
        val context = appContext
        if (holders.isNotEmpty() && context != null) {
            startConnect(context)
        }
    }

    private fun closeAppLayer() {
        val session = manager ?: return
        if (!appLayerOpen) return
        try {
            session.closeAppMatrix()
        } catch (error: Exception) {
            Log.w(TAG, "closeAppMatrix", error)
        }
        appLayerOpen = false
    }

    /**
     * Last holder has left. Official example: stop drawing, [GlyphMatrixManager.turnOff],
     * then [GlyphMatrixManager.unInit]. Do not open the app-matrix layer from a
     * toy teardown — that left the Phone (3) matrix dark until lock/unlock.
     */
    private fun shutdown() {
        if (releasing && !connected && !bound) return
        generation += 1
        connecting = false
        connected = false
        val session = manager
        manager = null
        matrixLength = 0
        pending.clear()
        if (session == null) {
            releasing = false
            bound = false
            appLayerOpen = false
            return
        }
        releasing = true
        if (appLayerOpen) {
            try {
                session.closeAppMatrix()
            } catch (error: Exception) {
                Log.w(TAG, "closeAppMatrix", error)
            }
            appLayerOpen = false
        }
        try {
            session.turnOff()
        } catch (error: Exception) {
            Log.w(TAG, "turnOff", error)
        }
        try {
            session.unInit()
        } catch (error: Exception) {
            Log.w(TAG, "unInit", error)
        }
        bound = false
        GlyphStatus.report("Released the matrix.")
        // unInit unbinds asynchronously. Wait for onServiceDisconnected before
        // the next init(), with a short fallback if the callback never arrives.
        val settled = generation
        main.postDelayed({
            if (generation == settled && releasing) {
                onSessionEnded("Glyph service released.")
            }
        }, RELEASE_SETTLE_MS)
    }

    private fun failPending(detail: String) {
        Log.e(TAG, detail)
        GlyphStatus.report(detail)
        val waiters = pending.toList()
        pending.clear()
        holders.clear()
        waiters.forEach { it.onError(detail) }
    }

    /** Record that playback opened the app matrix, so shutdown/close can pair it. */
    fun markAppLayerOpen() {
        runOnMain { appLayerOpen = true }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else main.post(block)
    }

    private data class Request(
        val holder: String,
        val onReady: (GlyphMatrixManager, Int) -> Unit,
        val onError: (String) -> Unit,
    )
}
