package me.rerere.rikkahub.data.ai.tools.local

import com.dokar.quickjs.QuickJsException
import com.dokar.quickjs.QuickJsInterruptedException
import com.dokar.quickjs.binding.function
import com.dokar.quickjs.quickJs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import kotlin.time.Duration.Companion.milliseconds

internal fun buildJavascriptTool(): Tool = Tool(
    name = "eval_javascript",
    description = """
        Execute JavaScript code using QuickJS engine (ES2020).
        The result is the value of the last expression in the code.
        For calculations with decimals, use toFixed() to control precision.
        Console output (log/info/warn/error) is captured and returned in 'logs' field.
        No DOM or Node.js APIs available.
        Example: '1 + 2' returns 3; 'const x = 5; x * 2' returns 10.
    """.trimIndent().replace("\n", " "),
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("code", buildJsonObject {
                    put("type", "string")
                    put("description", "The JavaScript code to execute")
                })
            },
            required = listOf("code")
        )
    },
    execute = {
        val code = requireNotNull(it.jsonObject["code"]?.jsonPrimitive?.contentOrNull) {
            "JavaScript code is required"
        }
        listOf(UIMessagePart.Text(evaluateJavascript(code)))
    }
)

internal suspend fun evaluateJavascript(
    code: String,
    timeoutMillis: Long = JS_EXECUTION_TIMEOUT_MS,
): String = withContext(Dispatchers.Default) {
    val logs = StringBuilder()
    var logsTruncated = false
    fun appendLog(line: String) {
        val remaining = JS_MAX_LOG_CHARS - logs.length
        if (remaining <= 0) {
            logsTruncated = true
            return
        }
        val entry = if (logs.isEmpty()) line else "\n$line"
        logs.append(entry.take(remaining))
        if (entry.length > remaining) logsTruncated = true
    }

    fun errorPayload(message: String) = buildJsonObject {
        put("error", message)
    }.toString()

    try {
        withTimeoutOrNull(timeoutMillis.milliseconds) {
            // This binding interrupts native evaluation on timeout/cancellation and closes
            // the runtime only after execution stops, including result serialization.
            quickJs(Dispatchers.Default) {
                memoryLimit = JS_MEMORY_LIMIT_BYTES
                maxStackSize = JS_MAX_STACK_BYTES
                evaluationTimeoutMillis = timeoutMillis
                function("__rikkahubLog") { args ->
                    appendLog(args[0] as String)
                }
                // Convert values inside the timed evaluation: getters/toJSON can run JS,
                // and returning arbitrary objects would also bypass the output limit.
                val result = evaluate<String?>(
                    """
                    (() => {
                        const log = globalThis.__rikkahubLog;
                        delete globalThis.__rikkahubLog;
                        const stringify = JSON.stringify;
                        const toString = String;
                        const format = value => {
                            if (value !== null && typeof value === 'object') {
                                try { return stringify(value); } catch (_) {}
                            }
                            return toString(value);
                        };
                        globalThis.console = {};
                        for (const level of ['log', 'info', 'warn', 'error', 'debug']) {
                            console[level] = (...args) => {
                                let line = '[' + (level === 'debug' ? 'LOG' : level.toUpperCase()) + ']';
                                for (const arg of args) {
                                    line += ' ' + format(arg);
                                    if (line.length > $JS_MAX_LOG_CHARS) {
                                        line = line.slice(0, $JS_MAX_LOG_CHARS) + ' [truncated]';
                                        break;
                                    }
                                }
                                log(line);
                            };
                        }
                        // 植入版改动：btoa/atob UTF-8 polyfill（QuickJS 本身没有）
                        globalThis.btoa=function(s){var c='ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/',b=[],r='';for(var i=0;i<s.length;i++){var ch=s.charCodeAt(i);if(ch>=55296&&ch<=57343){if(i+1<s.length){var ch2=s.charCodeAt(i+1);if(ch2>=56320&&ch2<=57343){i++;var cp=((ch-55296)<<10)+(ch2-56320)+65536;b.push(240|(cp>>18),128|((cp>>12)&63),128|((cp>>6)&63),128|(cp&63));continue;}}b.push(239,191,189);}else if(ch<128)b.push(ch);else if(ch<2048){b.push(192|(ch>>6),128|(ch&63));}else{b.push(224|(ch>>12),128|((ch>>6)&63),128|(ch&63));}}for(var j=0;j<b.length;j+=3){var n=(b[j]<<16)|((j+1<b.length?b[j+1]:0)<<8)|(j+2<b.length?b[j+2]:0);r+=c[(n>>18)&63]+c[(n>>12)&63]+(j+1<b.length?c[(n>>6)&63]:'=')+(j+2<b.length?c[n&63]:'=');}return r;};globalThis.atob=function(s){var c='ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/',t=s.replace(/[^A-Za-z0-9+/]/g,''),b=[],r='';for(var i=0;i<t.length;i+=4){var n=(c.indexOf(t[i])<<18)|(c.indexOf(t[i+1])<<12)|(t[i+2]?c.indexOf(t[i+2])<<6:0)|(t[i+3]?c.indexOf(t[i+3]):0);b.push((n>>16)&255);if(t[i+2])b.push((n>>8)&255);if(t[i+3])b.push(n&255);}for(var j=0;j<b.length;){var b0=b[j++];if(b0<128){r+=String.fromCharCode(b0);}else if(b0<224){r+=String.fromCharCode(((b0&31)<<6)|(b[j++]&63));}else if(b0<240){var b1=b[j++];var b2=b[j++];r+=String.fromCharCode(((b0&15)<<12)|((b1&63)<<6)|(b2&63));}else{var b1=b[j++];var b2=b[j++];var b3=b[j++];var cp=((b0&7)<<18)|((b1&63)<<12)|((b2&63)<<6)|(b3&63);var p1=cp-65536;r+=String.fromCharCode(55296+((p1>>10)&1023),56320+(p1&1023));}}return r;};
                        const result = (0, eval)(${JsonPrimitive(code)});
                        if (result == null) return null;
                        const type = typeof result;
                        const text = type === 'object' || type === 'function'
                            ? stringify(result) : toString(result);
                        if (text != null && text.length > $JS_MAX_RESULT_CHARS) {
                            throw new Error('JavaScript result exceeds output limit');
                        }
                        return text == null ? null : text;
                    })()
                    """.trimIndent()
                )
                buildJsonObject {
                    if (logs.isNotEmpty()) {
                        put("logs", logs.toString() + if (logsTruncated) "\n[Logs truncated]" else "")
                    }
                    put("result", result?.let(::JsonPrimitive) ?: JsonNull)
                }.toString()
            }
        } ?: errorPayload("JavaScript execution timed out after ${timeoutMillis}ms")
    } catch (_: QuickJsInterruptedException) {
        errorPayload("JavaScript execution timed out after ${timeoutMillis}ms")
    } catch (e: QuickJsException) {
        errorPayload((e.message ?: "JavaScript execution failed").take(JS_MAX_LOG_CHARS))
    }
}

private const val JS_EXECUTION_TIMEOUT_MS = 10_000L
private const val JS_MEMORY_LIMIT_BYTES = 64L * 1024 * 1024
private const val JS_MAX_STACK_BYTES = 256L * 1024
private const val JS_MAX_LOG_CHARS = 64 * 1024
private const val JS_MAX_RESULT_CHARS = 1024 * 1024
