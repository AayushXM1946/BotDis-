package com.example.runtime

import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

enum class DiscordVoiceStatus(val label: String) {
    DISCONNECTED("Not in Voice"),
    CONNECTING("Joining VC..."),
    CONNECTED("Live in Server VC"),
    DAVE_REQUIRED("DAVE E2EE Required"),
    ERROR("Voice Error")
}

data class DiscordVoiceHandshake(
    val botId: Long,
    val guildId: String,
    val channelId: String,
    val botUserId: String,
    val sessionId: String,
    val token: String,
    val endpoint: String
)

interface DiscordVoiceBridge {
    fun getUserVoiceChannelId(guildId: String, userId: String): String?
    fun getBotVoiceChannelId(guildId: String): String?
    fun getActiveBotIdForGuild(guildId: String): Long?
    fun isBotOnline(botId: Long): Boolean
    suspend fun joinVoiceChannel(botId: Long, guildId: String, channelId: String): Result<DiscordVoiceHandshake>
    suspend fun leaveVoiceChannel(botId: Long, guildId: String)
}

/**
 * Pure-Kotlin implementation of Discord Voice UDP IP Discovery (74-byte packet),
 * RFC 3550 RTP 12-byte headers, and Voice Gateway v8 `aead_aes256_gcm_rtpsize` packet encryption.
 */
object DiscordVoicePacketCrypto {
    const val AEAD_AES256_GCM_RTPSIZE = "aead_aes256_gcm_rtpsize"
    const val IP_DISCOVERY_PACKET_BYTES = 74
    const val RTP_HEADER_BYTES = 12
    const val OPUS_PAYLOAD_TYPE: Byte = 0x78 // 120
    val OPUS_SILENCE_FRAME = byteArrayOf(0xF8.toByte(), 0xFF.toByte(), 0xFE.toByte())

    fun buildIpDiscoveryRequest(ssrc: Int): ByteArray {
        val buf = ByteBuffer.allocate(IP_DISCOVERY_PACKET_BYTES).order(ByteOrder.BIG_ENDIAN)
        buf.putShort(1) // Type 1 = Request
        buf.putShort(70) // Length 70
        buf.putInt(ssrc)
        return buf.array()
    }

    fun parseIpDiscoveryResponse(packet: ByteArray): Pair<String, Int>? {
        if (packet.size < IP_DISCOVERY_PACKET_BYTES) return null
        var endIp = 8
        while (endIp < 72 && packet[endIp] != 0.toByte()) {
            endIp++
        }
        val ip = String(packet, 8, endIp - 8, Charsets.US_ASCII).trim()
        if (ip.isEmpty()) return null
        val port = ((packet[72].toInt() and 0xFF) shl 8) or (packet[73].toInt() and 0xFF)
        return ip to port
    }

    fun buildRtpHeader(sequence: Int, timestamp: Long, ssrc: Int): ByteArray {
        val buf = ByteBuffer.allocate(RTP_HEADER_BYTES).order(ByteOrder.BIG_ENDIAN)
        buf.put(0x80.toByte()) // Version 2, P=0, X=0, CC=0
        buf.put(OPUS_PAYLOAD_TYPE) // M=0, PT=120
        buf.putShort((sequence and 0xFFFF).toShort())
        buf.putInt((timestamp and 0xFFFFFFFFL).toInt())
        buf.putInt(ssrc)
        return buf.array()
    }

    fun buildAeadAes256GcmPacket(
        secretKey32: ByteArray,
        sequence: Int,
        timestamp: Long,
        ssrc: Int,
        nonceCounter: Int,
        opusPayload: ByteArray
    ): ByteArray {
        require(secretKey32.size == 32) { "Discord voice secret key must be 32 bytes" }
        val rtpHeader = buildRtpHeader(sequence, timestamp, ssrc)

        val nonce12 = ByteArray(12)
        ByteBuffer.wrap(nonce12, 8, 4).order(ByteOrder.BIG_ENDIAN).putInt(nonceCounter)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(secretKey32, "AES"),
            GCMParameterSpec(128, nonce12)
        )
        cipher.updateAAD(rtpHeader)
        val encryptedWithTag = cipher.doFinal(opusPayload)

        val out = ByteBuffer.allocate(RTP_HEADER_BYTES + encryptedWithTag.size + 4)
            .order(ByteOrder.BIG_ENDIAN)
        out.put(rtpHeader)
        out.put(encryptedWithTag)
        out.putInt(nonceCounter)
        return out.array()
    }

    fun openAeadAes256GcmPacket(
        secretKey32: ByteArray,
        udpPacket: ByteArray
    ): Pair<ByteArray, ByteArray>? {
        if (secretKey32.size != 32 || udpPacket.size <= RTP_HEADER_BYTES + 16 + 4) return null
        val rtpHeader = udpPacket.copyOfRange(0, RTP_HEADER_BYTES)
        val cipherTextAndTag = udpPacket.copyOfRange(RTP_HEADER_BYTES, udpPacket.size - 4)
        val nonceSuffix = udpPacket.copyOfRange(udpPacket.size - 4, udpPacket.size)

        val nonce12 = ByteArray(12)
        System.arraycopy(nonceSuffix, 0, nonce12, 8, 4)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(secretKey32, "AES"),
            GCMParameterSpec(128, nonce12)
        )
        cipher.updateAAD(rtpHeader)
        val plaintext = cipher.doFinal(cipherTextAndTag)
        return rtpHeader to plaintext
    }
}
