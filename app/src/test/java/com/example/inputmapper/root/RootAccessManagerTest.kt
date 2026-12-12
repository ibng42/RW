package com.example.inputmapper.root

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootAccessManagerTest {
    @Test fun recognizesRootUid() {
        assertTrue(RootAccessManager.isRootUid("uid=0(root) gid=0(root)"))
        assertTrue(RootAccessManager.isRootUid("uid=0 gid=0"))
    }

    @Test fun rejectsNonRootUid() {
        assertFalse(RootAccessManager.isRootUid("uid=1000(u0_a123) gid=1000"))
        assertFalse(RootAccessManager.isRootUid("permission denied"))
    }
}
