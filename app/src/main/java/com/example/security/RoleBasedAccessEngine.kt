package com.example.security

import com.example.data.local.UserAccountEntity
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.SupervisorPermission
import com.example.data.model.TransactionType
import com.example.data.model.UserRole

/**
 * Centralized Role-Based Access Control (RBAC) engine for C&A GAS.
 *
 * Enforced on BOTH frontend navigation/components AND backend repository/ViewModel mutations.
 * Never relies solely on hiding UI buttons.
 */
enum class AppModule(val label: String) {
    DASHBOARD("Dashboard"),
    INVENTORY("Inventory"),
    STORE_STOCK("Store Stock"),
    PURCHASE_ENTRY("Purchase Entry"),
    VEHICLE_OPERATIONS("Vehicle Operations"),
    QUICK_CYLINDER_ENTRIES("Quick Cylinder Entries"),
    FULL_RETURN_TO_STORE("Full Return to Store"),
    CUSTOMER_EXCHANGE("Customer Exchange"),
    LPG_EXCHANGE("LPG Exchange"),
    INDUSTRIAL_GAS_EXCHANGE("Industrial Gas Exchange"),
    EXCHANGE_HISTORY("Exchange History"),
    REPORTS("Reports"),
    SECURITY_ACTIVITY("Security & Login Activity"),
    ADMIN_SETTINGS("Admin Settings"),
    ADMIN_PIN_MANAGEMENT("Admin PIN Management"),
    USER_MANAGEMENT("User Management"),
    ROLE_MANAGEMENT("Role Management"),
    SECURITY_CONFIGURATION("Security Configuration"),
    BUSINESS_CONFIGURATION("Business Configuration"),
    ADMIN_APPROVALS("Admin Approvals"),
    DAILY_MANUAL_SALES_ENTRY("Daily Manual Sales Entry")
}

enum class AppAction {
    VIEW,
    CREATE,
    EDIT,
    DELETE,
    APPROVE,
    CONFIGURE
}

sealed class AccessDecision {
    data object Allowed : AccessDecision()
    data class Denied(
        val reason: String,
        val auditEventType: String = "UNAUTHORIZED_ACCESS_ATTEMPT"
    ) : AccessDecision()

    val isAllowed: Boolean get() = this is Allowed
}

object RoleBasedAccessEngine {

    private val adminOnlyModules: Set<AppModule> = setOf(
        AppModule.ADMIN_SETTINGS,
        AppModule.ADMIN_PIN_MANAGEMENT,
        AppModule.USER_MANAGEMENT,
        AppModule.ROLE_MANAGEMENT,
        AppModule.SECURITY_CONFIGURATION,
        AppModule.BUSINESS_CONFIGURATION,
        AppModule.ADMIN_APPROVALS
    )

    private val ownerViewAllowedModules: Set<AppModule> = setOf(
        AppModule.DASHBOARD,
        AppModule.INVENTORY,
        AppModule.STORE_STOCK,
        AppModule.PURCHASE_ENTRY,
        AppModule.VEHICLE_OPERATIONS,
        AppModule.EXCHANGE_HISTORY,
        AppModule.REPORTS,
        AppModule.SECURITY_ACTIVITY,
        AppModule.DAILY_MANUAL_SALES_ENTRY
    )

