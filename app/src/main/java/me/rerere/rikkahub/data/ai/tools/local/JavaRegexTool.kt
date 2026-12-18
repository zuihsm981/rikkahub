package me.rerere.rikkahub.data.ai.tools.local

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.buildJsonObject
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import java.util.regex.Pattern

internal fun buildJavaRegexTool(): Tool = Tool(
    name = "java_regex_test",
    description = "Test a Java regex (java.util.regex.Pattern, same engine as mt_apk_search) against text. " +
        "Returns matched/matchCount/groupCount/firstMatch/allMatches/groups. " +
        "Use inline flags like (?i) for case-insensitive. " +
        "Example: pattern='sget-object.*->FIELD', text='sget-object v0, Lcom/x/Foo;->bar:String;'.",
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("pattern", buildJsonObject {
                    put("type", "string")
                    put(
                        "description",
                        "Java regex pattern (java.util.regex.Pattern syntax). Use inline flags like (?i) for case-insensitive."
                    )
                })
                put("text", buildJsonObject {
                    put("type", "string")
                    put("description", "The text to test the pattern against")
                })
            },
            required = listOf("pattern", "text")
        )
    },
    execute = { args ->
        val obj = args.jsonObject
        val pattern = obj.argString("pattern")
        val text = obj.argString("text")
        val payload = LinkedHashMap<String, JsonElement>()
        try {
            val matcher = Pattern.compile(pattern).matcher(text)
            val allMatches = ArrayList<String>()
            var firstGroups: List<String>? = null
            var count = 0
            val groupCount = matcher.groupCount()
            while (matcher.find()) {
                count++
                allMatches.add(matcher.group(0))
                if (firstGroups == null) {
                    val groups = ArrayList<String>()
                    var i = 0
                    while (i <= groupCount) {
                        groups.add(matcher.group(i))
                        i++
                    }
                    firstGroups = groups
                }
            }
            payload["matched"] = JsonPrimitive(if (count > 0) "true" else "false")
            payload["matchCount"] = JsonPrimitive(count.toString())
            payload["groupCount"] = JsonPrimitive(groupCount.toString())
            payload["firstMatch"] = JsonPrimitive(if (count > 0) allMatches[0] else "")
            payload["allMatches"] = JsonPrimitive(allMatches.joinToString("\n---\n"))
            payload["groups"] = JsonPrimitive(firstGroups?.joinToString("\n") ?: "")
        } catch (e: Exception) {
            payload["matched"] = JsonPrimitive("false")
            payload["error"] = JsonPrimitive(e.message ?: "unknown error")
        }
        listOf(UIMessagePart.Text(JsonObject(payload).toString()))
    }
)
