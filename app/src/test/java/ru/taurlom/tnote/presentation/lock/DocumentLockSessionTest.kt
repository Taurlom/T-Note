package ru.taurlom.tnote.presentation.lock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentLockSessionTest {
    @Test
    fun `picker round trip keeps unlocked form but next background locks`() {
        val session = DocumentLockSession()
        session.unlock()
        session.launchExternal { }
        session.background(deviceLocked = false)
        assertTrue(session.unlocked)
        session.resumed()
        session.background(deviceLocked = false)
        assertFalse(session.unlocked)
    }

    @Test
    fun `failed and cancelled launches cannot exempt a later background`() {
        val session = DocumentLockSession()
        session.unlock()
        runCatching { session.launchExternal { error("No picker") } }
        session.background(deviceLocked = false)
        assertFalse(session.unlocked)

        session.unlock()
        session.launchExternal { }
        session.resumed()
        session.background(deviceLocked = false)
        assertFalse(session.unlocked)
    }

    @Test
    fun `external launch cannot unlock a locked or recreated session`() {
        val session = DocumentLockSession()
        session.launchExternal { }
        session.background(deviceLocked = false)
        session.resumed()
        assertFalse(session.unlocked)
        session.unlock()
        session.launchExternal { }
        assertFalse(DocumentLockSession().unlocked)
    }

    @Test
    fun `device lock takes precedence and exemption is consumed only once`() {
        val session = DocumentLockSession()
        session.unlock()
        session.launchExternal { }
        session.background(deviceLocked = true)
        assertFalse(session.unlocked)

        session.unlock()
        session.launchExternal { }
        session.background(deviceLocked = false)
        session.background(deviceLocked = false)
        assertFalse(session.unlocked)
    }
}
