package com.example.riskchecker

import java.util.Locale

/**
 * Turns what the user typed ("Camera", " sms ", "android.permission.CAMERA")
 * into Android permission names.
 *
 * This is plain Kotlin with no Android classes, so it can be unit tested on a PC.
 */
internal object PermissionMapper {

    const val PREFIX = "android.permission."

    /** The table from the task. A linked map keeps the rows in this order. */
    val FRIENDLY_NAMES: Map<String, Set<String>> = linkedMapOf(
        "Camera" to permissions("CAMERA"),
        "Microphone" to permissions("RECORD_AUDIO"),
        "Location" to permissions("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"),
        "Contacts" to permissions("READ_CONTACTS"),
        "SMS" to permissions("READ_SMS", "RECEIVE_SMS", "SEND_SMS"),
        "Phone" to permissions("READ_PHONE_STATE", "CALL_PHONE"),
        "Draw over other apps" to permissions("SYSTEM_ALERT_WINDOW")
    )

    /**
     * @param targets label to show (friendly name or full permission name) -> permissions behind it
     * @param unknownLabels what the user typed that we did not recognise
     */
    class Resolved(
        val targets: Map<String, Set<String>>,
        val unknownLabels: List<String>
    )

    fun resolve(labels: List<String>): Resolved {
        val targets = LinkedHashMap<String, Set<String>>()
        val unknown = ArrayList<String>()

        for (raw in labels) {
            // " draw   over other apps " -> "draw over other apps"
            val text = raw.trim().replace(Regex("\\s+"), " ")
            if (text.isEmpty()) continue

            val friendlyName = findFriendlyName(text)
            if (friendlyName != null) {
                // Use the name from the table ("Camera"), not what the user typed ("camera").
                targets[friendlyName] = FRIENDLY_NAMES.getValue(friendlyName)
            } else if (isFullPermissionName(text)) {
                val fullName = PREFIX + text.substring(PREFIX.length).uppercase(Locale.ROOT)
                targets[fullName] = setOf(fullName)
            } else if (!unknown.contains(text)) {
                unknown.add(text)
            }
        }
        return Resolved(targets, unknown)
    }

    private fun findFriendlyName(text: String): String? {
        return FRIENDLY_NAMES.keys.firstOrNull { it.equals(text, ignoreCase = true) }
    }

    /** True for "android.permission.SOMETHING" (any permission, not only the table). */
    private fun isFullPermissionName(text: String): Boolean {
        return text.length > PREFIX.length &&
            text.startsWith(PREFIX, ignoreCase = true) &&
            !text.contains(" ")
    }

    private fun permissions(vararg shortNames: String): Set<String> {
        return shortNames.map { PREFIX + it }.toSet()
    }
}
