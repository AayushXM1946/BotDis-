package com.example.data.model

import com.example.data.local.BotTemplateEntity

/**
 * 20 ready T-Rex mascot avatar presets for ReXTer bot customization.
 */
data class RexterAvatarPreset(
    val id: String,
    val name: String,
    val primaryHex: Long,
    val accentHex: Long,
    val badgeTag: String
)

data class BotStylePreset(
    val key: String,
    val label: String,
    val description: String,
    val defaultPrefix: String,
    val embedColorHex: String,
    val welcomeEnabled: Boolean,
    val moderationEnabled: Boolean,
    val starterCommands: List<String>
)

object ReXTerPresets {
    const val AVATAR_URI_PREFIX = "rexter://avatar/"

    val twentyRexAvatars: List<RexterAvatarPreset> = listOf(
        RexterAvatarPreset("rex_cyber", "Cyber Rex", 0xFF00FFFF, 0xFF0A192F, "CYB"),
        RexterAvatarPreset("rex_neon", "Neon Rex", 0xFF00E5FF, 0xFF1A103D, "NEO"),
        RexterAvatarPreset("rex_dj", "DJ Rex", 0xFF1DB954, 0xFF0D2118, "DJ"),
        RexterAvatarPreset("rex_mod", "Guard Rex", 0xFFF23F43, 0xFF2B1014, "MOD"),
        RexterAvatarPreset("rex_gamer", "Gamer Rex", 0xFF5865F2, 0xFF161A3A, "GG"),
        RexterAvatarPreset("rex_study", "Scholar Rex", 0xFFF0B232, 0xFF2B2009, "EDU"),
        RexterAvatarPreset("rex_pixel", "Pixel Rex", 0xFF22D3EE, 0xFF0D2532, "8BIT"),
        RexterAvatarPreset("rex_gold", "Gold Rex", 0xFFFFD700, 0xFF261E04, "VIP"),
        RexterAvatarPreset("rex_frost", "Frost Rex", 0xFF7DD3FC, 0xFF0E2538, "ICE"),
        RexterAvatarPreset("rex_plasma", "Plasma Rex", 0xFFE879F9, 0xFF2D1038, "PLS"),
        RexterAvatarPreset("rex_holo", "Holo Rex", 0xFF34D399, 0xFF0B2A21, "HLO"),
        RexterAvatarPreset("rex_stealth", "Stealth Rex", 0xFF94A3B8, 0xFF0F172A, "STL"),
        RexterAvatarPreset("rex_turbo", "Turbo Rex", 0xFFFB923C, 0xFF301607, "TRB"),
        RexterAvatarPreset("rex_synth", "Synth Rex", 0xFFF472B6, 0xFF341025, "SYN"),
        RexterAvatarPreset("rex_laser", "Laser Rex", 0xFFEF4444, 0xFF2E0B0B, "LZR"),
        RexterAvatarPreset("rex_cosmic", "Cosmic Rex", 0xFFA78BFA, 0xFF1D133B, "SPC"),
        RexterAvatarPreset("rex_emerald", "Emerald Rex", 0xFF10B981, 0xFF08271E, "EMR"),
        RexterAvatarPreset("rex_crimson", "Crimson Rex", 0xFFFB7185, 0xFF310D17, "CRM"),
        RexterAvatarPreset("rex_royal", "Royal Rex", 0xFF38BDF8, 0xFF092338, "RYL"),
        RexterAvatarPreset("rex_byte", "Byte Rex", 0xFF4ADE80, 0xFF0B2616, "DEV")
    )

    fun findAvatar(idOrUri: String?): RexterAvatarPreset? {
        if (idOrUri.isNullOrBlank()) return null
        val key = idOrUri.removePrefix(AVATAR_URI_PREFIX)
        return twentyRexAvatars.firstOrNull { it.id == key }
    }

