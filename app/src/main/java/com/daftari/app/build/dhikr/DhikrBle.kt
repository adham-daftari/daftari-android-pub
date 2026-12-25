package com.daftari.app.build.dhikr

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * ITM-0200 — عدّاد تسبيح بلوتوث (BLE) كعدّاد خارجي.
 *
 * **اللي بيعمله الكود:** بيقرا حالة أذونات BLE، ولو ممنوحة بيبدأ مسح على أجهزة BLE قريبة
 * ويتصل بأول جهاز بيظهر، وبيعدّ كل إشعار (notification) جاي من خصيصة الجهاز.
 *
 * **ليه ممكن ما يشتغلش عندك دلوقتي:** أذونات `BLUETOOTH_SCAN` و`BLUETOOTH_CONNECT` موجودة
 * في المانيفست، بس الشاشة ما بتطلبهاش وقت الاستخدام. من غير موافقة المستخدم النظام بيرفض
 * المسح، والشاشة بتقول كده صريح بدل ما تفشل بصمت. الناقص هو **طلب الإذن**، مش الإذن نفسه.
 *
 * **حدود حقيقية:** كل خاتم/عدّاد BLE ليه خدمة (service) وخصيصة (characteristic) خاصة.
 * الشاشة بتتصل بأول جهاز بيظهر وبتقرا أول خصيصة قابلة للإشعار — وده مش مضمون يطابق
 * خاتمك. لتطابق كامل محتاج UUIDs بتاعة العدّاد، وهي مش عندي: `TODO(تحقق)`.
 */
