package com.example.location

import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import kotlin.test.assertEquals

class StoreLocatorTest {
    @Test
    fun `recommends the closest store that has the requested product`() {
        val stores = mock(StoreRepository::class.java)
        `when`(stores.findStockedBySku("DOG-TOY-001")).thenReturn(
            listOf(
                Store(1, "Vector Pets Enge", "Enge", 47.3651, 8.5306),
                Store(2, "Vector Pets Oerlikon", "Oerlikon", 47.4097, 8.5441),
            ),
        )

        val result = StoreLocator(stores).closestStockedStore("DOG-TOY-001", 47.3705, 8.5370)

        assertEquals("Vector Pets Enge", result?.name)
    }
}