    val botStyles: List<BotStylePreset> = listOf(
        BotStylePreset(
            key = "GAMING",
            label = "Gaming",
            description = "Squad games, XP ranks, voice logs, memes & tournaments",
            defaultPrefix = "!",
            embedColorHex = "#00FFFF",
            welcomeEnabled = true,
            moderationEnabled = true,
            starterCommands = listOf("ping", "help", "rank", "leaderboard", "rps", "tictactoe", "trivia", "meme", "8ball", "play")
        ),
        BotStylePreset(
            key = "MUSIC",
            label = "Music",
            description = "17 legal music commands, queues, filters, lyrics & DJ roles",
            defaultPrefix = "m!",
            embedColorHex = "#1DB954",
            welcomeEnabled = false,
            moderationEnabled = false,
            starterCommands = listOf("play", "pause", "resume", "skip", "stop", "queue", "nowplaying", "volume", "loop", "shuffle", "lyrics", "filters", "autoplay")
        ),
        BotStylePreset(
            key = "STUDY",
            label = "Study",
            description = "Reminders, AFK focus mode, AI tutor, polls, timers & translation",
            defaultPrefix = "s!",
            embedColorHex = "#F0B232",
            welcomeEnabled = true,
            moderationEnabled = false,
            starterCommands = listOf("help", "ai", "ai-quiz", "ai-translate", "remind", "timer", "afk", "calc", "define", "poll")
        ),
        BotStylePreset(
            key = "COMMUNITY",
            label = "Community",
            description = "Welcomes, tickets, giveaways, suggestions, reaction roles & XP",
            defaultPrefix = "!",
            embedColorHex = "#00FFFF",
            welcomeEnabled = true,
            moderationEnabled = true,
            starterCommands = listOf("welcome", "ticket", "suggest", "poll", "rank", "leaderboard", "daily", "balance", "rules", "serverinfo")
        ),
        BotStylePreset(
            key = "FUN",
            label = "Fun & Economy",
            description = "Memes, jokes, mini-games, coins economy, shop, daily & badges",
            defaultPrefix = "?",
            embedColorHex = "#E879F9",
            welcomeEnabled = false,
            moderationEnabled = false,
            starterCommands = listOf("meme", "joke", "8ball", "coinflip", "dice", "slots", "blackjack", "balance", "work", "daily", "shop", "ai-meme")
        ),
        BotStylePreset(
            key = "MODERATION",
            label = "Moderation",
            description = "Full ProBot + Sapphire shield: warn, ban, tempban, slowmode & logs",
            defaultPrefix = ".",
            embedColorHex = "#F23F43",
            welcomeEnabled = true,
            moderationEnabled = true,
            starterCommands = listOf("warn", "warnings", "kick", "ban", "tempban", "unban", "timeout", "clear", "slowmode", "lock", "unlock", "setup-logs")
        ),
        BotStylePreset(
            key = "ALL_IN_ONE",
            label = "All-in-One",
            description = "Complete ReXTer ecosystem with AI, Music, Games, Economy & AutoMod",
            defaultPrefix = "!",
            embedColorHex = "#00FFFF",
            welcomeEnabled = true,
            moderationEnabled = true,
            starterCommands = emptyList()
        )
    )

    val commandCategories: List<String> = listOf(
        "All", "General", "Fun", "Games", "Music", "Moderation", "Tickets", "Economy", "Levels", "Utility", "AI", "Setup"
    )

