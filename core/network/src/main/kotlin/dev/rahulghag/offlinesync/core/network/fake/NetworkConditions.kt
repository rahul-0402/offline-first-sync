package dev.rahulghag.offlinesync.core.network.fake

import kotlin.time.Duration

/** How the fake server's network behaves. Rates are per request, from 0.0 (never) to 1.0 (always). */
data class NetworkConditions(
    val latency: Duration = Duration.ZERO,
    /** Requests answered with 503 before the server looks at them. Nothing changes on the server. */
    val errorRate: Double = 0.0,
    /**
     * Requests the server handles whose response never arrives. The write happened, but the client can't know, so
     * a retry meets its own earlier write. This is the case that makes sync idempotency matter.
     */
    val lostResponseRate: Double = 0.0,
    /** Every request fails to connect, as with no network at all. */
    val offline: Boolean = false,
) {
    init {
        require(!latency.isNegative()) { "latency must not be negative: $latency" }
        require(errorRate in 0.0..1.0) { "errorRate must be in 0.0..1.0: $errorRate" }
        require(lostResponseRate in 0.0..1.0) { "lostResponseRate must be in 0.0..1.0: $lostResponseRate" }
    }
}
