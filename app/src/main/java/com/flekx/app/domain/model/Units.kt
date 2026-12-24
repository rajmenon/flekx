package com.flekx.app.domain.model

import java.util.Locale
import kotlin.math.round

enum class WeightUnit(val suffix: String) {
    LB("lb"),
    KG("kg"),
}

object UnitConverter {
    const val KG_PER_LB = 0.45359237
    const val LB_PER_KG = 2.20462262185
    const val G_PER_OZ = 28.349523125

    fun kgToLb(kg: Double): Double = kg * LB_PER_KG

    fun lbToKg(lb: Double): Double = lb * KG_PER_LB

    fun ozToGrams(oz: Double): Double = oz * G_PER_OZ

    fun gramsToOz(grams: Double): Double = grams / G_PER_OZ

    fun toDisplayWeight(kg: Double, unit: WeightUnit): Double = when (unit) {
        WeightUnit.LB -> kgToLb(kg)
        WeightUnit.KG -> kg
    }

    fun fromDisplayWeight(value: Double, unit: WeightUnit): Double = when (unit) {
        WeightUnit.LB -> lbToKg(value)
        WeightUnit.KG -> value
    }

    fun formatWeight(kg: Double, unit: WeightUnit, decimals: Int = 1): String {
        val converted = toDisplayWeight(kg, unit)
        return String.format(Locale.US, "%.${decimals}f %s", converted, unit.suffix)
    }

    fun roundToPlateIncrementLb(lb: Double, increment: Double = 2.5): Double {
        if (increment <= 0.0) return lb
        return round(lb / increment) * increment
    }
}
