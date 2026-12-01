package com.example.data.model

enum class UserRole {
    ADMIN,
    STAFF,
    OWNER_VIEW,
    SUPERVISOR,
    GUEST;

    val isReadOnlyRole: Boolean
        get() = this == OWNER_VIEW || this == SUPERVISOR

    val displayLabel: String
        get() = when (this) {
            ADMIN -> "Admin"
            STAFF -> "Staff"
            OWNER_VIEW -> "Owner View"
            SUPERVISOR -> "Supervisor (View-Only)"
            GUEST -> "Guest Demo"
        }
}

enum class ProductUnitType(
    val displayName: String,
    val shortUnit: String,
    val supportsEmptyTracking: Boolean,
    val openingLabel: String,
    val currentLabel: String,
    val damagedLabel: String,
    val purchaseInLabel: String,
    val salesOutLabel: String
) {
    CYLINDER(
        displayName = "Cylinder (Full / Empty)",
        shortUnit = "Cyl",
        supportsEmptyTracking = true,
        openingLabel = "Opening Full",
        currentLabel = "Full Balance",
        damagedLabel = "Damaged",
        purchaseInLabel = "Purchase Full",
        salesOutLabel = "Sales / Dispatch"
    ),
    PIECE(
        displayName = "Piece / PCS (Accessories)",
        shortUnit = "PCS",
        supportsEmptyTracking = false,
        openingLabel = "Opening Qty",
        currentLabel = "Current Qty",
        damagedLabel = "Damaged Qty",
        purchaseInLabel = "Purchase IN",
        salesOutLabel = "Sales OUT"
    ),
    METER(
        displayName = "Meter / M (Pipe)",
        shortUnit = "M",
        supportsEmptyTracking = false,
        openingLabel = "Opening Length",
        currentLabel = "Current Length",
        damagedLabel = "Damaged Length",
        purchaseInLabel = "Purchase IN (M)",
        salesOutLabel = "Sales OUT (M)"
    );

    companion object {
        fun fromRaw(raw: String?): ProductUnitType {
            if (raw.isNullOrBlank()) return CYLINDER
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }?.let { return it }
            return when (raw.trim().uppercase()) {
                "PCS", "PIECE", "PIECES", "PC", "SET", "UNIT", "NO", "NOS" -> PIECE
                "M", "METER", "METERS", "MTR", "METRE", "METRES" -> METER
                else -> CYLINDER
            }
        }
    }
}

enum class ProductCategory(
    val displayName: String,
    val shortCode: String,
    val sortOrder: Int,
    val isActiveCategory: Boolean = true
) {
    INDUSTRIAL_GAS("INDUSTRIAL GAS – REGULAR", "IND", 1, true),
    MCG_CUTTING_GAS("CUTTING GAS", "CUT", 2, true),
    COOKING_GAS("LPG GAS", "LPG", 3, true),
    SMALL_48_CFT("INDUSTRIAL GAS – 48 CFT SMALL", "48CFT", 4, true);

    val defaultCategoryId: Long
        get() = when (this) {
            INDUSTRIAL_GAS -> 1L
            MCG_CUTTING_GAS -> 2L
            COOKING_GAS -> 3L
            SMALL_48_CFT -> 4L
        }

    companion object {
        /**
         * All four active core gas categories:
         * 1. INDUSTRIAL GAS – REGULAR
         * 2. CUTTING GAS (MCG 22 KG, MCG 44 KG)
         * 3. LPG GAS (11 KG, 22 KG, 44 KG)
         * 4. INDUSTRIAL GAS – 48 CFT SMALL
         */
        val activeEntries: List<ProductCategory> = entries.filter { it.isActiveCategory }
    }
}

enum class ExchangePeriodFilter(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly (7D)"),
    MONTHLY("Monthly")
}

enum class ExchangeSectionFilter(val label: String) {
    ALL("All Exchanges"),
    LPG("LPG Exchange"),
    INDUSTRIAL_REGULAR("Industrial Regular"),
    SMALL_48_CFT("48 CFT Small"),
    CUTTING_GAS("Cutting Gas"),
    ARAB_GAS_RETURNS("Arab Gas Empty"),
    EMIRATES_GAS_RETURNS("Emirates Gas Empty")
}

/**
 * Authorized LPG Empty Cylinder Return Companies.
 * Used exclusively for returned empty-cylinder company tracking inside LPG Exchange records,
 * never as separate LPG product categories.
 */
enum class LpgReturnCompany(val displayName: String) {
    ARAB_GAS("Arab Gas"),
    EMIRATES_GAS("Emirates Gas")
}

/**
 * All stock movement transaction types across Store and Vehicles.
 * Note:
 * - VEHICLE_FULL_RECEIVED == Store Full Dispatch to Vehicle (reduces Store Full, increases Vehicle Full)
 * - VEHICLE_EMPTY_RETURN_TO_STORE == Vehicle Empty Returned to Store (reduces Vehicle Empty, increases Store Empty)
 * - Damaged stock types track damaged cylinders separately without altering Full/Empty closing math.
 */