    val curatedExploreTemplates: List<BotTemplateEntity> = listOf(
        BotTemplateEntity(
            name = "ReXTer Ultimate All-in-One",
            makerName = "ReXTer Team",
            style = "ALL_IN_ONE",
            description = "Complete flagship setup: AI chat & image gen, 17 music commands, Sapphire automod, ProBot leveling, Economy & Tickets.",
            avatarPresetId = "rex_cyber",
            prefix = "!",
            commandsCsv = "ping,help,ai,imagine,play,nowplaying,warn,kick,ban,rank,balance,daily,ticket,meme,rps",
            likesCount = 1280,
            usesCount = 4320,
            isFeatured = true,
            isBuiltIn = true
        ),
        BotTemplateEntity(
            name = "Cyber Gaming Arena",
            makerName = "RexSquad",
            style = "GAMING",
            description = "Built for gaming clans with XP leaderboards, mini-games (/rps, /trivia, /blackjack), AFK & clan auto-roles.",
            avatarPresetId = "rex_gamer",
            prefix = "!",
            commandsCsv = "ping,rank,leaderboard,rps,tictactoe,trivia,blackjack,slots,meme,afk,serverinfo",
            likesCount = 840,
            usesCount = 2690,
            isFeatured = true,
            isBuiltIn = true
        ),
        BotTemplateEntity(
            name = "DJ Neon Legal Music Bot",
            makerName = "SynthWave",
            style = "MUSIC",
            description = "Legal HTTPS stream player & Spotify metadata lookup with /play, /queue, /filters, /lyrics, /loop & DJ roles.",
            avatarPresetId = "rex_dj",
            prefix = "m!",
            commandsCsv = "play,pause,resume,skip,stop,queue,nowplaying,volume,loop,shuffle,lyrics,filters,autoplay",
            likesCount = 720,
            usesCount = 2110,
            isFeatured = true,
            isBuiltIn = true
        ),
        BotTemplateEntity(
            name = "Study Focus & AI Tutor",
            makerName = "ScholarLab",
            style = "STUDY",
            description = "Gemini-powered study helper (/ai, /ai-quiz, /ai-translate, /ai-code), countdown timers, reminders & AFK study mode.",
            avatarPresetId = "rex_study",
            prefix = "s!",
            commandsCsv = "help,ai,ai-quiz,ai-translate,ai-code,remind,timer,afk,calc,define,poll",
            likesCount = 590,
            usesCount = 1480,
            isFeatured = false,
            isBuiltIn = true
        ),
        BotTemplateEntity(
            name = "Sentinel Pro Moderation",
            makerName = "ShieldOps",
            style = "MODERATION",
            description = "Zero-tolerance auto-mod shield with anti-raid, anti-invite, bad-word filter, tempbans, channel lock & full audit logs.",
            avatarPresetId = "rex_mod",
            prefix = ".",
            commandsCsv = "warn,warnings,kick,ban,tempban,unban,timeout,clear,slowmode,lock,unlock,setup-antispam,setup-logs",
            likesCount = 670,
            usesCount = 1940,
            isFeatured = true,
            isBuiltIn = true
        ),
        BotTemplateEntity(
            name = "Coin Tycoon Economy",
            makerName = "VaultMaster",
            style = "FUN",
            description = "Full Discord economy loop with wallet/bank, /work, /beg, /rob, /shop, /buy, /daily streaks & casino games.",
            avatarPresetId = "rex_gold",
            prefix = "$",
            commandsCsv = "balance,work,beg,rob,deposit,withdraw,transfer,shop,buy,inventory,crime,daily,weekly,slots,blackjack",
            likesCount = 510,
            usesCount = 1320,
            isFeatured = false,
            isBuiltIn = true
        ),
        BotTemplateEntity(
            name = "Creator Community Hub",
            makerName = "StudioHost",
            style = "COMMUNITY",
            description = "Welcome cards, button role menus, private support tickets, community suggestions, polls & giveaways.",
            avatarPresetId = "rex_holo",
            prefix = "!",
            commandsCsv = "help,rules,ticket,suggest,poll,announce,rank,leaderboard,setup-welcome,setup-tickets",
            likesCount = 430,
            usesCount = 1150,
            isFeatured = false,
            isBuiltIn = true
        ),
        BotTemplateEntity(
            name = "Gemini Creative Studio Bot",
            makerName = "ReXTer AI",
            style = "FUN",
            description = "Showcase all AI features inside Discord: /ai, /ai-story, /ai-meme, /ai-quiz, /ai-code & /imagine art generation.",
            avatarPresetId = "rex_plasma",
            prefix = "?",
            commandsCsv = "ai,ai-story,ai-meme,ai-quiz,ai-code,ai-translate,imagine,meme,joke",
            likesCount = 915,
            usesCount = 2980,
            isFeatured = true,
            isBuiltIn = true
        )
    )
}

