package com.androidsweeper.app.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.androidsweeper.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

sealed interface ShizukuState {
    data object NotInstalled : ShizukuState
    data object NotRunning : ShizukuState
    data object PermissionRequired : ShizukuState
    data object Connecting : ShizukuState
    data object Ready : ShizukuState
}

class ShizukuBridge(private val context: Context) {

    companion object {
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE_SHIZUKU = 9401
    }

    private val _state = MutableStateFlow<ShizukuState>(ShizukuState.NotInstalled)
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private val _shellUid = MutableStateFlow(-1)
    val shellUid: StateFlow<Int> = _shellUid.asStateFlow()

    @Volatile
    private var shellService: ISweeperShellService? = null

    @Volatile
    private var isBinding = false

    @Volatile
    private var bindingStartedAtMs = 0L

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(context, SweeperShellService::class.java)
        )
            .daemon(false)
            .processNameSuffix("sweeper_shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isBinding = false
            bindingStartedAtMs = 0L
            val stub = ISweeperShellService.Stub.asInterface(service)
            shellService = stub
            if (stub != null) {
                _shellUid.value = runCatching { stub.shellUid }.getOrDefault(-1)
                _state.value = ShizukuState.Ready
            } else {
                _shellUid.value = -1
                _state.value = ShizukuState.NotRunning
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBinding = false
            bindingStartedAtMs = 0L
            shellService = null
            _shellUid.value = -1
            refreshState()
        }

        override fun onBindingDied(name: ComponentName?) {
            isBinding = false
            bindingStartedAtMs = 0L
            shellService = null
            _shellUid.value = -1
            refreshState()
        }

        override fun onNullBinding(name: ComponentName?) {
            isBinding = false
            bindingStartedAtMs = 0L
            shellService = null
            _shellUid.value = -1
            _state.value = ShizukuState.NotRunning
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shellService = null
        isBinding = false
        refreshState()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    refreshState()
                } else {
                    _state.value = ShizukuState.PermissionRequired
                }
            }
        }

    init {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshState()
    }

    fun refreshState() {
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            shellService = null
            isBinding = false
            bindingStartedAtMs = 0L
            _shellUid.value = -1
            _state.value = if (isShizukuAppInstalled()) {
                ShizukuState.NotRunning
            } else {
                ShizukuState.NotInstalled
            }
            return
        }

        if (runCatching { Shizuku.isPreV11() }.getOrDefault(false)) {
            shellService = null
            isBinding = false
            bindingStartedAtMs = 0L
            _shellUid.value = -1
            _state.value = ShizukuState.NotRunning
            return
        }

        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            shellService = null
            isBinding = false
            bindingStartedAtMs = 0L
            _shellUid.value = -1
            _state.value = ShizukuState.PermissionRequired
            return
        }

        if (shellService != null && shellService?.asBinder()?.isBinderAlive == true) {
            if (_shellUid.value < 0) {
                _shellUid.value = runCatching { shellService?.shellUid ?: -1 }.getOrDefault(-1)
            }
            _state.value = ShizukuState.Ready
            return
        }

        if (isBinding && System.currentTimeMillis() - bindingStartedAtMs > 6_000L) {
            isBinding = false
        }

        bindServiceIfNeeded()
    }

    fun requestPermission() {
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            _shellUid.value = -1
            _state.value = if (isShizukuAppInstalled()) {
                ShizukuState.NotRunning
            } else {
                ShizukuState.NotInstalled
            }
            return
        }
        if (runCatching { Shizuku.isPreV11() }.getOrDefault(false)) {
            _shellUid.value = -1
            _state.value = ShizukuState.NotRunning
            return
        }
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (granted) {
            bindServiceIfNeeded()
        } else {
            runCatching {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            }
        }
    }

    private fun bindServiceIfNeeded() {
        val now = System.currentTimeMillis()
        if (isBinding && now - bindingStartedAtMs <= 6_000L) {
            _state.value = ShizukuState.Connecting
            return
        }
        isBinding = true
        bindingStartedAtMs = now
        _state.value = ShizukuState.Connecting
        val result = runCatching {
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        }
        if (result.isFailure) {
            isBinding = false
            bindingStartedAtMs = 0L
            _state.value = ShizukuState.NotRunning
        }
    }

    suspend fun uninstallPackage(packageName: String, isSystemApp: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val service = shellService ?: return@withContext false
            runCatching {
                service.uninstallPackage(packageName, isSystemApp) == 0
            }.getOrDefault(false)
        }

    suspend fun pathExists(path: String): Boolean = withContext(Dispatchers.IO) {
        val service = shellService ?: return@withContext false
        runCatching { service.pathExists(path) }.getOrDefault(false)
    }

    suspend fun getPathSizeBytes(path: String): Long = withContext(Dispatchers.IO) {
        val service = shellService ?: return@withContext 0L
        runCatching { service.getPathSizeBytes(path) }.getOrDefault(0L)
    }

    suspend fun getPathFileCount(path: String): Int = withContext(Dispatchers.IO) {
        val service = shellService ?: return@withContext 0
        runCatching { service.getPathFileCount(path) }.getOrDefault(0)
    }

    suspend fun listChildNames(directoryPath: String): List<String> =
        withContext(Dispatchers.IO) {
            val service = shellService ?: return@withContext emptyList()
            runCatching { service.listChildNames(directoryPath)?.toList().orEmpty() }
                .getOrDefault(emptyList())
        }

    suspend fun deletePath(path: String): Boolean = withContext(Dispatchers.IO) {
        val service = shellService ?: return@withContext false
        runCatching { service.deletePath(path) }.getOrDefault(false)
    }

    suspend fun grantSelfPermissions(): Boolean = withContext(Dispatchers.IO) {
        val service = shellService ?: return@withContext false
        runCatching { service.grantAppOpsPermissions(context.packageName) }.getOrDefault(false)
    }

    suspend fun measureSubdirectoriesBytes(directoryPath: String): Map<String, Long> =
        withContext(Dispatchers.IO) {
            val service = shellService ?: return@withContext emptyMap()
            runCatching {
                val entries = service.measureSubdirectoriesBytes(directoryPath)
                    ?: return@withContext emptyMap()
                val map = HashMap<String, Long>(entries.size)
                for (entry in entries) {
                    val tabIdx = entry.lastIndexOf('\t')
                    if (tabIdx > 0) {
                        val name = entry.substring(0, tabIdx)
                        val bytes = entry.substring(tabIdx + 1).toLongOrNull() ?: 0L
                        map[name] = bytes
                    }
                }
                map
            }.getOrDefault(emptyMap())
        }

    fun isReady(): Boolean =
        _state.value == ShizukuState.Ready && shellService?.asBinder()?.isBinderAlive == true

    fun unbind() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
        runCatching {
            Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
        }
        shellService = null
        isBinding = false
        bindingStartedAtMs = 0L
        _shellUid.value = -1
    }

    private fun isShizukuAppInstalled(): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }
}
