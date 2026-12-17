package com.example.data.model

enum class UserRole {
    ADMIN,
    STAFF,
    OWNER_VIEW,
    SUPERVISOR,
    GUEST;

    /** Legacy safe read-only default for screens without granular Supervisor overrides. */
    val isReadOnlyRole: Boolean
        get() = this == OWNER_VIEW || this == SUPERVISOR

    val isOwnerReadOnly: Boolean
        get() = this == OWNER_VIEW

    val isSupervisor: Boolean
        get() = this == SUPERVISOR

    val displayLabel: String
        get() = when (this) {
            ADMIN -> "Admin"
            STAFF -> "Staff"
            OWNER_VIEW -> "Owner View"
            SUPERVISOR -> "Supervisor"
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
    VEHICLE_EMPTY_RECEIVED("Empty Received from Store", true, true),
    VEHICLE_FULL_RETURN_TO_STORE("Full Returned to Store", true, true),
    VEHICLE_FULL_RETURN_DISPATCH("Vehicle Full Return (Pending Store)", false, true),
    VEHICLE_CUSTOMER_SALE("Customer Sale", false, true),
    VEHICLE_NEW_CUSTOMER_SALE("New Customer Full Sale", false, true),
    VEHICLE_CUSTOMER_COMPLAINT_REPLACE("Customer Complaint Replace", false, true),
    VEHICLE_CUSTOMER_CHANGE_FULL_IN("Customer Full Change (In)", false, true),
    VEHICLE_CUSTOMER_CHANGE_FULL_OUT("Customer Full Change (Out)", false, true),
    VEHICLE_CUSTOMER_CHANGE_EMPTY_IN("Customer Empty Change (In)", false, true),
    VEHICLE_CUSTOMER_CHANGE_EMPTY_OUT("Customer Empty Change (Out)", false, true),
    VEHICLE_EMPTY_FROM_CUSTOMER("Customer Empty Received", false, true),
    VEHICLE_EMPTY_RETURN_TO_STORE("Empty Returned to Store", true, true),
    VEHICLE_EMPTY_RETURN_DISPATCH("Vehicle Empty Return (Pending Store)", false, true),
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
    STAFF_WORK_HOURS("Staff Work Hours", "Daily punch in, lunch break, duty close & net hours (Admin/Owner)"),
    QR_SCAN_HISTORY("QR Scan History", "Complete QR & barcode scan log across Store, Exchange & Vehicles"),
    VEHICLE_TRANSFER_REPORT("Vehicle Transfer Report", "Atomic Vehicle-to-Vehicle & Store-to-Vehicle Full/Empty transfers"),
    MANUAL_ENTRY_REPORT("Manual Trips & Audit Report", "Unlimited manual trips, transfers, exchanges & entry audit trail"),
    VEHICLE_EMPTY_RETURNS("Vehicle Empty Returns", "Vehicle-wise & staff-wise empty cylinder returns, pending & store receipts"),
    MANUAL_PURCHASE_REPORT("Manual Purchases Report", "Manual mode supplier invoices, full/empty quantities & AED totals"),
    MANUAL_PENDING_FIFO_REPORT("Manual Pending & FIFO", "Customer-wise pending empty balances & strict FIFO clearances"),
    MANUAL_CLOSING_REPORT("Daily Opening & Closing", "Opening & closing balance, simplified night closing & carry-forward"),
    MANUAL_QUARANTINE_REPORT("Customer Replacement & Complaint", "Defective, complaint & replacement cylinders isolated from Store Empty"),
    STAFF_TRIP_REPORT("Staff-Wise Trip Report", "Sequential Trip 1, 2, 3... history by staff & vehicle"),
    DAILY_EMPTY_COLLECTION_REPORT("Daily Empty Collection", "Staff-wise, vehicle-wise & product-wise old empty collections"),
    CROSS_CATEGORY_EXCHANGE_REPORT("Cross Category Exchange", "Full-to-Empty cross-category exchanges across LPG, Industrial & MCG"),
    COMPLAINT_PENDING_REPORT("Complaint Cylinder Pending", "Vehicle complaint returns awaiting store receipt & replacement");

    val isManualOnly: Boolean
        get() = this == MANUAL_ENTRY_REPORT ||
            this == MANUAL_PURCHASE_REPORT ||
            this == MANUAL_PENDING_FIFO_REPORT ||
            this == MANUAL_CLOSING_REPORT ||
            this == MANUAL_QUARANTINE_REPORT ||
            this == STAFF_TRIP_REPORT ||
            this == DAILY_EMPTY_COLLECTION_REPORT ||
            this == CROSS_CATEGORY_EXCHANGE_REPORT ||
            this == COMPLAINT_PENDING_REPORT

    val isQrOnly: Boolean
        get() = this == QR_SCAN_HISTORY || this == VEHICLE_EMPTY_RETURNS

    fun isVisibleInMode(mode: com.example.data.local.AppOperatingMode): Boolean = when (mode) {
        com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS -> !isQrOnly
        com.example.data.local.AppOperatingMode.QR_OPERATIONS_READY -> !isManualOnly
    }
}

enum class StaffFeaturePermission(val label: String, val shortLabel: String) {
    STAFF_QR_SCANNER("Smart QR Scanner (Staff)", "QR Scanner"),
    MY_VEHICLE_STOCK("My Vehicle Stock & Inventory", "Vehicle Stock"),
    FULL_OUT("Full Cylinder OUT / Quick Sales", "Quick Sales"),
    EMPTY_IN("Empty Cylinder IN / Return", "Empty IN"),
    DELIVERY_ENTRIES("Quick Cylinder & Delivery Entries", "Quick Entries"),
    FULL_RETURN_TO_STORE("Full Return to Store", "Full Return"),
    CUSTOMER_EXCHANGE("Customer Exchange (Full / Empty)", "Customer Exchange"),
    LPG_EXCHANGE("LPG Empty Exchange (Arab / Emirates)", "LPG Exchange"),
    SMART_EXCHANGE("C&A Smart Exchange (Full / Empty)", "Smart Exchange"),
    INDUSTRIAL_DELIVERY("Industrial Gas Exchange & Delivery", "Industrial Gas"),
    VEHICLE_TRANSFER("Vehicle Transfer (Vehicle → Vehicle)", "Vehicle Transfer"),
    STORE_TRANSFER("Store Transfer (Store-Level Dispatch)", "Store Transfer"),
    STOCK_VERIFICATION("Stock Verification & Count Audit", "Stock Verify"),
    EXCHANGE_HISTORY("Exchange History (View)", "Exchange History"),
    MY_DAILY_REPORT("My Daily Sales Report", "Reports"),
    MY_ACTIVITY_HISTORY("My Activity History", "Activity"),
    PURCHASE_ENTRY("Assigned Purchase Entry / Stock In", "Purchase Entry");