data class ReXTerCommandSpec(
    val blueprint: BuiltInCommandBlueprint,
    val category: String
)

object ReXTerCommandsCatalog {
    private val categoryMap = mapOf(
        // General
        "ping" to "General", "help" to "General", "botinfo" to "General", "info" to "General",
        "invite" to "General", "support" to "General", "uptime" to "General", "rules" to "General",
        // Moderation
        "clear" to "Moderation", "kick" to "Moderation", "ban" to "Moderation", "timeout" to "Moderation",
        "warn" to "Moderation", "warnings" to "Moderation", "tempban" to "Moderation", "unban" to "Moderation",
        "slowmode" to "Moderation", "lock" to "Moderation", "unlock" to "Moderation",
        // Tickets & Community
        "ticket" to "Tickets", "suggest" to "General", "announce" to "General", "poll" to "General",
        // Levels
        "profile" to "Levels", "rank" to "Levels", "leaderboard" to "Levels", "badges" to "Levels",
        // Utility
        "userinfo" to "Utility", "serverinfo" to "Utility", "avatar" to "Utility", "banner" to "Utility",
        "roleinfo" to "Utility", "channelinfo" to "Utility", "serverstats" to "Utility", "membercount" to "Utility",
        "say" to "Utility", "embed" to "Utility", "backup" to "Setup",
        // Economy
        "daily" to "Economy", "weekly" to "Economy",
        // Music
        "play" to "Music", "pause" to "Music", "resume" to "Music", "skip" to "Music",
        "stop" to "Music", "queue" to "Music", "nowplaying" to "Music", "volume" to "Music",
        "loop" to "Music", "shuffle" to "Music", "clearqueue" to "Music", "remove" to "Music",
        "jump" to "Music", "seek" to "Music", "lyrics" to "Music", "filters" to "Music", "autoplay" to "Music"
    )

