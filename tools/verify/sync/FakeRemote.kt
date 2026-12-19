package com.daftari.sync

internal class FakeRemote(
    var file: RemoteFileRef? = RemoteFileRef("f1", "daftari-sync-phone.json"),
    var updateOutcome: WriteOutcome = WriteOutcome.OK,
    var createOutcome: WriteOutcome = WriteOutcome.OK,
    var forceSearch: SearchResult? = null,
    /** the file vanishes between the search and the update, as when the user deletes it */
    var vanishOnUpdate: Boolean = false
) : SyncRemote {
    var creates = 0
    var updates = 0
    var searches = 0
    var createdBodies = ArrayList<String>()

    override fun search(device: String): SearchResult {
        searches++
        forceSearch?.let { return it }
        return file?.let { SearchResult.Found(it) } ?: SearchResult.Absent
    }

    override fun create(device: String, body: String): WriteOutcome {
        creates++
        createdBodies.add(body)
        if (createOutcome == WriteOutcome.OK && file == null) file = RemoteFileRef("f" + (creates + 1), "daftari-sync-phone.json")
        return createOutcome
    }

    override fun update(fileId: String, body: String): WriteOutcome {
        updates++
        if (vanishOnUpdate) file = null
        return updateOutcome
    }
}

