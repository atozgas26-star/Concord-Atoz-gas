package com.example.data.model

import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.VehicleEntity

enum class CylinderFillStatus(val label: String) {
    FULL("FULL"),
    EMPTY("EMPTY"),
    DAMAGED("DAMAGED");

    companion object {
        fun fromRaw(raw: String): CylinderFillStatus =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: FULL
    }
}

enum class CylinderLocationType(val label: String) {
    MAIN_STORE("Main Store"),
    VEHICLE("Vehicle"),
    CUSTOMER("Customer"),
    REFILL_PLANT("Refill Plant"),
    SUPPLIER("Supplier"),
    PENDING_EMPTY_RETURN("Pending Empty Return"),
    DAMAGED_QUARANTINE("Damaged / Quarantine"),
    OLD_EMPTY_COLLECTION("Old Empty Collection");

    companion object {
        fun fromRaw(raw: String): CylinderLocationType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: MAIN_STORE
    }
}

/**
 * Controlled QR cylinder lifecycle status transitions (Smart Exchange System Update Section 10).
 * Every transition validates the previous state, preserves the original QR serial,
 * and is recorded in permanent audit history exactly once.
 */
enum class CylinderLifecycleStatus(val label: String) {
    AVAILABLE_FULL("Available Full"),
    DELIVERED_TO_CUSTOMER("Delivered to Customer"),
    CUSTOMER_RETURNED_PENDING_STORE("Returned – Pending Store Receive"),
    STORE_EMPTY_RECEIVED("Store Empty Received"),
    SOLD_TO_CUSTOMER("Sold to Customer (Ownership Transferred)"),
    CUSTOMER_OLD_EMPTY_COLLECTED("Old Empty Collected – Pending Store"),
    AT_REFILL_PLANT("At Refill Plant"),
    DAMAGED_QUARANTINE("Damaged / Quarantine");

