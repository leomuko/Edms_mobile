package com.edmsplus.mobile.feature.documents.scan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.ScanDocument
import com.edmsplus.mobile.core.navigation.Upload
import com.edmsplus.mobile.core.platform.ImagesToPdf
import com.edmsplus.mobile.core.platform.PickResult
import com.edmsplus.mobile.core.platform.rememberDocumentScanner
import com.edmsplus.mobile.core.platform.rememberFilePicker
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.documents.support.InterceptBack
import com.edmsplus.mobile.feature.documents.support.readOrNull
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ScanRoute(key: ScanDocument, navigator: AppNavigator) {
    val viewModel: ScanViewModel = koinViewModel(key = "scan-${key.destinationFolderId}")
    val state by viewModel.state.collectAsState()
    val scanner = rememberDocumentScanner()
    val picker = rememberFilePicker()
    val imagesToPdf: ImagesToPdf = koinInject()
    val scope = rememberCoroutineScope()

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is ScanEffect.RequestScan -> scope.launch { viewModel.onAction(ScanAction.ScanFinished(scanner.scan(effect.maxPages))) }
            ScanEffect.PickPhotos -> scope.launch {
                val pages = (picker.pickPhotos() as? PickResult.Picked)?.files.orEmpty()
                    // One at a time: twenty full-size photos would not fit in memory together.
                    .mapNotNull { file -> readOrNull { file.read() }?.let { imagesToPdf.shrink(it) } }
                viewModel.onAction(ScanAction.PhotosPicked(pages))
            }
            // Back first so Upload sits where the scanner was; Upload ignores a second copy of itself on top.
            ScanEffect.OpenUpload -> {
                navigator.back()
                navigator.navigate(Upload(key.destinationFolderId))
            }
            ScanEffect.Close -> navigator.back()
        }
    }
    InterceptBack { viewModel.onAction(ScanAction.Cancel) }
    ScanScreen(state, viewModel::onAction)
}
