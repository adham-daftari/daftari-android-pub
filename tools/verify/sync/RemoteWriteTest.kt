package com.daftari.sync

// Group 4: what each HTTP answer means, and when a re-create is allowed.

internal fun remoteWriteClassifyTests() {
    section("Re-creating the file: only on proven absence")

    // what each HTTP answer means
    check("200 is OK", RemoteWrite.classify(200) == WriteOutcome.OK)
    check("204 is OK", RemoteWrite.classify(204) == WriteOutcome.OK)
    check("404 means missing", RemoteWrite.classify(404) == WriteOutcome.MISSING)
    check("410 means missing", RemoteWrite.classify(410) == WriteOutcome.MISSING)
    check("401 is not missing", RemoteWrite.classify(401) == WriteOutcome.UNAUTHORIZED)
    check("403 is not missing", RemoteWrite.classify(403) == WriteOutcome.FORBIDDEN)
    check("429 is not missing", RemoteWrite.classify(429) == WriteOutcome.RATE_LIMITED)
    check("500 is not missing", RemoteWrite.classify(500) == WriteOutcome.SERVER_ERROR)
    check("503 is not missing", RemoteWrite.classify(503) == WriteOutcome.SERVER_ERROR)
    check("a dropped connection is not missing", RemoteWrite.classify(null, networkError = true) == WriteOutcome.NETWORK_ERROR)
    check("an unknown status is not missing", RemoteWrite.classify(418) == WriteOutcome.UNKNOWN)

    // the decision
    check("a successful update is done", RemoteWrite.decide(WriteOutcome.OK) { SearchResult.Absent } == WriteAction.DONE)
    check("missing plus a confirmed absence creates",
        RemoteWrite.decide(WriteOutcome.MISSING) { SearchResult.Absent } == WriteAction.CREATE)
    check("missing but the file is still there does not create",
        RemoteWrite.decide(WriteOutcome.MISSING) { SearchResult.Found(RemoteFileRef("f9", "n")) } == WriteAction.FAIL)
    check("missing but the search failed does not create",
        RemoteWrite.decide(WriteOutcome.MISSING) { SearchResult.Failed("timeout") } == WriteAction.FAIL)

    var asked = 0
    val allOther = listOf(WriteOutcome.UNAUTHORIZED, WriteOutcome.FORBIDDEN, WriteOutcome.RATE_LIMITED,
        WriteOutcome.SERVER_ERROR, WriteOutcome.NETWORK_ERROR, WriteOutcome.UNKNOWN)
    var neverCreates = true
    for (outcome in allOther) {
        for (research in listOf(SearchResult.Absent, SearchResult.Found(RemoteFileRef("f", "n")), SearchResult.Failed("x"))) {
            val action = RemoteWrite.decide(outcome) { asked++; research }
            if (action == WriteAction.CREATE) neverCreates = false
        }
    }
    check("no outcome other than a proven 404 ever creates", neverCreates)
    check("and for those outcomes the search is not even asked", asked == 0, "asked=$asked")

}

fun main() {
    remoteWriteClassifyTests()
    finish()
}
