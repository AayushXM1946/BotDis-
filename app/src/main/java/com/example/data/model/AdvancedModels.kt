package com.example.data.model

import com.squareup.moshi.JsonClass

/**
 * All 19 dedicated dashboard sections & independently toggleable modules per server.
 */
enum class StudioDashboardSection(
    val key: String,
    val title: String,
    val subtitle: String,
    val toggleablePerServer: Boolean,
    val group: String
) {
    OVERVIEW("overview", "Overview", "Bot KPIs, quick launch & recent activity", false, "Core"),
    BOT_PROFILE("bot_profile", "Bot Profile", "Avatar, banner, username, description & branding", false, "Bot Control"),
    BOT_PRESENCE("bot_presence", "Bot Presence", "Online/Idle/DND & Playing/Listening/Watching", false, "Bot Control"),
    CLOUD_HOSTING("cloud_hosting", "Cloud Hosting", "24/7 containers, CPU/RAM meters, logs & deploy", false, "Cloud & Account"),
    VIP_MEMBERSHIP("vip_membership", "VIP Plans", "Free, Basic, Pro, VIP & Premium limits & pricing", false, "Cloud & Account"),
    API_ACCESS("api_access", "API & Backups", "Scoped SHA-256 API keys & config snapshots", false, "Cloud & Account"),
    WELCOME("welcome", "Welcome", "Greetings, embeds, banners & auto-roles", true, "Community & Roles"),
    AUTO_MODERATION("auto_moderation", "Auto-Mod", "Anti-spam, anti-link, anti-invite, caps, emoji & raid", true, "Moderation & Logging"),
    MODERATION("moderation", "Moderation", "Warn, kick, ban, tempban, slowmode, lock & purge", true, "Moderation & Logging"),
    REACTION_ROLES("reaction_roles", "Reaction Roles", "Emoji reaction self-assignable role panels", true, "Community & Roles"),
    BUTTON_ROLES("button_roles", "Button Roles", "Interactive buttons & dropdown role pickers", true, "Community & Roles"),
    LEVELING("leveling", "Leveling", "XP rates, daily/weekly rewards, badges & leaderboards", true, "Community & Roles"),
    CUSTOM_COMMANDS("custom_commands", "Commands", "Trigger -> Conditions -> Actions -> Response", true, "Core"),
    AUTORESPONDER("autoresponder", "Autoresponder", "Keyword & regex auto-replies with reactions", true, "Core"),
    LOGGING("logging", "Logging", "Message, member, role, channel & voice logs", true, "Moderation & Logging"),
    MUSIC("music", "Music", "17 commands, per-server queues & legal streams", true, "Music & Engagement"),
    TICKETS("tickets", "Tickets", "Category panels, private channels & transcripts", true, "Music & Engagement"),
    GIVEAWAYS("giveaways", "Giveaways", "Auditable SecureRandom draws, entry & reroll", true, "Music & Engagement"),
    POLLS("polls", "Polls & Votes", "Polls, announcements & community suggestions", true, "Music & Engagement"),
    SERVER_STATS("server_stats", "Server Stats", "Per-server channels, roles & member counters", false, "Server & Settings"),
    EMBEDS("embeds", "Embeds", "Visual Discord embed designer & live dispatch", true, "Core"),
    AUTOMATION("automation", "Automation", "Multi-step event trigger -> action pipelines", true, "Core"),
    BOT_SETTINGS("bot_settings", "Bot Settings", "Profile, Keystore vault, roles, runtime & export", false, "Server & Settings"),
    ANALYTICS("analytics", "Analytics", "Real collected telemetry & command usage charts", false, "Server & Settings"),
    AI_BUILDER("ai_builder", "AI Builder", "Describe your bot -> discord.js v14 code & 1-tap deploy", false, "AI & Templates"),
    EXPLORE_TEMPLATES("explore_templates", "Templates", "Browse presets, like templates & publish your bot", false, "AI & Templates"),
    ADMIN_PANEL("admin_panel", "Admin & Safety", "Sticky notes, blocked IDs, reports & account deletion", false, "Cloud & Account")
}