    private val extraReXTerCommands: List<ReXTerCommandSpec> = listOf(
        // General
        cmd("info", "General", "View ReXTer bot overview, active modules, and developer stats"),
        cmd("invite", "General", "Get the official OAuth2 invite link to add this bot to any server"),
        cmd("support", "General", "Display support desk and server rules info"),
        cmd("uptime", "General", "Show exact live Gateway session uptime and heartbeat ping"),

        // Fun
        cmd("meme", "Fun", "Drop a fresh coding & gaming meme embed in chat"),
        cmd("joke", "Fun", "Tell a clean developer or community joke"),
        cmd("dadjoke", "Fun", "Send a classic pun-filled dad joke"),
        cmd("8ball", "Fun", "Ask the Magic 8-Ball a yes/no question", listOf(arg("question", "Your question", true))),
        cmd("coinflip", "Fun", "Flip a coin — Heads or Tails"),
        cmd("dice", "Fun", "Roll a multi-sided dice (default 6)", listOf(intArg("sides", "Number of sides (2-100)", false))),
        cmd("random", "Fun", "Pick a random number between min and max", listOf(intArg("max", "Maximum value (default 100)", false))),
        cmd("choose", "Fun", "Pick randomly from comma-separated choices", listOf(arg("options", "Comma separated options", true))),
        cmd("roast", "Fun", "Send a lighthearted friendly roast", listOf(userArg("target", "Member to roast", false))),
        cmd("compliment", "Fun", "Send a wholesome compliment to a member", listOf(userArg("target", "Member to praise", false))),
        cmd("ship", "Fun", "Check fun compatibility percentage between two members", listOf(userArg("target", "Second member", true))),
        cmd("truth", "Fun", "Get a Truth prompt for Truth or Dare"),
        cmd("dare", "Fun", "Get a safe, fun Dare challenge"),
        cmd("wouldyourather", "Fun", "Post an interactive Would You Rather dilemma"),
        cmd("riddle", "Fun", "Challenge the server with a brain-teaser riddle"),
        cmd("fact", "Fun", "Share a fascinating science, gaming, or dino fact"),
        cmd("quote", "Fun", "Post an inspiring creator/gamer quote"),

        // Games
        cmd("rps", "Games", "Play Rock Paper Scissors vs the bot", listOf(arg("choice", "rock, paper, or scissors", true))),
        cmd("tictactoe", "Games", "Start a live Tic-Tac-Toe board in chat", listOf(userArg("opponent", "Optional opponent", false))),
        cmd("guessthenumber", "Games", "Guess a secret number from 1-10", listOf(intArg("guess", "Your guess (1-10)", true))),
        cmd("trivia", "Games", "Play a fast multi-topic trivia round"),
        cmd("mathquiz", "Games", "Solve a quick mental math challenge"),
        cmd("slots", "Games", "Spin the 3-reel Discord emoji slot machine"),
        cmd("blackjack", "Games", "Deal a quick hand of Blackjack against ReXTer"),
        cmd("highlow", "Games", "Guess if the next mystery card is Higher or Lower", listOf(arg("guess", "higher or lower", false))),

        // Economy
        cmd("balance", "Economy", "Check your Wallet, Bank balance, and net worth", listOf(userArg("target", "Member to inspect", false))),
        cmd("work", "Economy", "Work a shift to earn Coins (cooldown 60s)"),
        cmd("beg", "Economy", "Try your luck begging for spare Coins"),
        cmd("rob", "Economy", "Attempt to steal Wallet coins from a member", listOf(userArg("target", "Target member", true))),
        cmd("deposit", "Economy", "Move Coins from your Wallet into safe Bank storage", listOf(intArg("amount", "Coins to deposit", true))),
        cmd("withdraw", "Economy", "Withdraw Coins from your Bank to Wallet", listOf(intArg("amount", "Coins to withdraw", true))),
        cmd("transfer", "Economy", "Send Coins to another member", listOf(userArg("target", "Recipient", true), intArg("amount", "Amount", true))),
        cmd("shop", "Economy", "Browse ReXTer Coin Shop items and perks"),
        cmd("buy", "Economy", "Purchase an item from the Coin Shop", listOf(arg("item", "Item name (e.g. vip-badge, shield)", true))),
        cmd("inventory", "Economy", "Inspect your purchased Shop items and collectibles"),
        cmd("crime", "Economy", "Take a high-risk heist for bonus Coins (or fine!)"),

        // Utility
        cmd("remind", "Utility", "Schedule a reminder sent back to this channel", listOf(intArg("minutes", "Minutes from now", true), arg("message", "Reminder note", true))),
        cmd("afk", "Utility", "Set your AFK status so mentions auto-notify others", listOf(arg("reason", "AFK reason", false))),
        cmd("timer", "Utility", "Start a channel countdown timer in seconds", listOf(intArg("seconds", "Seconds (5-300)", true), arg("label", "Timer label", false))),
        cmd("calc", "Utility", "Evaluate a math expression safely (e.g. 24 * 7 + 12)", listOf(arg("expression", "Math expression", true))),
        cmd("password", "Utility", "Generate a cryptographically random password (ephemeral)", listOf(intArg("length", "Length (8-32)", false))),
        cmd("define", "Utility", "Look up a concise Discord & tech glossary definition", listOf(arg("term", "Term to define", true))),
        cmd("countdown", "Utility", "Show countdown status for an event", listOf(arg("event", "Event title", true))),

        // AI (Powered by Firebase AI Logic / Gemini)
        cmd("ai", "AI", "Ask Gemini AI anything directly inside Discord", listOf(arg("prompt", "Your question or prompt", true))),
        cmd("ai-story", "AI", "Generate a creative short story with Gemini AI", listOf(arg("topic", "Story theme", true))),
        cmd("ai-meme", "AI", "Generate a custom clever meme caption via Gemini", listOf(arg("topic", "Meme topic", true))),
        cmd("ai-quiz", "AI", "Generate a fresh multiple-choice quiz question via Gemini", listOf(arg("topic", "Quiz subject", false))),
        cmd("ai-code", "AI", "Generate a clean code snippet via Gemini AI", listOf(arg("task", "Describe what to code", true))),
        cmd("ai-translate", "AI", "Translate text accurately using Gemini AI", listOf(arg("text", "Text to translate (e.g. 'to Spanish: hello')", true))),
        cmd("imagine", "AI", "Generate custom AI artwork using Gemini Image Generation", listOf(arg("prompt", "Image description", true))),

        // Setup & Automation Slash Shortcuts
        cmd("setup-welcome", "Setup", "Quick-enable Welcome messages in the current channel", listOf(arg("message", "Custom welcome message", false)), perm = "ADMINISTRATOR"),
        cmd("setup-logs", "Setup", "Set the current channel as the live Audit & Event Log channel", perm = "ADMINISTRATOR"),
        cmd("setup-autorole", "Setup", "Assign an automatic join role for new members", listOf(CommandArgument("role", "Role to auto-assign", CommandArgType.ROLE.name, true)), perm = "ADMINISTRATOR"),
        cmd("setup-tickets", "Setup", "Enable Support Tickets and use this channel as panel channel", perm = "ADMINISTRATOR"),
        cmd("setup-levels", "Setup", "Toggle XP leveling system on/off via slash command", perm = "ADMINISTRATOR"),
        cmd("setup-antispam", "Setup", "Enable Anti-Spam burst protection", perm = "ADMINISTRATOR"),
        cmd("setup-antilink", "Setup", "Enable Anti-Link & Anti-Invite protection", perm = "ADMINISTRATOR"),
        cmd("setup-badwords", "Setup", "Configure comma-separated blocked words filter", listOf(arg("words", "Comma-separated bad words", true)), perm = "ADMINISTRATOR")
    )