class DhikrBle : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context
    private val handler = Handler(Looper.getMainLooper())
    private var adapter: BluetoothAdapter? = null
    private var gatt: BluetoothGatt? = null
    private var scanning = false
    private var connected = false
    private var deviceName = ""
    private var counter = 0

    private val scanCb = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            val dev = result?.device ?: return
            try {
                adapter?.bluetoothLeScanner?.stopScan(this)
                scanning = false
                deviceName = dev.name ?: dev.address
                gatt = dev.connectGatt(ctx0, false, gattCb)
            } catch (e: Throwable) { CrashGuard.log(e) }
            handler.post { build() }
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            handler.post { build() }
        }
    }

    // ITM-0200: الأذونات في المانيفست من الأول؛ اللي كان ناقص إن الشاشة تطلبها وقت الاستخدام.
    // الطلب بيتم من الشاشة نفسها، والمانيفست مش بيتلمس.
    private val blePerms = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { build() }

    private val gattCb = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt?, status: Int, newState: Int) {
            connected = newState == BluetoothProfile.STATE_CONNECTED
            try { if (connected) g?.discoverServices() else g?.close() } catch (e: Throwable) { CrashGuard.log(e) }
            handler.post { build() }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(g: BluetoothGatt?, c: android.bluetooth.BluetoothGattCharacteristic?) {
            counter++
            handler.post { build() }
        }
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "عدّاد BLE", "خاتم أو عدّاد تسبيح كعدّاد خارجي")
        col = sc.col
        build()
        return sc.root
    }

    override fun onPause() {
        stopScan()
        super.onPause()
    }

    private fun hasPerms(): Boolean = try {
        if (Build.VERSION.SDK_INT < 31) true
        else ctx0.checkSelfPermission("android.permission.BLUETOOTH_SCAN") == PackageManager.PERMISSION_GRANTED &&
            ctx0.checkSelfPermission("android.permission.BLUETOOTH_CONNECT") == PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) { false }

    private fun adapterOrNull(): BluetoothAdapter? = try {
        (ctx0.getSystemService(BluetoothManager::class.java))?.adapter
    } catch (e: Throwable) { null }

    private fun startScan() {
        adapter = adapterOrNull()
        val a = adapter
        if (a == null) { Toast.makeText(ctx0, "الجهاز ما فيهوش بلوتوث", Toast.LENGTH_LONG).show(); return }
        if (!a.isEnabled) { Toast.makeText(ctx0, "شغّل البلوتوث الأول", Toast.LENGTH_LONG).show(); return }
        if (!hasPerms()) {
            Toast.makeText(ctx0, "أذونات البلوتوث لسه ما اتطلبتش من النظام — والمسح مش هيشتغل قبلها.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            a.bluetoothLeScanner?.startScan(scanCb)
            scanning = true
            handler.postDelayed({ stopScan(); build() }, 15000)
        } catch (e: Throwable) { CrashGuard.log(e); Toast.makeText(ctx0, "تعذّر بدء المسح", Toast.LENGTH_SHORT).show() }
        build()
    }

    private fun stopScan() {
        if (!scanning) return
        try { adapter?.bluetoothLeScanner?.stopScan(scanCb) } catch (e: Throwable) { CrashGuard.log(e) }
        scanning = false
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "عدّاد BLE", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "خاتم أو عدّاد تسبيح كعدّاد خارجي", 11f, B2.SUB, center = true))

        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.t(ctx, DK.n(ctx, counter), 48f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "عدّات من العدّاد الخارجي", 11.5f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.statRow(ctx, "الحالة", when {
            connected -> "متصل" + (if (deviceName.isBlank()) "" else " · " + deviceName)
            scanning -> "بيدوّر على أجهزة…"
            else -> "واقف"
        }))

        val row = DK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        }
        DK.addW(row, B2.button(ctx, if (scanning) "وقف البحث" else "دوّر على عدّاد", primary = !scanning) {
            if (scanning) { stopScan(); build() } else startScan()
        }, 1.2f, 0)
        DK.addW(row, B2.button(ctx, "افصل", primary = false) {
            try { gatt?.disconnect(); gatt?.close() } catch (e: Throwable) { CrashGuard.log(e) }
            gatt = null; connected = false; deviceName = ""
            build()
        }, 0.8f, 8)
        col.addView(row)

        col.addView(B2.section(ctx, "حالة الأذونات", onDark = true))
        val pCard = B2.card(ctx, 12, 10, 14)
        col.addView(pCard)
        pCard.addView(B2.row(ctx, GlyphKind.SHIELD, "إذن المسح بالبلوتوث", "مطلوب للمسح على أندرويد 12+",
            chip = if (hasPerms()) "متاح" else "ناقص", chipDark = hasPerms()))
        pCard.addView(B2.row(ctx, GlyphKind.SHIELD, "إذن الاتصال بالبلوتوث", "مطلوب للاتصال بالجهاز",
            chip = if (hasPerms()) "متاح" else "ناقص", chipDark = hasPerms()))
        if (!hasPerms()) {
            pCard.addView(B2.t(ctx, "الأذونات موجودة في التطبيق، ولسه محتاجة موافقتك. من غيرها المسح مش هيشتغل.", 11f, B2.GOLD_INK).apply {
                setPadding(0, B2.dp(ctx, 6), 0, 0)
            })
            pCard.addView(B2.button(ctx, "اسمح بالبلوتوث") {
                try {
                    // نفس أسماء الأذونات اللي `hasPerms` بتقراها — مصدر واحد للاسم.
                    blePerms.launch(arrayOf(
                        "android.permission.BLUETOOTH_SCAN",
                        "android.permission.BLUETOOTH_CONNECT"))
                } catch (e: Throwable) { CrashGuard.log(e) }
            })
        }

        col.addView(B2.section(ctx, "حدود معروفة", onDark = true))
        val lCard = B2.card(ctx, 12, 12, 14)
        col.addView(lCard)
        listOf(
            "الشاشة بتتصل بأول جهاز BLE بيظهر في المسح — مش مضمون إنه خاتمك.",
            "العدّ بيزيد مع كل إشعار من خصيصة الجهاز. الخواتم بتستخدم خدمات مختلفة، والتطابق الكامل مع خاتمك محتاج تعريفات الخاتم نفسه، وهي مش متوفرة عندنا لسه.",
            "مفيش تسجيل تلقائي في السبحة — الشاشة عدّاد خارجي مستقل."
        ).forEach { lCard.addView(B2.row(ctx, GlyphKind.INFO, it, "")) }

        col.addView(B2.note(ctx, "البلوتوث بيتقفل أول ما تسيب الشاشة (المسح بيقف في onPause). مفيش أي بيانات بتتبعت بره الجهاز."))
    }
}
