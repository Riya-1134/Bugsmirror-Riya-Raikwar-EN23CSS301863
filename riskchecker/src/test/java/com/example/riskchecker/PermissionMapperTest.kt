package com.example.riskchecker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionMapperTest {

    @Test
    fun friendlyName_mapsToItsPermissions() {
        val resolved = PermissionMapper.resolve(listOf("SMS"))

        assertEquals(
            setOf(
                "android.permission.READ_SMS",
                "android.permission.RECEIVE_SMS",
                "android.permission.SEND_SMS"
            ),
            resolved.targets["SMS"]
        )
        assertTrue(resolved.unknownLabels.isEmpty())
    }

    @Test
    fun caseAndExtraSpaces_areIgnored() {
        val resolved = PermissionMapper.resolve(listOf("  camera ", "DRAW  over   other apps"))

        // The labels come back as written in the table, not as typed.
        assertEquals(listOf("Camera", "Draw over other apps"), resolved.targets.keys.toList())
    }

    @Test
    fun fullPermissionName_isAcceptedForAnyPermission() {
        val resolved = PermissionMapper.resolve(listOf("android.permission.BLUETOOTH_CONNECT"))

        assertEquals(
            setOf("android.permission.BLUETOOTH_CONNECT"),
            resolved.targets["android.permission.BLUETOOTH_CONNECT"]
        )
    }

    @Test
    fun unknownNames_areReturnedAndDoNotThrow() {
        val resolved = PermissionMapper.resolve(listOf("Camera", "Camra", "", "   "))

        assertEquals(listOf("Camera"), resolved.targets.keys.toList())
        assertEquals(listOf("Camra"), resolved.unknownLabels)
    }

    @Test
    fun emptyList_givesEmptyResult() {
        val resolved = PermissionMapper.resolve(emptyList())

        assertTrue(resolved.targets.isEmpty())
        assertTrue(resolved.unknownLabels.isEmpty())
    }
}
