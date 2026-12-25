package com.edmsplus.mobile.core.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.edmsplus.mobile.core.designsystem.components.SignaturePoint
import com.edmsplus.mobile.core.designsystem.components.SignatureStroke
import com.edmsplus.mobile.core.designsystem.components.SignatureView
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.platform.ImageDecodeResult
import com.edmsplus.mobile.core.platform.ImageDecoder
import org.koin.compose.koinInject

/** A saved or new signature, drawn (3:1, like the pad) or an image fitted into [modifier]'s box. */
@Composable
fun SignatureArtworkView(artwork: SignatureArtwork, modifier: Modifier = Modifier, contentDescription: String? = null) {
    when (artwork) {
        is SignatureArtwork.Drawn ->
            SignatureView(artwork.strokes.map { stroke -> SignatureStroke(stroke.map { SignaturePoint(it.x, it.y) }) }, modifier)
        is SignatureArtwork.Image -> SignatureImage(artwork.content, modifier, contentDescription)
    }
}

@Composable
fun SignatureImage(content: FileContent.Bytes, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val decoder = koinInject<ImageDecoder>()
    val bitmap by produceState<ImageBitmap?>(null, content) {
        value = (decoder.decode(content.bytes, maxDimensionPx = 1024) as? ImageDecodeResult.Decoded)?.image
    }
    bitmap?.let { Image(it, contentDescription, modifier, contentScale = ContentScale.Fit) }
}
