package com.lpu.hostel

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReceiptGenerator {

    fun generateReceiptPdf(context: Context, fee: Fee, user: User): File {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 Size
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val paint = Paint()
        val textPaint = Paint()

        // Background
        paint.color = Color.WHITE
        canvas.drawRect(0f, 0f, 595f, 842f, paint)

        // Top Accent Banner (LPU Orange)
        paint.color = Color.parseColor("#E65100")
        canvas.drawRect(0f, 0f, 595f, 100f, paint)

        // Header Title
        textPaint.color = Color.WHITE
        textPaint.textSize = 22f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("LOVELY PROFESSIONAL UNIVERSITY", 595f / 2f, 45f, textPaint)

        textPaint.textSize = 14f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Official Hostel Fee Payment Receipt", 595f / 2f, 75f, textPaint)

        // Receipt Info Box
        val boxPaint = Paint()
        boxPaint.color = Color.parseColor("#FFF3E0")
        canvas.drawRoundRect(40f, 130f, 555f, 210f, 16f, 16f, boxPaint)

        val borderPaint = Paint()
        borderPaint.color = Color.parseColor("#E65100")
        borderPaint.style = Paint.Style.STROKE
        borderPaint.strokeWidth = 2f
        canvas.drawRoundRect(40f, 130f, 555f, 210f, 16f, 16f, borderPaint)

        textPaint.color = Color.parseColor("#E65100")
        textPaint.textSize = 16f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("RECEIPT NO: LPU-RCPT-${fee.id}", 60f, 165f, textPaint)

        textPaint.color = Color.DKGRAY
        textPaint.textSize = 12f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val dateStr = SimpleDateFormat("dd MMMM yyyy, hh:mm a", Locale.getDefault()).format(Date(if (fee.paidOn > 0) fee.paidOn else System.currentTimeMillis()))
        canvas.drawText("Date: $dateStr", 60f, 190f, textPaint)
        canvas.drawText("Payment Method: ${fee.method.ifBlank { "Online" }}", 330f, 190f, textPaint)

        // Section: Student Details
        paint.color = Color.parseColor("#F1F3F5")
        canvas.drawRect(40f, 240f, 555f, 275f, paint)

        textPaint.color = Color.BLACK
        textPaint.textSize = 12f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("STUDENT DETAILS", 50f, 262f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Student Name: ${user.name}", 50f, 300f, textPaint)
        canvas.drawText("Registration No: ${user.regNo}", 50f, 325f, textPaint)
        canvas.drawText("Course / Branch: ${user.course.ifBlank { "N/A" }}", 50f, 350f, textPaint)
        canvas.drawText("Contact Phone: ${user.phone.ifBlank { "N/A" }}", 50f, 375f, textPaint)

        // Section: Fee Details
        paint.color = Color.parseColor("#F1F3F5")
        canvas.drawRect(40f, 410f, 555f, 445f, paint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("FEE DESCRIPTION", 50f, 432f, textPaint)
        canvas.drawText("AMOUNT (INR)", 410f, 432f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(fee.title, 50f, 475f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("₹ ${fee.amount}", 410f, 475f, textPaint)

        // Horizontal Line
        paint.color = Color.LTGRAY
        canvas.drawLine(40f, 510f, 555f, 510f, paint)

        textPaint.textSize = 14f
        canvas.drawText("Total Paid:", 310f, 540f, textPaint)
        textPaint.color = Color.parseColor("#2E7D32")
        textPaint.textSize = 18f
        canvas.drawText("₹ ${fee.amount}", 410f, 540f, textPaint)

        // Stamp
        val stampPaint = Paint()
        stampPaint.color = Color.parseColor("#2E7D32")
        stampPaint.style = Paint.Style.STROKE
        stampPaint.strokeWidth = 3f
        canvas.drawRoundRect(60f, 580f, 230f, 630f, 10f, 10f, stampPaint)

        textPaint.color = Color.parseColor("#2E7D32")
        textPaint.textSize = 14f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("PAID & VERIFIED", 145f, 610f, textPaint)

        // Footer
        textPaint.color = Color.GRAY
        textPaint.textSize = 10f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("This is a computer-generated official receipt for LPU Hostel Management System.", 595f / 2f, 780f, textPaint)
        canvas.drawText("Lovely Professional University, Phagwara, Punjab - 144411", 595f / 2f, 795f, textPaint)

        pdfDocument.finishPage(page)

        val docsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        val file = File(docsDir, "LPU_Fee_Receipt_${fee.id}.pdf")

        FileOutputStream(file).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        return file
    }

    fun openPdf(context: Context, file: File) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Open Fee Receipt"))
    }

    fun sharePdf(context: Context, file: File) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share Fee Receipt"))
    }
}
