package io.github.cbeley.dosebell

import io.github.cbeley.dosebell.data.RxTermsClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RxTermsParserTest {

    @Test
    fun `parses valid NIH RxTerms v3 JSON response with names, routes, and strengths`() {
        val sampleJson = """
            [
              2,
              ["ALLOPURINOL (Oral Pill)", "ALLOPURINOL SODIUM (Injectable)"],
              {
                "STRENGTHS_AND_FORMS": [
                  ["100 mg Tab", "300 mg Tab"],
                  ["500 mg/vial Injection"]
                ]
              },
              [
                ["ALLOPURINOL (Oral Pill)"],
                ["ALLOPURINOL SODIUM (Injectable)"]
              ]
            ]
        """.trimIndent()

        val results = RxTermsClient.parseResponse(sampleJson)
        assertEquals(2, results.size)

        assertEquals("Allopurinol", results[0].displayName)
        assertEquals("Oral Pill", results[0].route)
        assertEquals(listOf("100 mg Tab", "300 mg Tab"), results[0].strengths)

        assertEquals("Allopurinol Sodium", results[1].displayName)
        assertEquals("Injectable", results[1].route)
        assertEquals(listOf("500 mg/vial Injection"), results[1].strengths)
    }

    @Test
    fun `handles malformed or empty JSON gracefully`() {
        assertTrue(RxTermsClient.parseResponse("").isEmpty())
        assertTrue(RxTermsClient.parseResponse("not-json").isEmpty())
        assertTrue(RxTermsClient.parseResponse("[0, [], {}]").isEmpty())
    }
}
