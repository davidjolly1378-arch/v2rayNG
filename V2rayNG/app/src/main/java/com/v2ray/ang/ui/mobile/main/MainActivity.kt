package com.v2ray.ang.ui.mobile.main

import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.enums.PermissionType
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.helper.PermissionHelper
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.vm.ZakiViewModel

/**
 * V2Zaki has exactly one screen. See [ZakiScreen].
 */
class MainActivity : BaseComponentActivity() {

    private val viewModel: ZakiViewModel by viewModels()
    private lateinit var permissionRequester: PermissionHelper

    private val requestVpnPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == RESULT_OK) {
                startCore()
            } else {
                viewModel.markDisconnected()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        permissionRequester = PermissionHelper(this)
        permissionRequester.request(PermissionType.POST_NOTIFICATIONS) {}
    }

    override fun onStart() {
        super.onStart()
        // Every time the app is opened: refresh the subscription(s) and the remaining data.
        viewModel.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    @Composable
    override fun ScreenContent() {
        BackHandler { moveTaskToBack(false) }
        ZakiScreen(viewModel = viewModel, onToggleConnection = ::onToggleConnection)
    }

    private fun onToggleConnection() {
        val state = viewModel.state.value
        if (state.link == ZakiViewModel.Link.Disconnected) {
            if (state.selectedGuid.isNullOrEmpty()) {
                viewModel.showMessage("Add a subscription first.")
                return
            }
            viewModel.markConnecting()
            requestServiceStart()
        } else {
            LauncherManager.stopService(this)
            viewModel.markDisconnected()
        }
    }

    private fun requestServiceStart() {
        if (!SettingsManager.isVpnMode()) {
            startCore()
            return
        }
        val intent = VpnService.prepare(this)
        if (intent == null) startCore() else requestVpnPermission.launch(intent)
    }

    private fun startCore() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            permissionRequester.request(PermissionType.ACCESS_LOCAL_NETWORK) {}
        }
        LauncherManager.startService(this)
    }
}
