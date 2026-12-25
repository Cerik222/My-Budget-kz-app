package kz.mybudget.util

import kotlinx.coroutines.delay
import java.io.IOException

/**
 * 10-дәріс: экспоненциалды күтумен қайталау (retry).
 * Тек IOException кезінде қайталайды, ал CancellationException ешқашан жұтылмайды.
 */
suspend fun <T> retryWithBackoff(
    times: Int = 3,
    initialDelayMillis: Long = 500L,
    factor: Double = 2.0,
    block: suspend () -> T
): T {
    require(times >= 1) { "times кемінде 1 болуы керек" }
    var currentDelay = initialDelayMillis
    repeat(times - 1) {
        try {
            return block()
        } catch (_: IOException) {
            delay(currentDelay)
            currentDelay = (currentDelay * factor).toLong()
        }
    }
    return block()
}
