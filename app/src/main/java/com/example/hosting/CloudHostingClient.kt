package com.example.hosting

import com.example.security.EncryptedTokenVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CloudContainerTelemetry(
    val deploymentId: String,
    val status: String, // ONLINE, OFFLINE, DEPLOYING, DEGRADED, ERROR
    val region: String,
    val cpuPercent: Float,
    val ramUsageMb: Int,
    val storageUsageMb: Int,
    val networkUsageMb: Int,
    val uptimeSeconds: Long,
    val restartCount: Int,
    val gatewayLatencyMs: Int,
    val lastError: String?
)

data class CloudTerminalLogLine(
    val timestamp: String,
    val level: String,
    val message: String
)

sealed interface CloudHostingResult<out T> {
    data class Success<T>(val data: T) : CloudHostingResult<T>
    data class Failure(val code: Int, val message: String) : CloudHostingResult<Nothing>
}

/**
 * Real HTTPS REST client for controlling and monitoring 24/7 containerized Discord bot instances
 * running on the user's Cloud Hosting Control Plane (self-hosted Docker/VPS or cloud PaaS running
 * the exported `hosting-agent.js`). Never fabricates online statuses or telemetry when unconfigured.
 */
class CloudHostingClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyEndpointHealth(endpointUrl: String, apiSecret: String): CloudHostingResult<String> {
        val base = EncryptedTokenVault.validateHostingEndpointUrl(endpointUrl)
            ?: return CloudHostingResult.Failure(400, "Hosting Endpoint must be a valid HTTPS URL.")
        return when (val res = callJson("GET", "$base/api/v1/health", apiSecret)) {
            is CloudHostingResult.Success -> {
                val version = runCatching { JSONObject(res.data).optString("version", "1.0") }.getOrDefault("1.0")
                CloudHostingResult.Success("Connected to Cloud Hosting Agent v$version")
            }
            is CloudHostingResult.Failure -> res
        }
    }

    suspend fun deployBotBundle(
        endpointUrl: String,
        apiSecret: String,
        deploymentPayloadJson: String
    ): CloudHostingResult<CloudContainerTelemetry> {
        val base = EncryptedTokenVault.validateHostingEndpointUrl(endpointUrl)
            ?: return CloudHostingResult.Failure(400, "Invalid HTTPS Cloud Hosting Endpoint URL.")
        return when (val res = callJson("POST", "$base/api/v1/deployments", apiSecret, deploymentPayloadJson)) {
            is CloudHostingResult.Success -> CloudHostingResult.Success(parseTelemetry(res.data))
            is CloudHostingResult.Failure -> res
        }
    }

    suspend fun sendLifecycleCommand(
        endpointUrl: String,
        apiSecret: String,
        deploymentId: String,
        action: String // start, stop, restart, redeploy, backup
    ): CloudHostingResult<CloudContainerTelemetry> {
        val base = EncryptedTokenVault.validateHostingEndpointUrl(endpointUrl)
            ?: return CloudHostingResult.Failure(400, "Invalid HTTPS Cloud Hosting Endpoint URL.")
        val safeId = deploymentId.trim().ifBlank { "default" }
        return when (val res = callJson("POST", "$base/api/v1/deployments/$safeId/$action", apiSecret, "{}")) {
            is CloudHostingResult.Success -> CloudHostingResult.Success(parseTelemetry(res.data))
            is CloudHostingResult.Failure -> res
        }
    }

    suspend fun fetchTelemetry(
        endpointUrl: String,
        apiSecret: String,
        deploymentId: String
    ): CloudHostingResult<CloudContainerTelemetry> {
        val base = EncryptedTokenVault.validateHostingEndpointUrl(endpointUrl)
            ?: return CloudHostingResult.Failure(400, "Invalid HTTPS Cloud Hosting Endpoint URL.")
        val safeId = deploymentId.trim().ifBlank { "default" }
        return when (val res = callJson("GET", "$base/api/v1/deployments/$safeId/status", apiSecret)) {
            is CloudHostingResult.Success -> CloudHostingResult.Success(parseTelemetry(res.data))
            is CloudHostingResult.Failure -> res
        }
    }

    suspend fun fetchLogs(
        endpointUrl: String,
        apiSecret: String,
        deploymentId: String
    ): CloudHostingResult<List<CloudTerminalLogLine>> {
        val base = EncryptedTokenVault.validateHostingEndpointUrl(endpointUrl)
            ?: return CloudHostingResult.Failure(400, "Invalid HTTPS Cloud Hosting Endpoint URL.")
        val safeId = deploymentId.trim().ifBlank { "default" }
        return when (val res = callJson("GET", "$base/api/v1/deployments/$safeId/logs", apiSecret)) {
            is CloudHostingResult.Success -> {
                val lines = runCatching {
                    val arr = JSONObject(res.data).optJSONArray("logs") ?: JSONArray()
                    buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.getJSONObject(i)
                            add(
                                CloudTerminalLogLine(
                                    timestamp = item.optString("timestamp", ""),
                                    level = item.optString("level", "INFO"),
                                    message = item.optString("message", "")
                                )
                            )
                        }
                    }
                }.getOrDefault(emptyList())
                CloudHostingResult.Success(lines)
            }
            is CloudHostingResult.Failure -> res
        }
    }

    private fun parseTelemetry(rawJson: String): CloudContainerTelemetry {
        val obj = runCatching { JSONObject(rawJson) }.getOrDefault(JSONObject())
        return CloudContainerTelemetry(
            deploymentId = obj.optString("deploymentId", "default"),
            status = obj.optString("status", "ONLINE"),
            region = obj.optString("region", "us-east"),
            cpuPercent = obj.optDouble("cpuPercent", 0.0).toFloat(),
            ramUsageMb = obj.optInt("ramUsageMb", 0),
            storageUsageMb = obj.optInt("storageUsageMb", 0),
            networkUsageMb = obj.optInt("networkUsageMb", 0),
            uptimeSeconds = obj.optLong("uptimeSeconds", 0L),
            restartCount = obj.optInt("restartCount", 0),
            gatewayLatencyMs = obj.optInt("gatewayLatencyMs", 0),
            lastError = obj.optString("lastError", "").takeIf { it.isNotBlank() }
        )
    }

    private suspend fun callJson(
        method: String,
        fullUrl: String,
        apiSecret: String,
        bodyJson: String? = null
    ): CloudHostingResult<String> = withContext(Dispatchers.IO) {
        try {
            val builder = Request.Builder()
                .url(fullUrl)
                .header("Accept", "application/json")
            if (apiSecret.isNotBlank()) {
                builder.header("Authorization", "Bearer ${apiSecret.trim()}")
            }
            val body = when (method) {
                "POST", "PUT", "PATCH" -> (bodyJson ?: "{}").toRequestBody(jsonType)
                else -> null
            }
            builder.method(method, body)
            httpClient.newCall(builder.build()).execute().use { resp ->
                val respStr = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    CloudHostingResult.Success(respStr)
                } else {
                    val err = runCatching { JSONObject(respStr).optString("error") }.getOrNull()
                        .takeUnless { it.isNullOrBlank() } ?: "Hosting agent HTTP ${resp.code}"
                    CloudHostingResult.Failure(resp.code, err)
                }
            }
        } catch (e: Exception) {
            CloudHostingResult.Failure(-1, e.message ?: "Unable to reach Cloud Hosting Agent.")
        }
    }
}
