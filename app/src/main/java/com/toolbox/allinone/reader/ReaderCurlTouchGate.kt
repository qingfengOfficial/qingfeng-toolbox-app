package com.toolbox.allinone.reader

/**
 * Avoids starting a horizontal page curl from a vertical-dominant diagonal movement.
 * Before recognition the current displacement must be more horizontal than vertical;
 * after recognition all samples continue to reach Legado's CurlPan so it can settle.
 */
internal object ReaderCurlTouchGate {
    fun shouldFeedCurl(deltaX: Float, deltaY: Float, alreadyRecognized: Boolean): Boolean =
        alreadyRecognized || kotlin.math.abs(deltaX) > kotlin.math.abs(deltaY)
}
