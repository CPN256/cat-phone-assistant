package com.catcpn.catphone

data class CatCommandGroup(
    val name: String,
    val supportedExamples: List<String>,
    val plannedExamples: List<String>
)

/**
 * User-facing command catalogue. "Supported" means CAT has a local Android
 * intent/action for the command; Android may still ask the user to confirm it.
 */
object CatCommandCatalog {
    val groups = listOf(
        CatCommandGroup("Assistant", listOf("hello CAT", "help", "stop listening"), listOf("wake word customization", "conversation mode")),
        CatCommandGroup("Apps and phone", listOf("open YouTube", "open camera", "open calculator", "open settings", "go home"), listOf("find contacts by name", "share a file")),
        CatCommandGroup("Web and maps", listOf("search for Uganda news", "visit catcpn.cc.cd", "navigate to Seeta", "weather Kampala"), listOf("summarise a webpage", "compare search results")),
        CatCommandGroup("Calls and messages", listOf("call 0700000000", "text message Hello", "WhatsApp Hello"), listOf("contact lookup", "message dictation with preview")),
        CatCommandGroup("Daily planning", listOf("set alarm for 6:30 AM", "set timer for 5 minutes", "add calendar event team meeting", "take a note buy books"), listOf("recurring reminders", "task lists", "calendar availability")),
        CatCommandGroup("Phone settings", listOf("turn on flashlight", "turn off flashlight", "volume up", "volume down", "Wi-Fi settings", "Bluetooth settings", "display settings", "battery status"), listOf("brightness slider", "ringer profiles", "per-app controls")),
        CatCommandGroup("Information", listOf("what time is it", "what is the date", "battery level"), listOf("weather forecast provider", "news briefing", "unit conversions")),
        CatCommandGroup("Files and productivity", emptyList(), listOf("find documents", "read selected documents aloud", "create documents", "email attachments")),
        CatCommandGroup("Accessibility", emptyList(), listOf("voice typing in supported fields", "larger text shortcuts", "accessibility settings")),
        CatCommandGroup("Smart devices", emptyList(), listOf("control supported smart-home devices through their official integrations"))
    )

    val supportedCommandCount: Int
        get() = groups.sumOf { it.supportedExamples.size }
}
