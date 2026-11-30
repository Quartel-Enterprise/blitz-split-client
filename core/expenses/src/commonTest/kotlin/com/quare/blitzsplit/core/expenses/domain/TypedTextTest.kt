package com.quare.blitzsplit.core.expenses.domain

import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.expenses.domain.model.TypedText
import com.quare.blitzsplit.core.model.GroupCurrency
import kotlin.test.Test
import kotlin.test.assertEquals

class TypedTextTest {
    @Test
    fun `GIVEN an amount pasted with its symbol and letters WHEN typed THEN reads the amount in it`() {
        // Given
        val text = "R$ 1.234,56abc"

        // When
        val kept = TypedText.toAmountText(
            previous = "12,34",
            typed = "12,34$text",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1.234,56", kept)
    }

    @Test
    fun `GIVEN a percentage with a sign and four digits WHEN typed THEN keeps the first three digits`() {
        // Given
        val text = "1005%"

        // When
        val kept = TypedText.toPercentText(text)

        // Then
        assertEquals("100", kept)
    }

    @Test
    fun `GIVEN Valores and percent WHEN typing a split value THEN each keeps the text of its own field`() {
        // Given
        val text = "12,50"

        // When
        val amount = TypedText.toSplitValueText(
            previous = "",
            typed = text,
            mode = SplitMode.AMOUNT,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )
        val percent = TypedText.toSplitValueText(
            previous = "",
            typed = text,
            mode = SplitMode.PERCENT,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12,50", amount)
        assertEquals("125", percent)
    }

    @Test
    fun `GIVEN a decimal separator AmountInput cannot read WHEN picking the one to write THEN it is the dot`() {
        // Given
        val arabic = '٫'

        // When
        val separator = TypedText.amountSeparatorOf(arabic)

        // Then
        assertEquals('.', separator)
        assertEquals(',', TypedText.amountSeparatorOf(','))
    }

    @Test
    fun `GIVEN reais and a comma WHEN typing digits one at a time THEN they come in from the right`() {
        // Given
        val keys = "123456"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.BRL,
            decimalSeparator = ',',
        )

        // Then
        assertEquals(listOf("0,01", "0,12", "1,23", "12,34", "123,45", "1.234,56"), texts)
    }

    @Test
    fun `GIVEN reais and a dot WHEN typing digits one at a time THEN groups thousands with the comma`() {
        // Given
        val keys = "123456"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.BRL,
            decimalSeparator = '.',
        )

        // Then
        assertEquals(listOf("0.01", "0.12", "1.23", "12.34", "123.45", "1,234.56"), texts)
    }

    @Test
    fun `GIVEN yen and a comma WHEN typing digits one at a time THEN writes no decimals and groups with the dot`() {
        // Given
        val keys = "12345"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.JPY,
            decimalSeparator = ',',
        )

