package com.barangayconnect.support;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Safety checks for the destructive MySQL integration-test fixture. */
class TestDatabaseSafetyTest {

    @Test
    void acceptsDedicatedTestSchemaNames() {
        assertDoesNotThrow(() ->
                TestDatabase.validateTestDatabaseName("barangayconnect_test", "barangayconnect"));
        assertDoesNotThrow(() ->
                TestDatabase.validateTestDatabaseName("barangayconnect_desktop_release_test",
                        "barangayconnect"));
    }

    @Test
    void rejectsApplicationDatabaseNames() {
        assertThrows(IllegalArgumentException.class, () ->
                TestDatabase.validateTestDatabaseName("barangayconnect", "barangayconnect_demo"));
        assertThrows(IllegalArgumentException.class, () ->
                TestDatabase.validateTestDatabaseName("barangayconnect_test", "barangayconnect_test"));
    }

    @Test
    void rejectsNamesOutsideTheSafeSchemaPattern() {
        assertThrows(IllegalArgumentException.class, () ->
                TestDatabase.validateTestDatabaseName("barangayconnect_test; DROP DATABASE barangayconnect",
                        "barangayconnect"));
        assertThrows(IllegalArgumentException.class, () ->
                TestDatabase.validateTestDatabaseName("other_test", "barangayconnect"));
    }
}
