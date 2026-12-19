package com.daftari.sync.android

import android.app.Activity
import com.daftari.sync.SyncStatus

/**
 * اللي شاشة «الحساب والمزامنة» بتحتاجه من المزامنة، في واجهة واحدة.
 *
 * **14 ديسمبر 2026:** الشاشة كانت بتنده `SyncFacade` مباشرة. و`SyncFacade` بيبني `TokenStore`
 * في أول حقل، و`TokenStore` بينده `KeyStore.getInstance("AndroidKeyStore")` — وده مش موجود
 * في بيئة الرندر، فالبناء نفسه بيرمي، والشاشة كانت بترسم سطر خطأ واحد ومفيش اختبار يقدر
 * يقيس الأرقام اللي عليها. الواجهة دي بتسمح للاختبار يحقن حالة معروفة بدل ما يبني الحقيقي.
 *
 * الإعداد ده اتكسر مرتين قبل كده في نفس المكان (`SyncUi.lastSyncText` و`B2.dateLine`)،
 * فالتست اللي بيقيسه لازم يفضل شغال مش متعطّل.
 */
interface SyncSurface {
    fun status(): SyncStatus
    fun observe(listener: (SyncStatus) -> Unit): () -> Unit
    fun signIn(activity: Activity)
    fun signOut()
    fun syncNow(onDone: (Boolean, String) -> Unit = { _, _ -> })
}
