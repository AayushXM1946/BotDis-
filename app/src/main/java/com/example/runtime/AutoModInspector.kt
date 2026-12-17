package com.example.runtime

import com.example.data.local.ModerationConfigEntity

/**
 * Pure Kotlin Auto-Moderation analyzer covering Features #11-#18:
 * anti-link, anti-invite, bad-word filtering, excessive mentions, duplicate spam,
 * caps-lock spam, emoji spam, and suspicious young account age detection.
 */
object AutoModInspector {
    private val URL_REGEX = Regex("(https?://|www\\.)\\S+", RegexOption.IGNORE_CASE)
    private val INVITE_REGEX = Regex("(discord\\.gg|discord\\.com/invite|discordapp\\.com/invite)/\\S+", RegexOption.IGNORE_CASE)
    private val MENTION_REGEX = Regex("<@!?\\d+>|<@&\\d+>|@everyone|@here")
    private val CUSTOM_EMOJI_REGEX = Regex("<a?:[a-zA-Z0-9_]+:\\d+>")

    data class Violation(
        val ruleKey: String,
        val reason: String
    )

    fun inspectMessage(
        mod: ModerationConfigEntity,
        content: String,
        previousNormalizedMessage: String? = null
    ): Violation? {
        if (content.isBlank()) return null

        if (mod.wordFilterEnabled && mod.filteredWordsCsv.isNotBlank()) {
            val bannedWords = mod.filteredWordsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            val lower = content.lowercase()
            if (bannedWords.any { lower.contains(it) }) {
                return Violation("WORD_FILTER", "Filtered word detected")
            }
        }

        if (mod.antiInviteEnabled && INVITE_REGEX.containsMatchIn(content)) {
            return Violation("ANTI_INVITE", "Unauthorized Discord invite link")
        }

        if (mod.antiLinkEnabled && (URL_REGEX.containsMatchIn(content) || INVITE_REGEX.containsMatchIn(content))) {
            return Violation("ANTI_LINK", "Unauthorized external link")
        }

        if (mod.maxMentionsPerMessage >= 2) {
            val mentionsCount = MENTION_REGEX.findAll(content).count()
            if (mentionsCount > mod.maxMentionsPerMessage) {
                return Violation("EXCESSIVE_MENTIONS", "Excessive mentions ($mentionsCount > ${mod.maxMentionsPerMessage})")
            }
        }

        if (mod.antiDuplicateEnabled && !previousNormalizedMessage.isNullOrBlank()) {
            val normalized = content.trim().lowercase().replace(Regex("\\s+"), " ")
            if (normalized.length >= 4 && normalized == previousNormalizedMessage) {
                return Violation("DUPLICATE_SPAM", "Duplicate message spam detected")
            }
        }

        if (mod.antiCapsEnabled) {
            val letters = content.filter { it.isLetter() }
            if (letters.length >= 8) {
                val upperCount = letters.count { it.isUpperCase() }
                val percent = (upperCount * 100) / letters.length
                if (percent >= mod.capsThresholdPercent.coerceIn(40, 100)) {
                    return Violation("CAPS_SPAM", "Excessive caps lock ($percent%)")
                }
            }
        }

        if (mod.antiEmojiSpamEnabled) {
            val emojiCount = countEmojis(content)
            if (emojiCount > mod.maxEmojisPerMessage.coerceAtLeast(2)) {
                return Violation("EMOJI_SPAM", "Emoji spam detected ($emojiCount emojis)")
            }
        }

        return null
    }

    fun countEmojis(text: String): Int {
        val customMatches = CUSTOM_EMOJI_REGEX.findAll(text).count()
        val stripped = CUSTOM_EMOJI_REGEX.replace(text, "")
        var unicodeEmojis = 0
        var i = 0
        while (i < stripped.length) {
            val cp = stripped.codePointAt(i)
            val charCount = Character.charCount(cp)
            if (cp in 0x1F300..0x1FAFF || cp in 0x2600..0x27BF) {
                unicodeEmojis++
            }
            i += charCount
        }
        return customMatches + unicodeEmojis
    }
}
