package com.soulware.sgt.shared.infrastructure.http

import com.soulware.sgt.shared.domain.FailureReason
import com.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import retrofit2.HttpException
import java.io.IOException

/**
 * What sgt and the beneficiary registry answer a refusal with. Both write the status and their own
 * message; sgt also names which failure it is in `code` and what it involves in `details`.
 */
@Serializable
data class ErrorEnvelope(
    val status: Int? = null,
    val code: String? = null,
    val message: String? = null,
    val details: JsonObject? = null,
)

private val errorJson = Json { ignoreUnknownKeys = true }

/** @return the refusal the response carried, or null when its body is not one */
fun HttpException.envelope(): ErrorEnvelope? = runCatching {
    response()?.errorBody()?.string()?.let { errorJson.decodeFromString<ErrorEnvelope>(it) }
}.getOrNull()

/** The failure an HTTP status stands for, when nothing more specific applies. */
fun HttpException.reason(envelope: ErrorEnvelope? = envelope()): FailureReason = when (code()) {
    401 -> FailureReason.SessionEnded
    403 -> FailureReason.NotAllowed
    in 400..499 -> FailureReason.Rejected(envelope?.message)
    else -> FailureReason.Unexpected
}

/**
 * Runs a call to the BFF and answers with what it came to, so no adapter lets an exception of the
 * HTTP stack out of the infrastructure layer.
 *
 * @param onRefused what a refusal that is an answer of its own comes to, such as a 404 meaning
 *                  "there is none"; null leaves the refusal a failure
 */
suspend fun <T> remoteCall(
    onRefused: (HttpException) -> Outcome<T>? = { null },
    call: suspend () -> T,
): Outcome<T> = try {
    Outcome.Success(call())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: IOException) {
    Outcome.Failure(FailureReason.Offline)
} catch (refused: HttpException) {
    onRefused(refused) ?: Outcome.Failure(refused.reason())
} catch (_: SerializationException) {
    Outcome.Failure(FailureReason.Unexpected)
}