    /**
     * Centralized permission evaluation verifying:
     * 1. Active user identity (non-null, active, non-Guest)
     * 2. Assigned role (ADMIN, OWNER_VIEW, SUPERVISOR, STAFF)
     * 3. Module permission
     * 4. Action permission (VIEW vs mutating CREATE/EDIT/DELETE/APPROVE/CONFIGURE)
     * 5. Admin-assigned Staff / Supervisor granular permissions
     */
    fun authorize(
        actor: UserAccountEntity?,
        module: AppModule,
        action: AppAction,
        staffPermissions: Set<StaffFeaturePermission> = emptySet(),
        supervisorPermissions: Set<SupervisorPermission> = emptySet()
    ): AccessDecision {
        if (actor == null) {
            return AccessDecision.Denied(
                reason = "Authentication required to access ${module.label}."
            )
        }
        if (!actor.isActive) {
            return AccessDecision.Denied(
                reason = "Account '${actor.displayName}' is deactivated and cannot access ${module.label}."
            )
        }
        if (actor.role == UserRole.GUEST) {
            return AccessDecision.Denied(
                reason = "Guest Demo cannot access live ${module.label}."
            )
        }

        return when (actor.role) {
            UserRole.ADMIN -> AccessDecision.Allowed

            UserRole.OWNER_VIEW -> {
                if (action != AppAction.VIEW) {
                    AccessDecision.Denied(
                        reason = "Owner access is strictly read-only and cannot ${action.name.lowercase()} in ${module.label}."
                    )
                } else if (module in adminOnlyModules) {
                    AccessDecision.Denied(
                        reason = "Owner access cannot open ${module.label}. Only Admin can manage settings, PINs, users, and permissions."
                    )
                } else if (module in ownerViewAllowedModules) {
                    AccessDecision.Allowed
                } else {
                    AccessDecision.Denied(
                        reason = "Owner access is limited to assigned monitoring modules."
                    )
                }
            }

            UserRole.SUPERVISOR -> {
                if (module in adminOnlyModules) {
                    AccessDecision.Denied(
                        reason = "Supervisor cannot access Admin-only module '${module.label}'."
                    )
                } else if (action != AppAction.VIEW) {
                    AccessDecision.Denied(
                        reason = "Supervisor role cannot perform '${action.name}' in ${module.label} without explicit Admin authorization."
                    )
                } else {
                    val allowed = when (module) {
                        AppModule.DASHBOARD -> true
                        AppModule.INVENTORY, AppModule.STORE_STOCK ->
                            SupervisorPermission.VIEW_INVENTORY_AND_STORE in supervisorPermissions
                        AppModule.VEHICLE_OPERATIONS ->
                            SupervisorPermission.VIEW_VEHICLES_AND_FLEET in supervisorPermissions
                        AppModule.REPORTS ->
                            SupervisorPermission.VIEW_REPORTS in supervisorPermissions
                        AppModule.EXCHANGE_HISTORY ->
                            SupervisorPermission.VIEW_SMART_EXCHANGE in supervisorPermissions
                        AppModule.DAILY_MANUAL_SALES_ENTRY -> true
                        else -> false
                    }
                    if (allowed) AccessDecision.Allowed
                    else AccessDecision.Denied(
                        reason = "Supervisor '${actor.displayName}' is not authorized for ${module.label}."
                    )
                }
            }

            UserRole.STAFF -> {
                if (module in adminOnlyModules || module == AppModule.SECURITY_ACTIVITY) {
                    return AccessDecision.Denied(
                        reason = "Access Denied: Staff cannot access Admin-only module '${module.label}'."
                    )
                }
                if (action == AppAction.DELETE || action == AppAction.APPROVE || action == AppAction.CONFIGURE) {
                    return AccessDecision.Denied(
                        reason = "Access Denied: Staff cannot perform '${action.name.lowercase()}' in ${module.label}."
                    )
                }

                val granted = when (module) {
                    AppModule.DASHBOARD -> action == AppAction.VIEW
                    AppModule.INVENTORY ->
                        action == AppAction.VIEW && StaffFeaturePermission.MY_VEHICLE_STOCK in staffPermissions
                    AppModule.STORE_STOCK -> false
                    AppModule.PURCHASE_ENTRY ->
                        StaffFeaturePermission.PURCHASE_ENTRY in staffPermissions
                    AppModule.VEHICLE_OPERATIONS ->
                        StaffFeaturePermission.MY_VEHICLE_STOCK in staffPermissions ||
                            StaffFeaturePermission.FULL_OUT in staffPermissions ||
                            StaffFeaturePermission.EMPTY_IN in staffPermissions ||
                            StaffFeaturePermission.DELIVERY_ENTRIES in staffPermissions ||
                            StaffFeaturePermission.FULL_RETURN_TO_STORE in staffPermissions ||
                            StaffFeaturePermission.CUSTOMER_EXCHANGE in staffPermissions ||
                            StaffFeaturePermission.LPG_EXCHANGE in staffPermissions ||
                            StaffFeaturePermission.INDUSTRIAL_DELIVERY in staffPermissions
                    AppModule.QUICK_CYLINDER_ENTRIES ->
                        StaffFeaturePermission.FULL_OUT in staffPermissions ||
                            StaffFeaturePermission.EMPTY_IN in staffPermissions ||
                            StaffFeaturePermission.DELIVERY_ENTRIES in staffPermissions
                    AppModule.FULL_RETURN_TO_STORE ->
                        StaffFeaturePermission.FULL_RETURN_TO_STORE in staffPermissions
                    AppModule.CUSTOMER_EXCHANGE ->
                        StaffFeaturePermission.CUSTOMER_EXCHANGE in staffPermissions
                    AppModule.LPG_EXCHANGE ->
                        StaffFeaturePermission.LPG_EXCHANGE in staffPermissions
                    AppModule.INDUSTRIAL_GAS_EXCHANGE ->
                        StaffFeaturePermission.INDUSTRIAL_DELIVERY in staffPermissions ||
                            StaffFeaturePermission.LPG_EXCHANGE in staffPermissions
                    AppModule.EXCHANGE_HISTORY ->
                        action == AppAction.VIEW && (
                            StaffFeaturePermission.EXCHANGE_HISTORY in staffPermissions ||
                                StaffFeaturePermission.MY_ACTIVITY_HISTORY in staffPermissions
                            )
                    AppModule.REPORTS ->
                        action == AppAction.VIEW && StaffFeaturePermission.MY_DAILY_REPORT in staffPermissions
                    else -> false
                }
                if (granted) AccessDecision.Allowed
                else AccessDecision.Denied(
                    reason = "Access Denied: '${module.label}' is not enabled for Staff '${actor.displayName}'. Ask Admin to grant permission."
                )
            }
        }
    }

