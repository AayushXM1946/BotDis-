package com.example.data.model

import com.squareup.moshi.JsonClass

enum class BotPresenceStatus(val apiValue: String, val label: String) {
    ONLINE("online", "Online"),
    IDLE("idle", "Idle"),
    DND("dnd", "Do Not Disturb"),
    INVISIBLE("invisible", "Invisible");

    companion object {
        fun fromApi(value: String): BotPresenceStatus =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: ONLINE
    }
}

enum class BotActivityType(val apiCode: Int, val label: String) {
    PLAYING(0, "Playing"),
    LISTENING(2, "Listening to"),
    WATCHING(3, "Watching"),
    COMPETING(5, "Competing in");

    companion object {
        fun fromCode(code: Int): BotActivityType =
            entries.firstOrNull { it.apiCode == code } ?: PLAYING
    }
}

enum class CommandTriggerType(val label: String) {
    SLASH("Slash (/)"),
    PREFIX("Prefix"),
    BOTH("Slash & Prefix")
}

enum class CommandResponseType(val label: String) {
    TEXT("Text Reply"),
    EMBED("Rich Embed"),
    INTERACTIVE("Buttons & Menu")
}

enum class CommandArgType(val discordType: Int, val label: String) {
    STRING(3, "Text"),
    INTEGER(4, "Number"),
    BOOLEAN(5, "True/False"),
    USER(6, "Member"),
    CHANNEL(7, "Channel"),
    ROLE(8, "Role")
}

@JsonClass(generateAdapter = true)
data class CommandArgument(
    val name: String,
    val description: String,
    val type: String = CommandArgType.STRING.name,
    val required: Boolean = false
)

@JsonClass(generateAdapter = true)
data class InteractiveButtonSpec(
    val id: String,
    val label: String,
    val style: Int = 1, // 1=Primary, 2=Secondary, 3=Success, 4=Danger
    val replyText: String = ""
)

@JsonClass(generateAdapter = true)
data class SelectMenuOptionSpec(
    val label: String,
    val value: String,
    val description: String = ""
)

@JsonClass(generateAdapter = true)
data class CommandComponentsSpec(
    val buttons: List<InteractiveButtonSpec> = emptyList(),
    val selectPlaceholder: String = "",
    val selectOptions: List<SelectMenuOptionSpec> = emptyList()
)

enum class AutomationTriggerType(val label: String, val gatewayEvent: String) {
    MEMBER_JOIN("Member Joins", "GUILD_MEMBER_ADD"),
    MEMBER_LEAVE("Member Leaves", "GUILD_MEMBER_REMOVE"),
    MESSAGE_SENT("Message Sent", "MESSAGE_CREATE"),
    MESSAGE_DELETED("Message Deleted", "MESSAGE_DELETE"),
    ROLE_ASSIGNED("Member Gets Role", "GUILD_MEMBER_UPDATE"),
    NICKNAME_CHANGED("Member Changes Nickname", "GUILD_MEMBER_UPDATE"),
    REACTION_ADDED("Reaction Added", "MESSAGE_REACTION_ADD"),
    SCHEDULED_EVENT("Scheduled Interval", "SCHEDULED_TICK")
}

enum class AutomationActionType(val label: String) {
    SEND_MESSAGE("Send Message"),
    SEND_EMBED("Send Embed"),
    ASSIGN_ROLE("Assign Role"),
    REMOVE_ROLE("Remove Role"),
    SEND_WELCOME("Send Welcome Message"),
    SEND_GOODBYE("Send Goodbye Message"),
    LOG_EVENT("Log Event"),
    DELETE_MESSAGE("Delete Message")
}

@JsonClass(generateAdapter = true)
data class AutomationActionStep(
    val actionType: String,
    val channelId: String = "",
    val roleId: String = "",
    val messageTemplate: String = "",
    val embedTitle: String = "",
    val embedColorHex: String = "#5865F2"
)

@JsonClass(generateAdapter = true)
data class EmbedFieldSpec(
    val name: String,
    val value: String,
    val inline: Boolean = false
)

@JsonClass(generateAdapter = true)
data class DiscordChannelSummary(
    val id: String,
    val name: String,
    val type: Int = 0 // 0 = GUILD_TEXT
)

