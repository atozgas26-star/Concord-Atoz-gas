package com.example.data.model

/**
 * Status of an official C&A GAS generated QR sticker in `qr_sticker_inventory`.
 * Strictly separated from cylinder Full/Empty status and stock balance.
 */
enum class QrStickerStatus(val label: String) {
    UNUSED("Unused"),
    PENDING_REGISTRATION("Pending Registration"),
    ASSIGNED("Assigned"),
    DAMAGED("Damaged"),
    RETIRED("Retired")
}

/**
 * Supported PDF page sizes for QR sticker printing.
 */
enum class QrPdfPageSize(val label: String, val widthMm: Float, val heightMm: Float) {
    A4("A4 (210 × 297 mm)", 210f, 297f),
    A5("A5 (148 × 210 mm)", 148f, 210f),
    CUSTOM("Custom Page Size", 210f, 297f)
}

/**
 * Standard preset sticker sizes (default: 40 × 40 mm).
 */
enum class QrStickerSizePreset(val label: String, val widthMm: Float, val heightMm: Float) {
    MM_25("25 × 25 mm", 25f, 25f),
    MM_30("30 × 30 mm", 30f, 30f),
    MM_35("35 × 35 mm", 35f, 35f),
    MM_40("40 × 40 mm (Default)", 40f, 40f),
    MM_50("50 × 50 mm", 50f, 50f),
    CUSTOM("Custom Size", 40f, 40f)
}

data class QrStickerPdfLayoutConfig(
    val stickerWidthMm: Float = 40f,
    val stickerHeightMm: Float = 40f,
    val pageSize: QrPdfPageSize = QrPdfPageSize.A4,
    val customPageWidthMm: Float = 210f,
    val customPageHeightMm: Float = 297f,
    val rowsPerPage: Int = 6,
    val colsPerPage: Int = 4,
    val marginLeftMm: Float = 10f,
    val marginTopMm: Float = 10f,
    val marginRightMm: Float = 10f,
    val marginBottomMm: Float = 10f,
    val horizontalSpacingMm: Float = 5f,
    val verticalSpacingMm: Float = 5f
) {
    val effectivePageWidthMm: Float
        get() = if (pageSize == QrPdfPageSize.CUSTOM) customPageWidthMm.coerceAtLeast(60f) else pageSize.widthMm

    val effectivePageHeightMm: Float
        get() = if (pageSize == QrPdfPageSize.CUSTOM) customPageHeightMm.coerceAtLeast(60f) else pageSize.heightMm

    fun maxFittingColumns(): Int {
        val usable = (effectivePageWidthMm - marginLeftMm - marginRightMm).coerceAtLeast(stickerWidthMm)
        return ((usable + horizontalSpacingMm) / (stickerWidthMm + horizontalSpacingMm)).toInt().coerceAtLeast(1)
    }

    fun maxFittingRows(): Int {
        val usable = (effectivePageHeightMm - marginTopMm - marginBottomMm).coerceAtLeast(stickerHeightMm)
        return ((usable + verticalSpacingMm) / (stickerHeightMm + verticalSpacingMm)).toInt().coerceAtLeast(1)
    }

    fun effectiveCols(): Int = colsPerPage.coerceIn(1, maxFittingColumns())
    fun effectiveRows(): Int = rowsPerPage.coerceIn(1, maxFittingRows())
}

/**
 * Summary statistics shown in Admin -> Settings -> QR Sticker Settings.
 */
data class QrSerialDashboardStats(
    val totalGenerated: Int = 0,
    val lastGeneratedSerial: String = "None",
    val nextAvailableSerial: String = "CAG-0001",
    val totalPrinted: Int = 0,
    val totalAssigned: Int = 0,
    val totalUnused: Int = 0,
    val totalPendingRegistration: Int = 0,
    val totalDamaged: Int = 0,
    val totalReprinted: Int = 0
)

/**
 * Status of a Pending / Hold Empty Return (Part 9).
 */
enum class PendingEmptyReturnStatus(val label: String) {
    PENDING_STORE_RECEIVING("Pending Store Receiving"),
    RECEIVED_BY_STORE("Received by Store"),
    CANCELLED("Cancelled")
}

/**
 * Review status for Invalid Scan Alerts (Part 10).
 * Marking Reviewed/Resolved NEVER modifies the original audit record or stock.
 */
enum class InvalidScanReviewStatus(val label: String) {
    OPEN("Open Alert"),
    REVIEWED("Reviewed"),
    RESOLVED("Resolved")
}

/**
 * Emergency Order lifecycle status (Part 13).
 */
enum class EmergencyOrderStatus(val label: String) {
    ACTIVE("Active – Dispatched to All Staff"),
    DELIVERED_PENDING_VERIFY("Delivered – Pending Verification"),
    COMPLETED("Completed & Verified"),
    CANCELLED("Cancelled")
}

/**
 * Independent per-Staff response status for an Emergency Order (Part 13.2).
 */
enum class EmergencyStaffResponseStatus(val label: String) {
    NO_RESPONSE("No Response"),
    VIEWED("Viewed"),
    ACKNOWLEDGED("Acknowledged"),
    ACCEPTED("Accepted"),
    REJECTED("Rejected"),
    OFF_DUTY_NEXT_SHIFT("Off-Duty – Next Shift")
}

