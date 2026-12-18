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

internal fun buildJniNameTool(): Tool = Tool(
    name = "jni_name",
    description = "Convert Java method to JNI native function name. " +
        "Params: class_name (e.g. com.x.Foo), method_name (e.g. bar), " +
        "params (optional Dalvik param types for overloaded methods, e.g. Ljava/lang/String;I). Returns jni_name.",
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("class_name", buildJsonObject {
                    put("type", "string")
                    put("description", "Java class name with dots (e.g. com.x.Foo)")
                })
                put("method_name", buildJsonObject {
                    put("type", "string")
                    put("description", "Java method name (e.g. bar)")
                })
                put("params", buildJsonObject {
                    put("type", "string")
                    put("description", "Optional Dalvik param types for overloaded methods (e.g. Ljava/lang/String;I)")
                })
            },
            required = listOf("class_name", "method_name")
        )
    },
    execute = { args ->
        val obj = args.jsonObject
        val className = obj.argString("class_name")
        val methodName = obj.argString("method_name")
        val params = obj.argString("params")
        val builder = StringBuilder()
        builder.append("Java_").append(className.replace(".", "_")).append("_").append(methodName)
        if (params.isNotEmpty()) {
            val encoded = params
                .replace("_", "_1")
                .replace("/", "_")
                .replace(";", "_2")
                .replace("[", "_3")
            builder.append("__").append(encoded)
        }
        val payload = LinkedHashMap<String, JsonElement>()
        payload["jni_name"] = JsonPrimitive(builder.toString())
        listOf(UIMessagePart.Text(JsonObject(payload).toString()))
    }
)
