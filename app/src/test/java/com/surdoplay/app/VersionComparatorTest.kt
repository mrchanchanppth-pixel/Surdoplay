package com.surdoplay.app

import com.surdoplay.app.data.update.VersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun detectsNewerSemanticVersions() {
        assertTrue(VersionComparator.isNewer("v1.0.1", "1.0.0"))
        assertTrue(VersionComparator.isNewer("1.2.0", "1.1.9"))
        assertTrue(VersionComparator.isNewer("v1.10.0", "1.2.5"))
        assertTrue(VersionComparator.isNewer("2.0.0", "1.9.9-debug"))
    }

    @Test
    fun rejectsEqualOrOlderVersions() {
        assertFalse(VersionComparator.isNewer("1.0.0", "1.0.0"))
        assertFalse(VersionComparator.isNewer("v1.0.0", "1.0.0-debug"))
        assertFalse(VersionComparator.isNewer("0.9.9", "1.0.0"))
        assertEquals(0, VersionComparator.compare("v1.4", "1.4.0"))
    }
}
