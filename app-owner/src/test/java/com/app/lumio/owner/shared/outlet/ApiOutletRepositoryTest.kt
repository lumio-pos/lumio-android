package com.app.lumio.owner.shared.outlet

import com.app.lumio.network.ApiResult
import com.app.lumio.network.Outlet as ApiOutlet
import com.app.lumio.owner.rejected
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant as ApiInstant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ApiOutletRepositoryTest {
    private val denpasar = ApiOutlet(
        id = "2",
        name = "Denpasar",
        address = "Jl. Teuku Umar No. 8",
        phone = "0361 123456",
        timeZone = "Asia/Makassar",
        businessDayCutoff = "04:00",
        businessDayEffectiveFrom = ApiInstant.parse("2026-12-24T20:00:00Z"),
        isActive = true,
    )
    private val archived = ApiOutlet("1", "Depok", null, null, "Asia/Jakarta", "00:00", null, isActive = false)

    @Test
    fun `the outlets keep their order and all their facts`() {
        val expected = listOf(
            Outlet(
                id = "2",
                name = "Denpasar",
                address = "Jl. Teuku Umar No. 8",
                phone = "0361 123456",
                zone = ZoneId.of("Asia/Makassar"),
                cutoff = LocalTime.of(4, 0),
                scheduleFrom = Instant.parse("2026-12-24T20:00:00Z"),
                isActive = true,
            ),
            Outlet("1", "Depok", null, null, ZoneId.of("Asia/Jakarta"), LocalTime.MIDNIGHT, null, isActive = false),
        )

        assertEquals(OutletsResult.Loaded(expected), outlets(ApiResult.Success(listOf(denpasar, archived))))
    }

    @Test
    fun `a zone or a time that cannot be read fails and does not crash`() {
        for (outlet in listOf(denpasar.copy(timeZone = "Asia/Bali"), denpasar.copy(businessDayCutoff = "24:30"))) {
            assertEquals(OutletsResult.Failed(), outlets(ApiResult.Success(listOf(archived, outlet))))
        }
    }

    @Test
    fun `every failure has a meaning for the user`() {
        val answers = mapOf(
            rejected("E-110011") to OutletsResult.NoAccess,
            ApiResult.NoConnection to OutletsResult.NoConnection,
            rejected("E-100004") to OutletsResult.Failed(),
            rejected("E-100004", 30.seconds) to OutletsResult.Failed(30.seconds),
            ApiResult.NoAnswer to OutletsResult.Failed(),
            ApiResult.Unreadable(502) to OutletsResult.Failed(),
            ApiResult.SignedOut to OutletsResult.Failed(),
        )

        for ((answer, result) in answers) assertEquals("$answer", result, outlets(answer))
    }

    private fun outlets(answer: ApiResult<List<ApiOutlet>>) =
        runBlocking { ApiOutletRepository(list = { answer }).outlets() }
}
