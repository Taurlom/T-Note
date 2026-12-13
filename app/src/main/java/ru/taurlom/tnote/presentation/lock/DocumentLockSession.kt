package ru.taurlom.tnote.presentation.lock

import androidx.compose.runtime.staticCompositionLocalOf

/** In-memory, one-stop exception for an external activity explicitly launched by a document form. */
internal class DocumentLockSession {
    var unlocked: Boolean = false
        private set
    private var externalStopExpected = false

    fun unlock() {
        unlocked = true
    }

    fun launchExternal(launch: () -> Unit) {
        externalStopExpected = unlocked
        try {
            launch()
        } catch (e: Exception) {
            externalStopExpected = false
            throw e
        }
    }

    fun background(deviceLocked: Boolean) {
        if (deviceLocked || !externalStopExpected) unlocked = false
        externalStopExpected = false
    }

    fun resumed() {
        // A cancelled picker or a launch that never stopped us cannot exempt a later Home press.
        externalStopExpected = false
    }
}

internal val LocalDocumentExternalActivity = staticCompositionLocalOf<(() -> Unit) -> Unit> { { it() } }
