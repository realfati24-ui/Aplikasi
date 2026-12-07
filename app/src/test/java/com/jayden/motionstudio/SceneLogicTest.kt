package com.jayden.motionstudio

import com.jayden.motionstudio.scene.AnimatedFloat
import com.jayden.motionstudio.scene.InterpKind
import com.jayden.motionstudio.scene.Keyframe
import com.jayden.motionstudio.scene.LayerState
import com.jayden.motionstudio.scene.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Jalankan: ./gradlew :app:testDebugUnitTest  (JVM murni, tanpa emulator). Status: NOT RUN di lingkungan pembuat. */
class SceneLogicTest {
    @Test fun noKeysReturnsBase() = assertEquals(5f, AnimatedFloat(5f).valueAt(123), 0f)

    @Test fun linearMidpoint() {
        val a = AnimatedFloat(0f)
        a.setKey(1000, 0f, Keyframe(1000, 0f, InterpKind.LINEAR)); a.setKey(2000, 100f)
        assertEquals(50f, a.valueAt(1500), 1e-3f)
        assertEquals(0f, a.valueAt(0), 0f); assertEquals(100f, a.valueAt(9000), 0f)
    }

    @Test fun holdKeepsValueUntilNextKey() {
        val a = AnimatedFloat(0f)
        a.setKey(0, 1f, Keyframe(0, 1f, InterpKind.HOLD)); a.setKey(1000, 9f)
        assertEquals(1f, a.valueAt(999), 0f); assertEquals(9f, a.valueAt(1000), 0f)
    }

    @Test fun easeInOutIsMonotonicAndSymmetric() {
        val a = AnimatedFloat(0f); a.setKey(0, 0f); a.setKey(1000, 100f)
        assertEquals(50f, a.valueAt(500), 0.1f)
        var prev = -1f
        for (t in 0..1000 step 10) { val v = a.valueAt(t.toLong()); assertTrue(v >= prev - 1e-3f); prev = v }
    }

    @Test fun setKeyAtSameTimeReplacesValue() {
        val a = AnimatedFloat(0f); a.setKey(100, 1f); a.setKey(100, 7f)
        assertEquals(1, a.keys.size); assertEquals(7f, a.keys[0].value, 0f)
    }

    @Test fun glMatrixMatchesOverlayCorners() {
        val s = LayerState(120f, -80f, 1.3f, 0.8f, 37f, 1f); val bw = 400; val bh = 300; val cw = 1080; val ch = 1920
        val m = Transform.clipMatrix(s, bw, bh, cw, ch); val c = Transform.corners(s, bw, bh)
        val uv = arrayOf(-.5f to .5f, .5f to .5f, .5f to -.5f, -.5f to -.5f)
        for (i in 0 until 4) {
            val (u, v) = uv[i]
            val x = (m[0] * u + m[3] * v + m[6]) * cw / 2f; val y = -(m[1] * u + m[4] * v + m[7]) * ch / 2f
            assertEquals(c[i * 2], x, 0.05f); assertEquals(c[i * 2 + 1], y, 0.05f)
        }
    }

    @Test fun hitTestRespectsRotation() {
        val s = LayerState(0f, 0f, 1f, 1f, 90f, 1f)      // 200x100 diputar 90 derajat -> 100 lebar x 200 tinggi
        assertTrue(Transform.hit(s, 200, 100, 0f, 90f)); assertTrue(!Transform.hit(s, 200, 100, 90f, 0f))
    }
}
