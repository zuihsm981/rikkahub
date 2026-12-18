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

internal fun buildDeobfuscatorTool(): Tool = Tool(
    name = "dex_string_deobfuscator",
    description = "Try common string deobfuscation on hex input: single-byte XOR brute force (0x00-0xFF), " +
        "show only printable results. Input: hex string.",
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("hex", buildJsonObject {
                    put("type", "string")
                    put("description", "Hex encoded string to deobfuscate (e.g. 1b1a1918)")
                })
            },
            required = listOf("hex")
        )
    },
    execute = { args ->
        val hex = args.jsonObject.argString("hex")
        val results = StringBuilder()
        var key = 0
        while (key < 256) {
            val decoded = StringBuilder()
            var printable = true
            var i = 0
            while (i < hex.length) {
                val value = hex.substring(i, i + 2).toInt(16) xor key
                if (value in 32..126) {
                    decoded.append(value.toChar())
                } else {
                    printable = false
                }
                i += 2
            }
            if (printable) {
                results.append("0x").append(Integer.toHexString(key)).append(": ")
                    .append(decoded).append("\n")
            }
            key++
        }
        val payload = LinkedHashMap<String, JsonElement>()
        payload["results"] = JsonPrimitive(results.toString())
        listOf(UIMessagePart.Text(JsonObject(payload).toString()))
    }
)
