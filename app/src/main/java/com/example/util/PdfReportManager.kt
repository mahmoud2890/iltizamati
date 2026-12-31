package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.ObligationCategory
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale

object PdfReportManager {

    private const val PAGE_WIDTH = 595   // A4 points
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun generateAnalyticsReportUri(
        context: Context,
        periodLabel: String,
        currencySymbol: String,
        totalPaid: Double,
        monthlyAverage: Double,
        onTimeRatePercent: Int,
        scheduledPaymentCount: Int,
        previousCycleDeltaText: String?,
        payments: List<PaymentRecordEntity>
    ): Uri {
        val doc = PdfDocument()
        val contentWidth = (PAGE_WIDTH - MARGIN * 2).toInt()
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas
        var y = MARGIN

        val emerald = Color.rgb(13, 92, 70)
        val gold = Color.rgb(200, 138, 30)
        val ink = Color.rgb(20, 33, 29)
        val muted = Color.rgb(83, 99, 93)
        val softBg = Color.rgb(240, 246, 243)
        val dividerColor = Color.rgb(218, 226, 222)

        val bgPaint = Paint().apply { isAntiAlias = true }
        val linePaint = Paint().apply {
            color = dividerColor
            strokeWidth = 1f
            isAntiAlias = true
        }

        val titlePaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = TextPaint().apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = TextPaint().apply {
            color = emerald
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = ink
            textSize = 10.5f
            isAntiAlias = true
        }
        val boldBodyPaint = TextPaint().apply {
            color = ink
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val mutedPaint = TextPaint().apply {
            color = muted
            textSize = 9.5f
            isAntiAlias = true
        }

        fun drawRtlText(
            c: Canvas,
            text: String,
            paint: TextPaint,
            xLeft: Float,
            yTop: Float,
            width: Int,
            align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
        ): Float {
            @Suppress("DEPRECATION")
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, width)
                .setAlignment(align)
                .setLineSpacing(2f, 1.15f)
                .build()
            c.save()
            c.translate(xLeft, yTop)
            layout.draw(c)
            c.restore()
            return layout.height.toFloat()
        }

        fun startNewPage() {
            doc.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = doc.startPage(pageInfo)
            canvas = page.canvas
            y = MARGIN
        }

        // Header banner
        bgPaint.color = emerald
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 76f, 14f, 14f, bgPaint)
        drawRtlText(
            canvas,
            "تقرير التزاماتي المالي",
            titlePaint,
            MARGIN + 18f,
            y + 16f,
            contentWidth - 36,
            Layout.Alignment.ALIGN_OPPOSITE
        )
        drawRtlText(
            canvas,
            "الفترة: $periodLabel  •  تاريخ التقرير: ${DateUtils.formatArabicDate(System.currentTimeMillis())}",
            subtitlePaint,
            MARGIN + 18f,
            y + 48f,
            contentWidth - 36,
            Layout.Alignment.ALIGN_OPPOSITE
        )
        y += 94f

