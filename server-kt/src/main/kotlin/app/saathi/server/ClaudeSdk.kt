package app.saathi.server

import com.anthropic.client.AnthropicClient
import com.anthropic.core.JsonValue
import com.anthropic.models.messages.ContentBlockParam
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.TextBlockParam
import com.anthropic.models.messages.Tool
import com.anthropic.models.messages.ToolResultBlockParam
import com.anthropic.models.messages.ToolUseBlockParam
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** The real Claude transport, using the official Anthropic Java SDK (the SDK for Kotlin). */
class AnthropicSdkTransport(private val client: AnthropicClient, private val model: String = CLAUDE_MODEL) : ClaudeTransport {

    private fun toSdkTool(t: ToolDef): Tool {
        val props = (t.schema["properties"] as? JsonObject) ?: JsonObject(emptyMap())
        val required = (t.schema["required"] as? JsonArray)?.map { (it as kotlinx.serialization.json.JsonPrimitive).content } ?: emptyList()
        val schema = Tool.InputSchema.builder().properties(JsonValue.from(fromJson(props)))
        required.forEach { schema.addRequired(it) }
        return Tool.builder().name(t.name).description(t.description).inputSchema(schema.build()).build()
    }

    private fun toParam(b: ClaudeBlock): ContentBlockParam = when (b) {
        is ClaudeBlock.Text -> ContentBlockParam.ofText(TextBlockParam.builder().text(b.text).build())
        is ClaudeBlock.ToolUse -> ContentBlockParam.ofToolUse(
            ToolUseBlockParam.builder().id(b.id).name(b.name).input(JsonValue.from(fromJson(b.input))).build(),
        )
        is ClaudeBlock.ToolResult -> ContentBlockParam.ofToolResult(
            ToolResultBlockParam.builder().toolUseId(b.toolUseId).content(b.content).isError(b.isError).build(),
        )
    }

    override fun send(system: String, messages: List<ClaudeMsg>): ClaudeResponse {
        val builder = MessageCreateParams.builder().model(model).maxTokens(1024L).system(system)
        TOOL_DEFS.forEach { builder.addTool(toSdkTool(it)) }
        for (m in messages) {
            val blocks = m.blocks.map { toParam(it) }
            if (m.role == "assistant") builder.addAssistantMessageOfContentBlockParams(blocks) else builder.addUserMessageOfContentBlockParams(blocks)
        }
        val res = client.messages().create(builder.build())

        val out = mutableListOf<ClaudeBlock>()
        for (block in res.content()) {
            block.text().ifPresent { out += ClaudeBlock.Text(it.text()) }
            block.toolUse().ifPresent { use ->
                val input = use._input().convert(Map::class.java)
                out += ClaudeBlock.ToolUse(use.id(), use.name(), (toJson(input) as? JsonObject) ?: JsonObject(emptyMap()))
            }
        }
        return ClaudeResponse(res.stopReason().map { it.asString() }.orElse(""), out)
    }
}
