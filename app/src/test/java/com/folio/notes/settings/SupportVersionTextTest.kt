package com.folio.notes.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class SupportVersionTextTest {
    @Test fun copiesOnlyVersionNameCodeAndApiLevel() {
        assertEquals(
            "Folio version: 1.2.3-exp.4\nVersion code: 1230004\nAndroid API level: 35",
            SupportVersionText.format("1.2.3-exp.4", 1230004L, 35),
        )
    }

    @Test fun reportsUnknownWhenPackageInfoIsUnavailable() {
        assertEquals(
            "Folio version: unknown\nVersion code: unknown\nAndroid API level: 26",
            SupportVersionText.format(null, null, 26),
        )
    }

    @Test fun keepsVersionCodesLargerThanAnInt() {
        assertEquals(
            "Folio version: 1.2.3\nVersion code: 2147483648\nAndroid API level: 35",
            SupportVersionText.format("1.2.3", 2147483648L, 35),
        )
    }
}
