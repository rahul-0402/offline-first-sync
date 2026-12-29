package dev.rahulghag.offlinesync.core.network.fake

import kotlin.time.Duration.Companion.milliseconds

/** The three networks worth switching between by hand. Anything finer-grained is a test's [NetworkConditions]. */
enum class NetworkProfile(val conditions: NetworkConditions) {

    /** A decent mobile connection: noticeable latency, nothing fails. */
    HEALTHY(NetworkConditions(latency = 150.milliseconds)),

    /**
     * Slow and unreliable. About a third of requests get a 503, and some of the rest are applied on the server but
     * lose their response, so retries meet their own earlier writes.
     */
    FLAKY(NetworkConditions(latency = 1_200.milliseconds, errorRate = 0.3, lostResponseRate = 0.15)),

    /** No connection at all. */
    OFFLINE(NetworkConditions(offline = true)),
    ;

    companion object {
        /** The profile [conditions] were set from, or null when something else set them (usually a test). */
        fun of(conditions: NetworkConditions): NetworkProfile? = entries.firstOrNull { it.conditions == conditions }
    }
}
