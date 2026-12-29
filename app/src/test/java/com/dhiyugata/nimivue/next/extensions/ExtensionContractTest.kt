package com.dhiyugata.nimivue.next.extensions

import org.junit.Assert.assertEquals
import org.junit.Test

class ExtensionContractTest {
    @Test fun noFeatureCannotMatch() {
        assertEquals(Assessment.NOT_EXTENSION, ExtensionContract.assess(false, ".Example", 17))
    }
    @Test fun blankClassRejected() {
        assertEquals(Assessment.INCOMPLETE, ExtensionContract.assess(true, " ", 17))
    }
    @Test fun unknownVersionRejected() {
        assertEquals(Assessment.UNKNOWN_VERSION, ExtensionContract.assess(true, ".Example", 99))
        assertEquals(Assessment.UNKNOWN_VERSION, ExtensionContract.assess(true, ".Example", null))
    }
    @Test fun documentedVersionsMatchMetadataOnly() {
        listOf(14, 16, 17).forEach {
            assertEquals(Assessment.METADATA_MATCH, ExtensionContract.assess(true, ".Example", it))
        }
    }
}