        // Summary KPI box
        bgPaint.color = softBg
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 78f, 12f, 12f, bgPaint)
        val colWidth = (contentWidth - 32) / 3
        val onTimeLabel = if (scheduledPaymentCount == 0) "—" else "$onTimeRatePercent%"

        drawRtlText(canvas, "إجمالي المدفوع", mutedPaint, MARGIN + 16f + colWidth * 2, y + 14f, colWidth, Layout.Alignment.ALIGN_CENTER)
        drawRtlText(canvas, DateUtils.formatCurrency(totalPaid, currencySymbol), sectionPaint, MARGIN + 16f + colWidth * 2, y + 32f, colWidth, Layout.Alignment.ALIGN_CENTER)

        drawRtlText(canvas, "المتوسط الشهري", mutedPaint, MARGIN + 16f + colWidth, y + 14f, colWidth, Layout.Alignment.ALIGN_CENTER)
        drawRtlText(canvas, DateUtils.formatCurrency(monthlyAverage, currencySymbol), boldBodyPaint, MARGIN + 16f + colWidth, y + 32f, colWidth, Layout.Alignment.ALIGN_CENTER)

        drawRtlText(canvas, "الالتزام بالموعد", mutedPaint, MARGIN + 16f, y + 14f, colWidth, Layout.Alignment.ALIGN_CENTER)
        drawRtlText(canvas, onTimeLabel, boldBodyPaint, MARGIN + 16f, y + 32f, colWidth, Layout.Alignment.ALIGN_CENTER)

        if (!previousCycleDeltaText.isNullOrBlank()) {
            val deltaPaint = TextPaint(mutedPaint).apply { color = gold; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            drawRtlText(canvas, previousCycleDeltaText, deltaPaint, MARGIN + 16f, y + 54f, contentWidth - 32, Layout.Alignment.ALIGN_CENTER)
        }
        y += 96f

        // Category breakdown
        val grouped = payments
            .groupBy { ObligationCategory.fromKey(it.category) }
            .mapValues { (_, list) -> list.sumOf { it.amountPaid } }
            .entries
            .sortedByDescending { it.value }

        if (grouped.isNotEmpty()) {
            y += drawRtlText(canvas, "توزيع الإنفاق حسب النوع", sectionPaint, MARGIN, y, contentWidth, Layout.Alignment.ALIGN_OPPOSITE) + 8f
            grouped.forEach { (category, amount) ->
                if (y > PAGE_HEIGHT - 80f) startNewPage()
                val pct = if (totalPaid <= 0.0) 0 else ((amount / totalPaid) * 100).toInt()
                drawRtlText(canvas, "${category.titleAr} ($pct%)", bodyPaint, MARGIN + contentWidth / 2f, y, contentWidth / 2, Layout.Alignment.ALIGN_OPPOSITE)
                drawRtlText(canvas, DateUtils.formatCurrency(amount, currencySymbol), boldBodyPaint, MARGIN, y, contentWidth / 2, Layout.Alignment.ALIGN_NORMAL)
                y += 20f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 8f
            }
            y += 10f
        }

        // Payments list
        if (payments.isNotEmpty()) {
            if (y > PAGE_HEIGHT - 120f) startNewPage()
            y += drawRtlText(canvas, "تفاصيل العمليات المدفوعة (${payments.size})", sectionPaint, MARGIN, y, contentWidth, Layout.Alignment.ALIGN_OPPOSITE) + 8f

            payments.sortedByDescending { it.paidDateMillis }.forEach { record ->
                if (y > PAGE_HEIGHT - 70f) startNewPage()
                val dateText = DateUtils.formatArabicDateShort(record.paidDateMillis)
                val catText = ObligationCategory.fromKey(record.category).shortTitleAr
                drawRtlText(canvas, record.obligationTitle, boldBodyPaint, MARGIN + 130f, y, contentWidth - 130, Layout.Alignment.ALIGN_OPPOSITE)
                drawRtlText(canvas, DateUtils.formatCurrency(record.amountPaid, currencySymbol), boldBodyPaint, MARGIN, y, 120, Layout.Alignment.ALIGN_NORMAL)
                y += 16f
                val meta = "$dateText • $catText" + if (record.notes.isNotBlank()) " • ${record.notes}" else ""
                y += drawRtlText(canvas, meta, mutedPaint, MARGIN, y, contentWidth, Layout.Alignment.ALIGN_OPPOSITE) + 6f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 8f
            }
        }

        doc.finishPage(page)

        val cacheDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val cal = Calendar.getInstance()
        val fileName = String.format(
            Locale.US,
            "iltizamati_report_%04d-%02d-%02d.pdf",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val outFile = File(cacheDir, fileName)
        FileOutputStream(outFile).use { stream ->
            doc.writeTo(stream)
        }
        doc.close()

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
    }
}
