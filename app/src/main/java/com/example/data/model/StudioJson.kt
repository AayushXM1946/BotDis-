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
    private val rolePanelListType = Types.newParameterizedType(List::class.java, RolePanelItemSpec::class.java)
    private val levelRewardListType = Types.newParameterizedType(List::class.java, LevelRewardSpec::class.java)
    private val trackListType = Types.newParameterizedType(List::class.java, MusicTrackSpec::class.java)
    private val permRuleListType = Types.newParameterizedType(List::class.java, CustomPermissionRuleSpec::class.java)
    private val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val boolMapType = Types.newParameterizedType(Map::class.java, String::class.java, Boolean::class.javaObjectType)

    private val argAdapter = moshi.adapter<List<CommandArgument>>(argListType)
    private val componentsAdapter = moshi.adapter(CommandComponentsSpec::class.java)
    private val pipelineAdapter = moshi.adapter(CommandPipelineSpec::class.java)
    private val actionAdapter = moshi.adapter<List<AutomationActionStep>>(actionListType)
    private val fieldAdapter = moshi.adapter<List<EmbedFieldSpec>>(fieldListType)
    private val channelAdapter = moshi.adapter<List<DiscordChannelSummary>>(channelListType)
    private val roleAdapter = moshi.adapter<List<DiscordRoleSummary>>(roleListType)
    private val rolePanelAdapter = moshi.adapter<List<RolePanelItemSpec>>(rolePanelListType)
    private val levelRewardAdapter = moshi.adapter<List<LevelRewardSpec>>(levelRewardListType)
    private val trackAdapter = moshi.adapter<List<MusicTrackSpec>>(trackListType)
    private val permRuleAdapter = moshi.adapter<List<CustomPermissionRuleSpec>>(permRuleListType)
    private val stringListAdapter = moshi.adapter<List<String>>(stringListType)
    private val boolMapAdapter = moshi.adapter<Map<String, Boolean>>(boolMapType)

    fun encodeArgs(args: List<CommandArgument>): String = argAdapter.toJson(args)
    fun decodeArgs(json: String): List<CommandArgument> = runCatching { argAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeComponents(spec: CommandComponentsSpec): String = componentsAdapter.toJson(spec)
    fun decodeComponents(json: String): CommandComponentsSpec = runCatching { componentsAdapter.fromJson(json) }.getOrNull() ?: CommandComponentsSpec()

    fun encodePipeline(spec: CommandPipelineSpec): String = pipelineAdapter.toJson(spec)
    fun decodePipeline(json: String): CommandPipelineSpec = runCatching { pipelineAdapter.fromJson(json) }.getOrNull() ?: CommandPipelineSpec()

    fun encodeActions(steps: List<AutomationActionStep>): String = actionAdapter.toJson(steps)
    fun decodeActions(json: String): List<AutomationActionStep> = runCatching { actionAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeEmbedFields(fields: List<EmbedFieldSpec>): String = fieldAdapter.toJson(fields)
    fun decodeEmbedFields(json: String): List<EmbedFieldSpec> = runCatching { fieldAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeChannels(channels: List<DiscordChannelSummary>): String = channelAdapter.toJson(channels)
    fun decodeChannels(json: String): List<DiscordChannelSummary> = runCatching { channelAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeRoles(roles: List<DiscordRoleSummary>): String = roleAdapter.toJson(roles)
    fun decodeRoles(json: String): List<DiscordRoleSummary> = runCatching { roleAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeRolePanelItems(items: List<RolePanelItemSpec>): String = rolePanelAdapter.toJson(items)
    fun decodeRolePanelItems(json: String): List<RolePanelItemSpec> = runCatching { rolePanelAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeLevelRewards(rewards: List<LevelRewardSpec>): String = levelRewardAdapter.toJson(rewards)
    fun decodeLevelRewards(json: String): List<LevelRewardSpec> = runCatching { levelRewardAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeTracks(tracks: List<MusicTrackSpec>): String = trackAdapter.toJson(tracks)
    fun decodeTracks(json: String): List<MusicTrackSpec> = runCatching { trackAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodePermRules(rules: List<CustomPermissionRuleSpec>): String = permRuleAdapter.toJson(rules)
    fun decodePermRules(json: String): List<CustomPermissionRuleSpec> = runCatching { permRuleAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeStringList(items: List<String>): String = stringListAdapter.toJson(items)
    fun decodeStringList(json: String): List<String> = runCatching { stringListAdapter.fromJson(json) }.getOrNull().orEmpty()

    fun encodeModuleMap(map: Map<String, Boolean>): String = boolMapAdapter.toJson(map)
    fun decodeModuleMap(json: String): Map<String, Boolean> = runCatching { boolMapAdapter.fromJson(json) }.getOrNull().orEmpty()
}