        // Then
        assertEquals(listOf("1", "12", "123", "1.234", "12.345"), texts)
    }

    @Test
    fun `GIVEN yen and a dot WHEN typing digits one at a time THEN writes no decimals and groups with the comma`() {
        // Given
        val keys = "12345"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.JPY,
            decimalSeparator = '.',
        )

        // Then
        assertEquals(listOf("1", "12", "123", "1,234", "12,345"), texts)
    }

    @Test
    fun `GIVEN chilean pesos WHEN typing a digit THEN it is a whole peso`() {
        // Given
        val previous = "99"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}9",
            currency = GroupCurrency.CLP,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("999", kept)
    }

    @Test
    fun `GIVEN an Arabic decimal separator WHEN typing digits THEN falls back to the dot and comma`() {
        // Given
        val keys = "123456"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.BRL,
            decimalSeparator = '٫',
        )

        // Then
        assertEquals("1,234.56", texts.last())
    }

    @Test
    fun `GIVEN an amount WHEN typing a comma after it THEN nothing changes`() {
        // Given
        val previous = "1,23"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "$previous,",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1,23", kept)
    }

    @Test
    fun `GIVEN an amount WHEN typing a dot after it THEN nothing changes`() {
        // Given
        val previous = "1,23"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "$previous.",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1,23", kept)
    }

    @Test
    fun `GIVEN an amount WHEN typing a letter THEN nothing changes`() {
        // Given
        val previous = "1,23"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}a",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1,23", kept)
    }

    @Test
    fun `GIVEN an empty field WHEN typing a separator THEN it stays empty`() {
        // Given
        val previous = ""

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = ",",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", kept)
    }

    @Test
    fun `GIVEN an amount WHEN deleting its last character THEN removes the last digit`() {
        // Given
        val previous = "1,23"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = previous.dropLast(1),
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,12", kept)
    }

    @Test
    fun `GIVEN thousands WHEN deleting the last character THEN regroups what is left`() {
        // Given
        val previous = "1.234,56"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = previous.dropLast(1),
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("123,45", kept)
    }

    @Test
    fun `GIVEN one cent WHEN deleting its last digit THEN the field is empty`() {
        // Given
        val previous = "0,01"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = previous.dropLast(1),
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", kept)
    }

    @Test
    fun `GIVEN an empty field WHEN typing a zero THEN it stays empty`() {
        // Given
        val previous = ""

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "0",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", kept)
    }

    @Test
    fun `GIVEN an amount WHEN the field holds the same text again THEN keeps it`() {
        // Given
        val previous = "1.234,56"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = previous,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1.234,56", kept)
    }

    @Test
    fun `GIVEN reais with the 11 digits of the cap WHEN typing another digit THEN keeps the field`() {
        // Given
        val previous = "100.000.000,00"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}1",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("100.000.000,00", kept)
    }

    @Test
    fun `GIVEN reais with 10 digits WHEN typing an 11th over the cap THEN keeps it for the form error`() {
        // Given
        val previous = "99.999.999,99"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}9",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("999.999.999,99", kept)
    }

    @Test
    fun `GIVEN yen with the 9 digits of the largest amount WHEN typing another digit THEN keeps the field as it was`() {
        // Given
        val previous = "123.456.789"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}1",
            currency = GroupCurrency.JPY,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("123.456.789", kept)
    }

    @Test
    fun `GIVEN an empty field WHEN pasting one decimal digit THEN reads it as tens of cents`() {
        // Given
        val pasted = "12,5"

        // When
        val kept = TypedText.toAmountText(
            previous = "",
            typed = pasted,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12,50", kept)
    }

    @Test
    fun `GIVEN an empty field WHEN pasting a whole number THEN reads it in reais`() {
        // Given
        val pasted = "50"

        // When
        val kept = TypedText.toAmountText(
            previous = "",
            typed = pasted,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("50,00", kept)
    }

    @Test
    fun `GIVEN an empty field WHEN pasting an amount with its symbol THEN reads the amount`() {
        // Given
        val pasted = "R$ 1.234,56"

        // When
        val kept = TypedText.toAmountText(
            previous = "",
            typed = pasted,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1.234,56", kept)
    }

    @Test
    fun `GIVEN a device with the comma WHEN pasting an amount written in English THEN writes it with the comma`() {
        // Given
        val pasted = "1,234.56"

        // When
        val kept = TypedText.toAmountText(
            previous = "",
            typed = pasted,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1.234,56", kept)
    }

    @Test
    fun `GIVEN an amount WHEN pasting another after it THEN only the pasted one counts`() {
        // Given
        val previous = "12,34"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}56,78",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("56,78", kept)
    }

    @Test
    fun `GIVEN an amount WHEN pasting a longer one over it THEN reads all of what was pasted`() {
        // Given
        val previous = "1,00"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "250,75",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("250,75", kept)
    }

    @Test
    fun `GIVEN an amount WHEN pasting more digits than the largest amount has THEN keeps the field as it was`() {
        // Given
        val previous = "1,00"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "1.000.000.000",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1,00", kept)
    }

    @Test
    fun `GIVEN an amount WHEN pasting more digits than any amount can have THEN keeps the field as it was`() {
        // Given
        val previous = "1,00"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "1234567890123",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1,00", kept)
    }

    @Test
    fun `GIVEN reais WHEN pasting the largest amount THEN keeps it`() {
        // Given
        val pasted = "100000000"

        // When
        val kept = TypedText.toAmountText(
            previous = "",
            typed = pasted,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("100.000.000,00", kept)
    }

    @Test
    fun `GIVEN an amount WHEN pasting letters after it THEN keeps the field as it was`() {
        // Given
        val previous = "1,00"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}abc",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1,00", kept)
    }

    @Test
    fun `GIVEN an empty field WHEN pasting zero THEN it stays empty`() {
        // Given
        val pasted = "0,00"

        // When
        val kept = TypedText.toAmountText(
            previous = "",
            typed = pasted,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", kept)
    }

    @Test
    fun `GIVEN Valores WHEN typing a digit in a split value THEN it comes in from the right`() {
        // Given
        val previous = "0,01"

        // When
        val kept = TypedText.toSplitValueText(
            previous = previous,
            typed = "0,012",
            mode = SplitMode.AMOUNT,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,12", kept)
    }

    @Test
    fun `GIVEN Partes WHEN typing a split value with a separator THEN keeps only its digits`() {
        // Given
        val typed = "2,5"

        // When
        val kept = TypedText.toSplitValueText(
            previous = "2,",
            typed = typed,
            mode = SplitMode.SHARES,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("25", kept)
    }

    @Test
    fun `GIVEN percent WHEN typing a fourth digit THEN keeps the first three`() {
        // Given
        val typed = "1000"

        // When
        val kept = TypedText.toSplitValueText(
            previous = "100",
            typed = typed,
            mode = SplitMode.PERCENT,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("100", kept)
    }

    @Test
    fun `GIVEN reais with cents WHEN moving to yen THEN keeps the same number without the cents`() {
        // Given
        val text = "12,50"

        // When
        val converted = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BRL,
            to = GroupCurrency.JPY,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12", converted)
    }

    @Test
    fun `GIVEN yen grouped WHEN moving to reais THEN keeps the same number with zero cents`() {
        // Given
        val text = "1.250"

        // When
        val converted = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.JPY,
            to = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1.250,00", converted)
    }

    @Test
    fun `GIVEN yen grouped by the comma WHEN moving to dollars on a device with the dot THEN writes it in English`() {
        // Given
        val text = "1,250"

        // When
        val converted = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.JPY,
            to = GroupCurrency.USD,
            showsSats = false,
            decimalSeparator = '.',
        )

        // Then
        assertEquals("1,250.00", converted)
    }

    @Test
    fun `GIVEN an Arabic decimal separator WHEN moving to another currency THEN writes the dot as decimal`() {
        // Given
        val text = "1,250"

        // When
        val converted = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.JPY,
            to = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = '٫',
        )

        // Then
        assertEquals("1,250.00", converted)
    }

    @Test
    fun `GIVEN the same currency WHEN moving to it THEN keeps the text as it is`() {
        // Given
        val text = "12,5"

        // When
        val converted = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BRL,
            to = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12,5", converted)
    }

    @Test
    fun `GIVEN a text that is no amount WHEN moving to another currency THEN the field is empty`() {
        // Given
        val text = "abc"

        // When
        val converted = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BRL,
            to = GroupCurrency.JPY,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", converted)
    }

    @Test
    fun `GIVEN an empty field WHEN moving to another currency THEN it stays empty`() {
        // Given
        val text = ""

        // When
        val converted = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.JPY,
            to = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", converted)
    }

    @Test
    fun `GIVEN only cents WHEN moving to yen THEN the field is empty`() {
        // Given
        val text = "0,50"

        // When
        val converted = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BRL,
            to = GroupCurrency.JPY,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", converted)
    }

    @Test
    fun `GIVEN an amount WHEN the field is selected whole and one digit typed THEN starts over from it`() {
        // Given
        val previous = "1.234,56"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "7",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,07", kept)
    }

    @Test
    fun `GIVEN a refused comma still shown WHEN typing a digit after it THEN the digit comes in from the right`() {
        // Given
        val previous = "0,05"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "0,05,1",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,51", kept)
    }

    @Test
    fun `GIVEN a field a key behind the amount WHEN typing the next digit THEN it comes in from the right`() {
        // Given
        val previous = "0,12"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "0,0123",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1,23", kept)
    }

    @Test
    fun `GIVEN a field a key behind the first digit WHEN typing the second THEN it comes in from the right`() {
        // Given
        val previous = "0,01"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "12",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,12", kept)
    }

    @Test
    fun `GIVEN an empty field WHEN pasting cents after a zero THEN reads them as tens of cents`() {
        // Given
        val pasted = "0,5"

        // When
        val kept = TypedText.toAmountText(
            previous = "",
            typed = pasted,
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,50", kept)
    }

    @Test
    fun `GIVEN a long amount WHEN pasting a shorter one over it THEN reads the pasted amount`() {
        // Given
        val previous = "1.234,56"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "12,5",
            currency = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12,50", kept)
    }

    @Test
    fun `GIVEN bitcoin and a comma WHEN typing digits one at a time THEN they come in with 8 decimals`() {
        // Given
        val keys = "123"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.BTC,
            decimalSeparator = ',',
        )

        // Then
        assertEquals(listOf("0,00000001", "0,00000012", "0,00000123"), texts)
    }

    @Test
    fun `GIVEN bitcoin in satoshis and a comma WHEN typing digits one at a time THEN writes whole sats`() {
        // Given
        val keys = "12345"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.BTC,
            decimalSeparator = ',',
            showsSats = true,
        )

        // Then
        assertEquals(listOf("1", "12", "123", "1.234", "12.345"), texts)
    }

    @Test
    fun `GIVEN bitcoin in satoshis and a dot WHEN typing digits one at a time THEN groups sats with the comma`() {
        // Given
        val keys = "1234"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.BTC,
            decimalSeparator = '.',
            showsSats = true,
        )

        // Then
        assertEquals(listOf("1", "12", "123", "1,234"), texts)
    }

    @Test
    fun `GIVEN satoshis shown and ether WHEN typing digits one at a time THEN keeps its 8 decimals`() {
        // Given
        val keys = "12"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.ETH,
            decimalSeparator = ',',
            showsSats = true,
        )

        // Then
        assertEquals(listOf("0,00000001", "0,00000012"), texts)
    }

    @Test
    fun `GIVEN satoshis shown and reais WHEN typing digits one at a time THEN keeps the cents`() {
        // Given
        val keys = "123"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.BRL,
            decimalSeparator = ',',
            showsSats = true,
        )

        // Then
        assertEquals(listOf("0,01", "0,12", "1,23"), texts)
    }

    @Test
    fun `GIVEN satoshis shown and yen WHEN typing digits one at a time THEN writes whole yen`() {
        // Given
        val keys = "1234"

        // When
        val texts = typeOneByOne(
            keys = keys,
            currency = GroupCurrency.JPY,
            decimalSeparator = ',',
            showsSats = true,
        )

        // Then
        assertEquals(listOf("1", "12", "123", "1.234"), texts)
    }

    @Test
    fun `GIVEN satoshis WHEN typing a comma after them THEN nothing changes`() {
        // Given
        val previous = "12.345"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "$previous,",
            currency = GroupCurrency.BTC,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12.345", kept)
    }

    @Test
    fun `GIVEN satoshis WHEN typing a dot after them THEN nothing changes`() {
        // Given
        val previous = "12.345"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "$previous.",
            currency = GroupCurrency.BTC,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12.345", kept)
    }

    @Test
    fun `GIVEN bitcoin WHEN typing a comma after it THEN nothing changes`() {
        // Given
        val previous = "0,00000012"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "$previous,",
            currency = GroupCurrency.BTC,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,00000012", kept)
    }

    @Test
    fun `GIVEN satoshis WHEN deleting the last character THEN regroups what is left`() {
        // Given
        val previous = "12.345"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "12.34",
            currency = GroupCurrency.BTC,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1.234", kept)
    }

    @Test
    fun `GIVEN bitcoin with the 16 digits of the cap WHEN typing another digit THEN keeps the field`() {
        // Given
        val previous = "21.000.000,00000000"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}1",
            currency = GroupCurrency.BTC,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("21.000.000,00000000", kept)
    }

    @Test
    fun `GIVEN bitcoin with 15 digits WHEN typing a 16th over the cap THEN keeps it for the form error`() {
        // Given
        val previous = "9.999.999,99999999"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}9",
            currency = GroupCurrency.BTC,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("99.999.999,99999999", kept)
    }

    @Test
    fun `GIVEN satoshis with the 16 digits of the cap WHEN typing another digit THEN keeps the field`() {
        // Given
        val previous = "2.100.000.000.000.000"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}1",
            currency = GroupCurrency.BTC,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("2.100.000.000.000.000", kept)
    }

    @Test
    fun `GIVEN satoshis with 15 digits WHEN typing a 16th THEN takes it`() {
        // Given
        val previous = "999.999.999.999.999"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}9",
            currency = GroupCurrency.BTC,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("9.999.999.999.999.999", kept)
    }

    @Test
    fun `GIVEN ether with the 16 digits of the cap WHEN typing another digit THEN keeps the field`() {
        // Given
        val previous = "90.000.000,00000000"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "${previous}1",
            currency = GroupCurrency.ETH,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("90.000.000,00000000", kept)
    }

    @Test
    fun `GIVEN an empty field WHEN pasting a fraction of a bitcoin THEN reads it with 8 decimals`() {
        // Given
        val pasted = "0,00125"

        // When
        val kept = TypedText.toAmountText(
            previous = "",
            typed = pasted,
            currency = GroupCurrency.BTC,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,00125000", kept)
    }

    @Test
    fun `GIVEN an empty field WHEN pasting satoshis grouped by a comma THEN reads whole sats`() {
        // Given
        val pasted = "12,345"

        // When
        val kept = TypedText.toAmountText(
            previous = "",
            typed = pasted,
            currency = GroupCurrency.BTC,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12.345", kept)
    }

    @Test
    fun `GIVEN an empty field WHEN pasting 21 million bitcoin THEN keeps it`() {
        // Given
        val pasted = "21000000"

        // When
        val kept = TypedText.toAmountText(
            previous = "",
            typed = pasted,
            currency = GroupCurrency.BTC,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("21.000.000,00000000", kept)
    }

    @Test
    fun `GIVEN bitcoin WHEN pasting more digits than the largest amount has THEN keeps the field as it was`() {
        // Given
        val previous = "0,00000001"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "100000000",
            currency = GroupCurrency.BTC,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,00000001", kept)
    }

    @Test
    fun `GIVEN satoshis WHEN pasting more digits than the largest amount has THEN keeps the field as it was`() {
        // Given
        val previous = "1"

        // When
        val kept = TypedText.toAmountText(
            previous = previous,
            typed = "21000000000000000",
            currency = GroupCurrency.BTC,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1", kept)
    }

    @Test
    fun `GIVEN reais with cents WHEN moving to bitcoin THEN keeps the number with 8 decimals`() {
        // Given
        val text = "12,50"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BRL,
            to = GroupCurrency.BTC,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12,50000000", moved)
    }

    @Test
    fun `GIVEN a fraction of a bitcoin under a cent WHEN moving to reais THEN the field is empty`() {
        // Given
        val text = "0,00125"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BTC,
            to = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", moved)
    }

    @Test
    fun `GIVEN bitcoin with decimals WHEN moving to reais THEN cuts them to the cents`() {
        // Given
        val text = "1,23456789"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BTC,
            to = GroupCurrency.BRL,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1,23", moved)
    }

    @Test
    fun `GIVEN satoshis WHEN moving to reais THEN keeps the number of sats with zero cents`() {
        // Given
        val text = "12.345"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BTC,
            to = GroupCurrency.BRL,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12.345,00", moved)
    }

    @Test
    fun `GIVEN reais with cents WHEN moving to bitcoin in satoshis THEN keeps the whole number of sats`() {
        // Given
        val text = "12,50"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BRL,
            to = GroupCurrency.BTC,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12", moved)
    }

    @Test
    fun `GIVEN satoshis WHEN moving to ether THEN keeps the number with 8 decimals`() {
        // Given
        val text = "12.345"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BTC,
            to = GroupCurrency.ETH,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12.345,00000000", moved)
    }

    @Test
    fun `GIVEN ether with satoshis shown WHEN moving to bitcoin THEN keeps the whole number of sats`() {
        // Given
        val text = "1,50000000"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.ETH,
            to = GroupCurrency.BTC,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("1", moved)
    }

    @Test
    fun `GIVEN bitcoin WHEN moving to ether THEN keeps the text as it reads`() {
        // Given
        val text = "0,00125000"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BTC,
            to = GroupCurrency.ETH,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,00125000", moved)
    }

    @Test
    fun `GIVEN 16 digits of satoshis WHEN moving to ether THEN the field is empty instead of overflowing`() {
        // Given
        val text = "9.999.999.999.999.999"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BTC,
            to = GroupCurrency.ETH,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", moved)
    }

    @Test
    fun `GIVEN 16 digits of satoshis WHEN moving to reais THEN keeps the number with zero cents`() {
        // Given
        val text = "9.999.999.999.999.999"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BTC,
            to = GroupCurrency.BRL,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("9.999.999.999.999.999,00", moved)
    }

    @Test
    fun `GIVEN satoshis shown WHEN moving reais to yen THEN cuts the cents as without them`() {
        // Given
        val text = "12,50"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BRL,
            to = GroupCurrency.JPY,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12", moved)
    }

    @Test
    fun `GIVEN a bitcoin amount WHEN moving to bitcoin THEN keeps the text as it is`() {
        // Given
        val text = "12.345"

        // When
        val moved = TypedText.toCurrency(
            text = text,
            from = GroupCurrency.BTC,
            to = GroupCurrency.BTC,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12.345", moved)
    }

    @Test
    fun `GIVEN a fraction of a bitcoin WHEN switching to satoshis THEN writes the same amount in whole sats`() {
        // Given
        val text = "0,00012345"

        // When
        val converted = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BTC,
            showedSats = false,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("12.345", converted)
    }

    @Test
    fun `GIVEN satoshis WHEN switching to bitcoin THEN writes the same amount with 8 decimals`() {
        // Given
        val text = "12.345"

        // When
        val converted = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BTC,
            showedSats = true,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,00012345", converted)
    }

    @Test
    fun `GIVEN one satoshi WHEN switching to bitcoin THEN it is the eighth decimal`() {
        // Given
        val text = "1"

        // When
        val converted = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BTC,
            showedSats = true,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("0,00000001", converted)
    }

    @Test
    fun `GIVEN a device with the dot WHEN switching bitcoin to satoshis THEN groups sats with the comma`() {
        // Given
        val text = "1.5"

        // When
        val converted = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BTC,
            showedSats = false,
            showsSats = true,
            decimalSeparator = '.',
        )

        // Then
        assertEquals("150,000,000", converted)
    }

    @Test
    fun `GIVEN 21 million bitcoin WHEN switching to satoshis and back THEN keeps the amount`() {
        // Given
        val text = "21.000.000,00000000"

        // When
        val sats = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BTC,
            showedSats = false,
            showsSats = true,
            decimalSeparator = ',',
        )
        val bitcoin = TypedText.toUnit(
            text = sats,
            currency = GroupCurrency.BTC,
            showedSats = true,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("2.100.000.000.000.000", sats)
        assertEquals(text, bitcoin)
    }

    @Test
    fun `GIVEN an empty field WHEN switching bitcoin to satoshis THEN it stays empty`() {
        // Given
        val text = ""

        // When
        val converted = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BTC,
            showedSats = false,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", converted)
    }

    @Test
    fun `GIVEN a text that is no amount WHEN switching satoshis to bitcoin THEN the field is empty`() {
        // Given
        val text = "abc"

        // When
        val converted = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BTC,
            showedSats = true,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", converted)
    }

    @Test
    fun `GIVEN zero bitcoin WHEN switching to satoshis THEN the field is empty`() {
        // Given
        val text = "0,00000000"

        // When
        val converted = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BTC,
            showedSats = false,
            showsSats = true,
            decimalSeparator = ',',
        )

        // Then
        assertEquals("", converted)
    }

    @Test
    fun `GIVEN ether WHEN satoshis are switched on or off THEN keeps the text as it is`() {
        // Given
        val text = "0,00012345"

        // When
        val switchedOn = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.ETH,
            showedSats = false,
            showsSats = true,
            decimalSeparator = ',',
        )
        val switchedOff = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.ETH,
            showedSats = true,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals(text, switchedOn)
        assertEquals(text, switchedOff)
    }

    @Test
    fun `GIVEN reais WHEN satoshis are switched on or off THEN keeps the text as it is`() {
        // Given
        val text = "1.234,56"

        // When
        val switchedOn = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BRL,
            showedSats = false,
            showsSats = true,
            decimalSeparator = ',',
        )
        val switchedOff = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BRL,
            showedSats = true,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals(text, switchedOn)
        assertEquals(text, switchedOff)
    }

    @Test
    fun `GIVEN yen WHEN satoshis are switched on or off THEN keeps the text as it is`() {
        // Given
        val text = "1.234"

        // When
        val switchedOn = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.JPY,
            showedSats = false,
            showsSats = true,
            decimalSeparator = ',',
        )
        val switchedOff = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.JPY,
            showedSats = true,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals(text, switchedOn)
        assertEquals(text, switchedOff)
    }

    @Test
    fun `GIVEN bitcoin in the same unit as before WHEN converting the unit THEN keeps the text as it is`() {
        // Given
        val sats = "12.345"
        val bitcoin = "0,5"

        // When
        val keptSats = TypedText.toUnit(
            text = sats,
            currency = GroupCurrency.BTC,
            showedSats = true,
            showsSats = true,
            decimalSeparator = ',',
        )
        val keptBitcoin = TypedText.toUnit(
            text = bitcoin,
            currency = GroupCurrency.BTC,
            showedSats = false,
            showsSats = false,
            decimalSeparator = ',',
        )

        // Then
        assertEquals(sats, keptSats)
        assertEquals(bitcoin, keptBitcoin)
    }

    @Test
    fun `GIVEN an Arabic decimal separator WHEN switching satoshis to bitcoin THEN writes the dot as decimal`() {
        // Given
        val text = "12345"

        // When
        val converted = TypedText.toUnit(
            text = text,
            currency = GroupCurrency.BTC,
            showedSats = true,
            showsSats = false,
            decimalSeparator = '٫',
        )

        // Then
        assertEquals("0.00012345", converted)
    }

    // Why: what the field holds after each key, as the ViewModel stores it and hands it back as the previous text.
    private fun typeOneByOne(
        keys: String,
        currency: GroupCurrency,
        decimalSeparator: Char,
        showsSats: Boolean = false,
    ): List<String> = keys
        .runningFold("") { previous, key ->
            TypedText.toAmountText(
                previous = previous,
                typed = previous + key,
                currency = currency,
                showsSats = showsSats,
                decimalSeparator = decimalSeparator,
            )
        }.drop(1)
}
