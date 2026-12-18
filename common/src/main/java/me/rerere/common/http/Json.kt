package me.rerere.common.http

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

val JsonElement.jsonObjectOrNull: JsonObject?
    get() = this as? JsonObject

val JsonElement.jsonArrayOrNull: JsonArray?
    get() = this as? JsonArray

/**
 * 植入版改动（JsonNull 防御）：等价于 kotlinx 的 `jsonArray`，但把 **JsonNull 当成空数组**。
 *
 * 模型返回的 JSON 里 `output`/`content`/`summary`/`choices` 这类字段经常是 `null`，
 * kotlinx.serialization 解析后是 `JsonNull` 对象而不是 Java null，`?.jsonArray` 拦不住，
 * 会抛 `IllegalArgumentException: Element class JsonNull is not a JsonArray`
 * （压缩对话历史时必现）。其它非数组元素仍然抛异常。
 */
val JsonElement.jsonArrayOrEmpty: JsonArray
    get() = when (this) {
        is JsonArray -> this
        is JsonNull -> JsonArray(emptyList())
        else -> error("Element ${this::class} is not a JsonArray")
    }

val JsonElement.jsonPrimitiveOrNull: JsonPrimitive?
    get() = this as? JsonPrimitive

/** [key] 对应的值是基本类型时返回它的字符串内容，不存在、是 null 或是对象/数组时返回 null */
fun JsonObject.stringOrNull(key: String): String? = this[key]?.jsonPrimitiveOrNull?.contentOrNull

fun JsonObject.getByKey(key: String): String {
    return evaluateJsonExpr(key, this)
}
