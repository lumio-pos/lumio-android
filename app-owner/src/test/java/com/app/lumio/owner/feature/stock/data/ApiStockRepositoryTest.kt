package com.app.lumio.owner.feature.stock.data

import com.app.lumio.network.ApiResult
import com.app.lumio.network.StockAlert
import com.app.lumio.network.StockLevel
import com.app.lumio.owner.feature.stock.domain.LowStockCount
import com.app.lumio.owner.feature.stock.domain.OutletAlerts
import com.app.lumio.owner.feature.stock.domain.StockBadge.Empty
import com.app.lumio.owner.feature.stock.domain.StockBadge.Low
import com.app.lumio.owner.feature.stock.domain.StockBadge.Minus
import com.app.lumio.owner.feature.stock.domain.StockItem
import com.app.lumio.owner.feature.stock.domain.StockResult
import com.app.lumio.owner.rejected
import com.app.lumio.owner.shared.outlet.Outlet
import com.app.lumio.owner.shared.outlet.OutletRepository
import com.app.lumio.owner.shared.outlet.OutletsResult
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class ApiStockRepositoryTest {
    /** The outlets whose levels were read, in order, each with the status that was asked for. */
    private val levelReads = mutableListOf<Pair<String, String>>()

    @Test
    fun `the sample shop shows two outlets, the most urgent items first`() {
        val outlets = listOf(
            outlet("bintaro", "Bintaro"),
            outlet("denpasar", "Denpasar"),
            outlet("depok", "Depok", isActive = false),
            outlet("kemang", "Kemang"),
            outlet("sudirman", "Sudirman"),
        )
        val alerts = listOf(
            alert("bintaro", "arabika", "2.305", "3"),
            alert("bintaro", "croissant", "10", "10"),
            alert("bintaro", "gula", "-0.02", "2.5"),
            alert("bintaro", "susu", "-1.4", "5"),
            alert("kemang", "senja", "-2", null),
            alert("kemang", "susu", "3.5", "5"),
        )
        val levels = mapOf(
            "bintaro" to listOf(
                level("arabika", "kg"),
                level("croissant", "pcs"),
                level("gula", "kg"),
                level("susu", "liter"),
            ),
            "kemang" to listOf(level("senja", "pcs"), level("susu", "liter")),
        )

        val expected = listOf(
            OutletAlerts(
                "bintaro",
                "Bintaro",
                listOf(
                    StockItem("gula", "Name of gula", "-0.02", "kg", "2.5", Minus),
                    StockItem("susu", "Name of susu", "-1.4", "liter", "5", Minus),
                    StockItem("arabika", "Name of arabika", "2.305", "kg", "3", Low),
                    StockItem("croissant", "Name of croissant", "10", "pcs", "10", Low),
                ),
            ),
            OutletAlerts(
                "kemang",
                "Kemang",
                listOf(
                    StockItem("senja", "Name of senja", "-2", "pcs", null, Minus),
                    StockItem("susu", "Name of susu", "3.5", "liter", "5", Low),
                ),
            ),
        )
        assertEquals(StockResult.Success(expected), lowStock(outlets, alerts, levels))
        assertEquals(listOf("bintaro" to "low", "kemang" to "low"), levelReads)
    }

    @Test
    fun `minus comes before empty and empty before low, and each keeps the order of the API`() {
        val alerts = listOf(
            alert("kemang", "galon", "0.001", "19"),
            alert("kemang", "cokelat", "2.35", "2.35"),
            alert("kemang", "cup", "0", "0"),
            alert("kemang", "mint", "-3", null),
            alert("kemang", "es", "0", "12.5"),
            alert("kemang", "gula", "1234567.125", "2000000"),
            alert("kemang", "krimer", "-0.001", "1"),
        )
        val levels = mapOf("kemang" to alerts.map { level(it.itemId, "kg") })

        val items = lowStock(listOf(outlet("kemang", "Kemang")), alerts, levels).rows().single().items

        val expected = listOf(
            "mint" to Minus,
            "krimer" to Minus,
            "cup" to Empty,
            "es" to Empty,
            "galon" to Low,
            "cokelat" to Low,
            "gula" to Low,
        )
        assertEquals(expected, items.map { it.id to it.badge })
    }

    @Test
    fun `a unit that is known is not read again, and an item without one still shows`() {
        val outlets = listOf(
            outlet("antasari", "Antasari"),
            outlet("bintaro", "Bintaro"),
            outlet("cikini", "Cikini"),
            outlet("denpasar", "Denpasar"),
        )
        val alerts = listOf(
            alert("antasari", "kopi", "1.5", "3"),
            alert("antasari", "kental", "2", "6"),
            alert("antasari", "susu", "-1.4", "5"),
            alert("bintaro", "susu", "3.5", "5"),
            alert("cikini", "teh", "0", "4"),
            alert("denpasar", "sirup", "1", "2"),
        )
        val levels = mapOf(
            "antasari" to listOf(level("kopi", "kg"), level("susu", "liter")),
            "cikini" to listOf(level("teh", "dus")),
            "denpasar" to emptyList(),
        )

        val rows = lowStock(outlets, alerts, levels).rows()

        val expected = mapOf(
            "Antasari" to listOf("susu" to "liter", "kopi" to "kg", "kental" to null),
            "Bintaro" to listOf("susu" to "liter"),
            "Cikini" to listOf("teh" to "dus"),
            "Denpasar" to listOf("sirup" to null),
        )
        assertEquals(expected, rows.associate { outlet -> outlet.outletName to outlet.items.map { it.id to it.unit } })
        assertEquals(listOf("antasari", "cikini", "denpasar"), levelReads.map { it.first })
    }

    @Test
    fun `an archived or unknown outlet does not show and its levels are not read`() {
        val outlets = listOf(outlet("bintaro", "Bintaro"), outlet("depok", "Depok", isActive = false))
        val alerts = listOf(alert("depok", "susu", "2", "5"), alert("gone", "air", "3", "12"))

        assertEquals(StockResult.Success(emptyList<OutletAlerts>()), lowStock(outlets, alerts, emptyMap()))
        assertEquals(emptyList<Any>(), levelReads)
    }

    @Test
    fun `two outlets with one name stay apart`() {
        val outlets = listOf(outlet("first", "Bintaro"), outlet("second", "Bintaro"))
        val alerts = listOf(alert("first", "susu", "1", "5"), alert("second", "susu", "-1", "5"))

        val rows = lowStock(outlets, alerts, mapOf("first" to listOf(level("susu", "liter")))).rows()

        assertEquals(listOf("first" to "1", "second" to "-1"), rows.map { it.outletId to it.items.single().onHand })
        assertEquals(listOf("first" to "low"), levelReads)
    }

    @Test
    fun `nothing is low and no levels are read`() {
        val result = lowStock(listOf(outlet("bintaro", "Bintaro")), emptyList(), emptyMap())

        assertEquals(StockResult.Success(emptyList<OutletAlerts>()), result)
        assertEquals(emptyList<Any>(), levelReads)
    }

    @Test
    fun `a failure of the alerts fails the whole read`() {
        val failures = mapOf(
            rejected("E-110011") to StockResult.Failure.NoAccess,
            ApiResult.NoConnection to StockResult.Failure.NoConnection,
            rejected("E-100004") to StockResult.Failure.NoAnswer(),
            rejected("E-100004", 30.seconds) to StockResult.Failure.NoAnswer(30.seconds),
            ApiResult.NoAnswer to StockResult.Failure.NoAnswer(),
            ApiResult.Unreadable(502) to StockResult.Failure.NoAnswer(),
            ApiResult.SignedOut to StockResult.Failure.NoAnswer(),
        )
        val outlets = OutletsResult.Loaded(listOf(outlet("a", "A")))

        for ((answer, failure) in failures) {
            assertEquals("$answer", failure, lowStock(outlets, { answer }) { ApiResult.Success(emptyList()) })
        }
    }

    @Test
    fun `an outlet whose units cannot be read keeps its items, without a unit`() {
        val failures = listOf(
            rejected("E-110011"),
            rejected("E-180001"),
            rejected("E-180002"),
            rejected("E-100004"),
            ApiResult.NoConnection,
            ApiResult.NoAnswer,
            ApiResult.Unreadable(502),
        )
        val ids = listOf("a", "b", "c", "d", "e")
        val outlets = OutletsResult.Loaded(ids.map { outlet(it, "Outlet $it") })
        val alerts = ids.map { alert(it, "item-$it", "1", "5") }

        for (failure in failures) {
            val rows = lowStock(outlets, { ApiResult.Success(alerts) }) { outletId ->
                if (outletId == "b") failure else ApiResult.Success(listOf(level("item-$outletId", "kg")))
            }.rows()

            val expected = ids.map { it to listOf("item-$it" to if (it == "b") null else "kg") }
            assertEquals("$failure", expected, rows.map { row -> row.outletId to row.items.map { it.id to it.unit } })
        }
    }

    @Test
    fun `the units of two outlets are read side by side`() = runBlocking {
        val bothAsked = CompletableDeferred<Unit>()
        val repository = ApiStockRepository(
            outlets = object : OutletRepository {
                override suspend fun outlets() = OutletsResult.Loaded(listOf(outlet("a", "A"), outlet("b", "B")))
            },
            alerts = { ApiResult.Success(listOf(alert("a", "susu", "1", "5"), alert("b", "teh", "1", "5"))) },
            levels = { outletId, _ ->
                if (outletId == "b") bothAsked.complete(Unit) else bothAsked.await()
                ApiResult.Success(listOf(level("susu", "liter"), level("teh", "dus")))
            },
        )

        val rows = withTimeout(5_000) { repository.lowStock() }.rows()

        assertEquals(listOf("liter", "dus"), rows.map { it.items.single().unit })
    }

    @Test
    fun `units that one outlet does not give are asked from one other outlet with the same items`() {
        val outlets = OutletsResult.Loaded(listOf(outlet("a", "A"), outlet("b", "B"), outlet("c", "C")))
        val alerts = listOf("a", "b", "c").map { alert(it, "susu", "1", "5") }
        fun unitsWhenFailing(vararg failing: String): List<String?> {
            levelReads.clear()
            return lowStock(outlets, { ApiResult.Success(alerts) }) {
                if (it in failing) ApiResult.NoAnswer else ApiResult.Success(listOf(level("susu", "liter")))
            }.rows().map { it.items.single().unit }
        }

        assertEquals(List(3) { "liter" }, unitsWhenFailing("a"))
        assertEquals(listOf("a", "b"), levelReads.map { it.first })

        // There is no third round.
        assertEquals(List(3) { null }, unitsWhenFailing("a", "b"))
        assertEquals(listOf("a", "b"), levelReads.map { it.first })
    }

    @Test
    fun `an outlet whose units take long does not hold back the rows`() = runBlocking {
        val repository = twoOutlets(unitsTimeout = 50.milliseconds) { outletId ->
            if (outletId == "b") awaitCancellation()
            ApiResult.Success(listOf(level("susu", "liter")))
        }

        val rows = withTimeout(5_000) { repository.lowStock() }.rows()

        assertEquals(listOf("liter", null), rows.map { it.items.single().unit })
    }

    @Test
    fun `a unit stays when a later read of it fails, and a new one takes its place`() = runBlocking {
        var teh: ApiResult<List<StockLevel>> = ApiResult.Success(listOf(level("teh", "dus")))
        val repository = twoOutlets { outletId ->
            if (outletId == "b") teh else ApiResult.Success(listOf(level("susu", "liter")))
        }
        val units = suspend { repository.lowStock().rows().map { it.items.single().unit } }
        assertEquals(listOf("liter", "dus"), units())

        teh = ApiResult.NoAnswer
        assertEquals(listOf("liter", "dus"), units())

        teh = ApiResult.Success(listOf(level("teh", "pak")))
        assertEquals(listOf("liter", "pak"), units())
    }

    @Test
    fun `when both reads fail, the longer pause that the API asks for counts`() {
        val levels = { _: String -> ApiResult.Success(emptyList<StockLevel>()) }
        val short = rejected("E-100004", 10.seconds)
        val long = rejected("E-100004", 30.seconds)
        val expected = StockResult.Failure.NoAnswer(30.seconds)

        assertEquals(expected, lowStock(OutletsResult.Failed(30.seconds), { short }, levels))
        assertEquals(expected, lowStock(OutletsResult.Failed(10.seconds), { long }, levels))
        assertEquals(expected, lowStock(OutletsResult.Failed(30.seconds), { ApiResult.NoConnection }, levels))
        assertEquals(
            StockResult.Failure.NoConnection,
            lowStock(OutletsResult.NoConnection, { ApiResult.NoConnection }, levels),
        )
    }

    @Test
    fun `a failure of the outlets fails the whole read`() {
        val failures = mapOf(
            OutletsResult.NoAccess to StockResult.Failure.NoAccess,
            OutletsResult.NoConnection to StockResult.Failure.NoConnection,
            OutletsResult.Failed(30.seconds) to StockResult.Failure.NoAnswer(30.seconds),
        )

        for ((answer, failure) in failures) {
            val result = lowStock(answer, { ApiResult.Success(emptyList()) }) { ApiResult.Success(emptyList()) }
            assertEquals("$answer", failure, result)
        }
    }

    @Test
    fun `a missing permission counts more than another failure beside it`() {
        val levels = { _: String -> ApiResult.Success(emptyList<StockLevel>()) }

        assertEquals(StockResult.Failure.NoAccess, lowStock(OutletsResult.NoAccess, { ApiResult.NoAnswer }, levels))
        assertEquals(StockResult.Failure.NoAccess, lowStock(OutletsResult.Failed(), { rejected("E-110011") }, levels))
    }

    @Test
    fun `the outlets and the alerts are read side by side`() = runBlocking {
        val alertsAsked = CompletableDeferred<Unit>()
        val outletsAsked = CompletableDeferred<Unit>()
        val repository = ApiStockRepository(
            outlets = object : OutletRepository {
                override suspend fun outlets(): OutletsResult {
                    outletsAsked.complete(Unit)
                    alertsAsked.await()
                    return OutletsResult.Loaded(emptyList())
                }
            },
            alerts = {
                alertsAsked.complete(Unit)
                outletsAsked.await()
                ApiResult.Success(emptyList())
            },
            levels = { _, _ -> ApiResult.Success(emptyList()) },
        )

        assertEquals(StockResult.Success(emptyList<OutletAlerts>()), withTimeout(5_000) { repository.lowStock() })
    }

    @Test
    fun `the stock of one outlet has every item, with a badge only where somebody has to look`() {
        val levels = listOf(
            StockLevel("air", "Air Galon", "liter", "48", null, isLow = false, isNegative = false),
            StockLevel("es", "Es Batu", "kg", "-0.001", null, isLow = false, isNegative = true),
            StockLevel("gelas", "Gelas 12 oz", "pcs", "0", null, isLow = false, isNegative = false),
            StockLevel("gula", "Gula Aren", "kg", "2.35", "2.5", isLow = true, isNegative = false),
        )

        val expected = listOf(
            StockItem("air", "Air Galon", "48", "liter", null, badge = null),
            StockItem("es", "Es Batu", "-0.001", "kg", null, Minus),
            StockItem("gelas", "Gelas 12 oz", "0", "pcs", null, Empty),
            StockItem("gula", "Gula Aren", "2.35", "kg", "2.5", Low),
        )
        assertEquals(StockResult.Success(expected), stock("kemang", ApiResult.Success(levels)))
        assertEquals(listOf("kemang" to "all"), levelReads)
    }

    @Test
    fun `a failure of one outlet says when the outlet itself is lost`() {
        val failures = mapOf(
            rejected("E-180001") to StockResult.Failure.OutletLost,
            rejected("E-180002") to StockResult.Failure.OutletLost,
            rejected("E-110011") to StockResult.Failure.NoAccess,
            rejected("E-100004") to StockResult.Failure.NoAnswer(),
            ApiResult.NoConnection to StockResult.Failure.NoConnection,
            ApiResult.NoAnswer to StockResult.Failure.NoAnswer(),
            ApiResult.Unreadable(502) to StockResult.Failure.NoAnswer(),
            ApiResult.SignedOut to StockResult.Failure.NoAnswer(),
        )

        for ((answer, failure) in failures) assertEquals("$answer", failure, stock("kemang", answer))
    }

    @Test
    fun `the count has each low item once for each outlet`() {
        val sampleShop = listOf(
            alert("bintaro", "arabika", "2.305", "3"),
            alert("bintaro", "croissant", "10", "10"),
            alert("bintaro", "gula", "-0.02", "2.5"),
            alert("bintaro", "susu", "-1.4", "5"),
            alert("kemang", "senja", "-2", null),
            alert("kemang", "susu", "3.5", "5"),
        )
        val sameItem = listOf(alert("bintaro", "susu", "1", "5"), alert("kemang", "susu", "1", "5"))

        for ((alerts, count) in listOf(
            sampleShop to LowStockCount(items = 6, outlets = 2),
            sameItem to LowStockCount(items = 2, outlets = 2),
            sampleShop.take(1) to LowStockCount(items = 1, outlets = 1),
            emptyList<StockAlert>() to LowStockCount(items = 0, outlets = 0),
        )) {
            assertEquals(StockResult.Success(count), lowStockCount(ApiResult.Success(alerts)))
        }
    }

    @Test
    fun `a failure of the alerts fails the count`() {
        val failures = mapOf(
            rejected("E-110011") to StockResult.Failure.NoAccess,
            rejected("E-100004", 30.seconds) to StockResult.Failure.NoAnswer(30.seconds),
            ApiResult.NoConnection to StockResult.Failure.NoConnection,
            ApiResult.NoAnswer to StockResult.Failure.NoAnswer(),
            ApiResult.Unreadable(502) to StockResult.Failure.NoAnswer(),
        )

        for ((answer, failure) in failures) assertEquals("$answer", failure, lowStockCount(answer))
    }

    private fun lowStockCount(alerts: ApiResult<List<StockAlert>>) = runBlocking {
        ApiStockRepository(
            outlets = object : OutletRepository {
                override suspend fun outlets() = error("The count needs no outlets")
            },
            alerts = { alerts },
            levels = { _, _ -> error("The count needs no units") },
        ).lowStockCount()
    }

    private fun stock(outletId: String, levels: ApiResult<List<StockLevel>>) = runBlocking {
        ApiStockRepository(
            outlets = object : OutletRepository {
                override suspend fun outlets() = error("One outlet needs no list of them")
            },
            alerts = { error("One outlet needs no alerts") },
            levels = { id, status ->
                levelReads += id to status
                levels
            },
        ).stock(outletId)
    }

    /** Milk is low in the first one and tea in the second. */
    private fun twoOutlets(
        unitsTimeout: Duration = 5.seconds,
        levels: suspend (outletId: String) -> ApiResult<List<StockLevel>>,
    ) = ApiStockRepository(
        outlets = object : OutletRepository {
            override suspend fun outlets() = OutletsResult.Loaded(listOf(outlet("a", "A"), outlet("b", "B")))
        },
        alerts = { ApiResult.Success(listOf(alert("a", "susu", "1", "5"), alert("b", "teh", "1", "5"))) },
        levels = { outletId, _ -> levels(outletId) },
        unitsTimeout = unitsTimeout,
    )

    private fun lowStock(outlets: List<Outlet>, alerts: List<StockAlert>, levels: Map<String, List<StockLevel>>) =
        lowStock(OutletsResult.Loaded(outlets), { ApiResult.Success(alerts) }) {
            ApiResult.Success(levels.getValue(it))
        }

    private fun lowStock(
        outlets: OutletsResult,
        alerts: () -> ApiResult<List<StockAlert>>,
        levels: (outletId: String) -> ApiResult<List<StockLevel>>,
    ): StockResult<List<OutletAlerts>> = runBlocking {
        ApiStockRepository(
            outlets = object : OutletRepository {
                override suspend fun outlets() = outlets
            },
            alerts = { alerts() },
            levels = { outletId, status ->
                levelReads += outletId to status
                levels(outletId)
            },
        ).lowStock()
    }

    private fun StockResult<List<OutletAlerts>>.rows() = (this as StockResult.Success).value

    private fun outlet(id: String, name: String, isActive: Boolean = true) =
        Outlet(id, name, null, null, ZoneId.of("Asia/Jakarta"), LocalTime.of(4, 0), null, isActive)

    private fun alert(outletId: String, itemId: String, onHand: String, threshold: String?) = StockAlert(
        outletId = outletId,
        itemId = itemId,
        itemName = "Name of $itemId",
        onHand = onHand,
        lowStockThreshold = threshold,
        isLow = threshold != null,
        isNegative = onHand.startsWith("-"),
    )

    /** Only the id and the unit of a level are read. */
    private fun level(itemId: String, unit: String) =
        StockLevel(itemId, "Name of $itemId", unit, "1", "5", isLow = true, isNegative = false)
}
