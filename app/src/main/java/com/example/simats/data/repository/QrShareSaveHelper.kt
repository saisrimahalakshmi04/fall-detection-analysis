package com.example.simats.data.repository

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object QrShareSaveHelper {

    /**
     * Renders a crisp, high-contrast printable PNG card containing ONLY the QR code
     * (opaque token), patient name, Patient ID, and instructions — never raw medical records.
     */
    fun renderPrintableQrCard(
        qrPayload: String,
        patientName: String,
        patientCode: String,
    ): Bitmap? {
        val qr = MedicalQrCodec.generateQrBitmap(qrPayload, 700) ?: return null
        val cardW = 860
        val cardH = 1040
        val card = Bitmap.createBitmap(cardW, cardH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(card)
        canvas.drawColor(Color.WHITE)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(37, 99, 235)
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val idPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }

        val cx = cardW / 2f
        canvas.drawText("SAFE FALL · MY MEDICAL QR CODE", cx, 66f, headerPaint)
        canvas.drawBitmap(qr, (cardW - qr.width) / 2f, 106f, null)

        val displayName = patientName.ifBlank { "Registered Patient" }
        canvas.drawText(displayName, cx, 868f, namePaint)
        val displayCode = if (patientCode.isNotBlank()) "Patient ID: $patientCode" else "Verified Safe Fall Patient"
        canvas.drawText(displayCode, cx, 918f, idPaint)
        canvas.drawText("Scan with Safe Fall Caregiver App", cx, 976f, notePaint)

        qr.recycle()
        return card
    }

    suspend fun saveQrToDeviceGallery(
        context: Context,
        qrPayload: String,
        patientName: String,
        patientCode: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderPrintableQrCard(qrPayload, patientName, patientCode)
                ?: error("Unable to generate QR image.")
            val safeTag = patientCode.ifBlank { "patient" }.replace("[^A-Za-z0-9_-]".toRegex(), "_")
            val fileName = "SafeFall_MedicalQR_${safeTag}_${System.currentTimeMillis()}.png"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SafeFall")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore entry.")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: error("Unable to write QR image stream.")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    throw e
                } finally {
                    bitmap.recycle()
                }
                "Saved to Pictures/SafeFall/$fileName"
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                    "SafeFall",
                ).apply { mkdirs() }
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                bitmap.recycle()
                "Saved to ${outFile.absolutePath}"
            }
        }
    }

    suspend fun shareQrImage(
        context: Context,
        qrPayload: String,
        patientName: String,
        patientCode: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderPrintableQrCard(qrPayload, patientName, patientCode)
                ?: error("Unable to prepare QR image for sharing.")
            val cacheDir = File(context.cacheDir, "shared_qr").apply { mkdirs() }
            val safeTag = patientCode.ifBlank { "patient" }.replace("[^A-Za-z0-9_-]".toRegex(), "_")
            val file = File(cacheDir, "SafeFall_MedicalQR_${safeTag}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Safe Fall Medical QR Code ($patientCode)")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Safe Fall Medical QR Code for ${patientName.ifBlank { "Patient" }} (${patientCode}). " +
                        "Scan using the Safe Fall Caregiver Scanner.",
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(intent, "Share Medical QR Code"))
            }
            Unit
        }
    }
}