    companion object {
        fun fromRawOrNull(raw: String?): CylinderLifecycleStatus? =
            if (raw.isNullOrBlank()) null
            else entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * The four independent Smart Exchange operations exposed identically on both Admin and Staff dashboards.
 */
enum class SmartExchangeOperation(
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val testTagKey: String
) {
    FULL_CYLINDER_DELIVERY(
        title = "FULL CYLINDER DELIVERY",
        shortTitle = "Full Delivery",
        subtitle = "Full delivery + Empty return in 1 atomic save",
        testTagKey = "smart_exchange_op_full_delivery"
    ),
    EMPTY_CYLINDER_COLLECTION(
        title = "EMPTY CYLINDER COLLECTION",
        shortTitle = "Empty Collection",
        subtitle = "Collect customer empties (Pending Store Receive)",
        testTagKey = "smart_exchange_op_empty_collection"
    ),
    DIRECT_FULL_CYLINDER_SALE(
        title = "DIRECT FULL CYLINDER SALE",
        shortTitle = "Direct Full Sale",
        subtitle = "Paid purchase • Ownership transfer • No empty return",
        testTagKey = "smart_exchange_op_direct_sale"
    ),
    OLD_EMPTY_COLLECTION_CUSTOMER(
        title = "OLD EMPTY COLLECTION – CUSTOMER",
        shortTitle = "Old Empty (Cust)",
        subtitle = "Independent old empty intake • Pending Store verify",
        testTagKey = "smart_exchange_op_old_empty"
    ),
    STORE_EMPTY_RECEIVING(
        title = "STORE EMPTY RECEIVE",
        shortTitle = "Store Receive",
        subtitle = "Scan pending returned / old empties into Store stock",
        testTagKey = "smart_exchange_op_store_receive"
    )
}

enum class DirectSalePaymentMethod(val label: String) {
    CASH("Cash"),
    CARD("Card / POS"),
    BANK_TRANSFER("Bank Transfer"),
    CREDIT("Credit Account")
}

enum class DirectSalePaymentStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partially Paid"),
    PENDING("Payment Pending")
}

enum class QrFolderSection {
    STAFF_OPERATIONS,
    ADMIN_STORE_ACTIONS,
    ADMIN_QR_OPERATIONS
}

/**
 * Complete role-based catalog of dedicated QR Scan operation folders.
 *
 * - Staff QR SCAN Folder: All 14 required operational categories (strictly gated by Admin-assigned permissions).
 * - Admin QR SCAN Folder: All 13 EXACT existing Store Actions (verbatim names from StoreManagementScreen.kt)
 *   + Admin QR Operations, Permanent QR Sticker Registration & Approvals.
 * - Owner View: Read-only — zero QR scanning or stock modification permissions.
 */
enum class QrOperationCategory(
    val title: String,
    val subtitle: String,
    val section: QrFolderSection,
    val accentHex: Long,
    val requiredStaffPermission: StaffFeaturePermission? = null,
    val isHistoryOrLookupOnly: Boolean = false,
    val isAdminManagementAction: Boolean = false,
    val requiresVehiclePickerForAdmin: Boolean = false,
    val requiresTargetVehicle: Boolean = false,
    val requiresCustomerName: Boolean = false,
    val requiresSupplierName: Boolean = false,
    val requiresExchangeProduct: Boolean = false,
    val requiresAdjustmentMode: Boolean = false
) {
    // =========================================================================
    // 1. STAFF QR SCAN FOLDER — ALL 14 DEDICATED CATEGORIES
    // =========================================================================
    STAFF_RECEIVE_FULL_FROM_STORE(
        title = "Receive Full from Store",
        subtitle = "Scan full cylinder loaded from Main Store to vehicle",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFF0F766E,
        requiredStaffPermission = StaffFeaturePermission.DELIVERY_ENTRIES
    ),
    STAFF_CUSTOMER_SALE(
        title = "Customer Sale",
        subtitle = "Scan full cylinder delivered / sold to customer",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFFDC2626,
        requiredStaffPermission = StaffFeaturePermission.FULL_OUT,
        requiresCustomerName = true
    ),
    STAFF_EMPTY_RECEIVED_CUSTOMER(
        title = "Empty Received (Customer)",
        subtitle = "Scan empty cylinder collected back from customer",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFF1D4ED8,
        requiredStaffPermission = StaffFeaturePermission.EMPTY_IN,
        requiresCustomerName = true
    ),
    STAFF_RETURN_EMPTY_TO_STORE(
        title = "Return Empty to Store",
        subtitle = "Scan empty cylinder returned from vehicle to Main Store",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFFC2410C,
        requiredStaffPermission = StaffFeaturePermission.DELIVERY_ENTRIES
    ),
    STAFF_NEW_CUSTOMER_FULL_SET(
        title = "New Customer Full Set",
        subtitle = "Scan full cylinder issued as a new customer set",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFF4338CA,
        requiredStaffPermission = StaffFeaturePermission.FULL_OUT,
        requiresCustomerName = true
    ),
    STAFF_COMPLAINT_REPLACE(
        title = "Complaint Replace",
        subtitle = "Scan replacement full cylinder for customer complaint",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFF7E22CE,
        requiredStaffPermission = StaffFeaturePermission.DELIVERY_ENTRIES,
        requiresCustomerName = true
    ),
    STAFF_FULL_RETURN_TO_STORE(
        title = "Full Return to Store",
        subtitle = "Scan unsold full cylinder returned from vehicle to store",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFF047857,
        requiredStaffPermission = StaffFeaturePermission.DELIVERY_ENTRIES
    ),
    STAFF_CUSTOMER_CHANGE(
        title = "Customer Change (Full / Empty)",
        subtitle = "Scan cylinder for customer full or empty product change",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFF9333EA,
        requiredStaffPermission = StaffFeaturePermission.DELIVERY_ENTRIES,
        requiresCustomerName = true,
        requiresExchangeProduct = true
    ),
    STAFF_LPG_INDUSTRIAL_EXCHANGE(
        title = "LPG & Industrial Gas Exchange",
        subtitle = "Scan cylinder for cross-product or Arab/Emirates exchange",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFFFF6B1A,
        requiredStaffPermission = StaffFeaturePermission.LPG_EXCHANGE,
        requiresCustomerName = true,
        requiresExchangeProduct = true
    ),
    STAFF_EXCHANGE_HISTORY(
        title = "Exchange History",
        subtitle = "Scan cylinder QR to inspect exchange records & history",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFF1D63ED,
        requiredStaffPermission = StaffFeaturePermission.LPG_EXCHANGE,
        isHistoryOrLookupOnly = true
    ),
    STAFF_VEHICLE_TRANSFER(
        title = "Vehicle → Vehicle Transfer (Full & Empty)",
        subtitle = "Scan full or empty cylinder transferred to another vehicle",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFF0284C7,
        requiredStaffPermission = StaffFeaturePermission.DELIVERY_ENTRIES,
        requiresTargetVehicle = true
    ),
    STAFF_NO_EMPTY_PENDING_RETURN(
        title = "No Empty / Pending Return",
        subtitle = "Scan delivered cylinder with pending customer empty return",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFFB45309,
        requiredStaffPermission = StaffFeaturePermission.FULL_OUT,
        requiresCustomerName = true
    ),
    STAFF_REFILL_MANAGEMENT(
        title = "Refill Management",
        subtitle = "Scan empty cylinder staged for refill return to store",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFF059669,
        requiredStaffPermission = StaffFeaturePermission.DELIVERY_ENTRIES
    ),
    STAFF_CYLINDER_HISTORY(
        title = "Individual Cylinder History",
        subtitle = "Scan any permanent QR sticker to view full cylinder timeline",
        section = QrFolderSection.STAFF_OPERATIONS,
        accentHex = 0xFF2563EB,
        requiredStaffPermission = StaffFeaturePermission.MY_ACTIVITY_HISTORY,
        isHistoryOrLookupOnly = true
    ),

    // =========================================================================
    // 2. ADMIN QR SCAN FOLDER — ALL 13 EXACT EXISTING STORE ACTIONS (VERBATIM)
    // =========================================================================
    ADMIN_STORE_PURCHASE_FULL(
        title = "Purchase Full",
        subtitle = "Scan full cylinder purchased from supplier into Main Store",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFF15803D,
        requiresSupplierName = true
    ),
    ADMIN_STORE_PURCHASE_EMPTY(
        title = "Purchase Empty",
        subtitle = "Scan empty cylinder purchased from supplier into Main Store",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFF059669,
        requiresSupplierName = true
    ),
    ADMIN_STORE_COMPLAINT_REPLACE(
        title = "Complaint Replace",
        subtitle = "Scan supplier complaint replacement cylinder at Main Store",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFFFF6B1A,
        requiresSupplierName = true
    ),
    ADMIN_STORE_DISPATCH_TO_VEHICLE(
        title = "Dispatch to Vehicle",
        subtitle = "Scan full cylinder dispatched from Main Store to vehicle",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFFEA580C,
        requiresVehiclePickerForAdmin = true
    ),
    ADMIN_STORE_FULL_RETURN_VEH(
        title = "Full Return (Veh)",
        subtitle = "Scan full cylinder returned by delivery vehicle to store",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFF1D63ED,
        requiresVehiclePickerForAdmin = true
    ),
    ADMIN_STORE_EMPTY_RECD_VEH(
        title = "Empty Recd (Veh)",
        subtitle = "Scan empty cylinder returned by vehicle to Main Store",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFF2563EB,
        requiresVehiclePickerForAdmin = true
    ),
    ADMIN_STORE_CUSTOMER_CHANGE(
        title = "Customer Change",
        subtitle = "Scan cylinder for Main Store full or empty customer change",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFF7C3AED,
        requiresCustomerName = true,
        requiresExchangeProduct = true
    ),
    ADMIN_STORE_DIFF_GAS_RETURN(
        title = "Diff Gas Return",
        subtitle = "Scan cylinder for cross-product or Arab/Emirates gas return",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFFFF6B1A,
        requiresCustomerName = true,
        requiresExchangeProduct = true
    ),
    ADMIN_STORE_RETURN_HISTORY(
        title = "Return History",
        subtitle = "Scan cylinder QR to inspect customer & staff exchange history",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFF1D4ED8,
        isHistoryOrLookupOnly = true
    ),
    ADMIN_STORE_FULL_INWARD(
        title = "Full Inward",
        subtitle = "Scan full cylinder for direct inward entry into Main Store",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFF15803D
    ),
    ADMIN_STORE_EMPTY_INWARD(
        title = "Empty Inward",
        subtitle = "Scan empty cylinder for direct inward entry into Main Store",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFF047857
    ),
    ADMIN_STORE_EMPTY_DISPATCH(
        title = "Empty Dispatch",
        subtitle = "Scan empty cylinder dispatched to refill plant",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFFC2410C,
        requiresSupplierName = true
    ),
    ADMIN_STORE_STOCK_ADJUSTMENT(
        title = "Stock Adjustment",
        subtitle = "Scan cylinder to adjust full, empty, or damaged store balance",
        section = QrFolderSection.ADMIN_STORE_ACTIONS,
        accentHex = 0xFF1D63ED,
        requiresAdjustmentMode = true
    ),

    // =========================================================================
    // 3. ADMIN QR OPERATIONS, PERMANENT STICKER REGISTRY & APPROVALS
    // =========================================================================
    ADMIN_REGISTER_PERMANENT_QR(
        title = "Register / Print Permanent QR",
        subtitle = "Create ONE permanent QR sticker identity per physical cylinder",
        section = QrFolderSection.ADMIN_QR_OPERATIONS,
        accentHex = 0xFF1D63ED,
        isAdminManagementAction = true
    ),
    ADMIN_CYLINDER_HISTORY(
        title = "Individual Cylinder History",
        subtitle = "Scan any cylinder QR to audit full movement & custody log",
        section = QrFolderSection.ADMIN_QR_OPERATIONS,
        accentHex = 0xFF2563EB,
        isHistoryOrLookupOnly = true
    ),
    ADMIN_CUSTOMER_SALE(
        title = "Customer Sale (Store / Vehicle)",
        subtitle = "Scan full cylinder sold directly from Main Store or Vehicle",
        section = QrFolderSection.ADMIN_QR_OPERATIONS,
        accentHex = 0xFFDC2626,
        requiresCustomerName = true
    ),
    ADMIN_VEHICLE_TRANSFER(
        title = "Vehicle → Vehicle Transfer (Full & Empty)",
        subtitle = "Scan cylinder to transfer between any two fleet vehicles",
        section = QrFolderSection.ADMIN_QR_OPERATIONS,
        accentHex = 0xFF0284C7,
        requiresVehiclePickerForAdmin = true,
        requiresTargetVehicle = true
    ),
    ADMIN_NO_EMPTY_PENDING_RETURN(
        title = "No Empty / Pending Return",
        subtitle = "Scan cylinder to track customer pending empty return",
        section = QrFolderSection.ADMIN_QR_OPERATIONS,
        accentHex = 0xFFB45309,
        requiresCustomerName = true
    ),
    ADMIN_REFILL_MANAGEMENT(
        title = "Refill Management",
        subtitle = "Scan cylinder dispatched for plant refilling or returned filled",
        section = QrFolderSection.ADMIN_QR_OPERATIONS,
        accentHex = 0xFF059669,
        requiresSupplierName = true
    );

    companion object {
        val allStaffCategories: List<QrOperationCategory>
            get() = entries.filter { it.section == QrFolderSection.STAFF_OPERATIONS }

        val all13AdminStoreActions: List<QrOperationCategory>
            get() = entries.filter { it.section == QrFolderSection.ADMIN_STORE_ACTIONS }

        val allAdminExtraOperations: List<QrOperationCategory>
            get() = entries.filter { it.section == QrFolderSection.ADMIN_QR_OPERATIONS }

        fun permittedForRole(
            role: UserRole,
            staffPermissions: Set<StaffFeaturePermission>
        ): List<QrOperationCategory> = when (role) {
            UserRole.OWNER_VIEW, UserRole.SUPERVISOR, UserRole.GUEST -> emptyList()
            UserRole.ADMIN -> all13AdminStoreActions + allAdminExtraOperations
            UserRole.STAFF -> allStaffCategories.filter { cat ->
                val req = cat.requiredStaffPermission
                req == null || req in staffPermissions ||
                    (cat == STAFF_CYLINDER_HISTORY && StaffFeaturePermission.MY_VEHICLE_STOCK in staffPermissions)
            }
        }
    }
}

enum class QrStockAdjustmentMode(val label: String, val txType: TransactionType) {
    FULL_IN("Full Adjustment (+1)", TransactionType.STORE_ADJUST_FULL_IN),
    FULL_OUT("Full Adjustment (-1)", TransactionType.STORE_ADJUST_FULL_OUT),
    EMPTY_IN("Empty Adjustment (+1)", TransactionType.STORE_ADJUST_EMPTY_IN),
    EMPTY_OUT("Empty Adjustment (-1)", TransactionType.STORE_ADJUST_EMPTY_OUT),
    DAMAGED_ADD("Mark Damaged (+1)", TransactionType.STORE_DAMAGED_ADD),
    DAMAGED_REMOVE("Resolve Damaged (-1)", TransactionType.STORE_DAMAGED_REMOVE)
}

data class QrMovementDeltaLine(
    val locationLabel: String,
    val metricLabel: String,
    val beforeValue: Int,
    val delta: Int,
    val afterValue: Int
) {
    val formattedDelta: String
        get() = if (delta >= 0) "+$delta" else "$delta"
}

data class QrScanPreviewResult(
    val isValid: Boolean,
    val validationError: String? = null,
    val cylinder: CylinderQrEntity,
    val operation: QrOperationCategory,
    val beforeStateSummary: String,
    val afterStateSummary: String,
    val nextFillStatus: CylinderFillStatus,
    val nextLocationType: CylinderLocationType,
    val nextVehicleId: Long?,
    val nextVehicleName: String,
    val nextCustomerName: String,
    val nextSupplierName: String,
    val nextPendingEmptyReturn: Boolean,
    val mappedTransactionType: TransactionType?,
    val movementLines: List<QrMovementDeltaLine>,
    val exchangePreviewNote: String? = null
)

/**
 * Pure deterministic preview & validation engine backed directly by StockCalculator.
 * Guarantees:
 * - Zero negative stock
 * - Role & permission enforcement
 * - Physical cylinder fill-status & location consistency checks
 * - Clear Plus / Minus / Exchange preview before confirmation
 */
object QrScanPreviewEngine {