enum class TransactionType(
    val label: String,
    val isStoreLevel: Boolean,
    val isVehicleLevel: Boolean
) {
    STORE_PURCHASE_FULL("Full Purchase (Supplier)", true, false),
    STORE_PURCHASE_EMPTY("Empty Purchase (Supplier)", true, false),
    STORE_PURCHASE_COMPLAINT_REPLACE("Supplier Complaint Replace", true, false),
    STORE_FULL_INWARD("Full Cylinder Inward", true, false),
    STORE_EMPTY_INWARD("Empty Cylinder Inward", true, false),
    STORE_EMPTY_FROM_CUSTOMER("Customer Empty Return (Store)", true, false),
    STORE_FULL_DISPATCH_DIRECT("Direct Full Dispatch", true, false),
    STORE_EMPTY_DISPATCH("Empty Dispatch (Refill/Plant)", true, false),
    STORE_CUSTOMER_CHANGE_FULL_IN("Store Customer Full Change (In)", true, false),
    STORE_CUSTOMER_CHANGE_FULL_OUT("Store Customer Full Change (Out)", true, false),
    STORE_CUSTOMER_CHANGE_EMPTY_IN("Store Customer Empty Change (In)", true, false),
    STORE_CUSTOMER_CHANGE_EMPTY_OUT("Store Customer Empty Change (Out)", true, false),
    STORE_ADJUST_FULL_IN("Store Full Adjustment (+)", true, false),
    STORE_ADJUST_FULL_OUT("Store Full Adjustment (-)", true, false),
    STORE_ADJUST_EMPTY_IN("Store Empty Adjustment (+)", true, false),
    STORE_ADJUST_EMPTY_OUT("Store Empty Adjustment (-)", true, false),
    STORE_DAMAGED_ADD("Store Damaged Cylinder (+)", true, false),
    STORE_DAMAGED_REMOVE("Store Damaged Resolved (-)", true, false),

    VEHICLE_FULL_RECEIVED("Full Received from Store", true, true),
    VEHICLE_FULL_RETURN_TO_STORE("Full Returned to Store", true, true),
    VEHICLE_CUSTOMER_SALE("Customer Sale", false, true),
    VEHICLE_NEW_CUSTOMER_SALE("New Customer Full Sale", false, true),
    VEHICLE_CUSTOMER_COMPLAINT_REPLACE("Customer Complaint Replace", false, true),
    VEHICLE_CUSTOMER_CHANGE_FULL_IN("Customer Full Change (In)", false, true),
    VEHICLE_CUSTOMER_CHANGE_FULL_OUT("Customer Full Change (Out)", false, true),
    VEHICLE_CUSTOMER_CHANGE_EMPTY_IN("Customer Empty Change (In)", false, true),
    VEHICLE_CUSTOMER_CHANGE_EMPTY_OUT("Customer Empty Change (Out)", false, true),
    VEHICLE_EMPTY_FROM_CUSTOMER("Customer Empty Received", false, true),
    VEHICLE_EMPTY_RETURN_TO_STORE("Empty Returned to Store", true, true),
    VEHICLE_TRANSFER_FULL_OUT("Full Transfer Out (To Vehicle)", false, true),
    VEHICLE_TRANSFER_FULL_IN("Full Transfer In (From Vehicle)", false, true),
    VEHICLE_TRANSFER_EMPTY_OUT("Empty Transfer Out (To Vehicle)", false, true),
    VEHICLE_TRANSFER_EMPTY_IN("Empty Transfer In (From Vehicle)", false, true),
    VEHICLE_ADJUST_FULL_IN("Vehicle Full Adjustment (+)", false, true),
    VEHICLE_ADJUST_FULL_OUT("Vehicle Full Adjustment (-)", false, true),
    VEHICLE_ADJUST_EMPTY_IN("Vehicle Empty Adjustment (+)", false, true),
    VEHICLE_ADJUST_EMPTY_OUT("Vehicle Empty Adjustment (-)", false, true),
    VEHICLE_DAMAGED_ADD("Vehicle Damaged Cylinder (+)", false, true),
    VEHICLE_DAMAGED_REMOVE("Vehicle Damaged Resolved (-)", false, true),

    CUSTOMER_EMPTY_PENDING_ADD("Customer Pending Empty (+)", false, false)
}

enum class CustomerChangeMode(val label: String, val shortLabel: String) {
    FULL_TO_FULL("Full → Full Change", "Full → Full"),
    EMPTY_TO_EMPTY("Empty → Empty Change", "Empty → Empty"),
    RETURN_EMPTY("Customer Return Empty", "Return Empty")
}

