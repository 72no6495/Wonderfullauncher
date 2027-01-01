package com.wonderful.launcher.data


import org.junit.Test
import org.junit.Assert.*

class DeepCleanTest {
    @Test fun parses() {
        assertEquals(listOf("com.a", "com.b:push"), DeepClean.parseProcesses("NAME\ncom.a\n\n com.b:push \ncom.a\n"))
    }
    @Test fun safety() {
        assertTrue(DeepClean.safe("com.google.android.youtube"))
        assertTrue(DeepClean.safe("com.x:remote"))
        assertFalse(DeepClean.safe("com.x; rm -rf /"))
        assertFalse(DeepClean.safe("\$(id)"))
        assertFalse(DeepClean.safe(""))
        assertFalse(DeepClean.safe("a:b:c"))
    }
    @Test fun targetsFilter() {
        val t = DeepClean.targets(
            listOf("com.a", "com.a:svc", "com.keep", "system_server", "com.evil;x", "com.b"),
            setOf("com.a", "com.keep", "com.b", "com.evil;x"), setOf("com.keep"),
        )
        assertEquals(listOf("com.a", "com.a:svc", "com.b"), t.processes)
        assertEquals(listOf("com.a", "com.b"), t.packages)
    }
    @Test fun script() {
        val t = DeepClean.Targets(listOf("com.a", "com.a:svc"), listOf("com.a"))
        val s = DeepClean.boostScript(t, forceStop = false, root = false)
        assertTrue("send-trim-memory com.a:svc COMPLETE" in s)
        assertFalse("force-stop" in s)
        assertFalse("drop_caches" in s)
        assertTrue("kill-all" in s)
        val s2 = DeepClean.boostScript(t, forceStop = true, root = true)
        assertEquals(1, Regex("force-stop com.a ").findAll(s2).count())
        assertTrue("drop_caches" in s2)
    }
}