    fun computePreview(
        cylinder: CylinderQrEntity,
        operation: QrOperationCategory,
        userRole: UserRole,
        staffPermissions: Set<StaffFeaturePermission>,
        assignedVehicle: VehicleEntity?,
        selectedVehicle: VehicleEntity?,
        targetVehicle: VehicleEntity?,
        exchangeProduct: ProductEntity?,
        exchangeMode: CustomerChangeMode,
        adjustmentMode: QrStockAdjustmentMode,
        customerName: String,
        supplierName: String,
        openings: List<OpeningStockEntity>,
        transactions: List<StockTransactionEntity>
    ): QrScanPreviewResult {
        val beforeState = "${cylinder.fillStatus.label} @ ${cylinder.locationDisplayLabel}"

        fun invalid(reason: String) = QrScanPreviewResult(
            isValid = false,
            validationError = reason,
            cylinder = cylinder,
            operation = operation,
            beforeStateSummary = beforeState,
            afterStateSummary = beforeState,
            nextFillStatus = cylinder.fillStatus,
            nextLocationType = cylinder.locationType,
            nextVehicleId = cylinder.vehicleId,
            nextVehicleName = cylinder.vehicleName,
            nextCustomerName = cylinder.customerName,
            nextSupplierName = cylinder.supplierName,
            nextPendingEmptyReturn = cylinder.isPendingEmptyReturn,
            mappedTransactionType = null,
            movementLines = emptyList()
        )

        // 1. Strict Role & Permission Enforcement
        if (userRole.isReadOnlyRole || userRole == UserRole.GUEST) {
            return invalid("Owner View / Supervisor / Guest accounts are strictly read-only and cannot scan or modify stock.")
        }
        val permitted = QrOperationCategory.permittedForRole(userRole, staffPermissions)
        if (operation !in permitted) {
            return invalid("Unauthorized operation: your account does not have permission for '${operation.title}'.")
        }
        if (operation.isHistoryOrLookupOnly) {
            return QrScanPreviewResult(
                isValid = true,
                cylinder = cylinder,
                operation = operation,
                beforeStateSummary = beforeState,
                afterStateSummary = beforeState,
                nextFillStatus = cylinder.fillStatus,
                nextLocationType = cylinder.locationType,
                nextVehicleId = cylinder.vehicleId,
                nextVehicleName = cylinder.vehicleName,
                nextCustomerName = cylinder.customerName,
                nextSupplierName = cylinder.supplierName,
                nextPendingEmptyReturn = cylinder.isPendingEmptyReturn,
                mappedTransactionType = null,
                movementLines = emptyList(),
                exchangePreviewNote = "Read-only history / inspection scan — no stock balance changed."
            )
        }

        val activeVehicle = if (userRole == UserRole.STAFF) assignedVehicle else selectedVehicle
        val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(cylinder.productId, openings, transactions)
        val (vehFull, vehEmpty) = if (activeVehicle != null) {
            StockCalculator.currentVehicleBalance(activeVehicle.id, cylinder.productId, openings, transactions)
        } else 0 to 0

        val lines = mutableListOf<QrMovementDeltaLine>()
        var nextFill = cylinder.fillStatus
        var nextLoc = cylinder.locationType
        var nextVehId = cylinder.vehicleId
        var nextVehName = cylinder.vehicleName
        var nextCust = cylinder.customerName
        var nextSup = cylinder.supplierName
        var nextPending = cylinder.isPendingEmptyReturn
        var txType: TransactionType? = null
        var exchangeNote: String? = null

        when (operation) {
            // ---------------- STAFF & ADMIN VEHICLE LOAD / DISPATCH ----------------
            QrOperationCategory.STAFF_RECEIVE_FULL_FROM_STORE,
            QrOperationCategory.ADMIN_STORE_DISPATCH_TO_VEHICLE -> {
                val veh = activeVehicle ?: return invalid("Please select a target vehicle first.")
                if (cylinder.fillStatus != CylinderFillStatus.FULL) {
                    return invalid("Cylinder ${cylinder.qrCodeId} is ${cylinder.fillStatus.label}. Only FULL cylinders can be dispatched to a vehicle.")
                }
                if (cylinder.locationType != CylinderLocationType.MAIN_STORE) {
                    return invalid("Cylinder ${cylinder.qrCodeId} is currently at ${cylinder.locationDisplayLabel}, not Main Store.")
                }
                if (storeFull < 1) {
                    return invalid("Insufficient Main Store Full stock (${storeFull}) for ${cylinder.productName}. Negative stock blocked.")
                }
                txType = TransactionType.VEHICLE_FULL_RECEIVED
                nextFill = CylinderFillStatus.FULL
                nextLoc = CylinderLocationType.VEHICLE
                nextVehId = veh.id
                nextVehName = veh.name
                nextCust = ""
                nextPending = false
                lines += QrMovementDeltaLine("Main Store", "Full", storeFull, -1, storeFull - 1)
                lines += QrMovementDeltaLine("Vehicle ${veh.name}", "Full", vehFull, +1, vehFull + 1)
            }

            // ---------------- CUSTOMER SALE / NEW CUSTOMER SET ----------------
            QrOperationCategory.STAFF_CUSTOMER_SALE,
            QrOperationCategory.STAFF_NEW_CUSTOMER_FULL_SET,
            QrOperationCategory.ADMIN_CUSTOMER_SALE -> {
                if (customerName.isBlank()) return invalid("Please enter Customer Name before confirming.")
                if (cylinder.fillStatus != CylinderFillStatus.FULL) {
                    return invalid("Cylinder ${cylinder.qrCodeId} is ${cylinder.fillStatus.label}. Only FULL cylinders can be sold.")
                }
                val isDirectStoreSale = operation == QrOperationCategory.ADMIN_CUSTOMER_SALE && activeVehicle == null
                if (isDirectStoreSale) {
                    if (cylinder.locationType != CylinderLocationType.MAIN_STORE) {
                        return invalid("Select a Vehicle or scan a cylinder located in Main Store for direct store sale.")
                    }
                    if (storeFull < 1) {
                        return invalid("Insufficient Main Store Full stock (${storeFull}) for ${cylinder.productName}.")
                    }
                    txType = TransactionType.STORE_FULL_DISPATCH_DIRECT
                    lines += QrMovementDeltaLine("Main Store", "Full", storeFull, -1, storeFull - 1)
                    lines += QrMovementDeltaLine("Customer ($customerName)", "Delivered Full", 0, +1, 1)
                } else {
                    val veh = activeVehicle ?: return invalid("Assigned vehicle required for customer sale.")
                    if (cylinder.locationType == CylinderLocationType.VEHICLE && cylinder.vehicleId != null && cylinder.vehicleId != veh.id) {
                        return invalid("Cylinder ${cylinder.qrCodeId} belongs to Vehicle ${cylinder.vehicleName}, not ${veh.name}.")
                    }
                    if (vehFull < 1) {
                        return invalid("Insufficient Vehicle ${veh.name} Full stock (${vehFull}) for ${cylinder.productName}. Negative stock blocked.")
                    }
                    txType = if (operation == QrOperationCategory.STAFF_NEW_CUSTOMER_FULL_SET) {
                        TransactionType.VEHICLE_NEW_CUSTOMER_SALE
                    } else {
                        TransactionType.VEHICLE_CUSTOMER_SALE
                    }
                    lines += QrMovementDeltaLine("Vehicle ${veh.name}", "Full", vehFull, -1, vehFull - 1)
                    lines += QrMovementDeltaLine("Customer ($customerName)", "Delivered Full", 0, +1, 1)
                }
                nextFill = CylinderFillStatus.FULL
                nextLoc = CylinderLocationType.CUSTOMER
                nextVehId = null
                nextVehName = ""
                nextCust = customerName.trim()
                nextPending = false
            }

            // ---------------- EMPTY RECEIVED FROM CUSTOMER ----------------
            QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER -> {
                val veh = activeVehicle ?: return invalid("Assigned vehicle required.")
                if (customerName.isBlank()) return invalid("Please enter Customer Name before confirming.")
                txType = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER
                nextFill = CylinderFillStatus.EMPTY
                nextLoc = CylinderLocationType.VEHICLE
                nextVehId = veh.id
                nextVehName = veh.name
                nextCust = customerName.trim()
                nextPending = false
                lines += QrMovementDeltaLine("Customer ($customerName)", "Returned Empty", 1, -1, 0)
                lines += QrMovementDeltaLine("Vehicle ${veh.name}", "Empty", vehEmpty, +1, vehEmpty + 1)
            }

            // ---------------- RETURN EMPTY TO STORE ----------------
            QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE,
            QrOperationCategory.ADMIN_STORE_EMPTY_RECD_VEH,
            QrOperationCategory.STAFF_REFILL_MANAGEMENT -> {
                val veh = activeVehicle ?: return invalid("Please select a vehicle returning empty cylinder.")
                if (cylinder.fillStatus != CylinderFillStatus.EMPTY) {
                    return invalid("Cylinder ${cylinder.qrCodeId} is ${cylinder.fillStatus.label}. Only EMPTY cylinders can be returned as empty.")
                }
                if (vehEmpty < 1) {
                    return invalid("Insufficient Vehicle ${veh.name} Empty stock (${vehEmpty}) for ${cylinder.productName}.")
                }
                txType = TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
                nextFill = CylinderFillStatus.EMPTY
                nextLoc = CylinderLocationType.MAIN_STORE
                nextVehId = null
                nextVehName = ""
                nextPending = false
                lines += QrMovementDeltaLine("Vehicle ${veh.name}", "Empty", vehEmpty, -1, vehEmpty - 1)
                lines += QrMovementDeltaLine("Main Store", "Empty", storeEmpty, +1, storeEmpty + 1)
                if (operation == QrOperationCategory.STAFF_REFILL_MANAGEMENT) {
                    exchangeNote = "Refill Management: Empty cylinder queued back into Main Store for plant refilling."
                }
            }

            // ---------------- FULL RETURN TO STORE ----------------
            QrOperationCategory.STAFF_FULL_RETURN_TO_STORE,
            QrOperationCategory.ADMIN_STORE_FULL_RETURN_VEH -> {
                val veh = activeVehicle ?: return invalid("Please select a vehicle returning full cylinder.")
                if (cylinder.fillStatus != CylinderFillStatus.FULL) {
                    return invalid("Cylinder ${cylinder.qrCodeId} is ${cylinder.fillStatus.label}. Only FULL cylinders can use Full Return to Store.")
                }
                if (vehFull < 1) {
                    return invalid("Insufficient Vehicle ${veh.name} Full stock (${vehFull}) for ${cylinder.productName}.")
                }
                txType = TransactionType.VEHICLE_FULL_RETURN_TO_STORE
                nextFill = CylinderFillStatus.FULL
                nextLoc = CylinderLocationType.MAIN_STORE
                nextVehId = null
                nextVehName = ""
                nextPending = false
                lines += QrMovementDeltaLine("Vehicle ${veh.name}", "Full", vehFull, -1, vehFull - 1)
                lines += QrMovementDeltaLine("Main Store", "Full", storeFull, +1, storeFull + 1)
            }

            // ---------------- STAFF COMPLAINT REPLACE ----------------
            QrOperationCategory.STAFF_COMPLAINT_REPLACE -> {
                val veh = activeVehicle ?: return invalid("Assigned vehicle required.")
                if (customerName.isBlank()) return invalid("Please enter Customer Name for complaint replacement.")
                if (vehFull < 1) {
                    return invalid("Insufficient Vehicle ${veh.name} Full stock (${vehFull}) to issue replacement.")
                }
                txType = TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE
                nextFill = CylinderFillStatus.FULL
                nextLoc = CylinderLocationType.CUSTOMER
                nextVehId = null
                nextVehName = ""
                nextCust = customerName.trim()
                lines += QrMovementDeltaLine("Vehicle ${veh.name}", "Full", vehFull, -1, vehFull - 1)
                lines += QrMovementDeltaLine("Vehicle ${veh.name}", "Empty (Defective)", vehEmpty, +1, vehEmpty + 1)
                exchangeNote = "Complaint Replacement: Issued 1 Full to $customerName and received 1 defective Empty."
            }

            // ---------------- NO EMPTY / PENDING RETURN ----------------
            QrOperationCategory.STAFF_NO_EMPTY_PENDING_RETURN,
            QrOperationCategory.ADMIN_NO_EMPTY_PENDING_RETURN -> {
                if (customerName.isBlank()) return invalid("Please enter Customer Name for pending empty return.")
                txType = TransactionType.CUSTOMER_EMPTY_PENDING_ADD
                nextFill = cylinder.fillStatus
                nextLoc = CylinderLocationType.CUSTOMER
                nextVehId = activeVehicle?.id
                nextVehName = activeVehicle?.name.orEmpty()
                nextCust = customerName.trim()
                nextPending = true
                lines += QrMovementDeltaLine("Customer ($customerName)", "Pending Empty Due", 0, +1, 1)
                exchangeNote = "No Empty Returned: Tracked 1 Pending Empty cylinder against $customerName."
            }

            // ---------------- VEHICLE -> VEHICLE TRANSFER ----------------
            QrOperationCategory.STAFF_VEHICLE_TRANSFER,
            QrOperationCategory.ADMIN_VEHICLE_TRANSFER -> {
                val src = activeVehicle ?: return invalid("Please select Source Vehicle.")
                val dst = targetVehicle ?: return invalid("Please select Target Vehicle.")
                if (src.id == dst.id) return invalid("Source and Target vehicles must be different.")
                val (dstFull, dstEmpty) = StockCalculator.currentVehicleBalance(dst.id, cylinder.productId, openings, transactions)
                if (cylinder.fillStatus == CylinderFillStatus.FULL) {
                    if (vehFull < 1) return invalid("Insufficient Full stock on ${src.name} (${vehFull}).")
                    txType = TransactionType.VEHICLE_TRANSFER_FULL_OUT
                    lines += QrMovementDeltaLine("Vehicle ${src.name}", "Full", vehFull, -1, vehFull - 1)
                    lines += QrMovementDeltaLine("Vehicle ${dst.name}", "Full", dstFull, +1, dstFull + 1)
                } else {
                    if (vehEmpty < 1) return invalid("Insufficient Empty stock on ${src.name} (${vehEmpty}).")
                    txType = TransactionType.VEHICLE_TRANSFER_EMPTY_OUT
                    lines += QrMovementDeltaLine("Vehicle ${src.name}", "Empty", vehEmpty, -1, vehEmpty - 1)
                    lines += QrMovementDeltaLine("Vehicle ${dst.name}", "Empty", dstEmpty, +1, dstEmpty + 1)
                }
                nextLoc = CylinderLocationType.VEHICLE
                nextVehId = dst.id
                nextVehName = dst.name
                nextCust = ""
            }

            // ---------------- CUSTOMER CHANGE (FULL / EMPTY) ----------------
            QrOperationCategory.STAFF_CUSTOMER_CHANGE,
            QrOperationCategory.ADMIN_STORE_CUSTOMER_CHANGE -> {
                if (customerName.isBlank()) return invalid("Please enter Customer Name.")
                val given = if (exchangeMode == CustomerChangeMode.RETURN_EMPTY) null else {
                    exchangeProduct ?: return invalid("Please select the replacement/given gas product.")
                }
                val isStoreLevel = operation == QrOperationCategory.ADMIN_STORE_CUSTOMER_CHANGE
                val (givenAvailFull, givenAvailEmpty) = if (given == null) {
                    0 to 0
                } else if (isStoreLevel) {
                    StockCalculator.currentStoreBalance(given.id, openings, transactions)
                } else {
                    val veh = activeVehicle ?: return invalid("Assigned vehicle required.")
                    StockCalculator.currentVehicleBalance(veh.id, given.id, openings, transactions)
                }
                val locTitle = if (isStoreLevel) "Main Store" else "Vehicle ${activeVehicle?.name.orEmpty()}"

                when (exchangeMode) {
                    CustomerChangeMode.FULL_TO_FULL -> {
                        val g = given!!
                        if (givenAvailFull < 1) return invalid("Insufficient Full stock of ${g.name} ($givenAvailFull) at $locTitle.")
                        lines += QrMovementDeltaLine(locTitle, "${cylinder.productName} Full In", if (isStoreLevel) storeFull else vehFull, +1, (if (isStoreLevel) storeFull else vehFull) + 1)
                        lines += QrMovementDeltaLine(locTitle, "${g.name} Full Out", givenAvailFull, -1, givenAvailFull - 1)
                        nextFill = CylinderFillStatus.FULL
                    }
                    CustomerChangeMode.EMPTY_TO_EMPTY -> {
                        val g = given!!
                        if (givenAvailEmpty < 1) return invalid("Insufficient Empty stock of ${g.name} ($givenAvailEmpty) at $locTitle.")
                        lines += QrMovementDeltaLine(locTitle, "${cylinder.productName} Empty In", if (isStoreLevel) storeEmpty else vehEmpty, +1, (if (isStoreLevel) storeEmpty else vehEmpty) + 1)
                        lines += QrMovementDeltaLine(locTitle, "${g.name} Empty Out", givenAvailEmpty, -1, givenAvailEmpty - 1)
                        nextFill = CylinderFillStatus.EMPTY
                    }
                    CustomerChangeMode.RETURN_EMPTY -> {
                        lines += QrMovementDeltaLine(locTitle, "${cylinder.productName} Empty In", if (isStoreLevel) storeEmpty else vehEmpty, +1, (if (isStoreLevel) storeEmpty else vehEmpty) + 1)
                        nextFill = CylinderFillStatus.EMPTY
                    }
                }
                nextLoc = if (isStoreLevel) CylinderLocationType.MAIN_STORE else CylinderLocationType.VEHICLE
                nextVehId = if (isStoreLevel) null else activeVehicle?.id
                nextVehName = if (isStoreLevel) "" else activeVehicle?.name.orEmpty()
                nextCust = customerName.trim()
                txType = if (isStoreLevel) TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_IN else TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN
                exchangeNote = if (given != null) {
                    "Exchange Preview (${exchangeMode.label}): Received ${cylinder.productName} ← Given ${given.name}"
                } else {
                    "Customer Return Empty: Received 1 Empty ${cylinder.productName} into $locTitle"
                }
            }

            // ---------------- LPG & INDUSTRIAL GAS EXCHANGE / DIFF GAS RETURN ----------------
            QrOperationCategory.STAFF_LPG_INDUSTRIAL_EXCHANGE,
            QrOperationCategory.ADMIN_STORE_DIFF_GAS_RETURN -> {
                if (customerName.isBlank()) return invalid("Please enter Customer Name.")
                val returnedGas = exchangeProduct ?: return invalid("Please select the returned empty gas product.")
                val isStoreLevel = operation == QrOperationCategory.ADMIN_STORE_DIFF_GAS_RETURN
                val locTitle = if (isStoreLevel) "Main Store" else "Vehicle ${activeVehicle?.name.orEmpty()}"
                val availFull = if (isStoreLevel) storeFull else vehFull
                if (availFull < 1) {
                    return invalid("Insufficient Full stock of ${cylinder.productName} ($availFull) at $locTitle.")
                }
                val (_, retEmpBefore) = if (isStoreLevel) {
                    StockCalculator.currentStoreBalance(returnedGas.id, openings, transactions)
                } else {
                    val veh = activeVehicle ?: return invalid("Assigned vehicle required.")
                    StockCalculator.currentVehicleBalance(veh.id, returnedGas.id, openings, transactions)
                }
                lines += QrMovementDeltaLine(locTitle, "${cylinder.productName} Full Out", availFull, -1, availFull - 1)
                lines += QrMovementDeltaLine(locTitle, "${returnedGas.name} Empty In", retEmpBefore, +1, retEmpBefore + 1)
                nextFill = CylinderFillStatus.FULL
                nextLoc = CylinderLocationType.CUSTOMER
                nextVehId = null
                nextVehName = ""
                nextCust = customerName.trim()
                txType = if (isStoreLevel) TransactionType.STORE_FULL_DISPATCH_DIRECT else TransactionType.VEHICLE_CUSTOMER_SALE
                exchangeNote = "Cross-Gas Exchange: Delivered 1 Full ${cylinder.productName} → Returned 1 Empty ${returnedGas.name}"
            }

            // ---------------- ADMIN 13 STORE ACTIONS ----------------
            QrOperationCategory.ADMIN_STORE_PURCHASE_FULL -> {
                if (supplierName.isBlank()) return invalid("Please enter or select Supplier Name.")
                txType = TransactionType.STORE_PURCHASE_FULL
                nextFill = CylinderFillStatus.FULL
                nextLoc = CylinderLocationType.MAIN_STORE
                nextVehId = null
                nextVehName = ""
                nextSup = supplierName.trim()
                nextPending = false
                lines += QrMovementDeltaLine("Main Store", "Full (Purchase)", storeFull, +1, storeFull + 1)
            }

            QrOperationCategory.ADMIN_STORE_PURCHASE_EMPTY -> {
                if (supplierName.isBlank()) return invalid("Please enter or select Supplier Name.")
                txType = TransactionType.STORE_PURCHASE_EMPTY
                nextFill = CylinderFillStatus.EMPTY
                nextLoc = CylinderLocationType.MAIN_STORE
                nextVehId = null
                nextVehName = ""
                nextSup = supplierName.trim()
                nextPending = false
                lines += QrMovementDeltaLine("Main Store", "Empty (Purchase)", storeEmpty, +1, storeEmpty + 1)
            }

            QrOperationCategory.ADMIN_STORE_COMPLAINT_REPLACE -> {
                if (supplierName.isBlank()) return invalid("Please enter or select Supplier Name.")
                if (storeEmpty < 1) return invalid("Insufficient Main Store Empty stock ($storeEmpty) for supplier complaint replace.")
                txType = TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE
                nextFill = CylinderFillStatus.FULL
                nextLoc = CylinderLocationType.MAIN_STORE
                nextVehId = null
                nextVehName = ""
                nextSup = supplierName.trim()
                lines += QrMovementDeltaLine("Main Store", "Empty Out (Defective)", storeEmpty, -1, storeEmpty - 1)
                lines += QrMovementDeltaLine("Main Store", "Full In (Replaced)", storeFull, +1, storeFull + 1)
            }

            QrOperationCategory.ADMIN_STORE_FULL_INWARD -> {
                txType = TransactionType.STORE_FULL_INWARD
                nextFill = CylinderFillStatus.FULL
                nextLoc = CylinderLocationType.MAIN_STORE
                nextVehId = null
                nextVehName = ""
                lines += QrMovementDeltaLine("Main Store", "Full Inward", storeFull, +1, storeFull + 1)
            }

            QrOperationCategory.ADMIN_STORE_EMPTY_INWARD -> {
                txType = TransactionType.STORE_EMPTY_INWARD
                nextFill = CylinderFillStatus.EMPTY
                nextLoc = CylinderLocationType.MAIN_STORE
                nextVehId = null
                nextVehName = ""
                lines += QrMovementDeltaLine("Main Store", "Empty Inward", storeEmpty, +1, storeEmpty + 1)
            }

            QrOperationCategory.ADMIN_STORE_EMPTY_DISPATCH,
            QrOperationCategory.ADMIN_REFILL_MANAGEMENT -> {
                if (cylinder.fillStatus != CylinderFillStatus.EMPTY) {
                    return invalid("Cylinder ${cylinder.qrCodeId} is ${cylinder.fillStatus.label}. Only EMPTY cylinders can be dispatched for refill.")
                }
                if (storeEmpty < 1) {
                    return invalid("Insufficient Main Store Empty stock ($storeEmpty) for ${cylinder.productName}.")
                }
                txType = TransactionType.STORE_EMPTY_DISPATCH
                nextFill = CylinderFillStatus.EMPTY
                nextLoc = CylinderLocationType.REFILL_PLANT
                nextVehId = null
                nextVehName = ""
                nextSup = supplierName.trim().ifBlank { "Refill Plant" }
                lines += QrMovementDeltaLine("Main Store", "Empty Dispatch", storeEmpty, -1, storeEmpty - 1)
                lines += QrMovementDeltaLine("Refill Plant ($nextSup)", "At Plant", 0, +1, 1)
            }

            QrOperationCategory.ADMIN_STORE_STOCK_ADJUSTMENT -> {
                txType = adjustmentMode.txType
                val storeDamaged = StockCalculator.currentStoreDamagedBalance(cylinder.productId, transactions)
                when (adjustmentMode) {
                    QrStockAdjustmentMode.FULL_IN -> {
                        nextFill = CylinderFillStatus.FULL
                        nextLoc = CylinderLocationType.MAIN_STORE
                        lines += QrMovementDeltaLine("Main Store", "Full Adjust", storeFull, +1, storeFull + 1)
                    }
                    QrStockAdjustmentMode.FULL_OUT -> {
                        if (storeFull < 1) return invalid("Insufficient Main Store Full stock ($storeFull) to subtract.")
                        nextFill = CylinderFillStatus.FULL
                        nextLoc = CylinderLocationType.MAIN_STORE
                        lines += QrMovementDeltaLine("Main Store", "Full Adjust", storeFull, -1, storeFull - 1)
                    }
                    QrStockAdjustmentMode.EMPTY_IN -> {
                        nextFill = CylinderFillStatus.EMPTY
                        nextLoc = CylinderLocationType.MAIN_STORE
                        lines += QrMovementDeltaLine("Main Store", "Empty Adjust", storeEmpty, +1, storeEmpty + 1)
                    }
                    QrStockAdjustmentMode.EMPTY_OUT -> {
                        if (storeEmpty < 1) return invalid("Insufficient Main Store Empty stock ($storeEmpty) to subtract.")
                        nextFill = CylinderFillStatus.EMPTY
                        nextLoc = CylinderLocationType.MAIN_STORE
                        lines += QrMovementDeltaLine("Main Store", "Empty Adjust", storeEmpty, -1, storeEmpty - 1)
                    }
                    QrStockAdjustmentMode.DAMAGED_ADD -> {
                        nextFill = CylinderFillStatus.DAMAGED
                        nextLoc = CylinderLocationType.MAIN_STORE
                        lines += QrMovementDeltaLine("Main Store", "Damaged", storeDamaged, +1, storeDamaged + 1)
                    }
                    QrStockAdjustmentMode.DAMAGED_REMOVE -> {
                        if (storeDamaged < 1) return invalid("No damaged balance ($storeDamaged) to resolve for ${cylinder.productName}.")
                        nextFill = CylinderFillStatus.EMPTY
                        nextLoc = CylinderLocationType.MAIN_STORE
                        lines += QrMovementDeltaLine("Main Store", "Damaged", storeDamaged, -1, storeDamaged - 1)
                    }
                }
            }

            QrOperationCategory.ADMIN_REGISTER_PERMANENT_QR,
            QrOperationCategory.STAFF_EXCHANGE_HISTORY,
            QrOperationCategory.STAFF_CYLINDER_HISTORY,
            QrOperationCategory.ADMIN_STORE_RETURN_HISTORY,
            QrOperationCategory.ADMIN_CYLINDER_HISTORY -> Unit
        }

        val afterLocationText = when (nextLoc) {
            CylinderLocationType.MAIN_STORE -> "Main Store"
            CylinderLocationType.VEHICLE -> if (nextVehName.isNotBlank()) "Vehicle: $nextVehName" else "Vehicle"
            CylinderLocationType.CUSTOMER -> if (nextCust.isNotBlank()) "Customer: $nextCust" else "Customer"
            CylinderLocationType.REFILL_PLANT -> if (nextSup.isNotBlank()) "Refill Plant: $nextSup" else "Refill Plant"
            CylinderLocationType.SUPPLIER -> if (nextSup.isNotBlank()) "Supplier: $nextSup" else "Supplier"
            CylinderLocationType.PENDING_EMPTY_RETURN -> "Pending Empty Return"
            CylinderLocationType.DAMAGED_QUARANTINE -> "Damaged / Quarantine"
            CylinderLocationType.OLD_EMPTY_COLLECTION -> "Old Empty Collection"
        }

        return QrScanPreviewResult(
            isValid = true,
            cylinder = cylinder,
            operation = operation,
            beforeStateSummary = beforeState,
            afterStateSummary = "${nextFill.label} @ $afterLocationText",
            nextFillStatus = nextFill,
            nextLocationType = nextLoc,
            nextVehicleId = nextVehId,
            nextVehicleName = nextVehName,
            nextCustomerName = nextCust,
            nextSupplierName = nextSup,
            nextPendingEmptyReturn = nextPending,
            mappedTransactionType = txType,
            movementLines = lines,
            exchangePreviewNote = exchangeNote
        )
    }
}
