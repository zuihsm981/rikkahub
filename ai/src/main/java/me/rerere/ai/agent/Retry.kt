package me.rerere.ai.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import me.rerere.ai.util.HttpException
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * 请求模型失败时的重试策略：最多重试 [maxRetries] 次，等待时间从 [initialDelay] 开始每次翻倍。
 *
 * 植入版改动：除 [IOException]（连不上、超时、读到一半断开）外，还重试限流/配额类
 * [HttpException]（message 含 tpm/rpm/quota/rate/exhausted，如 `tpm exhausted`），
 * 其它业务错误（401、参数错、5xx…）立即抛出，保留错误弹窗与崩溃栈。
 * 初始延迟 15s，退避 15s/30s/60s 循环（见 [withRetry]），NETWORK 最多 127 次 ≈ 2 小时。
 */
data class RetryPolicy(
    val maxRetries: Int,
    val initialDelay: Duration = 15.seconds,
    val retryOn: (Throwable) -> Boolean = { error ->
        error is IOException || (error is HttpException && error.isThrottleError())
    },
) {
    companion object {
        val NONE = RetryPolicy(maxRetries = 0)

        /** 网络自动重试：最多 127 次，间隔 15s、30s、60s 循环 */
        val NETWORK = RetryPolicy(maxRetries = 127)
    }
}

/** 限流/配额类错误的关键词（`HttpException` 只有 message 带具体错误） */
private val THROTTLE_KEYWORDS = listOf("tpm", "rpm", "quota", "rate", "exhausted")

private fun Throwable.isThrottleError(): Boolean {
    val message = message?.lowercase() ?: return false
    return THROTTLE_KEYWORDS.any { message.contains(it) }
}

/** 第 [retry] 次重试（共 [maxRetries] 次）将在 [delay] 后开始，[cause] 是上一次失败的原因 */
data class RetryAttempt(
    val cause: Throwable,
    val retry: Int,
    val maxRetries: Int,
    val delay: Duration,
)

/**
 * 按 [policy] 执行 [block]：失败且允许重试时先调用 [onRetry]，等待后再执行一次。
 */
suspend fun <T> withRetry(
    policy: RetryPolicy,
    onRetry: suspend (RetryAttempt) -> Unit = {},
    block: suspend () -> T,
): T {
    var retries = 0
    while (true) {
        try {
            return block()
        } catch (error: Throwable) {
            // 用户主动停止生成时，底层连接也可能以 IOException("canceled") 收尾；
            // 先检查协程状态，确保取消不会被当作网络波动重新拉起。
            currentCoroutineContext().ensureActive()
            if (error is CancellationException || retries >= policy.maxRetries || !policy.retryOn(error)) {
                throw error
            }
            retries++
            // 植入版改动：退避 15s/30s/60s 循环（原 2^(retries-1) 会指数增长到数小时）
            val backoff = policy.initialDelay * (1 shl ((retries - 1) % 3))
            onRetry(RetryAttempt(error, retries, policy.maxRetries, backoff))
            delay(backoff)
        }
    }
}
