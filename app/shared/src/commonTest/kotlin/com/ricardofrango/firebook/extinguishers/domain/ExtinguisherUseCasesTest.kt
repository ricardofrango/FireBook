package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.extinguishers.testJpeg
import com.ricardofrango.firebook.extinguishers.PhotoRules
import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.FakeExtinguishersRepository
import com.ricardofrango.firebook.photos.ImageCompressor
import com.ricardofrango.firebook.photos.PhotoCompression
import com.ricardofrango.firebook.presentation.common.formatDecimal
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExtinguisherUseCasesTest {
    private val repository = FakeExtinguishersRepository()
    private val save = SaveExtinguisherUseCase(repository) { CalendarDate(2026, 11, 10) }

    private val valid = ExtinguisherDraft(
        number = "07", capacity = "6", tareKg = "9,8", pressureBar = "12.5",
        manufacturedOn = "14/03/2019", lastHydraulicTestOn = "12/01/2022", lastChargeOn = "10/11/2026",
    )

    @Test
    fun save_convertsNumbersAndDates() = runTest {
        assertIs<ExtinguisherSaveResult.Saved>(save("i1", null, valid))

        val values = repository.saved.single().second
        assertEquals(6.0, values.capacity)
        assertEquals(9.8, values.tareKg)
        assertEquals(12.5, values.pressureBar)
        assertNull(values.nominalChargeKg)
        assertEquals(CalendarDate(2019, 3, 14), values.manufacturedOn)
        assertEquals(CalendarDate(2026, 11, 10), values.lastChargeOn)
    }

    @Test
    fun save_reportsEveryWrongField() = runTest {
        val result = save(
            "i1", null,
            valid.copy(
                number = " ", agent = ExtinguisherAgent.OTHER, capacity = "-1", tareKg = "9,876", expectedWeightKg = "abc",
                manufacturedOn = "14/03/2031", inServiceOn = "31/02/2019", lastHydraulicTestOn = "12/01/2018",
            ),
        )

        assertEquals(
            mapOf(
                ExtinguisherField.NUMBER to FieldError.REQUIRED,
                ExtinguisherField.AGENT_DESCRIPTION to FieldError.REQUIRED,
                ExtinguisherField.CAPACITY to FieldError.INVALID_NUMBER,
                ExtinguisherField.TARE to FieldError.INVALID_NUMBER,
                ExtinguisherField.EXPECTED_WEIGHT to FieldError.INVALID_NUMBER,
                ExtinguisherField.MANUFACTURED_ON to FieldError.FUTURE_DATE,
                ExtinguisherField.IN_SERVICE_ON to FieldError.INVALID_DATE,
            ),
            assertIs<ExtinguisherSaveResult.Invalid>(result).fields,
        )
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun save_refusesTestsAndChargesBeforeManufacture() = runTest {
        val result = save("i1", null, valid.copy(lastHydraulicTestOn = "13/03/2019", lastChargeOn = "01/01/2019"))

        assertEquals(
            mapOf(ExtinguisherField.LAST_HYDRAULIC_TEST_ON to FieldError.BEFORE_MANUFACTURE, ExtinguisherField.LAST_CHARGE_ON to FieldError.BEFORE_MANUFACTURE),
            assertIs<ExtinguisherSaveResult.Invalid>(result).fields,
        )
    }

    @Test
    fun scrap_needsAReason() = runTest {
        val change = ChangeExtinguisherStatusUseCase(repository)

        assertEquals(StatusChangeResult.Failed(StatusChangeError.MISSING_REASON), change.scrap("e1", "  "))
        assertIs<StatusChangeResult.Changed>(change.scrap("e1", " Corrosão "))
        change.remove("e1", " ")
        assertEquals(listOf("scrap e1 Corrosão", "remove e1 null"), repository.changes)
    }

    @Test
    fun searchInstallations_waitsForText() = runTest {
        val search = SearchInstallationsUseCase(repository)

        assertEquals(LoadResult.Loaded(emptyList()), search("  "))
        search(" padaria ")
        assertEquals(listOf("padaria"), repository.installationSearches)
    }

    @Test
    fun decimalsAreReadAndWrittenThePortugueseWay() {
        assertEquals(9.8, parseDecimal("9,8"))
        assertEquals(9.8, parseDecimal("9.8"))
        assertEquals(12.0, parseDecimal("12"))
        assertNull(parseDecimal("9,876"))
        assertNull(parseDecimal("1e3"))
        assertEquals("9,8", formatDecimal(9.8))
        assertEquals("6", formatDecimal(6.0))
        assertEquals("15,25", formatDecimal(15.25))
    }

    @Test
    fun uploadPhoto_checksTypeAndSize_beforeSending() = runTest {
        val upload = UploadPhotoUseCase(repository)

        assertEquals(PhotoChangeResult.Failed(PhotoError.UNSUPPORTED_TYPE), upload("e1", PhotoKind.EQUIPMENT, "GIF89a".encodeToByteArray()))
        assertEquals(PhotoChangeResult.Failed(PhotoError.TOO_LARGE), upload("e1", PhotoKind.EQUIPMENT, testJpeg + ByteArray(PhotoRules.MAX_BYTES)))
        assertTrue(repository.photoChanges.isEmpty())

        assertIs<PhotoChangeResult.Changed>(upload("e1", PhotoKind.LOCATION, testJpeg))
        assertEquals(listOf("upload e1 location ${testJpeg.size}"), repository.photoChanges)
    }

    @Test
    fun uploadPhoto_sendsTheCompressedPhoto_whenItIsLargerThanTheTarget() = runTest {
        val compressor = FakeImageCompressor(result = testJpeg)
        val upload = UploadPhotoUseCase(repository, compressor)
        val big = testJpeg + ByteArray(PhotoCompression.TARGET_BYTES)

        assertIs<PhotoChangeResult.Changed>(upload("e1", PhotoKind.EQUIPMENT, big))
        assertEquals(listOf(big.size to PhotoCompression.TARGET_BYTES), compressor.requests)
        assertEquals(listOf("upload e1 equipment ${testJpeg.size}"), repository.photoChanges)
    }

    @Test
    fun uploadPhoto_keepsThePhoto_whenItCannotBeCompressed_andIsUnderTheServerLimit() = runTest {
        val upload = UploadPhotoUseCase(repository, FakeImageCompressor(result = null))
        val big = testJpeg + ByteArray(PhotoCompression.TARGET_BYTES)

        assertIs<PhotoChangeResult.Changed>(upload("e1", PhotoKind.EQUIPMENT, big))
        assertEquals(listOf("upload e1 equipment ${big.size}"), repository.photoChanges)
    }

    @Test
    fun uploadPhoto_refusesIt_whenCompressionStillLeavesItOverTheServerLimit() = runTest {
        val upload = UploadPhotoUseCase(repository, FakeImageCompressor(result = ByteArray(PhotoRules.MAX_BYTES + 1)))

        assertEquals(
            PhotoChangeResult.Failed(PhotoError.TOO_LARGE),
            upload("e1", PhotoKind.EQUIPMENT, testJpeg + ByteArray(PhotoCompression.TARGET_BYTES)),
        )
        assertTrue(repository.photoChanges.isEmpty())
    }

    @Test
    fun uploadPhoto_doesNotCompressSmallPhotos() = runTest {
        val compressor = FakeImageCompressor(result = ByteArray(10))
        val upload = UploadPhotoUseCase(repository, compressor)

        assertIs<PhotoChangeResult.Changed>(upload("e1", PhotoKind.EQUIPMENT, testJpeg))
        assertTrue(compressor.requests.isEmpty())
        assertEquals(listOf("upload e1 equipment ${testJpeg.size}"), repository.photoChanges)
    }
}

private class FakeImageCompressor(private val result: ByteArray?) : ImageCompressor {
    val requests = mutableListOf<Pair<Int, Int>>()

    override suspend fun compress(image: ByteArray, maxBytes: Int): ByteArray? {
        requests += image.size to maxBytes
        return result
    }
}