    companion object {
        val DEFAULT_STANDARD_PERMISSIONS: Set<StaffFeaturePermission> =
            entries.filter { it != PURCHASE_ENTRY && it != STORE_TRANSFER }.toSet()

        val ALL_DEFAULT_CSV: String = DEFAULT_STANDARD_PERMISSIONS.joinToString(",") { it.name }

        /**
         * Explicit sentinel saved when Admin intentionally revokes every optional Staff permission.
         */
        const val NONE_CSV: String = "NONE"

        fun parseCsv(csv: String?): Set<StaffFeaturePermission> {
            if (csv.isNullOrBlank()) return DEFAULT_STANDARD_PERMISSIONS
            if (csv.trim().equals(NONE_CSV, ignoreCase = true)) return emptySet()
            val parsed = csv.split(",")
                .map { it.trim() }
                .mapNotNull { raw -> entries.firstOrNull { it.name == raw } }
                .toMutableSet()
            if (parsed.isEmpty()) return DEFAULT_STANDARD_PERMISSIONS
            return parsed
        }

        fun toCsv(permissions: Set<StaffFeaturePermission>): String =
            if (permissions.isEmpty()) NONE_CSV
            else entries.filter { it in permissions }.joinToString(",") { it.name }
    }
}

/**
 * Granular permissions configurable ONLY by Admin for Supervisor accounts.
 * Least-privilege by design: Supervisors NEVER receive Admin account management,
 * system-wide security settings, or permission-granting privileges automatically.
 */
enum class SupervisorPermission(
    val label: String,
    val shortLabel: String,
    val category: String
) {
    // Collapsible Top-Right Utility Toolbar permissions
    TOOLBAR_SEARCH("Toolbar: Quick Item Search", "Search", "Toolbar"),
    TOOLBAR_NOTIFICATIONS("Toolbar: Notifications Bell", "Alerts", "Toolbar"),
    TOOLBAR_TEAM_CHAT("Toolbar: Team Chat", "Chat", "Toolbar"),
    TOOLBAR_APP_UPDATE("Toolbar: App Updates Check", "Updates", "Toolbar"),
    TOOLBAR_THEME_TOGGLE("Toolbar: Dark / Light Theme", "Theme", "Toolbar"),

    // Module & Operational Action permissions
    VIEW_INVENTORY_AND_STORE("View Inventory & Store Stock", "Inventory/Store", "Modules"),
    VIEW_VEHICLES_AND_FLEET("View Vehicles & Live Fleet", "Vehicles/Fleet", "Modules"),
    VIEW_REPORTS("View Reports & Analytics", "Reports", "Modules"),
    VIEW_SMART_EXCHANGE("View C&A Smart Exchange", "Smart Exchange", "Modules"),
    APPROVE_STORE_TRANSFERS("Approve / Reject Store Transfers", "Approve Transfers", "Operations"),
    MANAGE_CUSTOMERS("Manage Customer 360° Profiles", "Customers CRM", "Operations"),
    MANAGE_ORDERS_AND_DISPATCH("Manage Orders & Fleet Dispatch", "Orders/Dispatch", "Operations"),
    RECORD_BILLING_PAYMENTS("Create Invoices & Record Payments", "Billing/Payments", "Operations"),
    RECORD_OPERATING_EXPENSES("Record Operating Expenses", "Expenses", "Operations"),
    VIEW_AI_ASSISTANT("Use AI Operations Insights", "AI Insights", "Modules");

    companion object {
        /** Least-privilege safe defaults for newly created Supervisors (no write/approval rights until Admin enables). */
        val DEFAULT_PERMISSIONS: Set<SupervisorPermission> = setOf(
            TOOLBAR_SEARCH,
            TOOLBAR_NOTIFICATIONS,
            TOOLBAR_TEAM_CHAT,
            TOOLBAR_THEME_TOGGLE,
            VIEW_INVENTORY_AND_STORE,
            VIEW_VEHICLES_AND_FLEET,
            VIEW_REPORTS,
            VIEW_SMART_EXCHANGE
        )

        val DEFAULT_CSV: String = toCsv(DEFAULT_PERMISSIONS)

        /**
         * Parses a stored CSV strictly (empty string => empty set, NOT all permissions).
         * Only null (unconfigured legacy row) falls back to least-privilege DEFAULT_PERMISSIONS.
         */
        fun parseCsv(csv: String?): Set<SupervisorPermission> {
            if (csv == null) return DEFAULT_PERMISSIONS
            if (csv.isBlank()) return emptySet()
            return csv.split(",")
                .map { it.trim() }
                .mapNotNull { raw -> entries.firstOrNull { it.name == raw } }
                .toSet()
        }

        fun toCsv(permissions: Set<SupervisorPermission>): String =
            entries.filter { it in permissions }.joinToString(",") { it.name }
    }
}

/**
 * The six standard top-right utility toolbar actions supported across Admin, Supervisor, Staff, and Owner.
 */
enum class UtilityToolbarAction(val label: String) {
    SEARCH("Search"),
    NOTIFICATIONS("Alerts"),
    TEAM_CHAT("Chat"),
    APP_UPDATE("Update"),
    THEME_TOGGLE("Theme"),
    LOGOUT("Logout")
}

/**
 * Single source of truth enforcing which utility toolbar actions each of the 4 roles may see and execute.
 */
object RoleUtilityToolbarPolicy {
    fun allowedActionsFor(
        role: UserRole,
        supervisorPermissions: Set<SupervisorPermission> = SupervisorPermission.DEFAULT_PERMISSIONS,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): List<UtilityToolbarAction> {
        return when (role) {
            UserRole.ADMIN -> UtilityToolbarAction.entries.toList()
            UserRole.SUPERVISOR -> buildList {
                if (SupervisorPermission.TOOLBAR_SEARCH in supervisorPermissions) add(UtilityToolbarAction.SEARCH)
                if (SupervisorPermission.TOOLBAR_NOTIFICATIONS in supervisorPermissions) add(UtilityToolbarAction.NOTIFICATIONS)
                if (SupervisorPermission.TOOLBAR_TEAM_CHAT in supervisorPermissions) add(UtilityToolbarAction.TEAM_CHAT)
                if (SupervisorPermission.TOOLBAR_APP_UPDATE in supervisorPermissions) add(UtilityToolbarAction.APP_UPDATE)
                if (SupervisorPermission.TOOLBAR_THEME_TOGGLE in supervisorPermissions) add(UtilityToolbarAction.THEME_TOGGLE)
                // Logout is always permitted for any authenticated account
                add(UtilityToolbarAction.LOGOUT)
            }
            UserRole.STAFF -> buildList {
                // Staff gets the 6 utility actions scoped to Staff permissions
                add(UtilityToolbarAction.SEARCH)
                add(UtilityToolbarAction.NOTIFICATIONS)
                add(UtilityToolbarAction.TEAM_CHAT)
                add(UtilityToolbarAction.APP_UPDATE)
                add(UtilityToolbarAction.THEME_TOGGLE)
                add(UtilityToolbarAction.LOGOUT)
            }
            UserRole.OWNER_VIEW -> listOf(
                // Owner receives strictly view-only authorized actions (Search, Alerts, Chat monitor, Version info, Theme, Logout)
                UtilityToolbarAction.SEARCH,
                UtilityToolbarAction.NOTIFICATIONS,
                UtilityToolbarAction.TEAM_CHAT,
                UtilityToolbarAction.APP_UPDATE,
                UtilityToolbarAction.THEME_TOGGLE,
                UtilityToolbarAction.LOGOUT
            )
            UserRole.GUEST -> listOf(UtilityToolbarAction.THEME_TOGGLE, UtilityToolbarAction.LOGOUT)
        }
    }

    fun isActionAuthorized(
        role: UserRole,
        action: UtilityToolbarAction,
        supervisorPermissions: Set<SupervisorPermission> = SupervisorPermission.DEFAULT_PERMISSIONS,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): Boolean = action in allowedActionsFor(role, supervisorPermissions, staffPermissions)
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
