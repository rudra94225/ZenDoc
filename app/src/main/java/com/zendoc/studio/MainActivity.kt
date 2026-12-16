package com.zendoc.studio

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zendoc.studio.ui.ZenDocViewModel
import com.zendoc.studio.ui.ZenScreen
import com.zendoc.studio.ui.screens.EditorScreen
import com.zendoc.studio.ui.screens.HomeScreen
import com.zendoc.studio.ui.screens.PrivacyProofScreen
import com.zendoc.studio.ui.theme.ZenDocTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val vm: ZenDocViewModel = viewModel()
            val state by vm.uiState.collectAsState()

            val photoPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri ->
                if (uri != null) {
                    vm.onImagePicked(uri)
                }
            }

            fun launchPicker() {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }

            ZenDocTheme(
                themePreference = state.themePreference,
                dynamicColor = state.dynamicColor
            ) {
                BackHandler(enabled = state.currentScreen != ZenScreen.HOME) {
                    vm.navigateTo(ZenScreen.HOME)
                }

                when (state.currentScreen) {
                    ZenScreen.HOME -> {
                        HomeScreen(
                            state = state,
                            onPickPhoto = { mode, preset ->
                                vm.startFlow(mode, preset)
                                launchPicker()
                            },
                            onOpenPrivacy = { vm.navigateTo(ZenScreen.PRIVACY) }
                        )
                    }

                    ZenScreen.EDITOR -> {
                        EditorScreen(
                            state = state,
                            onBack = { vm.navigateTo(ZenScreen.HOME) },
                            onChangeImage = { launchPicker() },
                            onSelectPreset = vm::selectPreset,
                            onRotate90 = vm::rotate90,
                            onUpdateDop = vm::updateDopOptions,
                            onUpdateSignature = vm::updateSignatureOptions,
                            onAddCustomPreset = vm::addCustomPreset,
                            onDeleteCustomPreset = vm::deleteCustomPreset,
                            onSave = vm::saveCurrentExport,
                            onShare = {
                                val intent = vm.createShareIntent()
                                if (intent != null) {
                                    startActivity(Intent.createChooser(intent, "Share form-ready file"))
                                }
                            }
                        )
                    }

                    ZenScreen.PRIVACY -> {
                        PrivacyProofScreen(
                            state = state,
                            onBack = { vm.navigateTo(ZenScreen.HOME) },
                            onThemeChange = vm::setThemePreference,
                            onDynamicColorChange = vm::setDynamicColor,
                            onReducedEffectsChange = vm::setReducedEffects
                        )
                    }
                }
            }
        }
    }
}
