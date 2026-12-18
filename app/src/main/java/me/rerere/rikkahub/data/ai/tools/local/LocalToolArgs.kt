package me.rerere.rikkahub.data.ai.tools.local

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 取字符串参数：参数缺失、为 JsonNull 或不是基本类型时都按空串处理。
 *
 * 逆向开发工具（java_regex_test/inspect_bytes/...）的入参都可能被模型写成 null，
 * 这里统一容错，避免工具因为一个 null 参数直接抛异常。
 */
internal fun JsonObject.argString(key: String): String {
    val element = this[key] ?: return ""
    if (element is JsonNull) return ""
    return (element as? JsonPrimitive)?.contentOrNull ?: ""
}
