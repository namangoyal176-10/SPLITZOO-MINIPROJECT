package com.splitsmart.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Utils {

    fun formatAmount(amount: Double): String {
        return "₹%.2f".format(amount)
    }

    fun formatAmountInt(amount: Double): String {
        return "₹${amount.toLong().toIndianFormat()}"
    }

    fun Long.toIndianFormat(): String {
        val s = this.toString()
        if (s.length <= 3) return s
        val result = StringBuilder()
        val mod = s.length % 2
        s.forEachIndexed { i, c ->
            result.append(c)
            if (i == s.length - 4 || (i > 1 && i < s.length - 1 && (i - mod) % 2 == 1)) {
                result.append(',')
            }
        }
        return result.toString()
    }

    fun getCurrentTimestamp(): String {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        return sdf.format(Date())
    }

    fun generateTransactionId(): String {
        return "SS${System.currentTimeMillis().toString().takeLast(8)}"
    }

    fun vibrate(context: Context, duration: Long = 50) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                @Suppress("DEPRECATION")
                v.vibrate(duration)
            }
        } catch (_: Exception) {}
    }

    fun showToast(context: Context, message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun generateQRCode(content: String, size: Int = 512): Bitmap {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val writer = QRCodeWriter()
        val matrix = writer.encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bmp
    }

    fun View.visible() { visibility = View.VISIBLE }
    fun View.gone()    { visibility = View.GONE }
    fun View.invisible() { visibility = View.INVISIBLE }

    fun simulateBillText(total: Int): String {
        val items = listOf(
            "Paneer Tikka" to 280,
            "Dal Makhani"  to 220,
            "Naan x3"      to 90,
            "Lassi x2"     to 120,
            "Service Charge" to 71
        )
        val subtotal = items.sumOf { it.second }
        val gst = (subtotal * 0.05).toInt()
        val sb = StringBuilder()
        sb.appendLine("PUNJAB GRILL")
        sb.appendLine("Table: 4   Guests: 3")
        sb.appendLine("─".repeat(28))
        items.forEach { (name, price) -> sb.appendLine("${name.padEnd(20)}₹$price") }
        sb.appendLine("─".repeat(28))
        sb.appendLine("${"Subtotal".padEnd(20)}₹$subtotal")
        sb.appendLine("${"GST (5%)".padEnd(20)}₹$gst")
        sb.appendLine("─".repeat(28))
        sb.appendLine("${"TOTAL".padEnd(20)}₹${subtotal + gst}")
        return sb.toString()
    }
}
