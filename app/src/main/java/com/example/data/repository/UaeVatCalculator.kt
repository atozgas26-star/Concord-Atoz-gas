package com.example.data.repository

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Decimal-safe UAE VAT (default 5%) calculator for C&A GAS Enterprise 4.0.
 *
 * Uses [BigDecimal] with [RoundingMode.HALF_UP] at scale 2 (AED fils precision)
 * to eliminate IEEE-754 floating-point drift on invoices, VAT returns, and double-entry journals.
 * Existing normal calculator and billing calculator screens remain 100% untouched.
 */
enum class UaeVatMode(val label: String) {
    EXCLUSIVE("VAT Exclusive (+5%)"),
    INCLUSIVE("VAT Inclusive (5% Included)"),
    ZERO_RATED("Zero-Rated (0%)"),
    EXEMPT("VAT Exempt")
}

data class UaeVatLineInput(
    val description: String,
    val quantity: Int,
    val unitPriceAed: Double
)

data class UaeVatBreakdown(
    val subtotalAed: BigDecimal,
    val discountAed: BigDecimal,
    val netItemsAfterDiscountAed: BigDecimal,
    val deliveryChargeAed: BigDecimal,
    val taxableAmountAed: BigDecimal,
    val vatRatePercent: BigDecimal,
    val vatAmountAed: BigDecimal,
    val grandTotalAed: BigDecimal,
    val mode: UaeVatMode,
    val deliveryChargeTaxable: Boolean
) {
    val subtotalDouble: Double get() = subtotalAed.toDouble()
    val discountDouble: Double get() = discountAed.toDouble()
    val deliveryChargeDouble: Double get() = deliveryChargeAed.toDouble()
    val taxableAmountDouble: Double get() = taxableAmountAed.toDouble()
    val vatAmountDouble: Double get() = vatAmountAed.toDouble()
    val grandTotalDouble: Double get() = grandTotalAed.toDouble()
}

object UaeVatCalculator {
    private val HUNDRED = BigDecimal("100")

    fun bd(value: Double): BigDecimal =
        BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP)

    fun round2(value: BigDecimal): BigDecimal =
        value.setScale(2, RoundingMode.HALF_UP)

    fun calculate(
        subtotalAed: Double,
        discountAed: Double = 0.0,
        deliveryChargeAed: Double = 0.0,
        vatRatePercent: Double = 5.0,
        mode: UaeVatMode = UaeVatMode.EXCLUSIVE,
        deliveryChargeTaxable: Boolean = true
    ): UaeVatBreakdown {
        val safeSubtotal = bd(subtotalAed.coerceAtLeast(0.0))
        val safeDiscount = bd(discountAed.coerceIn(0.0, safeSubtotal.toDouble()))
        val safeDelivery = bd(deliveryChargeAed.coerceAtLeast(0.0))
        val effectiveRate = when (mode) {
            UaeVatMode.ZERO_RATED, UaeVatMode.EXEMPT -> BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            UaeVatMode.EXCLUSIVE, UaeVatMode.INCLUSIVE ->
                BigDecimal.valueOf(vatRatePercent.coerceIn(0.0, 100.0)).setScale(2, RoundingMode.HALF_UP)
        }

        val netAfterDiscount = round2(safeSubtotal.subtract(safeDiscount).coerceAtLeast(BigDecimal.ZERO))

        if (effectiveRate.compareTo(BigDecimal.ZERO) == 0) {
            val total = round2(netAfterDiscount.add(safeDelivery))
            return UaeVatBreakdown(
                subtotalAed = safeSubtotal,
                discountAed = safeDiscount,
                netItemsAfterDiscountAed = netAfterDiscount,
                deliveryChargeAed = safeDelivery,
                taxableAmountAed = if (mode == UaeVatMode.ZERO_RATED) total else BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                vatRatePercent = effectiveRate,
                vatAmountAed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                grandTotalAed = total,
                mode = mode,
                deliveryChargeTaxable = deliveryChargeTaxable
            )
        }

        val rateFraction = effectiveRate.divide(HUNDRED, 6, RoundingMode.HALF_UP)

        return when (mode) {
            UaeVatMode.EXCLUSIVE -> {
                val taxableBase = if (deliveryChargeTaxable) {
                    round2(netAfterDiscount.add(safeDelivery))
                } else {
                    netAfterDiscount
                }
                val vatAmount = round2(taxableBase.multiply(rateFraction))
                val grandTotal = round2(netAfterDiscount.add(safeDelivery).add(vatAmount))
                UaeVatBreakdown(
                    subtotalAed = safeSubtotal,
                    discountAed = safeDiscount,
                    netItemsAfterDiscountAed = netAfterDiscount,
                    deliveryChargeAed = safeDelivery,
                    taxableAmountAed = taxableBase,
                    vatRatePercent = effectiveRate,
                    vatAmountAed = vatAmount,
                    grandTotalAed = grandTotal,
                    mode = mode,
                    deliveryChargeTaxable = deliveryChargeTaxable
                )
            }

            UaeVatMode.INCLUSIVE -> {
                val divisor = BigDecimal.ONE.add(rateFraction)
                val grossTaxableBase = if (deliveryChargeTaxable) {
                    round2(netAfterDiscount.add(safeDelivery))
                } else {
                    netAfterDiscount
                }
                val netTaxable = grossTaxableBase.divide(divisor, 2, RoundingMode.HALF_UP)
                val vatAmount = round2(grossTaxableBase.subtract(netTaxable))
                val grandTotal = round2(netAfterDiscount.add(safeDelivery))
                UaeVatBreakdown(
                    subtotalAed = safeSubtotal,
                    discountAed = safeDiscount,
                    netItemsAfterDiscountAed = netAfterDiscount,
                    deliveryChargeAed = safeDelivery,
                    taxableAmountAed = netTaxable,
                    vatRatePercent = effectiveRate,
                    vatAmountAed = vatAmount,
                    grandTotalAed = grandTotal,
                    mode = mode,
                    deliveryChargeTaxable = deliveryChargeTaxable
                )
            }

            UaeVatMode.ZERO_RATED, UaeVatMode.EXEMPT -> {
                val total = round2(netAfterDiscount.add(safeDelivery))
                UaeVatBreakdown(
                    subtotalAed = safeSubtotal,
                    discountAed = safeDiscount,
                    netItemsAfterDiscountAed = netAfterDiscount,
                    deliveryChargeAed = safeDelivery,
                    taxableAmountAed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    vatRatePercent = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    vatAmountAed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    grandTotalAed = total,
                    mode = mode,
                    deliveryChargeTaxable = deliveryChargeTaxable
                )
            }
        }
    }

    fun calculateFromLines(
        lines: List<UaeVatLineInput>,
        discountAed: Double = 0.0,
        deliveryChargeAed: Double = 0.0,
        vatRatePercent: Double = 5.0,
        mode: UaeVatMode = UaeVatMode.EXCLUSIVE,
        deliveryChargeTaxable: Boolean = true
    ): UaeVatBreakdown {
        val subtotal = lines.fold(BigDecimal.ZERO) { acc, line ->
            val qty = BigDecimal.valueOf(line.quantity.coerceAtLeast(0).toLong())
            val unit = bd(line.unitPriceAed.coerceAtLeast(0.0))
            acc.add(qty.multiply(unit))
        }
        return calculate(
            subtotalAed = round2(subtotal).toDouble(),
            discountAed = discountAed,
            deliveryChargeAed = deliveryChargeAed,
            vatRatePercent = vatRatePercent,
            mode = mode,
            deliveryChargeTaxable = deliveryChargeTaxable
        )
    }
}
