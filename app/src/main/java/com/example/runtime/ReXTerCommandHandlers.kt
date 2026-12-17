package com.example.runtime

import com.example.ai.AiImageResult
import com.example.ai.ReXTerAiService
import com.example.data.local.BotCommandEntity
import com.example.data.local.BotProjectEntity
import com.example.data.model.StudioJson
import com.example.data.repository.AdvancedModulesRepository
import com.example.data.repository.BotStudioRepository
import com.example.data.repository.EconomyOpResult
import com.example.data.repository.ReXTerRepository
import com.example.discord.DiscordApiResult
import com.example.discord.DiscordRestClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import kotlin.random.Random

/**
 * Modular handler for all ReXTer General, Fun, Games, Economy, Utility, Setup, and Gemini AI commands.
 */
class ReXTerCommandHandlers(
    private val baseRepo: BotStudioRepository,
    private val advRepo: AdvancedModulesRepository,
    private val rexterRepo: ReXTerRepository,
    private val aiService: ReXTerAiService,
    private val restClient: DiscordRestClient
) {
    private val timerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun handle(
        bot: BotProjectEntity,
        cmd: BotCommandEntity,
        rawToken: String,
        guildId: String,
        channelId: String,
        invokerId: String,
        invokerName: String,
        options: Map<String, String>,
        gatewayLatencyMs: Long,
        startedAtMs: Long,
        interactionAppId: String?,
        interactionToken: String?,
        replyHandler: suspend (String?, JSONObject?, JSONArray?, Boolean) -> DiscordApiResult<Unit>
    ): Boolean? {
        val name = cmd.name.trim().lowercase()
        val colorInt = DiscordRestClient.parseHexColorInt(bot.embedColorHex.ifBlank { "#00FFFF" })
        val footerText = bot.embedFooterText.ifBlank { "Made by ReXTer" }

        fun makeEmbed(title: String, description: String): JSONObject = JSONObject().apply {
            put("title", title.take(256))
            put("description", description.take(4096))
            put("color", colorInt)
            put("footer", JSONObject().put("text", footerText))
        }

        val result: DiscordApiResult<Unit> = when (name) {
            // --- General ---
            "info" -> {
                val cmds = baseRepo.getEnabledCommands(bot.id).size
                val servers = baseRepo.getServers(bot.id).size
                replyHandler(
                    null,
                    makeEmbed(
                        "🦖 ${bot.name} — ReXTer Bot Overview",
                        "**Style:** ${bot.style}\n**Prefix:** `${bot.commandPrefix}`\n**Active Commands:** $cmds\n**Connected Servers:** $servers\n**Powered by:** ReXTer Studio & Gemini AI"
                    ),
                    null,
                    false
                )
            }
            "invite" -> {
                val cred = baseRepo.getCredential(bot.id)
                val appId = cred?.applicationId?.ifBlank { "YOUR_APP_ID" } ?: "YOUR_APP_ID"
                val url = "https://discord.com/oauth2/authorize?client_id=$appId&permissions=${bot.permissionsBitfield}&scope=bot%20applications.commands"
                replyHandler(null, makeEmbed("🔗 Invite ${bot.name}", "Add **${bot.name}** to any Discord server:\n$url"), null, false)
            }
            "support" -> {
                val logCfg = advRepo.getLoggingConfig(bot.id)
                replyHandler(
                    null,
                    makeEmbed("🛟 ReXTer Support & Server Guidelines", "**Bot Style:** ${bot.style}\n**Rules Summary:**\n${logCfg.serverRulesText.take(800)}"),
                    null,
                    false
                )
            }
            "uptime" -> {
                val sec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(0L)
                val label = "${sec / 86400}d ${(sec % 86400) / 3600}h ${(sec % 3600) / 60}m ${sec % 60}s"
                replyHandler(null, makeEmbed("⏱ Live Uptime", "**Online For:** $label\n**Gateway Ping:** ${if (gatewayLatencyMs > 0) "${gatewayLatencyMs}ms" else "Connected"}"), null, false)
            }

            // --- Fun ---
            "meme" -> {
                val memes = listOf(
                    "Me: *writes 10 lines of discord.js*\nAlso me: *now calls myself a cloud virtualization architect*",
                    "Discord mods watching chat slow down from 60fps to 0fps after `/slowmode 30` 😎",
                    "That one friend who turns on `/autoplay` and disappears for 4 hours 🎧",
                    "Server owner: 'No bots in #general'\nReXTer T-Rex entering with 90+ commands: 🦖⚡"
                )
                replyHandler(null, makeEmbed("😂 ReXTer Meme Drop", memes.random()), null, false)
            }
            "joke" -> {
                val jokes = listOf(
                    "Why do Java programmers wear glasses? Because they don't C#.",
                    "There are 10 types of people on Discord: those who understand binary and those who mute @everyone.",
                    "Why did the bot cross the voice channel? To join the low-latency guild on the other side!"
                )
                replyHandler(null, makeEmbed("🎭 Joke", jokes.random()), null, false)
            }
            "dadjoke" -> {
                val dads = listOf(
                    "I asked my T-Rex if he wanted to deploy a bot. He said, 'Wait, my arms are too short for the keyboard!'",
                    "Why don't eggs tell jokes on Discord? They'd crack each other up.",
                    "I used to play piano by ear, now I just use `/play`."
                )
                replyHandler(null, makeEmbed("👨 Dad Joke", dads.random()), null, false)
            }
            "8ball" -> {
                val q = options["question"].orEmpty().ifBlank { "Will today be awesome?" }
                val answers = listOf("It is certain.", "Without a doubt.", "Ask again later.", "Very doubtful.", "100% Yes!", "Outlook good.", "Cannot predict now.")
                replyHandler(null, makeEmbed("🎱 Magic 8-Ball", "**Question:** $q\n**Answer:** ${answers.random()}"), null, false)
            }
            "coinflip" -> replyHandler(null, makeEmbed("🪙 Coin Flip", "The coin landed on **${if (Random.nextBoolean()) "HEADS" else "TAILS"}**!"), null, false)
            "dice" -> {
                val sides = options["sides"]?.toIntOrNull()?.coerceIn(2, 100) ?: 6
                val roll = Random.nextInt(1, sides + 1)
                replyHandler(null, makeEmbed("🎲 Dice Roll (d$sides)", "<@$invokerId> rolled **$roll**!"), null, false)
            }
            "random" -> {
                val max = options["max"]?.toIntOrNull()?.coerceIn(2, 1_000_000) ?: 100
                replyHandler(null, makeEmbed("🔢 Random Number (1–$max)", "Picked **${Random.nextInt(1, max + 1)}**!"), null, false)
            }
            "choose" -> {
                val list = options["options"].orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val picked = list.ifEmpty { listOf("Option A", "Option B") }.random()
                replyHandler(null, makeEmbed("🎯 ReXTer Chooses", "I pick: **$picked**"), null, false)
            }
            "roast" -> {
                val target = options["target"]?.takeIf { it.isNotBlank() }?.let { "<@$it>" } ?: "<@$invokerId>"
                val roasts = listOf(
                    "$target types so slowly even Discord's typing indicator falls asleep.",
                    "$target brings an empty playlist to a 5-hour voice call.",
                    "$target still hasn't read `#rules` since 2021."
                )
                replyHandler(null, makeEmbed("🔥 Friendly Roast", roasts.random()), null, false)
            }
            "compliment" -> {
                val target = options["target"]?.takeIf { it.isNotBlank() }?.let { "<@$it>" } ?: "<@$invokerId>"
                val praises = listOf(
                    "$target keeps the whole server vibe 10/10! ✨",
                    "$target deserves VIP role status just for being awesome. 🦖",
                    "Every voice channel gets better when $target joins!"
                )
                replyHandler(null, makeEmbed("🌟 Compliment", praises.random()), null, false)
            }
            "ship" -> {
                val target = options["target"]?.takeIf { it.isNotBlank() } ?: invokerId
                val score = kotlin.math.abs((invokerId.hashCode() xor target.hashCode()) % 101)
                val bar = "█".repeat(score / 10) + "░".repeat(10 - (score / 10))
                replyHandler(null, makeEmbed("💞 Compatibility Meter", "<@$invokerId> × <@$target>\n**Match:** **$score%**\n`[$bar]`"), null, false)
            }
            "truth" -> {
                val truths = listOf("What's the funniest typo you've ever sent in Discord?", "Which server emoji do you overuse the most?", "What's your longest voice channel streak?")
                replyHandler(null, makeEmbed("💬 Truth", truths.random()), null, false)
            }
            "dare" -> {
                val dares = listOf("Send your favorite wholesome meme in chat!", "Compliment the next person who types.", "Change your Discord status to 'Rawr 🦖' for 10 minutes!")
                replyHandler(null, makeEmbed("⚡ Dare", dares.random()), null, false)
            }
            "wouldyourather" -> {
                val dilemmas = listOf(
                    "Would you rather have **unlimited Nitro** or **100 private gaming servers**?",
                    "Would you rather **debug at 3 AM** or **explain a server raid to 500 members**?",
                    "Would you rather **always use light mode** or **have slowmode 60s forever**?"
                )
                replyHandler(null, makeEmbed("🤔 Would You Rather", dilemmas.random()), null, false)
            }
            "riddle" -> {
                val riddles = listOf(
                    "I speak without a mouth and hear without ears. I have nobody, yet come alive in voice chat. What am I?\n||An Echo||",
                    "The more of them you take, the more you leave behind. What are they?\n||Footsteps||"
                )
                replyHandler(null, makeEmbed("🧩 Riddle", riddles.random()), null, false)
            }
            "fact" -> {
                val facts = listOf(
                    "A T-Rex's bite force was roughly 12,800 pounds — powerful enough to crush a server rack!",
                    "Discord was originally built so gamers could talk with ultra-low latency while playing Final Fantasy XIV.",
                    "Honey never spoils; archaeologists have found 3,000-year-old edible honey!"
                )
                replyHandler(null, makeEmbed("🦖 Fun Fact", facts.random()), null, false)
            }
            "quote" -> {
                val quotes = listOf(
                    "\"Build communities people genuinely look forward to opening every morning.\" — ReXTer",
                    "\"Clean architecture scales even when traffic spikes 100x.\" — Principal Architect",
                    "\"Small consistent wins beat sudden bursts every single week.\""
                )
                replyHandler(null, makeEmbed("✨ Quote", quotes.random()), null, false)
            }

            // --- Games ---
            "rps" -> {
                val userChoice = options["choice"].orEmpty().lowercase().trim()
                val valid = listOf("rock", "paper", "scissors")
                if (userChoice !in valid) {
                    replyHandler("Choose `rock`, `paper`, or `scissors`!", null, null, true)
                } else {
                    val botChoice = valid.random()
                    val outcome = when {
                        userChoice == botChoice -> "🤝 Draw!"
                        (userChoice == "rock" && botChoice == "scissors") ||
                            (userChoice == "paper" && botChoice == "rock") ||
                            (userChoice == "scissors" && botChoice == "paper") -> "🏆 You win!"
                        else -> "🦖 ReXTer wins!"
                    }
                    replyHandler(null, makeEmbed("✊ Rock Paper Scissors", "You picked **$userChoice** • ReXTer picked **$botChoice**\n\n**$outcome**"), null, false)
                }
            }
            "tictactoe" -> {
                val opp = options["opponent"]?.takeIf { it.isNotBlank() }?.let { "<@$it>" } ?: "ReXTer AI"
                replyHandler(null, makeEmbed("❌ Tic-Tac-Toe ⭕", "<@$invokerId> vs **$opp**\n```1️⃣ | 2️⃣ | 3️⃣\n---+---+---\n4️⃣ | 5️⃣ | 6️⃣\n---+---+---\n7️⃣ | 8️⃣ | 9️⃣```\nType `/rps` or reply with your move slot!"), null, false)
            }
            "guessthenumber" -> {
                val guess = options["guess"]?.toIntOrNull()?.coerceIn(1, 10) ?: 5
                val secret = Random.nextInt(1, 11)
                val win = guess == secret
                replyHandler(null, makeEmbed("🔢 Guess The Number", "You guessed **$guess** — Secret number was **$secret**!\n" + if (win) "🎉 **Bullseye!**" else "Better luck next round!"), null, false)
            }
            "trivia" -> {
                val bank = listOf(
                    "What HTTP status code means 'Too Many Requests'?\nA) 401  B) 403  C) **429**  D) 500\nAnswer: ||C) 429||",
                    "Which planet is known as the Red Planet?\nA) Venus  B) **Mars**  C) Jupiter  D) Saturn\nAnswer: ||B) Mars||"
                )
                replyHandler(null, makeEmbed("🧠 Quick Trivia", bank.random()), null, false)
            }
            "mathquiz" -> {
                val a = Random.nextInt(12, 48)
                val b = Random.nextInt(7, 29)
                replyHandler(null, makeEmbed("➕ Math Quiz", "What is **$a × $b**?\nAnswer: ||${a * b}||"), null, false)
            }
            "slots" -> {
                val reels = listOf("🍒", "🍋", "⚡", "💎", "🦖")
                val r1 = reels.random(); val r2 = reels.random(); val r3 = reels.random()
                val msg = when {
                    r1 == r2 && r2 == r3 -> "🎉 **JACKPOT!** Triple $r1!"
                    r1 == r2 || r2 == r3 || r1 == r3 -> "✨ Nice double match!"
                    else -> "Try another spin!"
                }
                replyHandler(null, makeEmbed("🎰 ReXTer Slots", "`[ $r1 | $r2 | $r3 ]`\n\n$msg"), null, false)
            }
            "blackjack" -> {
                val player = Random.nextInt(14, 22)
                val dealer = Random.nextInt(15, 22)
                val resText = when {
                    player > dealer -> "🏆 You beat the dealer!"
                    player == dealer -> "🤝 Push (Tie)!"
                    else -> "🃏 Dealer wins this hand."
                }
                replyHandler(null, makeEmbed("🃏 Blackjack", "Your Hand: **$player**\nDealer Hand: **$dealer**\n\n**$resText**"), null, false)
            }
            "highlow" -> {
                val current = Random.nextInt(2, 13)
                val next = Random.nextInt(1, 14)
                val guess = options["guess"].orEmpty().lowercase().ifBlank { "higher" }
                val win = (guess.startsWith("h") && next >= current) || (guess.startsWith("l") && next <= current)
                replyHandler(null, makeEmbed("🔼 High-Low", "Base Card: **$current** • Next Card: **$next**\nYour guess: **$guess** → ${if (win) "✅ Correct!" else "❌ Missed!"}"), null, false)
            }

            // --- Economy ---
            "balance" -> {
                val targetId = options["target"]?.takeIf { it.isNotBlank() } ?: invokerId
                val acc = rexterRepo.getOrCreateAccount(bot.id, guildId, targetId, if (targetId == invokerId) invokerName else "Member")
                replyHandler(
                    null,
                    makeEmbed("💰 Coin Balance — <@$targetId>", "**Wallet:** ${acc.wallet} Coins\n**Bank:** ${acc.bank} Coins\n**Net Worth:** ${acc.wallet + acc.bank} Coins"),
                    null,
                    false
                )
            }
            "work" -> handleEcoResult(rexterRepo.work(bot.id, guildId, invokerId, invokerName), "💼 Work Shift", ::makeEmbed, replyHandler)
            "beg" -> handleEcoResult(rexterRepo.beg(bot.id, guildId, invokerId, invokerName), "🪙 Beg", ::makeEmbed, replyHandler)
            "crime" -> handleEcoResult(rexterRepo.crime(bot.id, guildId, invokerId, invokerName), "🕶 Cyber Heist", ::makeEmbed, replyHandler)
            "rob" -> handleEcoResult(rexterRepo.rob(bot.id, guildId, invokerId, invokerName, options["target"].orEmpty()), "💰 Robbery", ::makeEmbed, replyHandler)
            "deposit" -> {
                val amt = options["amount"]?.toLongOrNull() ?: 0L
                handleEcoResult(rexterRepo.deposit(bot.id, guildId, invokerId, invokerName, amt), "🏦 Deposit", ::makeEmbed, replyHandler)
            }
            "withdraw" -> {
                val amt = options["amount"]?.toLongOrNull() ?: 0L
                handleEcoResult(rexterRepo.withdraw(bot.id, guildId, invokerId, invokerName, amt), "💵 Withdraw", ::makeEmbed, replyHandler)
            }
            "transfer" -> {
                val amt = options["amount"]?.toLongOrNull() ?: 0L
                handleEcoResult(rexterRepo.transfer(bot.id, guildId, invokerId, invokerName, options["target"].orEmpty(), amt), "💸 Transfer", ::makeEmbed, replyHandler)
            }
            "shop" -> {
                val desc = rexterRepo.shopCatalog.joinToString("\n\n") { item ->
                    "**${item.name}** (`${item.id}`) — **${item.price} Coins**\n${item.description}"
                }
                replyHandler(null, makeEmbed("🛒 ReXTer Coin Shop", "$desc\n\nUse `/buy item:<id>` to purchase!"), null, false)
            }
            "buy" -> {
                val itemId = options["item"].orEmpty()
                handleEcoResult(rexterRepo.buyItem(bot.id, guildId, invokerId, invokerName, itemId), "🛒 Shop Purchase", ::makeEmbed, replyHandler)
            }
            "inventory" -> {
                val acc = rexterRepo.getOrCreateAccount(bot.id, guildId, invokerId, invokerName)
                val items = StudioJson.decodeStringList(acc.inventoryJson)
                val desc = if (items.isEmpty()) "Your inventory is empty. Visit `/shop`!" else items.groupingBy { it }.eachCount().entries.joinToString("\n") { "• **${it.key}** ×${it.value}" }
                replyHandler(null, makeEmbed("🎒 Inventory — $invokerName", desc), null, false)
            }

            // --- Utility ---
            "remind" -> {
                val mins = options["minutes"]?.toIntOrNull()?.coerceIn(1, 10080) ?: 5
                val msg = options["message"].orEmpty().ifBlank { "Check Discord!" }
                rexterRepo.scheduleReminder(bot.id, guildId, channelId, invokerId, mins, msg)
                replyHandler(null, makeEmbed("⏰ Reminder Scheduled", "I'll remind <@$invokerId> in **$mins minute(s)**:\n> $msg"), null, false)
            }
            "afk" -> {
                val reason = options["reason"].orEmpty().ifBlank { "Step away from keyboard" }
                rexterRepo.setAfk(bot.id, guildId, invokerId, invokerName, reason)
                replyHandler(null, makeEmbed("💤 AFK Enabled", "<@$invokerId> is now AFK: **$reason**"), null, false)
            }
            "timer" -> {
                val secs = options["seconds"]?.toIntOrNull()?.coerceIn(5, 300) ?: 30
                val label = options["label"].orEmpty().ifBlank { "Timer" }
                timerScope.launch {
                    delay(secs * 1000L)
                    if (channelId.isNotBlank()) {
                        restClient.sendChannelMessage(rawToken, channelId, content = "<@$invokerId>", embed = makeEmbed("⏱ Timer Finished", "**$label** (${secs}s) is complete!"))
                    }
                }
                replyHandler(null, makeEmbed("⏱ Timer Started", "Counting down **$secs seconds** for **$label**..."), null, false)
            }
            "calc" -> {
                val expr = options["expression"].orEmpty()
                val eval = evaluateSimpleMath(expr)
                if (eval == null) replyHandler("Invalid math expression. Example: `(12 + 8) * 3`", null, null, true)
                else replyHandler(null, makeEmbed("🧮 Calculator", "`$expr` = **$eval**"), null, false)
            }
            "password" -> {
                val len = options["length"]?.toIntOrNull()?.coerceIn(8, 32) ?: 16
                val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%^&*"
                val rng = SecureRandom()
                val pw = (1..len).map { chars[rng.nextInt(chars.length)] }.joinToString("")
                replyHandler("🔐 Generated Password ($len chars): ||`$pw`||", null, null, true)
            }
            "define" -> {
                val term = options["term"].orEmpty().trim()
                val glossary = mapOf(
                    "webhook" to "An HTTP callback URL that lets external services push messages directly into a Discord channel.",
                    "slash command" to "A native Discord `/` application command with typed arguments and UI autocomplete.",
                    "gateway" to "Discord's real-time WebSocket API (v10) delivering live server events, messages, and heartbeats.",
                    "intent" to "A Gateway bitmask flag declaring which event categories a bot is authorized to receive.",
                    "embed" to "A richly formatted Discord card supporting titles, colors, fields, thumbnails, and footers."
                )
                val def = glossary[term.lowercase()] ?: "Use `/ai prompt:Define $term` for a full AI explanation of **$term**."
                replyHandler(null, makeEmbed("📖 Glossary — $term", def), null, false)
            }
            "countdown" -> {
                val event = options["event"].orEmpty().ifBlank { "Community Event" }
                replyHandler(null, makeEmbed("📅 Countdown Tracker", "**Event:** $event\nUse `/timer` or `/remind` to trigger live alerts in <#$channelId>!"), null, false)
            }

            // --- Gemini AI Commands (Powered by Firebase AI Logic) ---
            "ai", "ai-story", "ai-meme", "ai-quiz", "ai-code", "ai-translate" -> {
                val input = options["prompt"] ?: options["topic"] ?: options["task"] ?: options["text"] ?: ""
                val textResult = runCatching { aiService.runDiscordAiCommand(name, input) }
                    .getOrElse { err -> "AI error: ${err.message ?: "Unable to reach Gemini"}" }
                val embed = makeEmbed("🤖 ReXTer Gemini — /$name", textResult)
                if (interactionAppId != null && interactionToken != null) {
                    restClient.editInteractionReply(interactionAppId, interactionToken, embed = embed)
                } else {
                    replyHandler(null, embed, null, false)
                }
            }
            "imagine" -> {
                val prompt = options["prompt"].orEmpty().ifBlank { "cybernetic teal T-Rex mascot logo" }
                when (val imgRes = aiService.generateImagineImage(prompt)) {
                    is AiImageResult.Success -> {
                        val embed = makeEmbed("🎨 ReXTer Imagine", "**Prompt:** $prompt\n**Model:** ${imgRes.modelUsed}")
                        if (interactionAppId != null && interactionToken != null) {
                            restClient.editInteractionWithImage(interactionAppId, interactionToken, imgRes.pngBytes, embed = embed)
                        } else if (channelId.isNotBlank()) {
                            restClient.sendChannelImage(rawToken, channelId, imgRes.pngBytes, embed = embed)
                            DiscordApiResult.Success(Unit)
                        } else {
                            DiscordApiResult.Success(Unit)
                        }
                    }
                    is AiImageResult.Error -> {
                        if (interactionAppId != null && interactionToken != null) {
                            restClient.editInteractionReply(interactionAppId, interactionToken, content = "❌ ${imgRes.message}")
                        } else {
                            replyHandler("❌ ${imgRes.message}", null, null, true)
                        }
                    }
                }
            }

            // --- Setup Slash Shortcuts ---
            "setup-welcome" -> {
                val msg = options["message"].orEmpty()
                val current = baseRepo.getWelcomeConfig(bot.id) ?: com.example.data.local.WelcomeConfigEntity(bot.id)
                baseRepo.saveWelcomeConfig(current.copy(channelId = channelId, messageTemplate = msg.ifBlank { current.messageTemplate }))
                baseRepo.updateBot(bot.copy(welcomeEnabled = true))
                replyHandler(null, makeEmbed("✅ Welcome Configured", "Welcome messages enabled in <#$channelId>!"), null, false)
            }
            "setup-logs" -> {
                val cfg = advRepo.getLoggingConfig(bot.id)
                advRepo.saveLoggingConfig(cfg.copy(defaultLogChannelId = channelId, logMessageDeletes = true, logMessageEdits = true, logMemberJoins = true, logMemberLeaves = true))
                replyHandler(null, makeEmbed("✅ Audit Logs Configured", "Live server & Ghost Ping alerts will post to <#$channelId>."), null, false)
            }
            "setup-autorole" -> {
                val roleId = options["role"].orEmpty()
                val current = baseRepo.getWelcomeConfig(bot.id) ?: com.example.data.local.WelcomeConfigEntity(bot.id)
                baseRepo.saveWelcomeConfig(current.copy(autoRoleId = roleId))
                baseRepo.updateBot(bot.copy(welcomeEnabled = true))
                replyHandler(null, makeEmbed("✅ Auto-Role Configured", "New members will automatically receive <@&$roleId>."), null, false)
            }
            "setup-tickets" -> {
                val cfg = advRepo.getTicketConfig(bot.id)
                advRepo.saveTicketConfig(cfg.copy(enabled = true, panelChannelId = channelId))
                replyHandler(null, makeEmbed("✅ Ticket System Enabled", "Support ticket panel linked to <#$channelId>."), null, false)
            }
            "setup-levels" -> {
                val cfg = advRepo.getLevelingConfig(bot.id)
                val next = !cfg.enabled
                advRepo.saveLevelingConfig(cfg.copy(enabled = next))
                replyHandler(null, makeEmbed("📈 XP Leveling", "Leveling system is now **${if (next) "ENABLED" else "DISABLED"}**."), null, false)
            }
            "setup-antispam" -> {
                val mod = baseRepo.getModerationConfig(bot.id) ?: com.example.data.local.ModerationConfigEntity(bot.id)
                baseRepo.saveModerationConfig(mod.copy(antiSpamEnabled = true))
                baseRepo.updateBot(bot.copy(moderationEnabled = true))
                replyHandler(null, makeEmbed("🛡 Anti-Spam Active", "Burst message flood protection is now enabled."), null, false)
            }
            "setup-antilink" -> {
                val mod = baseRepo.getModerationConfig(bot.id) ?: com.example.data.local.ModerationConfigEntity(bot.id)
                baseRepo.saveModerationConfig(mod.copy(antiLinkEnabled = true, antiInviteEnabled = true))
                baseRepo.updateBot(bot.copy(moderationEnabled = true))
                replyHandler(null, makeEmbed("🔗 Anti-Link & Anti-Invite Active", "Unauthorized links and Discord invites will be filtered."), null, false)
            }
            "setup-badwords" -> {
                val words = options["words"].orEmpty()
                val mod = baseRepo.getModerationConfig(bot.id) ?: com.example.data.local.ModerationConfigEntity(bot.id)
                baseRepo.saveModerationConfig(mod.copy(wordFilterEnabled = true, filteredWordsCsv = words))
                baseRepo.updateBot(bot.copy(moderationEnabled = true))
                replyHandler(null, makeEmbed("🚫 Word Filter Updated", "Blocked words filter updated and active."), null, true)
            }
            else -> return null
        }
        return result is DiscordApiResult.Success
    }

    private suspend fun handleEcoResult(
        res: EconomyOpResult,
        title: String,
        makeEmbed: (String, String) -> JSONObject,
        replyHandler: suspend (String?, JSONObject?, JSONArray?, Boolean) -> DiscordApiResult<Unit>
    ): DiscordApiResult<Unit> = when (res) {
        is EconomyOpResult.Success -> replyHandler(null, makeEmbed(title, res.message), null, false)
        is EconomyOpResult.Failure -> replyHandler(res.reason, null, null, true)
    }

    companion object {
        fun evaluateSimpleMath(raw: String): String? {
            val expr = raw.replace("\\s+".toRegex(), "")
            if (expr.isEmpty() || !expr.all { it in "0123456789.+-*/()" }) return null
            return runCatching {
                var pos = -1
                var ch = 0
                fun nextChar() { ch = if (++pos < expr.length) expr[pos].code else -1 }
                fun eat(charToEat: Int): Boolean {
                    if (ch == charToEat) { nextChar(); return true }
                    return false
                }
                val parser = object {
                    fun parseExpression(): Double {
                        var x = parseTerm()
                        while (true) {
                            x = when {
                                eat('+'.code) -> x + parseTerm()
                                eat('-'.code) -> x - parseTerm()
                                else -> return x
                            }
                        }
                    }

                    fun parseTerm(): Double {
                        var x = parseFactor()
                        while (true) {
                            x = when {
                                eat('*'.code) -> x * parseFactor()
                                eat('/'.code) -> {
                                    val d = parseFactor()
                                    if (d == 0.0) throw ArithmeticException("Division by zero")
                                    x / d
                                }
                                else -> return x
                            }
                        }
                    }

                    fun parseFactor(): Double {
                        if (eat('+'.code)) return parseFactor()
                        if (eat('-'.code)) return -parseFactor()
                        val startPos = pos
                        val x: Double
                        if (eat('('.code)) {
                            x = parseExpression()
                            if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
                        } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                            while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                            x = expr.substring(startPos, pos).toDouble()
                        } else {
                            throw IllegalArgumentException("Unexpected char")
                        }
                        return x
                    }
                }
                nextChar()
                val res = parser.parseExpression()
                if (pos < expr.length) return null
                if (res % 1.0 == 0.0 && kotlin.math.abs(res) < 1e12) res.toLong().toString()
                else String.format(java.util.Locale.US, "%.4f", res).trimEnd('0').trimEnd('.')
            }.getOrNull()
        }
    }
}
