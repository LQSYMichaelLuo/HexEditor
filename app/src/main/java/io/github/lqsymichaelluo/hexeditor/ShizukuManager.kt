package io.github.lqsymichaelluo.hexeditor

import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

object ShizukuManager {

    private const val TAG = "ShizukuManager"
    private const val PERMISSION_REQUEST_CODE = 1001

    @Volatile
    private var initialized = false

    private val stateListeners = CopyOnWriteArrayList<(State) -> Unit>()
    private val _state = MutableStateFlow(State())
    val stateFlow: StateFlow<State> = _state.asStateFlow()
    private val _permissionResults = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    val permissionResults: SharedFlow<Boolean> = _permissionResults.asSharedFlow()

    data class State(
        val binderAlive: Boolean = false,
        val permissionGranted: Boolean = false,
        val canRequestPermission: Boolean = false,
        val shizukuVersion: Int = -1,
        val uid: Int = -1
    )

    val currentState: State
        get() = _state.value

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        refreshState()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == PERMISSION_REQUEST_CODE) {
                val granted = grantResult == PackageManager.PERMISSION_GRANTED
                Log.d(TAG, "permission result: ${if (granted) "granted" else "denied"}")
                refreshState()
                _permissionResults.tryEmit(granted)
            }
        }

    fun init() {
        if (initialized) return
        initialized = true

        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)

        refreshState()
    }

    fun destroy() {
        if (!initialized) return
        initialized = false
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
        stateListeners.clear()
    }

    fun refreshState(): State {
        val newState = runCatching { computeState() }.getOrDefault(State())
        _state.value = newState
        stateListeners.forEach { it(newState) }
        return newState
    }

    fun refreshAndGetState(): State = refreshState()

    private fun computeState(): State {
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) return State()

        val version = runCatching { Shizuku.getVersion() }.getOrDefault(-1)
        val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)

        val granted = runCatching {
            if (Shizuku.isPreV11()) false
            else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        val canRequest = if (granted) false
        else runCatching { Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(false)

        return State(
            binderAlive = true,
            permissionGranted = granted,
            canRequestPermission = canRequest,
            shizukuVersion = version,
            uid = uid
        )
    }

    fun observe(listener: (State) -> Unit): () -> Unit {
        stateListeners.add(listener)
        return { stateListeners.remove(listener) }
    }

    fun requestPermission() {
        if (!currentState.binderAlive || currentState.permissionGranted) return
        runCatching {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        }.onFailure {
            Log.e(TAG, "requestPermission failed", it)
        }
    }

    data class ShellResult(
        val exitCode: Int,
        val stdout: String,
        val stderr: String
    ) {
        val isSuccess: Boolean get() = exitCode == 0
    }

    fun execShell(command: String, timeoutSeconds: Long = 10): ShellResult {
        if (!currentState.binderAlive || !currentState.permissionGranted) {
            return ShellResult(-1, "", "Shizuku not available or permission not granted")
        }
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.N_MR1 && currentState.uid == 2000) {
            return ShellResult(-1, "", "ADB mode is unreliable on API 25; use Root mode instead")
        }
        return runCatching {
            val process = newProcessCompat(arrayOf("sh", "-c", command))
            process.outputStream.close()

            val stdout = StringBuilder()
            val stderr = StringBuilder()

            val outThread = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                    lines.forEach { stdout.append(it).append('\n') }
                }
            }.apply { start() }

            val errThread = Thread {
                BufferedReader(InputStreamReader(process.errorStream)).useLines { lines ->
                    lines.forEach { stderr.append(it).append('\n') }
                }
            }.apply { start() }

            val timeoutMs = TimeUnit.SECONDS.toMillis(timeoutSeconds)
            val finished = waitForCompat(process, timeoutMs)
            if (!finished) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    process.destroyForcibly()
                } else {
                    process.destroy()
                }
                return ShellResult(-1, stdout.toString().trim(), "timeout after ${timeoutSeconds}s")
            }

            outThread.join(1000)
            errThread.join(1000)

            ShellResult(
                exitCode = process.exitValue(),
                stdout = stdout.toString().trim(),
                stderr = stderr.toString().trim()
            )
        }.getOrElse {
            Log.e(TAG, "execShell failed: $command", it)
            ShellResult(-1, "", it.message ?: "unknown error")
        }
    }

    private fun waitForCompat(process: Process, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            try {
                process.exitValue()
                return true
            } catch (e: IllegalThreadStateException) {
                try {
                    Thread.sleep(50)
                } catch (ie: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return false
                }
            }
        }
        return false
    }

    private fun newProcessCompat(cmd: Array<String>): Process {
        val clazz = Class.forName("rikka.shizuku.Shizuku")
        val method = clazz.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        return method.invoke(null, cmd, null, null) as Process
    }
}