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

internal fun buildDalvikSigTool(): Tool = Tool(
    name = "parse_dalvik_signature",
    description = "Parse a Dalvik/Smali signature like Lcom/x/Foo;->bar(Ljava/lang/String;I)V into structured parts. " +
        "Returns class, method, params, returnType.",
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("signature", buildJsonObject {
                    put("type", "string")
                    put("description", "Dalvik method signature (e.g. Lcom/x/Foo;->bar(Ljava/lang/String;I)V)")
                })
            },
            required = listOf("signature")
        )
    },
    execute = { args ->
        val signature = args.jsonObject.argString("signature")
        var clazz = ""
        var method = ""
        var params = ""
        var returnType = ""
        val arrow = signature.indexOf("->")
        if (arrow >= 0) {
            clazz = signature.substring(0, arrow)
            val rest = signature.substring(arrow + 2)
            val paren = rest.indexOf("(")
            if (paren >= 0) {
                method = rest.substring(0, paren)
                val close = rest.indexOf(")", paren + 1)
                if (close >= 0) {
                    params = rest.substring(paren + 1, close)
                    returnType = rest.substring(close + 1)
                }
            }
        }
        val payload = LinkedHashMap<String, JsonElement>()
        payload["class"] = JsonPrimitive(clazz)
        payload["method"] = JsonPrimitive(method)
        payload["params"] = JsonPrimitive(params)
        payload["returnType"] = JsonPrimitive(returnType)
        listOf(UIMessagePart.Text(JsonObject(payload).toString()))
    }
)
