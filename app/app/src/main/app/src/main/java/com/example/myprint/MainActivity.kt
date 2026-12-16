package com.example.myprint

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.print.PrintHelper
import java.io.FileOutputStream

class MainActivity : Activity() {

    private var fileUri: Uri? = null
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        status = TextView(this).apply {
            text = "لم يتم اختيار ملف"
            textSize = 18f
            gravity = Gravity.CENTER
        }
        val pick = Button(this).apply {
            text = "اختيار ملف (PDF أو صورة)"
            setOnClickListener { pickFile() }
        }
        val print = Button(this).apply {
            text = "طباعة"
            setOnClickListener { doPrint() }
        }
        root.addView(status)
        root.addView(pick)
        root.addView(print)
        setContentView(root)

        if (intent?.action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            val u = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (u != null) setFile(u)
        }
    }

    private fun pickFile() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/pdf", "image/*"))
        }
        @Suppress("DEPRECATION")
        startActivityForResult(i, 1)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) {
            data?.data?.let { setFile(it) }
        }
    }

    private fun setFile(u: Uri) {
        fileUri = u
        status.text = "الملف: " + (u.lastPathSegment ?: u.toString())
    }

    private fun doPrint() {
        val u = fileUri
        if (u == null) {
            Toast.makeText(this, "اختر ملفاً أولاً", Toast.LENGTH_SHORT).show()
            return
        }
        val mime = contentResolver.getType(u) ?: ""
        try {
            if (mime.startsWith("image/")) {
                PrintHelper(this).apply {
                    scaleMode = PrintHelper.SCALE_MODE_FIT
                }.printBitmap("طباعة صورة", u)
            } else {
                val pm = getSystemService(PRINT_SERVICE) as PrintManager
                pm.print("طباعة مستند", UriPdfAdapter(this, u), null)
            }
        } catch (e: Exception) {
            Toast.makeText(this, "تعذرت الطباعة: " + e.message, Toast.LENGTH_LONG).show()
        }
    }
}

class UriPdfAdapter(private val activity: Activity, private val uri: Uri) :
    PrintDocumentAdapter() {

    override fun onLayout(
        old: PrintAttributes?, new: PrintAttributes?, c: CancellationSignal?,
        cb: LayoutResultCallback, extras: Bundle?
    ) {
        if (c?.isCanceled == true) { cb.onLayoutCancelled(); return }
        val info = PrintDocumentInfo.Builder("document.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
            .build()
        cb.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<PageRange>, dest: ParcelFileDescriptor,
        c: CancellationSignal?, cb: WriteResultCallback
    ) {
        Thread {
            try {
                activity.contentResolver.openInputStream(uri)!!.use { input ->
                    FileOutputStream(dest.fileDescriptor).use { out -> input.copyTo(out) }
                }
                cb.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                cb.onWriteFailed(e.message)
            }
        }.start()
    }
}
