package com.flekx.app

import com.flekx.app.domain.model.UnitConverter
import com.flekx.app.domain.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitConverterTest {
    @Test
    fun `lb to kg and back round-trip is accurate`() {
        val originalLb = 185.5
        val kg = UnitConverter.lbToKg(originalLb)
        val backToLb = UnitConverter.kgToLb(kg)
        assertEquals(originalLb, backToLb, 0.001)
    }

    @Test
    fun `roundToPlateIncrementLb snaps to nearest 2_5 lb`() {
        assertEquals(185.0, UnitConverter.roundToPlateIncrementLb(184.2), 0.001)
        assertEquals(187.5, UnitConverter.roundToPlateIncrementLb(186.6), 0.001)
    }

    @Test
    fun `formatWeight renders lb and kg cleanly`() {
        val kg = UnitConverter.lbToKg(200.0)
        assertEquals("200.0 lb", UnitConverter.formatWeight(kg, WeightUnit.LB, 1))
        assertEquals("90.7 kg", UnitConverter.formatWeight(kg, WeightUnit.KG, 1))
    }
}