    /**
     * Maps a stock transaction type to its required RBAC module & checks permission.
     */
    fun authorizeTransaction(
        actor: UserAccountEntity?,
        type: TransactionType,
        vehicleId: Long?,
        assignedVehicleId: Long?,
        staffPermissions: Set<StaffFeaturePermission> = emptySet()
    ): AccessDecision {
        if (actor == null || !actor.isActive) {
            return AccessDecision.Denied("Authentication required to record transactions.")
        }
        if (actor.role == UserRole.ADMIN) return AccessDecision.Allowed
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return AccessDecision.Denied("Owner / Read-Only accounts cannot record or modify stock transactions.")
        }

        // Staff transaction checks
        if (type == TransactionType.STORE_PURCHASE_FULL || type == TransactionType.STORE_PURCHASE_EMPTY) {
            return authorize(actor, AppModule.PURCHASE_ENTRY, AppAction.CREATE, staffPermissions)
        }
        if (type.isStoreLevel || vehicleId == null) {
            return AccessDecision.Denied("Access Denied: Staff cannot modify Main Store stock (${type.label}).")
        }
        if (assignedVehicleId != null && vehicleId != assignedVehicleId) {
            return AccessDecision.Denied("Access Denied: Staff can only record transactions on their assigned vehicle.")
        }

        val requiredModule = when (type) {
            TransactionType.VEHICLE_FULL_RETURN_TO_STORE -> AppModule.FULL_RETURN_TO_STORE
            TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_IN,
            TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_OUT,
            TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN,
            TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_OUT -> AppModule.CUSTOMER_EXCHANGE
            TransactionType.VEHICLE_FULL_RECEIVED,
            TransactionType.VEHICLE_CUSTOMER_SALE,
            TransactionType.VEHICLE_NEW_CUSTOMER_SALE,
            TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE,
            TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
            TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,
            TransactionType.VEHICLE_TRANSFER_FULL_OUT,
            TransactionType.VEHICLE_TRANSFER_FULL_IN,
            TransactionType.VEHICLE_TRANSFER_EMPTY_OUT,
            TransactionType.VEHICLE_TRANSFER_EMPTY_IN,
            TransactionType.CUSTOMER_EMPTY_PENDING_ADD -> AppModule.QUICK_CYLINDER_ENTRIES
            else -> AppModule.VEHICLE_OPERATIONS
        }
        return authorize(actor, requiredModule, AppAction.CREATE, staffPermissions)
    }

    /**
     * Direct-route guard for Admin-only screens (Admin Settings, Admin PIN Setup, Security Config, etc.).
     */
    fun authorizeRoute(
        actor: UserAccountEntity?,
        routeName: String,
        staffPermissions: Set<StaffFeaturePermission> = emptySet(),
        supervisorPermissions: Set<SupervisorPermission> = emptySet()
    ): AccessDecision {
        val normalized = routeName.trim().uppercase()
        val module = when (normalized) {
            "ADMIN_SETTINGS", "SETTINGS", "BUSINESS_CONFIGURATION" -> AppModule.ADMIN_SETTINGS
            "ADMIN_PIN_SETUP", "ADMIN_PIN_MANAGEMENT" -> AppModule.ADMIN_PIN_MANAGEMENT
            "USER_MANAGEMENT", "ROLE_MANAGEMENT" -> AppModule.USER_MANAGEMENT
            "SECURITY_CONFIGURATION" -> AppModule.SECURITY_CONFIGURATION
            "SECURITY_CENTER", "SECURITY_ACTIVITY" -> {
                if (actor?.role == UserRole.OWNER_VIEW) AppModule.SECURITY_ACTIVITY
                else AppModule.SECURITY_CONFIGURATION
            }
            "ADMIN_APPROVALS" -> AppModule.ADMIN_APPROVALS
            "REPORTS", "REPORTS_SCREEN" -> AppModule.REPORTS
            "EXCHANGE_HISTORY" -> AppModule.EXCHANGE_HISTORY
            "DAILY_MANUAL_SALES_ENTRY" -> AppModule.DAILY_MANUAL_SALES_ENTRY
            else -> AppModule.DASHBOARD
        }
        val action = if (module in adminOnlyModules) AppAction.CONFIGURE else AppAction.VIEW
        return authorize(actor, module, action, staffPermissions, supervisorPermissions)
    }
}
