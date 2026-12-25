package com.app.lumio.owner.feature.sale.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.feature.sale.domain.Payment
import com.app.lumio.owner.feature.sale.domain.PricedName
import com.app.lumio.owner.feature.sale.domain.ReceiptDetail
import com.app.lumio.owner.feature.sale.domain.ReceiptFlag
import com.app.lumio.owner.feature.sale.domain.ReceiptLine
import com.app.lumio.owner.feature.sale.domain.ReceiptPayment
import com.app.lumio.owner.feature.sale.domain.ReceiptRefund
import com.app.lumio.owner.feature.sale.domain.ReceiptStatus
import com.app.lumio.owner.feature.sale.domain.RefundReason
import com.app.lumio.owner.feature.sale.domain.RefundedLine
import com.app.lumio.owner.shared.stale.StaleReason
import com.app.lumio.owner.texts
import com.app.lumio.owner.waitUntil
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReceiptDetailScreenTest {
    @get:Rule
    val screen = ScreenRule()

    @Test
    fun aPartlyRefundedReceiptReadsRowByRow() = runBlocking(Dispatchers.Main) {
        show(RECEIPT)

        waitUntil(
            listOf(
                "Struk BTR-B-000470",
                "Rp 82.000|Refund sebagian|Sab, 19 Des 2026, 19.42 · Pesanan 38 · BTR-B-000470|Bintaro",
                "Item",
                "2 × Es Kopi Susu Gula Aren|Rp 54.000|Large +Rp 5.000 · Kurang manis",
                "1 × Croissant Cokelat Almond|Rp 28.000|1 direfund",
                "Total|Rp 82.000|Termasuk PBJT Rp 7.455",
                "Pembayaran",
                "Kartu di mesin EDC|Rp 82.000|Ref. 771140",
                "Refund",
                "Croissant Cokelat Almond × 1|−Rp 28.000|" +
                    "19 Des 19.58 · Kualitas buruk · Rina Wijaya · Kartu, ref. 771188",
                "Bersih setelah refund|Rp 54.000",
                "Refund dibuat di back office atau di kasir. Aplikasi ini hanya untuk melihat.",
            ),
        ) { stops() }
        assertEquals(listOf("Struk BTR-B-000470", "Item", "Pembayaran", "Refund"), headings())
    }

    @Test
    fun discountsAndTaxOnTopStandAboveTheTotal() = runBlocking(Dispatchers.Main) {
        val line = ReceiptLine(
            quantity = 2,
            name = "Kopi Susu",
            amount = 52_000,
            options = listOf(PricedName("Tanpa susu", -2_000)),
            discounts = listOf(PricedName("Promo Kopi 10%", 5_200), PricedName("Potongan manual", -1_000)),
            refundedQuantity = 0,
        )
        show(
            PAID.copy(
                lines = listOf(line),
                discountAmount = 9_200,
                orderDiscounts = listOf("Member 5%", "Voucher Rp 5.000"),
                taxAmount = 4_280,
                taxIncluded = false,
                totalAmount = 47_080,
            ),
        )

        waitUntil(
            listOf(
                "2 × Kopi Susu|Rp 52.000|" +
                    "Tanpa susu −Rp 2.000 · Promo Kopi 10% −Rp 5.200 · Potongan manual Rp 1.000",
                "Diskon|−Rp 9.200|Member 5% · Voucher Rp 5.000",
                "PBJT|Rp 4.280",
                "Total|Rp 47.080",
            ),
        ) { between("Item", "Pembayaran") }
    }

    @Test
    fun aReceiptOfZeroHasNoPaymentAndNoTax() = runBlocking(Dispatchers.Main) {
        show(
            PAID.copy(
                totalAmount = 0,
                taxAmount = 0,
                discountAmount = 18_000,
                orderDiscounts = listOf("Traktiran Pemilik"),
                payments = emptyList(),
            ),
        )

        waitUntil(listOf("1 × Americano|Rp 18.000", "Diskon|−Rp 18.000|Traktiran Pemilik", "Total|Rp 0")) {
            between("Item", NOTE)
        }
    }

    @Test
    fun cashIsTunaiWhateverItsName() = runBlocking(Dispatchers.Main) {
        show(PAID.copy(payments = listOf(ReceiptPayment(CASH, 10_000, null), ReceiptPayment(QRIS, 8_000, "667399"))))

        waitUntil(listOf("Tunai|Rp 10.000", "QRIS Meja|Rp 8.000|Ref. 667399")) { between("Pembayaran", NOTE) }
    }

    @Test
    fun eachRefundSaysOnceWhenWhyAndByWhom() = runBlocking(Dispatchers.Main) {
        val first = ReceiptRefund(
            madeAt = Instant.parse("2026-12-31T08:00:00Z"),
            reason = RefundReason.CustomerReturned,
            staffName = "Rina Wijaya",
            tender = CASH,
            reference = null,
            totalAmount = 30_000,
            lines = listOf(RefundedLine("Teh Melati", 1, 0), RefundedLine("Croissant", 2, 30_000)),
        )
        val nextYear = first.copy(
            madeAt = Instant.parse("2027-01-02T03:15:00Z"),
            reason = RefundReason.Other,
            totalAmount = 60_000,
            lines = listOf(RefundedLine("Biji Kopi", 1, 60_000)),
        )
        show(PAID.copy(totalAmount = 82_000, status = ReceiptStatus.Refunded, refunds = listOf(first, nextYear)))

        waitUntil(
            listOf(
                "Teh Melati × 1|Rp 0",
                "Croissant × 2|−Rp 30.000|31 Des 15.00 · Barang dikembalikan · Rina Wijaya · Tunai",
                "Biji Kopi × 1|−Rp 60.000|2 Jan 2027 10.15 · Alasan lain · Rina Wijaya · Tunai",
                "Bersih setelah refund|−Rp 8.000",
            ),
        ) { between("Refund", NOTE) }
    }

    @Test
    fun theDayIsThatOfTheOutlet() = runBlocking(Dispatchers.Main) {
        show(PAID.copy(soldAt = Instant.parse("2026-12-24T16:30:00Z")), ZoneId.of("Asia/Makassar"))

        waitUntil(true) { stops().any { "Jum, 25 Des 2026, 00.30 · Pesanan 38" in it } }
    }

    @Test
    fun aFlagTakesThePlaceOfLunasAndStandsBesideEveryOtherStatus() = runBlocking(Dispatchers.Main) {
        val expected = mapOf(
            ReceiptStatus.Paid to "Rp 18.000|Perlu dicek|",
            ReceiptStatus.Refunded to "Rp 18.000|Direfund|Perlu dicek|",
            null to "Rp 18.000|Status lain|Perlu dicek|",
        )
        for ((status, start) in expected) {
            show(PAID.copy(status = status, flags = listOf(ReceiptFlag.TotalsMismatch)))
            waitUntil(true) { stops().any { it.startsWith(start) } }
        }
        show(PAID)
        waitUntil(true) { stops().any { it.startsWith("Rp 18.000|Lunas|") } }
    }

    @Test
    fun theReasonForOldFiguresStandsBeforeOneBannerForEachFlag() = runBlocking(Dispatchers.Main) {
        val receipt = PAID.copy(flags = ReceiptFlag.entries)
        show(ReceiptDetailContent.Loaded(receipt, READ_AT, StaleReason.Offline))

        waitUntil(true) { stops().getOrNull(1).orEmpty().startsWith("Offline. Angka dari ") }
        assertEquals(
            listOf(
                "Total tidak cocok|Cocokkan struk dengan kasir.",
                "Nomor struk dipakai dua kali|Cek struk lain dengan nomor ini.",
                "Data tidak dikenal|Barang, metode bayar, staf, atau shift di struk ini tidak dikenal.",
                "Kasir tidak punya izin|Cek peran kasir di back office.",
                "Jam kasir tidak wajar|Cek tanggal dan jam di perangkat kasir.",
                "Struk perlu dicek|Cocokkan struk dengan kasir.",
            ),
            stops().drop(2).takeWhile { !it.startsWith("Rp ") },
        )
    }

    @Test
    fun aReceiptThatIsNotThereHasNoButtonAndAFailedOneTriesAgain() = runBlocking(Dispatchers.Main) {
        show(ReceiptDetailContent.NotThere)
        waitUntil(true) { "Struk tidak bisa dibuka" in stops() }
        assertFalse("Coba lagi" in stops())

        var tries = 0
        show(ReceiptDetailContent.Failed, onRetry = { tries++ })
        waitUntil(true) { "Coba lagi" in stops() }
        nodes().single { "Coba lagi" in it.texts() }.config[SemanticsActions.OnClick].action!!.invoke()
        assertEquals(1, tries)
    }

    @Test
    fun theNumberAndTheOutletShowWhileTheReceiptLoads() = runBlocking(Dispatchers.Main) {
        show(ReceiptDetailContent.Loading)

        waitUntil(true) { stops().containsAll(listOf("Struk BTR-B-000470", "Bintaro")) }
        assertTrue(stops().none { "Rp" in it })
    }

    private fun show(receipt: ReceiptDetail, zone: ZoneId = JAKARTA) =
        show(ReceiptDetailContent.Loaded(receipt, READ_AT, stale = null), zone)

    private fun show(content: ReceiptDetailContent, zone: ZoneId = JAKARTA, onRetry: () -> Unit = {}) =
        screen.show {
            LumioTheme {
                ReceiptDetailScreen(
                    content = content,
                    receiptNumber = "BTR-B-000470",
                    outletName = "Bintaro",
                    zone = zone,
                    onBack = {},
                    onRetry = onRetry,
                    contentPadding = PaddingValues(),
                )
            }
        }

    /** The texts of each stop of TalkBack from top to bottom, with ordinary spaces. */
    private fun stops() = nodes()
        .map { it.texts().joinToString("|").replace('\u00A0', ' ') }
        .filter { it.isNotEmpty() }

    /** The stops after [start] and before [end]. */
    private fun between(start: String, end: String) =
        stops().dropWhile { it != start }.drop(1).takeWhile { it != end }

    private fun headings() = nodes().filter { SemanticsProperties.Heading in it.config }.flatMap { it.texts() }

    /** From top to bottom. */
    private fun nodes() = screen.nodes().sortedBy { it.positionInRoot.y }

    private companion object {
        const val NOTE = "Refund dibuat di back office atau di kasir. Aplikasi ini hanya untuk melihat."
        val JAKARTA: ZoneId = ZoneId.of("Asia/Jakarta")
        val READ_AT: Instant = Instant.parse("2026-12-20T06:58:00Z")
        val CASH = Payment(isCash = true, "Cash")
        val QRIS = Payment(isCash = false, "QRIS Meja")

        /** Figma 183:640. */
        val RECEIPT = ReceiptDetail(
            receiptNumber = "BTR-B-000470",
            orderNumber = "38",
            soldAt = Instant.parse("2026-12-19T12:42:00Z"),
            totalAmount = 82_000,
            discountAmount = 0,
            taxAmount = 7_455,
            taxIncluded = true,
            status = ReceiptStatus.PartiallyRefunded,
            flags = emptyList(),
            lines = listOf(
                ReceiptLine(
                    quantity = 2,
                    name = "Es Kopi Susu Gula Aren",
                    amount = 54_000,
                    options = listOf(PricedName("Large", 5_000), PricedName("Kurang manis", 0)),
                    discounts = emptyList(),
                    refundedQuantity = 0,
                ),
                ReceiptLine(1, "Croissant Cokelat Almond", 28_000, emptyList(), emptyList(), refundedQuantity = 1),
            ),
            orderDiscounts = emptyList(),
            payments = listOf(ReceiptPayment(Payment(isCash = false, "Kartu di mesin EDC"), 82_000, "771140")),
            refunds = listOf(
                ReceiptRefund(
                    madeAt = Instant.parse("2026-12-19T12:58:00Z"),
                    reason = RefundReason.QualityIssue,
                    staffName = "Rina Wijaya",
                    tender = Payment(isCash = false, "Kartu"),
                    reference = "771188",
                    totalAmount = 28_000,
                    lines = listOf(RefundedLine("Croissant Cokelat Almond", 1, 28_000)),
                ),
            ),
        )
        val PAID = RECEIPT.copy(
            totalAmount = 18_000,
            taxAmount = 1_636,
            status = ReceiptStatus.Paid,
            lines = listOf(ReceiptLine(1, "Americano", 18_000, emptyList(), emptyList(), refundedQuantity = 0)),
            payments = listOf(ReceiptPayment(CASH, 18_000, null)),
            refunds = emptyList(),
        )
    }
}
