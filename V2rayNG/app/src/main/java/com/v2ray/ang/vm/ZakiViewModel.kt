package com.v2ray.ang.vm

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.v2ray.ang.AppConfig
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.handler.SubscriptionUpdater
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * State holder for the single V2Zaki screen.
 *
 * It only reads/writes through the existing handlers (MmkvManager, AngConfigManager, LauncherManager),
 * so the Xray core, the config parsing and the VPN service behave exactly as before.
 * The subscription link itself is never exposed to the UI.
 */
class ZakiViewModel(application: Application) : AndroidViewModel(application) {

    enum class Link { Disconnected, Connecting, Connected }

    /** A server row: name, address and port only. */
    data class ConfigRow(val guid: String, val name: String, val address: String)

    /** Remaining traffic of one subscription. No name and no link, on purpose. */
    data class UsageRow(
        val index: Int,
        val known: Boolean,
        val unlimited: Boolean,
        val remaining: Long,
        val total: Long,
    )

    data class UiState(
        val link: Link = Link.Disconnected,
        val configs: List<ConfigRow> = emptyList(),
        val selectedGuid: String? = null,
        val usage: List<UsageRow> = emptyList(),
        val refreshing: Boolean = false,
        val message: String? = null,
    )

    private val app: Application = application
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var refreshJob: Job? = null
    private var messageJob: Job? = null
    private var connectingJob: Job? = null

