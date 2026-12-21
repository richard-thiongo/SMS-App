package com.sms.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.sms.app.ui.SmsScreen
import com.sms.app.ui.SmsViewModel
import com.sms.app.ui.theme.SmsTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SmsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleIncomingIntent(intent)

        setContent {
            SmsTheme {
                val state by viewModel.uiState.collectAsState()

                BackHandler(enabled = state.showSettings || state.activeThreadKey != null) {
                    if (state.showSettings) {
                        viewModel.closeSettings()
                    } else {
                        viewModel.closeThread()
                    }
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    viewModel.completePermissionGate()
                }

                val defaultSmsLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    viewModel.refreshAll()
                }

                val pickContactLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickContact()
                ) { uri ->
                    viewModel.handlePickedContactUri(uri)
                }

                val requestSmsPermissions = {
                    val perms = buildList {
                        add(Manifest.permission.READ_SMS)
                        add(Manifest.permission.RECEIVE_SMS)
                        add(Manifest.permission.SEND_SMS)
                        add(Manifest.permission.READ_PHONE_STATE)
                        add(Manifest.permission.READ_CONTACTS)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            add(Manifest.permission.READ_PHONE_NUMBERS)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }.toTypedArray()
                    permissionLauncher.launch(perms)
                }

                val requestDefaultSmsRole = {
                    viewModel.repository.createDefaultSmsRoleIntent()?.let { roleIntent ->
                        defaultSmsLauncher.launch(roleIntent)
                    }
                    Unit
                }

                // Splash stays visible until permission check + initial load completes
                LaunchedEffect(Unit) {
                    if (!viewModel.repository.hasCoreSmsPermissions()) {
                        requestSmsPermissions()
                    } else {
                        viewModel.completePermissionGate()
                    }
                }

                SmsScreen(
                    state = state,
                    onSelectHomeTab = viewModel::selectHomeTab,
                    onOpenConversation = viewModel::openConversation,
                    onTogglePinThreads = viewModel::togglePinThreads,
                    onToggleArchiveThreads = viewModel::toggleArchiveThreads,
                    onMarkThreadsRead = viewModel::markThreadsRead,
                    onBlockSpamThreads = viewModel::blockSpamThreads,
                    onUnblockSender = viewModel::unblockSender,
                    onDeleteThreads = viewModel::deleteThreads,
                    onDeleteMessages = viewModel::deleteMessages,
                    onToggleMessagesBlur = viewModel::toggleMessagesBlur,
                    onScaleMessageTextSize = viewModel::scaleMessageTextSize,
                    onSetMessageTextSizeSp = viewModel::setMessageTextSizeSp,
                    onOpenNewCompose = viewModel::openNewCompose,
                    onCloseThread = viewModel::closeThread,
                    onOpenSettings = viewModel::openSettings,
                    onCloseSettings = viewModel::closeSettings,
                    onToggleBlurBalances = viewModel::toggleBlurBalances,
                    onToggleBalanceBlur = viewModel::toggleBalanceBlur,
                    onSelectContact = viewModel::selectContact,
                    onBrowseContactsClick = { pickContactLauncher.launch(null) },
                    onRecipientChange = viewModel::updateRecipientInput,
                    onMessageChange = viewModel::updateMessageInput,
                    onSendWithSim = viewModel::sendCurrentMessage,
                    onResendWithSim = viewModel::resendFailedMessage,
                    onRequestPermissions = requestSmsPermissions,
                    onRequestDefaultSms = requestDefaultSmsRole,
                    onSaveUserName = viewModel::saveUserName,
                    onDismissNamePrompt = viewModel::dismissNamePrompt,
                    onDismissStatusNotice = viewModel::clearStatusNotice
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAll()
    }
}