@JsonClass(generateAdapter = true)
data class DiscordRoleSummary(
    val id: String,
    val name: String,
    val colorInt: Int = 0
)

/**
 * Least-privilege Discord Permission bitfield flags & OAuth2 invite generator.
 */
enum class DiscordPermissionFlag(val bit: Long, val label: String, val description: String, val recommendedDefault: Boolean) {
    VIEW_CHANNEL(1L shl 10, "View Channels", "Read channels and see server structure", true),
    SEND_MESSAGES(1L shl 11, "Send Messages", "Send replies, embeds, and welcome messages", true),
    EMBED_LINKS(1L shl 14, "Embed Links", "Post rich formatted Discord embeds", true),
    READ_MESSAGE_HISTORY(1L shl 16, "Read Message History", "Read context for prefix commands and purges", true),
    ADD_REACTIONS(1L shl 6, "Add Reactions", "Add voting reactions to polls", true),
    CONNECT(1L shl 20, "Connect to Voice", "Join Discord voice and stage channels", true),
    SPEAK(1L shl 21, "Speak in Voice", "Stream audio in Discord voice channels", true),
    MANAGE_MESSAGES(1L shl 13, "Manage Messages", "Purge messages and run auto-moderation filters", false),
    MANAGE_ROLES(1L shl 28, "Manage Roles", "Assign auto-roles and automation role changes", false),
    KICK_MEMBERS(1L shl 1, "Kick Members", "Run /kick moderation command", false),
    BAN_MEMBERS(1L shl 2, "Ban Members", "Run /ban moderation command", false),
    MODERATE_MEMBERS(1L shl 40, "Timeout Members", "Run /timeout and anti-spam mutes", false);

    companion object {
        fun defaultLeastPrivilegeBitfield(): Long =
            entries.filter { it.recommendedDefault }.fold(0L) { acc, flag -> acc or flag.bit }

        fun hasFlag(bitfield: Long, flag: DiscordPermissionFlag): Boolean =
            (bitfield and flag.bit) != 0L

        fun toggleFlag(bitfield: Long, flag: DiscordPermissionFlag): Long =
            bitfield xor flag.bit

        fun buildOAuth2InviteUrl(applicationId: String, permissionsBitfield: Long): String {
            val cleanId = applicationId.trim()
            return "https://discord.com/oauth2/authorize?client_id=$cleanId&permissions=$permissionsBitfield&scope=bot%20applications.commands"
        }
    }
}

data class BuiltInCommandBlueprint(
    val name: String,
    val description: String,
    val triggerType: CommandTriggerType,
    val responseType: CommandResponseType,
    val requiredPermission: String,
    val cooldownSeconds: Int,
    val arguments: List<CommandArgument>,
    val responseTemplate: String
)