/**
 * Notification delivery status for reliable backend-tracked delivery & offline recovery (Part 10.9 & 25).
 */
enum class NotificationDeliveryState(val label: String) {
    SENT("Sent"),
    DELIVERED("Delivered"),
    QUEUED_OFFLINE("Queued (Offline)"),
    RETRYING("Retrying"),
    FAILED("Failed")
}

/**
 * Separate reward categories (Parts 14, 15, 16, 26).
 * Empty Collection Bonus, Full Delivery & Empty Return Bonus, and Emergency Order Bonus
 * are strictly three separate reward categories.
 */
enum class CoinRewardCategory(val label: String, val shortLabel: String) {
    EMPTY_COLLECTION_BONUS("Empty Cylinder Collection Bonus", "Empty Collection"),
    FULL_DELIVERY_EMPTY_RETURN_BONUS("Full Delivery & Empty Return Bonus", "Full + Empty Return"),
    EMERGENCY_ORDER_BONUS("Emergency Order Bonus", "Emergency Order"),
    ADMIN_ADJUSTMENT("Admin Authorized Adjustment", "Adjustment"),
    REVERSAL("Auditable Reversal", "Reversal")
}

/**
 * 5-stage Cylinder-wise Provisional Negative-to-Positive Coin Ledger (Part 17.4).
 * This is the provisional accounting presentation of Full Delivery & Empty Return Bonus,
 * NOT an additional reward category and NOT a cash debt or salary deduction.
 */
enum class CylinderCoinLedgerStage(val label: String, val stepNumber: Int) {
    FULL_ISSUED_NEGATIVE_PENDING("Full Cylinder Issued – Negative/Pending", 1),
    EMPTY_RETURNED_AWAITING_STORE("Empty Cylinder Returned – Awaiting Store Confirmation", 2),
    STORE_RECEIVED_PENDING_SETTLEMENT("Store Received – Pending Settlement", 3),
    RETURN_VERIFIED_NEGATIVE_CLEARED("Return Verified – Negative Entry Cleared", 4),
    BONUS_CREDITED_POSITIVE("Bonus Credited – Positive Coin", 5),
    REVERSED_CANCELLED("Cancelled / Reversed", 0)
}

/**
 * Vehicle-wise Coin Account summary (Part 19).
 * Note: [aedEquivalent] is populated ONLY for Admin/Owner views and MUST NEVER be shown to Staff.
 */
data class VehicleCoinAccountSummary(
    val vehicleId: Long,
    val vehicleName: String,
    val assignedStaffId: Long,
    val assignedStaffName: String,
    val totalEarnedCoins: Double,
    val currentMonthCoins: Double,
    val pendingNegativeCoins: Double,
    val settledNegativeCount: Int,
    val unreturnedCylinderCount: Int,
    val emptyCollectionCoins: Double,
    val fullDeliveryEmptyReturnCoins: Double,
    val emergencyOrderCoins: Double,
    val adjustmentCoins: Double,
    val aedEquivalent: Double? = null // STRICTLY null for Staff!
)

/**
 * Staff-safe personal Coin summary (Part 20.1 & Part 22).
 * Structurally contains NO AED, NO conversion rate, NO salary fields, and NO other Staff data.
 */
data class StaffPersonalCoinsSummary(
    val staffId: Long,
    val staffName: String,
    val assignedVehicleId: Long?,
    val assignedVehicleName: String,
    val totalCoinsEarned: Double,
    val currentMonthCoins: Double,
    val pendingNegativeCoins: Double,
    val pendingEmptyAwaitingStoreCount: Int,
    val settledCount: Int
)

/**
 * Staff Sales Performance row (Part 18).
 * Clearly separates Store Issued vs Actual Customer Deliveries vs Empty Collected vs Store Received.
 * Never automatically awards Coins.
 */
data class StaffSalesPerformanceRow(
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long?,
    val vehicleName: String,
    val fullIssuedToVehicle: Int,
    val actualCustomerDeliveries: Int,
    val emptyCollectedFromCustomer: Int,
    val emptyPhysicallyReceivedByStore: Int,
    val pendingHoldEmptyCount: Int,
    val qrTransactionCount: Int,
    val manualEntryTransactionCount: Int,
    val cancelledTransactionCount: Int
)

/**
 * Result returned when validating a QR scan globally (Part 10).
 */
data class GlobalQrValidationOutcome(
    val isValid: Boolean,
    val isUnregisteredOfficialSticker: Boolean = false,
    val isPendingAdminApproval: Boolean = false,
    val alertTitle: String = "",
    val staffWarningMessage: String = "",
    val expectedStatus: String = "",
    val actualStatus: String = "",
    val incidentId: String? = null
)

/**
 * Live duty status computed strictly from Admin-configured StaffDutyScheduleEntity (Part 12).
 */
data class StaffDutyStatusEvaluation(
    val isOnDuty: Boolean,
    val statusLabel: String,
    val reason: String,
    val emergencyRewardCoins: Double
)
