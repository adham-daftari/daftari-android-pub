package com.daftari.sync

/**
 * The one place the retention number lives. The purge uses it and the screen prints it, so the
 * sentence the user reads ("محفوظ 30 يوم") is the number the code actually applies.
 */
object Trash {
    const val RETENTION_DAYS = Compactor.RETENTION_DAYS

    fun retentionMs(): Long = Compactor.retentionMs(RETENTION_DAYS)

    /** The sentence that goes next to the trash list. Never hard-code this in a screen. */
    fun line(): String = "المحذوف بيتحفظ $RETENTION_DAYS يوم، وتقدر ترجّعه في أي وقت خلال المدة دي. بعدها بيتشال نهائي."
}
