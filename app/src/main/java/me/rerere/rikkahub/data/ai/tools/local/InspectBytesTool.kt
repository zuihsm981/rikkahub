package me.rerere.rikkahub.data.ai.tools.local

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart

internal fun buildInspectBytesTool(): Tool = Tool(
    name = "inspect_bytes",
    description = "Inspect hex bytes: show ASCII representation and length. " +
        "Input: hex string (e.g. 48656c6c6f). Returns ascii and length.",
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("hex", buildJsonObject {
                    put("type", "string")
                    put("description", "Hex encoded string to inspect (e.g. 48656c6c6f)")
                })
            },
            required = listOf("hex")
        )
    },
    execute = { args ->
        val hex = args.jsonObject.argString("hex")
        require(hex.length % 2 == 0) { "hex length must be even" }
        val ascii = StringBuilder()
        var i = 0
        while (i < hex.length) {
            val value = hex.substring(i, i + 2).toInt(16)
            ascii.append(if (value in 32..126) value.toChar() else '.')
            i += 2
        }
        val payload = LinkedHashMap<String, JsonElement>()
        payload["ascii"] = JsonPrimitive(ascii.toString())
        payload["length"] = JsonPrimitive((hex.length / 2).toString())
        listOf(UIMessagePart.Text(JsonObject(payload).toString()))
    }
)