    private val serviceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val safeIntent = intent ?: return
            when (safeIntent.getIntExtra("key", 0)) {
                AppConfig.MSG_STATE_RUNNING,
                AppConfig.MSG_STATE_START_SUCCESS -> setLink(Link.Connected)

                AppConfig.MSG_STATE_NOT_RUNNING,
                AppConfig.MSG_STATE_STOP_SUCCESS -> setLink(Link.Disconnected)

                AppConfig.MSG_STATE_START_FAILURE -> {
                    setLink(Link.Disconnected)
                    val detail = safeIntent.getStringExtra("content")
                    showMessage(if (detail.isNullOrBlank()) "Connection failed." else detail)
                }
            }
        }
    }

    init {
        runCatching {
            ContextCompat.registerReceiver(
                app,
                serviceReceiver,
                IntentFilter(AppConfig.BROADCAST_ACTION_ACTIVITY),
                Utils.receiverFlags()
            )
            MessageHelper.sendMsg2Service(app, AppConfig.MSG_REGISTER_CLIENT, "")
        }.onFailure {
            LogUtil.e(AppConfig.TAG, "Failed to register service receiver", it)
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                SettingsManager.initAssets(app, app.assets)
                SubscriptionUpdater.sync(app)
            }.onFailure {
                LogUtil.e(AppConfig.TAG, "Initialization failed", it)
            }
            loadLocal()
        }
    }

    override fun onCleared() {
        runCatching { MessageHelper.sendMsg2Service(app, AppConfig.MSG_UNREGISTER_CLIENT, "") }
        runCatching { app.unregisterReceiver(serviceReceiver) }
        super.onCleared()
    }

    // ---------------------------------------------------------------- connection state

    private fun setLink(link: Link) {
        connectingJob?.cancel()
        _state.update { it.copy(link = link) }
    }

    fun markConnecting() {
        _state.update { it.copy(link = Link.Connecting) }
        connectingJob?.cancel()
        connectingJob = viewModelScope.launch {
            delay(25_000)
            if (_state.value.link == Link.Connecting) {
                _state.update { it.copy(link = Link.Disconnected) }
                showMessage("Connection timed out.")
            }
        }
    }

    fun markDisconnected() = setLink(Link.Disconnected)

    fun showMessage(text: String) {
        _state.update { it.copy(message = text) }
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(4_500)
            _state.update { if (it.message == text) it.copy(message = null) else it }
        }
    }

    // ---------------------------------------------------------------- local data

    /** Reads subscriptions and servers from storage and publishes them to the UI. */
    private suspend fun loadLocal() = withContext(Dispatchers.IO) {
        val usage = mutableListOf<UsageRow>()
        MmkvManager.decodeSubscriptions()
            .filter { it.subscription.url.isNotEmpty() }
            .forEachIndexed { i, sub ->
                val info = sub.subscription.usageInfo
                usage += when {
                    info == null -> UsageRow(i + 1, known = false, unlimited = false, remaining = 0L, total = 0L)
                    info.total <= 0L -> UsageRow(i + 1, known = true, unlimited = true, remaining = 0L, total = 0L)
                    else -> UsageRow(
                        index = i + 1,
                        known = true,
                        unlimited = false,
                        remaining = (info.total - info.used).coerceAtLeast(0L),
                        total = info.total
                    )
                }
            }

        val rows = mutableListOf<ConfigRow>()
        for (guid in MmkvManager.decodeAllServerList()) {
            val profile = MmkvManager.decodeServerConfig(guid) ?: continue
            val host = profile.server.orEmpty()
            val port = profile.serverPort.orEmpty()
            val shownHost = if (host.contains(':') && !host.startsWith("[")) "[$host]" else host
            val address = when {
                host.isBlank() -> ""
                port.isBlank() -> shownHost
                else -> "$shownHost:$port"
            }
            rows += ConfigRow(guid, profile.remarks.ifBlank { host }, address)
        }

        val stored: String? = MmkvManager.getSelectServer()
        var selected: String? = stored
        if (rows.isEmpty()) {
            selected = null
        } else if (rows.none { it.guid == stored }) {
            val first = rows.first().guid
            MmkvManager.setSelectServer(first)
            selected = first
            if (_state.value.link == Link.Connected) LauncherManager.restartService(app)
        }
        val chosen: String? = selected

        _state.update { it.copy(configs = rows, selectedGuid = chosen, usage = usage) }
    }

    fun select(guid: String) {
        if (guid == _state.value.selectedGuid) return
        MmkvManager.setSelectServer(guid)
        _state.update { it.copy(selectedGuid = guid) }
        if (_state.value.link == Link.Connected) LauncherManager.restartService(app)
    }

    // ---------------------------------------------------------------- subscriptions

    /** Called every time the screen is opened: re-downloads each subscription and refreshes usage. */
    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _state.update { it.copy(refreshing = true) }
            withContext(Dispatchers.IO) {
                MmkvManager.decodeSubscriptions()
                    .filter { it.subscription.url.isNotEmpty() }
                    .forEach { sub ->
                        runCatching { AngConfigManager.updateConfigViaSub(sub) }
                            .onFailure { LogUtil.e(AppConfig.TAG, "Subscription refresh failed", it) }
                    }
            }
            loadLocal()
            _state.update { it.copy(refreshing = false) }
        }
    }

    /** Adds one more subscription link. [onResult] receives an error text, or null on success. */
    fun addSubscription(raw: String, onResult: (String?) -> Unit) {
        val url = raw.trim()
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) { tryAdd(url) }
            loadLocal()
            onResult(error)
        }
    }

    private fun tryAdd(url: String): String? {
        if (!Utils.isValidSubUrl(url)) return "Enter a valid link that starts with https://"
        if (MmkvManager.decodeSubscriptions().any { it.subscription.url == url }) {
            return "This subscription is already added."
        }
        return try {
            AngConfigManager.importBatchConfig(url, "", false)
            val sub = MmkvManager.decodeSubscriptions().firstOrNull { it.subscription.url == url }
            when {
                sub == null -> "This link could not be added."
                MmkvManager.decodeServerList(sub.guid).isEmpty() -> {
                    MmkvManager.removeSubscription(sub.guid)
                    "Could not load servers from this link. Check the link and your connection."
                }

                else -> null
            }
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to add subscription", e)
            "Something went wrong. Please try again."
        }
    }

    companion object {
        /** English, locale independent size text such as "37.2 GB". */
        fun formatBytes(bytes: Long): String {
            val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
            var value = bytes.coerceAtLeast(0L).toDouble()
            var i = 0
            while (value >= 1024.0 && i < units.size - 1) {
                value /= 1024.0
                i++
            }
            val text = when {
                i == 0 -> value.toLong().toString()
                value >= 100.0 -> String.format(Locale.US, "%.0f", value)
                value >= 10.0 -> String.format(Locale.US, "%.1f", value)
                else -> String.format(Locale.US, "%.2f", value)
            }
            return "$text ${units[i]}"
        }
    }
}
