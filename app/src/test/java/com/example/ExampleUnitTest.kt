package com.example

import org.junit.Assert.*
import org.junit.Test
import com.example.core.common.MoneyUtils

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun currencySymbolAlwaysUsesYemeniRial() {
    assertEquals("ر.ي", MoneyUtils.currencySymbol("YER"))
    assertEquals("ر.ي", MoneyUtils.currencySymbol("SAR"))
    assertEquals("ر.ي", MoneyUtils.currencySymbol("USD"))
    assertEquals("ر.ي", MoneyUtils.currencySymbol("AED"))
  }
}
