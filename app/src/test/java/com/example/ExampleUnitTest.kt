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

  @Test
  fun amountToArabicWordsFormatsYemeniRialAccurately() {
    assertEquals("", MoneyUtils.amountToArabicWords(0L))
    assertEquals("ريال يمني فقط", MoneyUtils.amountToArabicWords(100L))
    assertEquals("ريالان يمنيان فقط", MoneyUtils.amountToArabicWords(200L))
    assertEquals("خمسة ريالات يمنية فقط", MoneyUtils.amountToArabicWords(500L))
    assertEquals("خمسة عشر ريالاً يمنياً فقط", MoneyUtils.amountToArabicWords(1500L))
    assertEquals("مائة ريال يمني فقط", MoneyUtils.amountToArabicWords(10_000L))
    assertEquals("مائتان ريال يمني فقط", MoneyUtils.amountToArabicWords(20_000L))
    assertEquals("ألف وخمسمائة ريال يمني فقط", MoneyUtils.amountToArabicWords(150_000L))
    assertEquals("ثلاثة آلاف ريال يمني فقط", MoneyUtils.amountToArabicWords(300_000L))
    assertEquals("خمسة عشر ألفاً وخمسمائة ريال يمني فقط", MoneyUtils.amountToArabicWords(1_550_000L))
    assertEquals("مليون ريال يمني فقط", MoneyUtils.amountToArabicWords(100_000_000L))
    assertEquals("ثلاثة ريالات يمنية وخمسون فلساً فقط", MoneyUtils.amountToArabicWords(350L))
  }
}