@JsonClass(generateAdapter = true)
data class RolePanelItemSpec(
    val label: String,
    val emoji: String = "⭐",
    val roleId: String,
    val roleName: String = "",
    val buttonStyle: Int = 1 // 1=Primary, 2=Secondary, 3=Success, 4=Danger
)

@JsonClass(generateAdapter = true)
data class LevelRewardSpec(
    val level: Int,
    val roleId: String,
    val roleName: String = ""
)

@JsonClass(generateAdapter = true)
data class CommandConditionSpec(
    val conditionType: String, // HAS_ROLE, IN_CHANNEL, MIN_LEVEL, MESSAGE_CONTAINS, IS_MOD
    val targetValue: String
)

@JsonClass(generateAdapter = true)
data class CommandActionSpec(
    val actionType: String, // ASSIGN_ROLE, REMOVE_ROLE, ADD_REACTION, LOG_EVENT, DM_USER, GRANT_XP
    val targetValue: String
)

@JsonClass(generateAdapter = true)
data class CommandPipelineSpec(
    val aliases: List<String> = emptyList(),
    val conditions: List<CommandConditionSpec> = emptyList(),
    val actions: List<CommandActionSpec> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MusicTrackSpec(
    val id: String,
    val title: String,
    val artist: String = "Unknown Artist",
    val streamUrl: String, // Direct HTTPS legal stream URL (or empty if metadata-only)
    val sourceType: String = "DIRECT_STREAM", // DIRECT_STREAM, RADIO, SPOTIFY_METADATA
    val thumbnailUrl: String = "",
    val durationSec: Int = 0,
    val requestedBy: String = "Studio",
    val lyricsSnippet: String = ""
)

@JsonClass(generateAdapter = true)
data class CustomPermissionRuleSpec(
    val roleId: String,
    val roleName: String,
    val tier: String, // ADMIN, MODERATOR, DJ, SUPPORT, CUSTOM
    val allowedModulesCsv: String = "",
    val allowedCommandsCsv: String = ""
)

enum class MusicLoopMode(val label: String) {
    OFF("Off"),
    TRACK("Repeat One"),
    QUEUE("Repeat Queue")
}

enum class MusicFilterPreset(val label: String) {
    NONE("Flat / Studio"),
    BASSBOOST("Bass Boost"),
    NIGHTCORE("Nightcore"),
    VAPORWAVE("Vaporwave"),
    LOFI("Lo-Fi Warm")
}

object AdvancedBuiltInCommandsCatalog {
    /**
     * Full expanded catalog: original 12 + 17 Music + Utility/Moderation/Engagement commands (40 total executable commands!)
     */
    val all: List<BuiltInCommandBlueprint> = BuiltInCommandsCatalog.all + listOf(
        // nQN & ProBot Utility + Moderation + Engagement Commands
        BuiltInCommandBlueprint("banner", "Fetch a user's Discord profile banner image", CommandTriggerType.SLASH, CommandResponseType.EMBED, "EVERYONE", 3, listOf(CommandArgument("target", "Member to inspect", CommandArgType.USER.name, false)), "User profile banner."),
        BuiltInCommandBlueprint("roleinfo", "Display detailed info about a server role", CommandTriggerType.SLASH, CommandResponseType.EMBED, "EVERYONE", 3, listOf(CommandArgument("role", "Role to inspect", CommandArgType.ROLE.name, true)), "Role details."),
        BuiltInCommandBlueprint("channelinfo", "Display detailed info about a Discord channel", CommandTriggerType.SLASH, CommandResponseType.EMBED, "EVERYONE", 3, listOf(CommandArgument("channel", "Channel to inspect", CommandArgType.CHANNEL.name, false)), "Channel details."),
        BuiltInCommandBlueprint("botinfo", "Show live Discord Bot Studio version, uptime, ping, and modules", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 5, emptyList(), "Bot telemetry summary."),
        BuiltInCommandBlueprint("serverstats", "Show live server member count, channels, roles, and activity", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 10, emptyList(), "Server statistics."),
        BuiltInCommandBlueprint("membercount", "Display the current server member count", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 5, emptyList(), "Live member counter."),
        BuiltInCommandBlueprint("profile", "View your personal XP level, rank, messages, and bio", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 5, listOf(CommandArgument("target", "Member profile", CommandArgType.USER.name, false)), "Member profile card."),
        BuiltInCommandBlueprint("rank", "Display your current Leveling XP rank card", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 5, listOf(CommandArgument("target", "Member rank", CommandArgType.USER.name, false)), "XP Rank card."),
        BuiltInCommandBlueprint("leaderboard", "Show top 10 highest XP members in this server", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 10, emptyList(), "Server XP leaderboard."),
        BuiltInCommandBlueprint("warn", "Issue an official moderation warning to a member", CommandTriggerType.SLASH, CommandResponseType.EMBED, "MODERATE_MEMBERS", 3, listOf(CommandArgument("target", "Member to warn", CommandArgType.USER.name, true), CommandArgument("reason", "Warning reason", CommandArgType.STRING.name, true)), "Member warned."),
        BuiltInCommandBlueprint("warnings", "Inspect warning history for a server member", CommandTriggerType.SLASH, CommandResponseType.EMBED, "MODERATE_MEMBERS", 3, listOf(CommandArgument("target", "Member to check", CommandArgType.USER.name, true)), "Warning history."),
        BuiltInCommandBlueprint("tempban", "Temporarily ban a member for a specified duration in hours", CommandTriggerType.SLASH, CommandResponseType.EMBED, "BAN_MEMBERS", 5, listOf(CommandArgument("target", "Member to tempban", CommandArgType.USER.name, true), CommandArgument("hours", "Ban duration in hours", CommandArgType.INTEGER.name, true), CommandArgument("reason", "Ban reason", CommandArgType.STRING.name, false)), "Temporary ban issued."),
        BuiltInCommandBlueprint("suggest", "Submit a community suggestion for voting", CommandTriggerType.SLASH, CommandResponseType.EMBED, "EVERYONE", 15, listOf(CommandArgument("idea", "Your suggestion", CommandArgType.STRING.name, true)), "Suggestion posted!"),
        BuiltInCommandBlueprint("announce", "Broadcast a styled server announcement embed", CommandTriggerType.SLASH, CommandResponseType.EMBED, "MANAGE_MESSAGES", 5, listOf(CommandArgument("title", "Announcement headline", CommandArgType.STRING.name, true), CommandArgument("message", "Announcement details", CommandArgType.STRING.name, true)), "Announcement published."),
        BuiltInCommandBlueprint("rules", "Display the server's configured rules embed", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 10, emptyList(), "Server rules."),
        BuiltInCommandBlueprint("ticket", "Open a private support ticket channel", CommandTriggerType.SLASH, CommandResponseType.EMBED, "EVERYONE", 15, listOf(CommandArgument("reason", "How can staff help?", CommandArgType.STRING.name, true)), "Support ticket created."),
        // All 17 Music Bot Slash Commands (Legally compliant sources)
        BuiltInCommandBlueprint("play", "Join your voice channel and play a song search or legal HTTPS audio stream", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 2, listOf(CommandArgument("query", "Song title/artist or direct HTTPS MP3/OGG/M4A/Radio URL", CommandArgType.STRING.name, true)), "Queued track."),
        BuiltInCommandBlueprint("join", "Join your current Discord server voice channel", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, emptyList(), "Joined voice channel."),
        BuiltInCommandBlueprint("leave", "Leave the active Discord server voice channel and stop music", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, emptyList(), "Left voice channel."),
        BuiltInCommandBlueprint("pause", "Pause the currently playing track", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, emptyList(), "Playback paused."),
        BuiltInCommandBlueprint("resume", "Resume paused music playback", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, emptyList(), "Playback resumed."),
        BuiltInCommandBlueprint("skip", "Skip to the next track in this server's queue", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, emptyList(), "Skipped track."),
        BuiltInCommandBlueprint("stop", "Stop music playback and clear the active player", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, emptyList(), "Stopped playback."),
        BuiltInCommandBlueprint("queue", "View this server's independent music queue", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 3, emptyList(), "Current server queue."),
        BuiltInCommandBlueprint("nowplaying", "Show interactive Now Playing embed with progress bar and controls", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 3, emptyList(), "Now playing."),
        BuiltInCommandBlueprint("volume", "Set playback volume (0-100%)", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, listOf(CommandArgument("level", "Volume percentage (0-100)", CommandArgType.INTEGER.name, true)), "Volume updated."),
        BuiltInCommandBlueprint("loop", "Cycle repeat mode: Off, Repeat One, or Repeat Queue", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, listOf(CommandArgument("mode", "off, track, or queue", CommandArgType.STRING.name, false)), "Loop mode updated."),
        BuiltInCommandBlueprint("shuffle", "Shuffle all upcoming tracks in this server's queue", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 3, emptyList(), "Queue shuffled."),
        BuiltInCommandBlueprint("clearqueue", "Clear all upcoming tracks from this server's queue", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 3, emptyList(), "Queue cleared."),
        BuiltInCommandBlueprint("remove", "Remove a specific track position from the queue", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, listOf(CommandArgument("position", "Track number in queue (1+)", CommandArgType.INTEGER.name, true)), "Removed track."),
        BuiltInCommandBlueprint("jump", "Jump immediately to a specific track number in the queue", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, listOf(CommandArgument("position", "Track number to jump to", CommandArgType.INTEGER.name, true)), "Jumped to track."),
        BuiltInCommandBlueprint("seek", "Seek to a specific timestamp (seconds) in the active track", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 2, listOf(CommandArgument("seconds", "Position in seconds", CommandArgType.INTEGER.name, true)), "Seeked playback."),
        BuiltInCommandBlueprint("lyrics", "Display configured or track lyrics for the active song", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 5, listOf(CommandArgument("query", "Optional song title", CommandArgType.STRING.name, false)), "Track lyrics."),
        BuiltInCommandBlueprint("filters", "Switch audio filter preset (Flat, Bassboost, Nightcore, Vaporwave, Lo-Fi)", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 3, listOf(CommandArgument("preset", "none, bassboost, nightcore, vaporwave, or lofi", CommandArgType.STRING.name, true)), "Audio filter updated."),
        BuiltInCommandBlueprint("autoplay", "Toggle automatic playlist continuation when the queue ends", CommandTriggerType.BOTH, CommandResponseType.TEXT, "EVERYONE", 3, emptyList(), "Autoplay toggled."),
        // Ultimate 100 Features Commands (#4, #7, #8, #37, #38, #39, #90)
        BuiltInCommandBlueprint("slowmode", "Set slowmode delay (seconds) for the current Discord channel", CommandTriggerType.SLASH, CommandResponseType.TEXT, "MANAGE_CHANNELS", 3, listOf(CommandArgument("seconds", "Cooldown in seconds (0-21600)", CommandArgType.INTEGER.name, true)), "Slowmode updated."),
        BuiltInCommandBlueprint("lock", "Lock the current channel for @everyone", CommandTriggerType.SLASH, CommandResponseType.TEXT, "MANAGE_CHANNELS", 3, emptyList(), "Channel locked."),
        BuiltInCommandBlueprint("unlock", "Unlock the current channel for @everyone", CommandTriggerType.SLASH, CommandResponseType.TEXT, "MANAGE_CHANNELS", 3, emptyList(), "Channel unlocked."),
        BuiltInCommandBlueprint("unban", "Unban a user by Discord User ID", CommandTriggerType.SLASH, CommandResponseType.TEXT, "BAN_MEMBERS", 3, listOf(CommandArgument("user_id", "Discord User ID to unban", CommandArgType.STRING.name, true)), "Member unbanned."),
        BuiltInCommandBlueprint("daily", "Claim your daily XP and Coins streak reward", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 5, emptyList(), "Daily reward claimed!"),
        BuiltInCommandBlueprint("weekly", "Claim your weekly bonus XP and Coins chest", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 5, emptyList(), "Weekly reward claimed!"),
        BuiltInCommandBlueprint("badges", "Inspect unlocked member achievement badges", CommandTriggerType.BOTH, CommandResponseType.EMBED, "EVERYONE", 5, emptyList(), "Achievement badges."),
        BuiltInCommandBlueprint("backup", "Save an encrypted configuration backup snapshot for this bot", CommandTriggerType.SLASH, CommandResponseType.TEXT, "ADMINISTRATOR", 10, listOf(CommandArgument("note", "Backup snapshot label", CommandArgType.STRING.name, false)), "Configuration backup saved.")
    )
}
