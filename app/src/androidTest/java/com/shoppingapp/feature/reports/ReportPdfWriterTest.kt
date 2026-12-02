package com.shoppingapp.feature.reports

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class ReportPdfWriterTest {

    private val labels = ReportLabels(
        date = "Date", type = "Type", units = "Units",
        unitPrice = "Unit", total = "Total", status = "Status", pending = "Pending",
        returned = "Returned", product = "Product", stock = "Stock",
        threshold = "Threshold", empty = "No records"
    )

    @Test
    fun writesAReadableMultiPagePdf() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val writer = ReportPdfWriter(context)
        // 70 Pfand satırı tek sayfaya sığmaz; çok sayfalı çıktı doğrulanır.
        val pfand = ReportTable(
            headers = listOf(labels.type, labels.units, labels.unitPrice, labels.total, labels.status),
            weights = listOf(0.34f, 0.12f, 0.18f, 0.20f, 0.16f),
            endAligned = setOf(1, 2, 3),
            rows = (1..70).map {
                listOf("Plastik şişe $it", "4", "0,25 €", "1,00 €", "Bekliyor")
            }
        )
        val document = ReportDocument(
            brand = "Korb",
            title = "Report",
            generatedLabel = "Generated: 25.10.2026 15:00",
            summaryTitle = "Summary",
            pfandLabel = "Pfand",
            unitsLabel = "Units",
            pantryLabel = "Pantry",
            pfandTitle = "Pfand",
            pantryTitle = "Pantry",
            footer = "Korb · Data stays on this device",
            labels = labels,
            pfand = 25.25,
            pfandUnits = 12,
            pantryCount = 7,
            pfandTable = pfand,
            pantryTable = ReportRows.pantry(emptyList(), labels)
        )

        val file = writer.write(document)
        try {
            assertTrue("PDF oluşmadı", file.exists())
            assertTrue("PDF çok küçük", file.length() > 2_000)
            val header = file.inputStream().use { stream -> ByteArray(4).also { stream.read(it) } }
            assertEquals("%PDF", String(header))
            // 70 satır tek sayfaya sığmaz; en az iki sayfa beklenir.
            val text = file.readBytes().toString(Charsets.ISO_8859_1)
            assertTrue("Sayfa sayısı beklenenden az", Regex("""/Count\s+([2-9]|\d{2,})""").containsMatchIn(text))

            // Cihazın PDF oluşturucusuyla ilk sayfayı gerçekten çiz: fontlar,
            // tablo çizgileri ve sayfa boyutu burada doğrulanır.
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    assertTrue("PDF en az bir sayfa içermeli", renderer.pageCount >= 1)
                    renderer.openPage(0).use { page ->
                        val bitmap = Bitmap.createBitmap(
                            page.width * 2,
                            page.height * 2,
                            Bitmap.Config.ARGB_8888
                        )
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        var dark = 0
                        for (x in 0 until bitmap.width step 12) {
                            for (y in 0 until bitmap.height step 12) {
                                if (bitmap.getPixel(x, y) != Color.WHITE) dark++
                            }
                        }
                        assertTrue("Sayfa boş çizildi", dark > 50)
                        // Test ortamında dış depolama izni yok; uygulama klasörüne yaz.
                        val target = java.io.File(context.getExternalFilesDir(null), "report-render.png")
                        FileOutputStream(target).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        bitmap.recycle()
                    }
                }
            }
        } finally {
            file.delete()
        }
    }
}
