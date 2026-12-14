package com.example.data.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object StudioJson {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val argListType = Types.newParameterizedType(List::class.java, CommandArgument::class.java)
    private val actionListType = Types.newParameterizedType(List::class.java, AutomationActionStep::class.java)
    private val fieldListType = Types.newParameterizedType(List::class.java, EmbedFieldSpec::class.java)
    private val channelListType = Types.newParameterizedType(List::class.java, DiscordChannelSummary::class.java)
    private val roleListType = Types.newParameterizedType(List::class.java, DiscordRoleSummary::class.java)

    private val argAdapter = moshi.adapter<List<CommandArgument>>(argListType)
    private val componentsAdapter = moshi.adapter(CommandComponentsSpec::class.java)
    private val actionAdapter = moshi.adapter<List<AutomationActionStep>>(actionListType)
    private val fieldAdapter = moshi.adapter<List<EmbedFieldSpec>>(fieldListType)
    private val channelAdapter = moshi.adapter<List<DiscordChannelSummary>>(channelListType)
    private val roleAdapter = moshi.adapter<List<DiscordRoleSummary>>(roleListType)

    fun encodeArgs(args: List<CommandArgument>): String = argAdapter.toJson(args)
    fun decodeArgs(json: String): List<CommandArgument> =
        runCatching { argAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeComponents(spec: CommandComponentsSpec): String = componentsAdapter.toJson(spec)
    fun decodeComponents(json: String): CommandComponentsSpec =
        runCatching { componentsAdapter.fromJson(json) }.getOrNull() ?: CommandComponentsSpec()

    fun encodeActions(steps: List<AutomationActionStep>): String = actionAdapter.toJson(steps)
    fun decodeActions(json: String): List<AutomationActionStep> =
        runCatching { actionAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeEmbedFields(fields: List<EmbedFieldSpec>): String = fieldAdapter.toJson(fields)
    fun decodeEmbedFields(json: String): List<EmbedFieldSpec> =
        runCatching { fieldAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeChannels(channels: List<DiscordChannelSummary>): String = channelAdapter.toJson(channels)
    fun decodeChannels(json: String): List<DiscordChannelSummary> =
        runCatching { channelAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeRoles(roles: List<DiscordRoleSummary>): String = roleAdapter.toJson(roles)
    fun decodeRoles(json: String): List<DiscordRoleSummary> =
        runCatching { roleAdapter.fromJson(json) }.getOrNull().orEmpty()
}