enum class ReportType(val title: String, val subtitle: String) {
    DAILY_STORE("Daily Store Report", "Opening, purchases, returns, dispatch, damaged & closing"),
    DAILY_VEHICLE("Daily Vehicle Report", "Vehicle-wise full, empty & damaged stock movement"),
    LPG_EXCHANGE_REPORT("LPG & Gas Exchange", "Daily, monthly & staff-wise Full & Empty exchange ledger"),
    STAFF_PRODUCT_SALES("Staff Product Sales", "Daily & monthly staff sales breakdown product / cylinder wise"),
    PURCHASE_COMPANY_PRODUCT("Purchase Co. Product", "Daily & monthly purchase company breakdown product / cylinder wise"),
    MONTHLY_SALES("Monthly Sales Report", "Day-by-day & monthly cylinder sales summary"),
    PRODUCT_WISE_SALES("Product-Wise Sales", "Sales breakdown by gas category & cylinder"),
    STAFF_WISE_SALES("Staff-Wise Sales", "Performance & balances by staff/vehicle"),
    FULL_EMPTY_STOCK("Full & Empty Stock", "Combined Store + Vehicles inventory balance"),
    PURCHASE_REGISTER("Purchase Register", "Daily & monthly supplier entry log & complaint replacements"),
    CUSTOMER_PENDING("Customer Pending Empty", "Customer-wise full sold, empty collected & pending balance"),
    STAFF_WORK_HOURS("Staff Work Hours", "Daily punch in, lunch break, duty close & net hours (Admin/Owner)")
}

enum class StaffFeaturePermission(val label: String, val shortLabel: String) {
    MY_VEHICLE_STOCK("My Vehicle Stock", "Vehicle Stock"),
    FULL_OUT("Full Cylinder OUT / Sales", "Full OUT"),
    EMPTY_IN("Empty Cylinder IN / Return", "Empty IN"),
    DELIVERY_ENTRIES("LPG & Delivery Entries", "Deliveries"),
    LPG_EXCHANGE("LPG Empty Exchange (Arab / Emirates)", "LPG Exchange"),
    SMART_EXCHANGE("C&A Smart Exchange (QR Full/Empty)", "Smart Exchange"),
    INDUSTRIAL_DELIVERY("Industrial Gas Delivery", "Industrial"),
    MY_DAILY_REPORT("My Daily Sales Report", "Daily Report"),
    MY_ACTIVITY_HISTORY("My Activity History", "Activity");

    companion object {
        val ALL_DEFAULT_CSV: String = entries.joinToString(",") { it.name }

        fun parseCsv(csv: String?): Set<StaffFeaturePermission> {
            if (csv.isNullOrBlank()) return entries.toSet()
            val parsed = csv.split(",")
                .map { it.trim() }
                .mapNotNull { raw -> entries.firstOrNull { it.name == raw } }
                .toSet()
            return parsed.ifEmpty { entries.toSet() }
        }

        fun toCsv(permissions: Set<StaffFeaturePermission>): String =
            entries.filter { it in permissions }.joinToString(",") { it.name }
    }
}

enum class StoreTransferDirection(val label: String) {
    STORE_TO_VEHICLE_FULL("Full Received (Store → Vehicle)"),
    VEHICLE_TO_STORE_FULL("Full Return (Vehicle → Store)"),
    VEHICLE_TO_STORE_EMPTY("Empty Return (Vehicle → Store)")
}

enum class ApprovalStatus(val label: String) {
    PENDING("Pending Admin Check"),
    APPROVED("Accepted by Admin"),
    REJECTED("Rejected by Admin")
}

enum class NotificationCategory(val label: String) {
    TRANSFER_EXTRA("Vehicle Transfer"),
    STORE_APPROVAL("Store Approval"),
    ATTENDANCE("Staff Duty"),
    CHAT_IMPORTANT("Important Message"),
    SYSTEM_UPDATE("App Update"),
    SECURITY_ALERT("Security Alert"),
    INFO("Information")
}

enum class NotificationTargetScope {
    ALL,
    ADMIN_OWNER,
    STAFF
}

enum class ChatChannel(val label: String) {
    TEAM_CHAT("Team & Staff Chat"),
    ADMIN_OWNER("Admin & Owner Direct")
}

enum class ThemePreset(val title: String, val subtitle: String) {
    EMERALD_CORPORATE("Emerald Gas", "Classic green & red"),
    OCEANIC_TEAL("Oceanic Teal", "Deep industrial teal"),
    SUNSET_AMBER("Flame Amber", "Warm copper & navy"),
    MIDNIGHT_DARK("Midnight Pro", "High-contrast dark mode")
}

enum class AutoLogoutMode(val label: String, val idleTimeoutMs: Long) {
    OFF("Stay Logged In", 0L),
    ON_MINIMIZE("Lock on App Minimize", 0L),
    IDLE_5_MIN("Auto Logout (5 Min Idle)", 300_000L),
    IDLE_15_MIN("Auto Logout (15 Min Idle)", 900_000L)
}