    val allWithCategory: List<ReXTerCommandSpec> =
        AdvancedBuiltInCommandsCatalog.all.map { bp ->
            ReXTerCommandSpec(bp, categoryMap[bp.name] ?: "General")
        } + extraReXTerCommands

    val allBlueprints: List<BuiltInCommandBlueprint> = allWithCategory.map { it.blueprint }

    fun categoryForCommand(name: String): String =
        allWithCategory.firstOrNull { it.blueprint.name.equals(name, ignoreCase = true) }?.category ?: "Custom"

    private fun arg(name: String, desc: String, req: Boolean) =
        CommandArgument(name, desc, CommandArgType.STRING.name, req)

    private fun intArg(name: String, desc: String, req: Boolean) =
        CommandArgument(name, desc, CommandArgType.INTEGER.name, req)

    private fun userArg(name: String, desc: String, req: Boolean) =
        CommandArgument(name, desc, CommandArgType.USER.name, req)

    private fun cmd(
        name: String,
        category: String,
        description: String,
        args: List<CommandArgument> = emptyList(),
        perm: String = "EVERYONE"
    ) = ReXTerCommandSpec(
        blueprint = BuiltInCommandBlueprint(
            name = name,
            description = description,
            triggerType = CommandTriggerType.BOTH,
            responseType = CommandResponseType.EMBED,
            requiredPermission = perm,
            cooldownSeconds = if (category == "AI") 8 else 3,
            arguments = args,
            responseTemplate = description
        ),
        category = category
    )
}