object BuiltInCommandsCatalog {
    val all: List<BuiltInCommandBlueprint> = listOf(
        BuiltInCommandBlueprint(
            name = "ping",
            description = "Check real Discord Gateway heartbeat latency and API responsiveness",
            triggerType = CommandTriggerType.BOTH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = "EVERYONE",
            cooldownSeconds = 3,
            arguments = emptyList(),
            responseTemplate = "Pong! Gateway heartbeat: {latency}ms | Uptime: {uptime}"
        ),
        BuiltInCommandBlueprint(
            name = "help",
            description = "List all enabled slash and prefix commands for this bot",
            triggerType = CommandTriggerType.BOTH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = "EVERYONE",
            cooldownSeconds = 5,
            arguments = emptyList(),
            responseTemplate = "Here are all active commands configured in Discord Bot Studio."
        ),
        BuiltInCommandBlueprint(
            name = "userinfo",
            description = "Inspect a server member's Discord account ID, roles, and join info",
            triggerType = CommandTriggerType.SLASH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = "EVERYONE",
            cooldownSeconds = 5,
            arguments = listOf(
                CommandArgument("target", "Member to inspect (defaults to you)", CommandArgType.USER.name, false)
            ),
            responseTemplate = "Inspecting Discord member profile."
        ),
        BuiltInCommandBlueprint(
            name = "serverinfo",
            description = "Show live Discord server stats, channels, roles, and boost tier",
            triggerType = CommandTriggerType.BOTH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = "EVERYONE",
            cooldownSeconds = 10,
            arguments = emptyList(),
            responseTemplate = "Live server telemetry fetched from Discord API."
        ),
        BuiltInCommandBlueprint(
            name = "avatar",
            description = "Display a high-resolution avatar for yourself or a selected member",
            triggerType = CommandTriggerType.SLASH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = "EVERYONE",
            cooldownSeconds = 3,
            arguments = listOf(
                CommandArgument("target", "Member whose avatar to display", CommandArgType.USER.name, false)
            ),
            responseTemplate = "High-resolution Discord avatar."
        ),
        BuiltInCommandBlueprint(
            name = "clear",
            description = "Bulk delete between 1 and 100 recent messages in this channel",
            triggerType = CommandTriggerType.SLASH,
            responseType = CommandResponseType.TEXT,
            requiredPermission = "MANAGE_MESSAGES",
            cooldownSeconds = 5,
            arguments = listOf(
                CommandArgument("amount", "Number of messages to delete (1-100)", CommandArgType.INTEGER.name, true)
            ),
            responseTemplate = "Purged {amount} messages."
        ),
        BuiltInCommandBlueprint(
            name = "kick",
            description = "Kick a member from the server with an audit log reason",
            triggerType = CommandTriggerType.SLASH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = "KICK_MEMBERS",
            cooldownSeconds = 5,
            arguments = listOf(
                CommandArgument("target", "Member to kick", CommandArgType.USER.name, true),
                CommandArgument("reason", "Moderation reason", CommandArgType.STRING.name, false)
            ),
            responseTemplate = "Member kicked from server."
        ),
        BuiltInCommandBlueprint(
            name = "ban",
            description = "Ban a member from the server and record it in moderation logs",
            triggerType = CommandTriggerType.SLASH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = "BAN_MEMBERS",
            cooldownSeconds = 5,
            arguments = listOf(
                CommandArgument("target", "Member to ban", CommandArgType.USER.name, true),
                CommandArgument("reason", "Reason for ban", CommandArgType.STRING.name, false)
            ),
            responseTemplate = "Member banned from server."
        ),
        BuiltInCommandBlueprint(
            name = "timeout",
            description = "Temporarily mute a member using Discord communication timeout",
            triggerType = CommandTriggerType.SLASH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = "MODERATE_MEMBERS",
            cooldownSeconds = 5,
            arguments = listOf(
                CommandArgument("target", "Member to time out", CommandArgType.USER.name, true),
                CommandArgument("minutes", "Duration in minutes (1-40320)", CommandArgType.INTEGER.name, true),
                CommandArgument("reason", "Reason for timeout", CommandArgType.STRING.name, false)
            ),
            responseTemplate = "Member placed in timeout."
        ),
        BuiltInCommandBlueprint(
            name = "poll",
            description = "Create an instant interactive poll with reactions in the channel",
            triggerType = CommandTriggerType.SLASH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = "EVERYONE",
            cooldownSeconds = 10,
            arguments = listOf(
                CommandArgument("question", "Poll question to ask", CommandArgType.STRING.name, true),
                CommandArgument("option_a", "First choice", CommandArgType.STRING.name, true),
                CommandArgument("option_b", "Second choice", CommandArgType.STRING.name, true)
            ),
            responseTemplate = "Poll created!"
        ),
        BuiltInCommandBlueprint(
            name = "say",
            description = "Have the bot send a clean announcement message in the channel",
            triggerType = CommandTriggerType.SLASH,
            responseType = CommandResponseType.TEXT,
            requiredPermission = "MANAGE_MESSAGES",
            cooldownSeconds = 3,
            arguments = listOf(
                CommandArgument("message", "Message text to post", CommandArgType.STRING.name, true)
            ),
            responseTemplate = "{message}"
        ),
        BuiltInCommandBlueprint(
            name = "embed",
            description = "Send a rich custom Discord embed directly via slash command",
            triggerType = CommandTriggerType.SLASH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = "MANAGE_MESSAGES",
            cooldownSeconds = 5,
            arguments = listOf(
                CommandArgument("title", "Embed title", CommandArgType.STRING.name, true),
                CommandArgument("description", "Embed body content", CommandArgType.STRING.name, true),
                CommandArgument("color", "Hex color e.g. #5865F2", CommandArgType.STRING.name, false)
            ),
            responseTemplate = "Rich embed posted."
        )
    )
}
