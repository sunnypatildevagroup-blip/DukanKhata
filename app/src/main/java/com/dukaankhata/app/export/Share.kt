package com.dukaankhata.app.export

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Files are written to the app's private cache and shared through the system share sheet only. */
object Share {
    private fun dir(ctx: Context) = File(ctx.cacheDir, "share").apply { mkdirs() }
    fun newFile(ctx: Context, name: String) = File(dir(ctx), name)

    fun cleanup(ctx: Context) {
        val limit = System.currentTimeMillis() - 24L * 60 * 60 * 1000
        File(ctx.cacheDir, "share").listFiles()?.filter { it.lastModified() < limit }?.forEach { it.delete() }
    }

    fun file(ctx: Context, f: File, mime: String, title: String) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, title))
    }

    fun text(ctx: Context, text: String, title: String) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        ctx.startActivity(Intent.createChooser(i, title))
    }

    /** Opens WhatsApp with the message ready. The owner still has to press send. */
    fun whatsApp(ctx: Context, phone: String?, text: String, fallbackTitle: String) {
        val digits = phone.orEmpty().filter { it.isDigit() }
        val number = when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91" + digits.drop(1)
            digits.length >= 11 -> digits
            else -> ""
        }
        try {
            val i = if (number.isNotEmpty()) {
                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$number?text=" + Uri.encode(text)))
            } else {
                Intent(Intent.ACTION_SEND).setType("text/plain").setPackage("com.whatsapp").putExtra(Intent.EXTRA_TEXT, text)
            }
            ctx.startActivity(i)
        } catch (e: ActivityNotFoundException) {
            text(ctx, text, fallbackTitle)
        }
    }
}
