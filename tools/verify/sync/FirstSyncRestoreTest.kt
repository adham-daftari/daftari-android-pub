package com.daftari.sync

// Group 3: first sync for a new account, and restore after a file vanished - against a fake remote.

internal fun firstSyncRestoreTests() {
    // the whole sequence, against a fake
    run {
        val remote = FakeRemote()
        val ok = RemoteWriter.write(remote, "phone", "body")
        check("a normal sync updates the file and creates nothing", ok && remote.updates == 1 && remote.creates == 0,
            "updates=${remote.updates} creates=${remote.creates}")
    }
    // first sync for a new account: nothing exists, the search succeeds and says so, no update happens
    run {
        val remote = FakeRemote(file = null)
        val ok = RemoteWriter.write(remote, "phone", "body")
        check("a new account creates the file on the first sync",
            ok && remote.creates == 1 && remote.updates == 0, "creates=${remote.creates} updates=${remote.updates}")
        check("and it never attempts an update with no file id", remote.updates == 0)
    }
    run {
        // the same path when the folder itself does not exist yet: Google creates it on first create
        val remote = FakeRemote(file = null, forceSearch = SearchResult.Absent)
        check("an absent folder is still just an absent file", RemoteWriter.write(remote, "phone", "b") && remote.creates == 1)
    }
    run {
        val remote = FakeRemote(vanishOnUpdate = true, updateOutcome = WriteOutcome.MISSING)
        val ok = RemoteWriter.write(remote, "phone", "body")
        check("a file that really vanished is created again exactly once",
            ok && remote.creates == 1 && remote.updates == 1, "creates=${remote.creates}")
    }
    run {
        val remote = FakeRemote(updateOutcome = WriteOutcome.SERVER_ERROR)
        val ok = RemoteWriter.write(remote, "phone", "body")
        check("a 500 fails the pass and creates no copy", !ok && remote.creates == 0)
    }
    run {
        val remote = FakeRemote(updateOutcome = WriteOutcome.FORBIDDEN)
        val ok = RemoteWriter.write(remote, "phone", "body")
        check("a 403 fails the pass, creates no copy, and does not re-search",
            !ok && remote.creates == 0 && remote.searches == 1, "searches=${remote.searches}")
    }
    run {
        val remote = FakeRemote(forceSearch = SearchResult.Failed("no network"))
        val ok = RemoteWriter.write(remote, "phone", "body")
        check("a search that could not run does nothing at all", !ok && remote.creates == 0 && remote.updates == 0)
    }
    run {
        // Google's list can still return a file that was just deleted. Found means: do not duplicate.
        val remote = FakeRemote(updateOutcome = WriteOutcome.MISSING)
        val ok = RemoteWriter.write(remote, "phone", "body")
        check("an inconsistent re-search does not create a second file", !ok && remote.creates == 0)
    }
    run {
        val remote = FakeRemote(createOutcome = WriteOutcome.SERVER_ERROR, forceSearch = SearchResult.Absent)
        val ok = RemoteWriter.write(remote, "phone", "body")
        check("a failed create reports failure instead of pretending", !ok && remote.creates == 1)
    }
    run {
        val remote = FakeRemote(updateOutcome = WriteOutcome.RATE_LIMITED)
        RemoteWriter.write(remote, "phone", "body")
        check("no matter how many times it is retried, a rate limit never grows the file set",
            remote.creates == 0)
    }
}

fun main() {
    firstSyncRestoreTests()
    finish()
}
