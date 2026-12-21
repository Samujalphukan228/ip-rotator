package com.iprotator.app.data

data class ServerConfig(
    /** Stable id used by the UI and the service (never shown to the user). */
    val id: String,
    val name: String,
    val location: String,
    /** Raw WireGuard .conf text, parsed again right before connecting. */
    val raw: String,
    /** True if the config was imported at runtime (can be deleted), false if bundled in assets. */
    val imported: Boolean,
)

private val COUNTRY_FLAGS = mapOf(
    "united states" to "\uD83C\uDDFA\uD83C\uDDF8",
    "usa" to "\uD83C\uDDFA\uD83C\uDDF8",
    "us" to "\uD83C\uDDFA\uD83C\uDDF8",
    "germany" to "\uD83C\uDDE9\uD83C\uDDEA",
    "de" to "\uD83C\uDDE9\uD83C\uDDEA",
    "united kingdom" to "\uD83C\uDDEC\uD83C\uDDE7",
    "uk" to "\uD83C\uDDEC\uD83C\uDDE7",
    "london" to "\uD83C\uDDEC\uD83C\uDDE7",
    "netherlands" to "\uD83C\uDDF3\uD83C\uDDF1",
    "nl" to "\uD83C\uDDF3\uD83C\uDDF1",
    "singapore" to "\uD83C\uDDF8\uD83C\uDDEC",
    "sg" to "\uD83C\uDDF8\uD83C\uDDEC",
    "japan" to "\uD83C\uDDEF\uD83C\uDDF5",
    "jp" to "\uD83C\uDDEF\uD83C\uDDF5",
    "tokyo" to "\uD83C\uDDEF\uD83C\uDDF5",
    "france" to "\uD83C\uDDEB\uD83C\uDDF7",
    "canada" to "\uD83C\uDDE8\uD83C\uDDE6",
    "australia" to "\uD83C\uDDE6\uD83C\uDDFA",
    "india" to "\uD83C\uDDEE\uD83C\uDDF3",
    "brazil" to "\uD83C\uDDE7\uD83C\uDDF7",
    "switzerland" to "\uD83C\uDDE8\uD83C\uDDED",
    "sweden" to "\uD83C\uDDF8\uD83C\uDDEA",
    "finland" to "\uD83C\uDDEB\uD83C\uDDEE",
    "poland" to "\uD83C\uDDF5\uD83C\uDDF1",
    "south korea" to "\uD83C\uDDF0\uD83C\uDDF7",
    "korea" to "\uD83C\uDDF0\uD83C\uDDF7",
    "italy" to "\uD83C\uDDEE\uD83C\uDDF9",
    "spain" to "\uD83C\uDDEA\uD83C\uDDF8",
    "ireland" to "\uD83C\uDDEE\uD83C\uDDEA",
    "austria" to "\uD83C\uDDE6\uD83C\uDDF9",
    "belgium" to "\uD83C\uDDE7\uD83C\uDDEA",
    "norway" to "\uD83C\uDDF3\uD83C\uDDF4",
    "denmark" to "\uD83C\uDDE9\uD83C\uDDF0",
    "uae" to "\uD83C\uDDE6\uD83C\uDDEA",
    "united arab emirates" to "\uD83C\uDDE6\uD83C\uDDEA",
    "turkey" to "\uD83C\uDDF9\uD83C\uDDF7",
    "south africa" to "\uD83C\uDDFF\uD83C\uDDE6",
    "mexico" to "\uD83C\uDDF2\uD83C\uDDFD",
    "argentina" to "\uD83C\uDDE6\uD83C\uDDF7",
    "new zealand" to "\uD83C\uDDF3\uD83C\uDDFF",
    "israel" to "\uD83C\uDDEE\uD83C\uDDF1",
    "czechia" to "\uD83C\uDDE8\uD83C\uDDFF",
    "romania" to "\uD83C\uDDF7\uD83C\uDDF4",
    "portugal" to "\uD83C\uDDF5\uD83C\uDDF9",
    "greece" to "\uD83C\uDDEC\uD83C\uDDF7",
)

fun flagFor(location: String): String {
    val lower = location.trim().lowercase()
    if (lower.isEmpty()) return "\uD83C\uDF10"
    // Exact match first, then first/last word (e.g. "us oregon" -> "us", "oregon us" -> "us").
    COUNTRY_FLAGS[lower]?.let { return it }
    COUNTRY_FLAGS[lower.substringBefore(" ")]?.let { return it }
    COUNTRY_FLAGS[lower.substringAfterLast(" ")]?.let { return it }
    COUNTRY_FLAGS[lower.substringBefore("-")]?.let { return it }
    return "\uD83C\uDF10"
}
