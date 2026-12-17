package com.example.data.repository

import androidx.room.withTransaction
import com.example.auth.AdminCredentialCrypto
import com.example.auth.UaePhoneValidator
import com.example.data.local.AppNotificationEntity
import com.example.data.local.AuthorizedMobileEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.DifferentGasReturnEntity
import com.example.data.local.ManualStockAuditLogEntity
import com.example.data.local.ManualStockPermissionEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.PendingStoreTransferEntity
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.RegisteredDeviceEntity
import com.example.data.local.ReportFolderEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.AuthSession
import com.example.data.model.AutomatedStockSummary
import com.example.data.model.BatchProductEntry
import com.example.data.model.CompanyStockRow
import com.example.data.model.CustomerChangeMode
import com.example.data.model.CustomerExchangeItem
import com.example.data.model.CustomerPendingRow
import com.example.data.model.CustomerReturnHistoryGroup
import com.example.data.model.DashboardSummary
import com.example.data.model.DifferentGasLineItem
import com.example.data.model.GasNamingSanitizer
import com.example.data.model.MonthlyDailySaleRow
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.ProductSalesRow
import com.example.data.model.ProductUnitType
import com.example.data.model.ReportType
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StaffReturnHistoryGroup
import com.example.data.model.StaffSalesRow
import com.example.data.model.StockCalculator
import com.example.data.model.StoreStockRow
import com.example.data.model.TransactionDisplayItem
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.model.VehicleOverview
import com.example.data.model.VehicleStockRow
import com.example.data.remote.CloudSyncRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InventoryRepository(
    private val db: ConcordDatabase,
    private val cloudSync: CloudSyncRepository? = null
) {

    private val userDao = db.userDao()
    private val vehicleDao = db.vehicleDao()
    private val productCategoryDao = db.productCategoryDao()
    private val productDao = db.productDao()
    private val openingDao = db.openingStockDao()
    private val txDao = db.transactionDao()
    private val attendanceDao = db.staffAttendanceDao()
    private val pendingStoreTransferDao = db.pendingStoreTransferDao()
    private val notificationDao = db.appNotificationDao()
    private val chatMessageDao = db.chatMessageDao()
    private val differentGasReturnDao = db.differentGasReturnDao()
    private val authorizedMobileDao = db.authorizedMobileDao()
    private val registeredDeviceDao = db.registeredDeviceDao()
    private val securityAuditLogDao = db.securityAuditLogDao()
    private val supplierDao = db.supplierDao()
    private val reportFolderDao = db.reportFolderDao()
    private val manualStockDao = db.manualStockControlDao()
    private val adminManualSalesDao = db.adminManualSalesDao()
    private val manualOperationsDao = db.manualOperationsDao()

    val activeLedgerModeFlow: Flow<String> = adminManualSalesDao.observeOperatingMode().map { cfg ->
        StockCalculator.normalizeLedgerMode(cfg?.operatingMode)
    }

    suspend fun currentLedgerModeOnce(): String =
        StockCalculator.normalizeLedgerMode(adminManualSalesDao.getOperatingModeOnce()?.operatingMode)

    val bonusEmergencyCoordinator: BonusEmergencyCoordinator by lazy {
        BonusEmergencyCoordinator(db)
    }

    val qrMasterCoordinator: QrMasterWorkflowCoordinator by lazy {
        QrMasterWorkflowCoordinator(db, this, bonusEmergencyCoordinator)
    }

    val qrSmartCoordinator: QrSmartWorkflowCoordinator by lazy {
        QrSmartWorkflowCoordinator(db, this, qrMasterCoordinator)
    }

    val smartExchangeCoordinator: SmartExchangeCoordinator by lazy {
        SmartExchangeCoordinator(db)
    }

    val smartExchangeSystemCoordinator: SmartExchangeSystemCoordinator by lazy {
        SmartExchangeSystemCoordinator(db)
    }

    val smartQrScanMasterCoordinator: SmartQrScanMasterCoordinator by lazy {
        SmartQrScanMasterCoordinator(db)
    }

    val customerMasterCoordinator: CustomerMasterCoordinator by lazy {
        CustomerMasterCoordinator(db)
    }

    val sivanPurchaseCoordinator: SivanPurchaseCoordinator by lazy {
        SivanPurchaseCoordinator(db)
    }

    val biSecurityCoordinator: BusinessIntelligenceSecurityCoordinator by lazy {
        BusinessIntelligenceSecurityCoordinator(db)
    }

    val adminManualSalesCoordinator: AdminManualSalesCoordinator by lazy {
        AdminManualSalesCoordinator(db)
    }

    val adminDailyManualSalesCoordinator: AdminDailyManualSalesCoordinator by lazy {
        AdminDailyManualSalesCoordinator(db, cloudSync)
    }

    val manualPurchaseCoordinator: ManualPurchaseAndTripCoordinator by lazy {
        ManualPurchaseAndTripCoordinator(db)
    }

    val manualClosingCoordinator: ManualClosingAndExceptionsCoordinator by lazy {
        ManualClosingAndExceptionsCoordinator(db)
    }

    val testingDataResetCoordinator: TestingDataResetCoordinator by lazy {
        TestingDataResetCoordinator(db)
    }

    val manualPurchasesFlow: Flow<List<com.example.data.local.ManualPurchaseEntity>>
        get() = manualPurchaseCoordinator.purchasesFlow

    val manualOpeningSnapshotsFlow: Flow<List<com.example.data.local.ManualOpeningStockSnapshotEntity>>
        get() = manualPurchaseCoordinator.openingSnapshotsFlow

    val manualTripsFlow: Flow<List<com.example.data.local.ManualTripEntity>>
        get() = manualPurchaseCoordinator.tripsFlow

    val manualTripItemsFlow: Flow<List<com.example.data.local.ManualTripItemEntity>>
        get() = manualPurchaseCoordinator.tripItemsFlow

    val manualCustomerPendingsFlow: Flow<List<com.example.data.local.ManualCustomerPendingEntity>>
        get() = manualClosingCoordinator.pendingsFlow

    val manualPendingClearancesFlow: Flow<List<com.example.data.local.ManualPendingClearanceEntity>>
        get() = manualClosingCoordinator.clearancesFlow

    val manualVehicleTransfersFlow: Flow<List<com.example.data.local.ManualVehicleTransferEntity>>
        get() = manualClosingCoordinator.vehicleTransfersFlow

    val manualCustomerExchangesFlow: Flow<List<com.example.data.local.ManualCustomerExchangeEntity>>
        get() = manualClosingCoordinator.customerExchangesFlow

    val manualComplaintsFlow: Flow<List<com.example.data.local.ManualComplaintReplacementEntity>>
        get() = manualClosingCoordinator.complaintsFlow

    val manualQuarantineStockFlow: Flow<List<com.example.data.local.ManualQuarantineStockEntity>>
        get() = manualClosingCoordinator.quarantineStockFlow

    val manualFinalClosingsFlow: Flow<List<com.example.data.local.ManualFinalClosingEntity>>
        get() = manualClosingCoordinator.finalClosingsFlow

    val manualVehicleComplaintStockFlow: Flow<List<com.example.data.local.ManualVehicleComplaintStockEntity>>
        get() = manualClosingCoordinator.vehicleComplaintStockFlow

    val manualAllowedExchangeCombosFlow: Flow<List<com.example.data.local.ManualAllowedExchangeComboEntity>>
        get() = manualClosingCoordinator.allowedExchangeCombosFlow

    val manualOldEmptyCollectionsFlow: Flow<List<com.example.data.local.ManualOldEmptyCollectionEntity>>
        get() = manualClosingCoordinator.oldEmptyCollectionsFlow

    val resetSnapshotBackupsFlow: Flow<List<com.example.data.local.ResetSnapshotBackupEntity>>
        get() = testingDataResetCoordinator.resetBackupsFlow

    val biAnalyticsEngine: BusinessIntelligenceAnalyticsEngine by lazy {
        BusinessIntelligenceAnalyticsEngine(db)
    }

    val qrSmartDashboardReportBuilder: QrSmartDashboardReportBuilder by lazy {
        QrSmartDashboardReportBuilder(db, qrSmartCoordinator)
    }

    val nextUpdateCoordinator: NextUpdateCoordinator by lazy {
        NextUpdateCoordinator(db)
    }

    val smartFleetCoordinator: SmartFleetCoordinator by lazy {
        SmartFleetCoordinator(db)
    }

    val enterprise4Coordinator: Enterprise4Coordinator by lazy {
        Enterprise4Coordinator(db)
    }

    val staffQrBatchCoordinator: StaffQrBatchCoordinator by lazy {
        StaffQrBatchCoordinator(db) { staffId -> getStaffPermissionsForUser(staffId) }
    }

    val staffQrBatchesFlow: Flow<List<com.example.data.local.StaffQrBatchEntryEntity>> =
        staffQrBatchCoordinator.observeAllBatches()

    val vehicleQrTransferCoordinator: VehicleQrTransferCoordinator by lazy {
        VehicleQrTransferCoordinator(db) { staffId -> getStaffPermissionsForUser(staffId) }
    }

    val vehicleQrTransfersFlow: Flow<List<com.example.data.local.VehicleQrTransferEntity>> =
        vehicleQrTransferCoordinator.observeAllTransfers()

    val adminStoreOpsCoordinator: AdminStoreOperationsCoordinator by lazy {
        AdminStoreOperationsCoordinator(db)
    }

    val adminStoreOpBatchesFlow: Flow<List<com.example.data.local.AdminStoreOpBatchEntity>> =
        adminStoreOpsCoordinator.observeAllBatches()

    val vehicleEmptyReturnCoordinator: VehicleEmptyReturnCoordinator by lazy {
        VehicleEmptyReturnCoordinator(db)
    }

    val qrSupplyChainCoordinator: QrSupplyChainCoordinator by lazy {
        QrSupplyChainCoordinator(db)
    }

    val antiTheftCoordinator: AntiTheftSecurityCoordinator by lazy {
        AntiTheftSecurityCoordinator(db)
    }

    val antiTheftAlertsFlow: Flow<List<com.example.data.local.AntiTheftSecurityAlertEntity>> =
        antiTheftCoordinator.observeSecurityAlerts()

    val vehicleClosingVerificationsFlow: Flow<List<com.example.data.local.VehicleClosingVerificationEntity>> =
        antiTheftCoordinator.observeClosingVerifications()

    val permanentCylinderAuditLogsFlow: Flow<List<com.example.data.local.PermanentCylinderAuditEntity>> =
        antiTheftCoordinator.observePermanentAuditLogs()

    val offlineQrScanQueueFlow: Flow<List<com.example.data.local.OfflineQrScanQueueEntity>> =
        antiTheftCoordinator.observeOfflineQueue()

    val vehicleTransferHandshakesFlow: Flow<List<com.example.data.local.VehicleTransferHandshakeEntity>> =
        antiTheftCoordinator.observeTransferHandshakes()

    val purchaseQrBatchesFlow: Flow<List<com.example.data.local.PurchaseQrBatchEntity>> =
        qrSupplyChainCoordinator.observePurchaseQrBatches()

    val supplierEmptyReturnBatchesFlow: Flow<List<com.example.data.local.SupplierEmptyReturnBatchEntity>> =
        qrSupplyChainCoordinator.observeSupplierReturnBatches()

    val supplierEmptyReturnItemsFlow: Flow<List<com.example.data.local.SupplierEmptyReturnItemEntity>> =
        qrSupplyChainCoordinator.observeAllSupplierReturnItems()

    val vehicleEmptyReturnBatchesFlow: Flow<List<com.example.data.local.VehicleEmptyReturnBatchEntity>> =
        vehicleEmptyReturnCoordinator.observeAllBatches()

    val vehicleEmptyReturnItemsFlow: Flow<List<com.example.data.local.VehicleEmptyReturnItemEntity>> =
        vehicleEmptyReturnCoordinator.observeAllItems()

    val customerEmptyPendingFlow: Flow<List<CustomerEmptyPendingRecordEntity>> =
        db.qrSmartDao().observeAllCustomerEmptyPending()

    val usersFlow: Flow<List<UserAccountEntity>> = userDao.observeAllUsers()
    val vehiclesFlow: Flow<List<VehicleEntity>> = vehicleDao.observeActiveVehicles()
    val categoriesFlow: Flow<List<ProductCategoryEntity>> = productCategoryDao.observeAll()
    val activeCategoriesFlow: Flow<List<ProductCategoryEntity>> = productCategoryDao.observeActive()
    val activeProductsFlow: Flow<List<ProductEntity>> = productDao.observeActiveProducts()
    val allProductsFlow: Flow<List<ProductEntity>> = productDao.observeAllProducts()
    val openingsFlow: Flow<List<OpeningStockEntity>> = openingDao.observeAllOpenings()
    val transactionsFlow: Flow<List<StockTransactionEntity>> = txDao.observeAllTransactions()
    val activeModeTransactionsFlow: Flow<List<StockTransactionEntity>> =
        combine(transactionsFlow, activeLedgerModeFlow) { txs, activeMode ->
            StockCalculator.transactionsForMode(txs, activeMode)
        }.flowOn(Dispatchers.Default)
    val allAttendanceFlow: Flow<List<StaffAttendanceEntity>> = attendanceDao.observeAllAttendance()
    val allPendingStoreTransfersFlow: Flow<List<PendingStoreTransferEntity>> = pendingStoreTransferDao.observeAll()
    val allNotificationsFlow: Flow<List<AppNotificationEntity>> = notificationDao.observeAll()
    val allChatMessagesFlow: Flow<List<ChatMessageEntity>> = chatMessageDao.observeAll()
    val differentGasReturnsFlow: Flow<List<DifferentGasReturnEntity>> = differentGasReturnDao.observeAll()
    val authorizedMobilesFlow: Flow<List<AuthorizedMobileEntity>> = authorizedMobileDao.observeAll()
    val registeredDevicesFlow: Flow<List<RegisteredDeviceEntity>> = registeredDeviceDao.observeAll()
    val securityAuditLogsFlow: Flow<List<SecurityAuditLogEntity>> = securityAuditLogDao.observeRecent()
    val suppliersFlow: Flow<List<SupplierEntity>> = supplierDao.observeAllSuppliers()
    val activeSuppliersFlow: Flow<List<SupplierEntity>> = supplierDao.observeActiveSuppliers()
    val reportFoldersFlow: Flow<List<ReportFolderEntity>> = reportFolderDao.observeAllFolders()
    val manualStockPermissionsFlow: Flow<List<ManualStockPermissionEntity>> = manualStockDao.observeAllPermissions()
    val manualStockAuditLogsFlow: Flow<List<ManualStockAuditLogEntity>> = manualStockDao.observeRecentAuditLogs()

    val customerReturnHistoryFlow: Flow<List<CustomerReturnHistoryGroup>> = differentGasReturnsFlow.map { records ->
        records
            .groupBy { it.customerName.trim().lowercase(Locale.US) }
            .values
            .map { group ->
                val sorted = group.sortedByDescending { it.timestamp }
                val latest = sorted.first()
                CustomerReturnHistoryGroup(
                    customerName = latest.customerName,
                    customerPhone = sorted.firstOrNull { it.customerPhone.isNotBlank() }?.customerPhone.orEmpty(),
                    totalTransactions = sorted.size,
                    totalDeliveredFull = sorted.sumOf { it.totalDeliveredQty },
                    totalReturnedEmpty = sorted.sumOf { it.totalReturnedQty },
                    lastTimestampMs = latest.timestamp,
                    records = sorted
                )
            }
            .sortedByDescending { it.lastTimestampMs }
    }.flowOn(Dispatchers.Default)

    val staffReturnHistoryFlow: Flow<List<StaffReturnHistoryGroup>> = differentGasReturnsFlow.map { records ->
        records
            .groupBy { it.staffId }
            .values
            .map { group ->
                val sorted = group.sortedByDescending { it.timestamp }
                val latest = sorted.first()
                StaffReturnHistoryGroup(
                    staffId = latest.staffId,
                    staffName = latest.staffName,
                    vehicleName = sorted.firstOrNull { !it.vehicleName.isNullOrBlank() }?.vehicleName,
                    totalTransactions = sorted.size,
                    totalDeliveredFull = sorted.sumOf { it.totalDeliveredQty },
                    totalReturnedEmpty = sorted.sumOf { it.totalReturnedQty },
                    lastTimestampMs = latest.timestamp,
                    records = sorted
                )
            }
            .sortedByDescending { it.lastTimestampMs }
    }.flowOn(Dispatchers.Default)

    val recentPurchaseCompaniesFlow: Flow<List<String>> = combine(
        suppliersFlow,
        transactionsFlow
    ) { suppliers, txs ->
        val seen = LinkedHashSet<String>()
        val dedupLower = HashSet<String>()
        for (tx in txs) {
            val company = tx.purchaseCompanyName.trim()
            if (company.isNotEmpty() && dedupLower.add(company.lowercase(Locale.US))) {
                seen.add(company)
            }
        }
        for (sup in suppliers.filter { it.isActive }) {
            val company = sup.companyName.trim()
            if (company.isNotEmpty() && dedupLower.add(company.lowercase(Locale.US))) {
                seen.add(company)
            }
        }
        seen.toList()
    }.flowOn(Dispatchers.Default)

    val recentCustomerNamesFlow: Flow<List<String>> = transactionsFlow.map { txs ->
        val seen = LinkedHashSet<String>()
        val dedupLower = HashSet<String>()
        for (tx in txs) {
            val customer = tx.customerName.trim()
            if (customer.isNotEmpty() && dedupLower.add(customer.lowercase(Locale.US))) {
                seen.add(customer)
                if (seen.size >= 16) break
            }
        }
        seen.toList()
    }.flowOn(Dispatchers.Default)

    suspend fun initializeDatabase() {
        db.ensureSeeded()
    }

    suspend fun getUserById(userId: Long): UserAccountEntity? =
        userDao.getUserById(userId)

    fun verifyUserPin(user: UserAccountEntity, inputPin: String): Boolean {
        val clean = inputPin.trim()
        if (clean.isEmpty()) return false
        if (user.pinHash.isNotBlank()) {
            return AdminCredentialCrypto.verifyPassword(clean, user.pinHash)
        }
        return user.pin.isNotBlank() && user.pin == clean
    }

    fun isGuestBlocked(role: UserRole): Boolean = role == UserRole.GUEST

    suspend fun authenticate(
        userId: Long,
        pin: String,
        expectedRole: UserRole? = null
    ): AuthSession? {
        if (expectedRole == UserRole.GUEST) return null
        val user = userDao.getUserById(userId) ?: return null
        if (user.role == UserRole.GUEST) return null
        if (!user.isActive) return null
        if (expectedRole != null && user.role != expectedRole) return null
        // Run single salted PBKDF2 verification on Default dispatcher (eliminates 10x N-user main-thread freeze).
        // PIN uniqueness across accounts is strictly enforced on creation/update in updateUserPin().
        val pinValid = kotlinx.coroutines.withContext(Dispatchers.Default) {
            verifyUserPin(user, pin)
        }
        if (!pinValid) return null
        val vehicle = if (user.role == UserRole.STAFF) {
            vehicleDao.getVehicleByStaffUserId(user.id)
        } else {
            null
        }
        return AuthSession(user = user, assignedVehicle = vehicle)
    }

    suspend fun getSessionForUserId(userId: Long): AuthSession? {
        val user = userDao.getUserById(userId) ?: return null
        if (!user.isActive || user.role == UserRole.GUEST) return null
        val vehicle = if (user.role == UserRole.STAFF) {
            vehicleDao.getVehicleByStaffUserId(user.id)
        } else {
            null
        }
        return AuthSession(user = user, assignedVehicle = vehicle)
    }

    suspend fun updateUserPin(targetUserId: Long, newPin: String, actorName: String = "Admin"): OperationResult {
        if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
            return OperationResult.ValidationError("PIN must be exactly 4 digits.")
        }
        val allUsers = userDao.getAllUsersOnce()
        val targetUser = allUsers.firstOrNull { it.id == targetUserId }
            ?: return OperationResult.ValidationError("Account not found.")
        val localCollision = allUsers.firstOrNull { it.id != targetUserId && verifyUserPin(it, newPin) }
        if (localCollision != null) {
            return OperationResult.ValidationError(
                "This PIN is already assigned to ${localCollision.displayName} (${localCollision.role.name}). Each Admin and Staff must have a unique PIN."
            )
        }
        val cloudCollision = cloudSync?.findCloudPinCollisionDisplayName(targetUser.username, newPin)
        if (cloudCollision != null) {
            return OperationResult.ValidationError(
                "This PIN is already registered in cloud for $cloudCollision. Choose a unique PIN."
            )
        }
        val saltedHash = AdminCredentialCrypto.hashPassword(newPin)
        userDao.updatePinHash(targetUserId, saltedHash)
        userDao.getUserById(targetUserId)?.let { updatedUser ->
            cloudSync?.pushStaffAccount(updatedUser)
        }
        logSecurityEvent(
            eventType = "PIN_UPDATED",
            role = UserRole.ADMIN.name,
            actorName = actorName,
            details = "Individual PIN securely updated (salted PBKDF2 hash) for ${targetUser.displayName}.",
            isAlert = false
        )
        return OperationResult.Success("Individual PIN updated securely for ${targetUser.displayName}.")
    }

    suspend fun setUserActiveStatus(
        targetUserId: Long,
        isActive: Boolean,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can change account status.")
        }
        val target = userDao.getUserById(targetUserId)
            ?: return OperationResult.ValidationError("Account not found.")
        if (target.role == UserRole.ADMIN || target.role == UserRole.OWNER_VIEW) {
            return OperationResult.ValidationError("Protected Admin/Owner accounts cannot be deactivated here.")
        }
        userDao.updateIsActive(targetUserId, isActive)
        if (!isActive) {
            // Immediately revoke active device sessions for deactivated Staff without deleting any historical records
            val devices = registeredDeviceDao.getAllOnce().filter { it.userId == targetUserId && !it.isRevoked }
            for (device in devices) {
                registeredDeviceDao.revokeDevice(device.deviceId)
            }
        }
        userDao.getUserById(targetUserId)?.let { updated ->
            cloudSync?.pushStaffAccount(updated)
        }
        logSecurityEvent(
            eventType = if (isActive) "ACCOUNT_ACTIVATED" else "ACCOUNT_DEACTIVATED",
            role = actor.role.name,
            actorName = actor.displayName,
            details = "${target.displayName} account set to active=$isActive${if (!isActive) " (sessions revoked; history preserved)" else ""}",
            isAlert = !isActive
        )
        return OperationResult.Success("${target.displayName} is now ${if (isActive) "Active" else "Inactive"}.")
    }

    suspend fun updateStaffName(
        targetUserId: Long,
        newDisplayName: String,
        newVehicleName: String? = null
    ): OperationResult {
        val cleanName = newDisplayName.trim().take(100)
        if (cleanName.isEmpty()) {
            return OperationResult.ValidationError("Staff name cannot be empty.")
        }

        var updatedUser: UserAccountEntity? = null
        var updatedVehicle: VehicleEntity? = null

        val result = db.withTransaction {
            val user = userDao.getUserById(targetUserId)
                ?: return@withTransaction OperationResult.ValidationError("Staff account not found.")

            val linkedVehicle = if (user.role == UserRole.STAFF) {
                vehicleDao.getVehicleByStaffUserId(user.id)
            } else {
                null
            }

            if (linkedVehicle != null && newVehicleName != null) {
                val cleanVehicle = newVehicleName.trim().take(64)
                if (cleanVehicle.isEmpty()) {
                    return@withTransaction OperationResult.ValidationError("Vehicle name cannot be empty.")
                }
                val otherVehicles = vehicleDao.getAllVehiclesOnce().filter { it.id != linkedVehicle.id }
                if (otherVehicles.any { it.name.equals(cleanVehicle, ignoreCase = true) }) {
                    return@withTransaction OperationResult.ValidationError("Vehicle name '$cleanVehicle' is already in use.")
                }
                if (cleanVehicle != linkedVehicle.name) {
                    vehicleDao.updateName(linkedVehicle.id, cleanVehicle)
                    updatedVehicle = linkedVehicle.copy(name = cleanVehicle)
                }
            }

            userDao.updateDisplayName(user.id, cleanName)
            updatedUser = user.copy(displayName = cleanName)
            val vehNote = updatedVehicle?.let { " & vehicle '${it.name}'" } ?: ""
            OperationResult.Success("Updated name to '$cleanName'$vehNote.")
        }

        if (result is OperationResult.Success && cloudSync != null) {
            updatedUser?.let { cloudSync.pushStaffAccount(it) }
            updatedVehicle?.let { cloudSync.pushVehicle(it) }
        }
        return result
    }

    /**
     * Admin-only: creates a new Supervisor (View-Only) account with individual 4-digit PIN (PIN-only login).
     * Supervisor has the exact same strictly read-only viewing scope as Owner View and cannot perform writes.
     */
    suspend fun addSupervisorAccount(
        actor: UserAccountEntity,
        supervisorName: String,
        pin: String
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can create Supervisor accounts.")
        }
        val cleanName = supervisorName.trim().take(100)
        val cleanPin = pin.trim()
        if (cleanName.isEmpty()) {
            return OperationResult.ValidationError("Supervisor name cannot be empty.")
        }
        if (cleanPin.length != 4 || !cleanPin.all { it.isDigit() }) {
            return OperationResult.ValidationError("Supervisor PIN must be exactly 4 digits.")
        }
        val cloudPinCollision = cloudSync?.findCloudPinCollisionDisplayName(null, cleanPin)
        if (cloudPinCollision != null) {
            return OperationResult.ValidationError(
                "PIN '$cleanPin' is already registered in cloud for $cloudPinCollision. Choose a unique 4-digit PIN."
            )
        }
        var createdSupervisor: UserAccountEntity? = null
        val result = db.withTransaction {
            val existingUsers = userDao.getAllUsersOnce()
            val pinCollision = existingUsers.firstOrNull { verifyUserPin(it, cleanPin) }
            if (pinCollision != null) {
                return@withTransaction OperationResult.ValidationError(
                    "This PIN is already assigned to ${pinCollision.displayName} (${pinCollision.role.name}). Each account requires a unique PIN."
                )
            }
            val baseSlug = "sup_" + cleanName.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "supervisor" }
                .take(36)
            var candidateUsername = baseSlug
            var suffix = 2
            while (existingUsers.any { it.username.equals(candidateUsername, ignoreCase = true) }) {
                candidateUsername = "${baseSlug}_$suffix"
                suffix++
            }
            val draft = UserAccountEntity(
                username = candidateUsername,
                displayName = cleanName,
                role = UserRole.SUPERVISOR,
                pin = "",
                pinHash = AdminCredentialCrypto.hashPassword(cleanPin),
                isActive = true
            )
            val newId = userDao.insert(draft)
            createdSupervisor = draft.copy(id = newId)
            db.enterprise4Dao().upsertSupervisorPermissionConfig(
                com.example.data.local.SupervisorPermissionConfigEntity(
                    supervisorUserId = newId,
                    supervisorUsername = candidateUsername,
                    supervisorDisplayName = cleanName,
                    grantedPermissionsCsv = com.example.data.model.SupervisorPermission.DEFAULT_CSV,
                    updatedByAdminName = actor.displayName,
                    updatedAtMs = System.currentTimeMillis(),
                    syncedToCloud = false
                )
            )
            OperationResult.Success("Supervisor account '$cleanName' created with least-privilege default permissions. Configure in Settings.")
        }
        if (result is OperationResult.Success) {
            createdSupervisor?.let { cloudSync?.pushStaffAccount(it) }
            logSecurityEvent(
                eventType = "SUPERVISOR_CREATED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Created Supervisor account '$cleanName' with unique 4-digit PIN and least-privilege permissions.",
                isAlert = false
            )
        }
        return result
    }

    suspend fun recordSupervisorActionAudit(
        actor: UserAccountEntity,
        actionType: String,
        target: String,
        details: String,
        authorized: Boolean = true
    ) {
        logSecurityEvent(
            eventType = actionType,
            role = actor.role.name,
            actorName = actor.displayName,
            details = details.take(360),
            isAlert = !authorized
        )
        val now = System.currentTimeMillis()
        db.enterprise4Dao().insertAuditLog(
            com.example.data.local.EnterpriseAuditLogEntity(
                auditKey = "SUP_${now}_${java.util.UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorName = actor.displayName,
                actorRole = actor.role.name,
                actionType = actionType.take(64),
                recordType = target.take(64),
                recordId = actor.id.toString(),
                newValue = details.take(400),
                reason = if (authorized) "Authorized Supervisor action" else "Blocked unauthorized Supervisor attempt",
                timestampMs = now
            )
        )
    }

    suspend fun addStaffAndVehicle(
        staffName: String,
        vehicleName: String,
        pin: String
    ): OperationResult {
        val cleanStaff = staffName.trim().take(100)
        val cleanVehicle = vehicleName.trim().uppercase().take(64)
        val cleanPin = pin.trim()
        if (cleanStaff.isEmpty()) {
            return OperationResult.ValidationError("Staff name cannot be empty.")
        }
        if (cleanVehicle.isEmpty()) {
            return OperationResult.ValidationError("Vehicle name cannot be empty.")
        }
        if (cleanPin.length != 4 || !cleanPin.all { it.isDigit() }) {
            return OperationResult.ValidationError("PIN must be exactly 4 digits.")
        }

        val cloudPinCollision = cloudSync?.findCloudPinCollisionDisplayName(null, cleanPin)
        if (cloudPinCollision != null) {
            return OperationResult.ValidationError(
                "PIN '$cleanPin' is already registered in cloud for $cloudPinCollision. Choose a unique 4-digit PIN."
            )
        }

        var createdUser: UserAccountEntity? = null
        var createdVehicle: VehicleEntity? = null

        val result = db.withTransaction {
            val existingUsers = userDao.getAllUsersOnce()
            val pinCollision = existingUsers.firstOrNull { verifyUserPin(it, cleanPin) }
            if (pinCollision != null) {
                return@withTransaction OperationResult.ValidationError(
                    "This PIN is already assigned to ${pinCollision.displayName} (${pinCollision.role.name}). Each login requires a unique PIN."
                )
            }
            val existingVehicles = vehicleDao.getAllVehiclesOnce()
            if (existingVehicles.any { it.name.equals(cleanVehicle, ignoreCase = true) }) {
                return@withTransaction OperationResult.ValidationError("Vehicle '$cleanVehicle' already exists.")
            }

            val baseSlug = cleanStaff.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "staff" }
                .take(40)
            var candidateUsername = baseSlug
            var suffix = 2
            while (existingUsers.any { it.username.equals(candidateUsername, ignoreCase = true) }) {
                candidateUsername = "${baseSlug}_$suffix"
                suffix++
            }

            val newUserDraft = UserAccountEntity(
                username = candidateUsername,
                displayName = cleanStaff,
                role = UserRole.STAFF,
                pin = "",
                pinHash = AdminCredentialCrypto.hashPassword(cleanPin),
                isActive = true
            )
            val newUserId = userDao.insert(newUserDraft)
            val savedUser = newUserDraft.copy(id = newUserId)

            val newVehicleDraft = VehicleEntity(
                name = cleanVehicle,
                staffUserId = newUserId,
                isActive = true
            )
            val newVehicleId = vehicleDao.insert(newVehicleDraft)
            val savedVehicle = newVehicleDraft.copy(id = newVehicleId)

            createdUser = savedUser
            createdVehicle = savedVehicle
            OperationResult.Success("Added staff '$cleanStaff' with vehicle '$cleanVehicle' (secure hashed PIN set).")
        }

        if (result is OperationResult.Success && cloudSync != null) {
            createdUser?.let { cloudSync.pushStaffAccount(it) }
            createdVehicle?.let { cloudSync.pushVehicle(it) }
        }
        return result
    }

    // --- Dynamic Product Master: Category Folders (Permanent Category IDs) ---

    suspend fun createCategory(
        name: String,
        description: String = "",
        iconKey: String = "GAS_CYLINDER",
        categoryType: String = "INDUSTRIAL_REGULAR",
        isActive: Boolean = true,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can create product category folders.")
        }
        val cleanName = GasNamingSanitizer.sanitizeCompanyOrProductName(name).take(100)
        val cleanDesc = description.trim().take(240)
        val cleanIcon = iconKey.trim().uppercase(Locale.US).take(40).ifBlank { "GAS_CYLINDER" }
        val cleanType = categoryType.trim().uppercase(Locale.US).take(40).ifBlank { "CUSTOM" }
        if (cleanName.isEmpty()) {
            return OperationResult.ValidationError("Category name cannot be empty.")
        }
        val mappedEnum = when (cleanType) {
            "LPG", "COOKING_GAS" -> ProductCategory.COOKING_GAS
            "CUTTING_GAS", "MCG_CUTTING_GAS" -> ProductCategory.MCG_CUTTING_GAS
            "SMALL_48_CFT" -> ProductCategory.SMALL_48_CFT
            else -> ProductCategory.INDUSTRIAL_GAS
        }
        var createdCategory: ProductCategoryEntity? = null
        val result = db.withTransaction {
            val allCats = productCategoryDao.getAllOnce()
            if (allCats.any { it.name.equals(cleanName, ignoreCase = true) }) {
                return@withTransaction OperationResult.ValidationError("Category '$cleanName' already exists.")
            }
            val nextSort = (allCats.maxOfOrNull { it.sortOrder } ?: 4) + 1
            val baseCode = cleanName.uppercase(Locale.US)
                .replace(Regex("[^A-Z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "CUSTOM_CAT" }
                .take(48)
            var candidateCode = baseCode
            var suffix = 2
            while (allCats.any { it.code.equals(candidateCode, ignoreCase = true) }) {
                candidateCode = "${baseCode}_$suffix"
                suffix++
            }
            val nowMs = System.currentTimeMillis()
            val draft = ProductCategoryEntity(
                code = candidateCode,
                name = cleanName,
                description = cleanDesc,
                iconKey = cleanIcon,
                categoryType = cleanType,
                legacyEnum = mappedEnum,
                sortOrder = nextSort,
                isActive = isActive,
                isSystemDefault = false,
                createdAtMs = nowMs,
                updatedAtMs = nowMs
            )
            val newId = productCategoryDao.insert(draft)
            createdCategory = draft.copy(id = newId)
            OperationResult.Success("Created category folder '$cleanName'.")
        }
        if (result is OperationResult.Success && createdCategory != null) {
            cloudSync?.pushProductCategory(createdCategory!!)
            logSecurityEvent(
                eventType = "CATEGORY_CREATED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Created category folder '${createdCategory!!.name}' (ID=${createdCategory!!.id})",
                isAlert = false
            )
        }
        return result
    }

    suspend fun updateCategory(
        categoryId: Long,
        name: String,
        description: String,
        iconKey: String,
        categoryType: String,
        isActive: Boolean,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can edit product category folders.")
        }
        val cleanName = GasNamingSanitizer.sanitizeCompanyOrProductName(name).take(100)
        val cleanDesc = description.trim().take(240)
        val cleanIcon = iconKey.trim().uppercase(Locale.US).take(40).ifBlank { "GAS_CYLINDER" }
        val cleanType = categoryType.trim().uppercase(Locale.US).take(40).ifBlank { "CUSTOM" }
        if (cleanName.isEmpty()) {
            return OperationResult.ValidationError("Category name cannot be empty.")
        }
        var updatedCategory: ProductCategoryEntity? = null
        val result = db.withTransaction {
            val allCats = productCategoryDao.getAllOnce()
            val target = allCats.firstOrNull { it.id == categoryId }
                ?: return@withTransaction OperationResult.ValidationError("Category folder not found.")
            if (allCats.any { it.id != categoryId && it.name.equals(cleanName, ignoreCase = true) }) {
                return@withTransaction OperationResult.ValidationError("Another category named '$cleanName' already exists.")
            }
            // Permanent Category ID and code remain immutable so stock & historical records stay intact
            val updated = target.copy(
                name = cleanName,
                description = cleanDesc,
                iconKey = cleanIcon,
                categoryType = if (target.isSystemDefault) target.categoryType else cleanType,
                isActive = isActive,
                updatedAtMs = System.currentTimeMillis()
            )
            productCategoryDao.update(updated)
            updatedCategory = updated
            OperationResult.Success("Updated category folder '$cleanName' (ID #${target.id} preserved).")
        }
        if (result is OperationResult.Success && updatedCategory != null) {
            cloudSync?.pushProductCategory(updatedCategory!!)
            logSecurityEvent(
                eventType = "CATEGORY_UPDATED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Updated category folder ID=${updatedCategory!!.id} -> '${updatedCategory!!.name}' (active=${updatedCategory!!.isActive})",
                isAlert = false
            )
        }
        return result
    }

    suspend fun toggleCategoryActive(
        category: ProductCategoryEntity,
        actor: UserAccountEntity
    ): OperationResult {
        return updateCategory(
            categoryId = category.id,
            name = category.name,
            description = category.description,
            iconKey = category.iconKey,
            categoryType = category.categoryType,
            isActive = !category.isActive,
            actor = actor
        )
    }

    /**
     * Safe Category Deletion / Archiving rule:
     * - System default categories are NEVER permanently deleted.
     * - Custom categories with ANY products, stock balances, or transaction history are NEVER
     *   permanently deleted — they are archived (marked Inactive) so all historical data remains intact.
     * - Only empty, unused custom categories with zero products and zero history can be permanently deleted.
     */
    suspend fun deleteOrArchiveCategory(
        categoryId: Long,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can delete or archive product categories.")
        }
        var permanentlyDeleted = false
        var archivedCategory: ProductCategoryEntity? = null
        var categoryLabel = ""

        val result = db.withTransaction {
            val target = productCategoryDao.getById(categoryId)
                ?: return@withTransaction OperationResult.ValidationError("Category folder not found.")
            categoryLabel = target.name
            if (target.isSystemDefault) {
                return@withTransaction OperationResult.ValidationError(
                    "'${target.name}' is a core system category and cannot be deleted. You can edit it or manage its products."
                )
            }
            val productsInCategory = productDao.getAllProductsOnce().filter { it.categoryId == categoryId }
            val hasLinkedHistory = productsInCategory.any { prod ->
                txDao.countTransactionsForProduct(prod.id) > 0 ||
                    openingDao.getOpeningsForProduct(prod.id).any { it.openingFull != 0 || it.openingEmpty != 0 }
            }
            if (productsInCategory.isEmpty() && !hasLinkedHistory) {
                productCategoryDao.deleteById(categoryId)
                permanentlyDeleted = true
                OperationResult.Success("Permanently deleted empty category '${target.name}'.")
            } else {
                val archived = target.copy(
                    isActive = false,
                    updatedAtMs = System.currentTimeMillis()
                )
                productCategoryDao.update(archived)
                archivedCategory = archived
                OperationResult.Success(
                    "'${target.name}' contains ${productsInCategory.size} product(s) or transaction history — archived (marked Inactive) to preserve all records."
                )
            }
        }

        if (result is OperationResult.Success) {
            if (permanentlyDeleted) {
                cloudSync?.deleteProductCategory(categoryId)
                logSecurityEvent(
                    eventType = "CATEGORY_DELETED",
                    role = actor.role.name,
                    actorName = actor.displayName,
                    details = "Permanently deleted unused custom category '$categoryLabel' (ID=$categoryId)",
                    isAlert = false
                )
            } else {
                archivedCategory?.let { cat ->
                    cloudSync?.pushProductCategory(cat)
                    logSecurityEvent(
                        eventType = "CATEGORY_ARCHIVED",
                        role = actor.role.name,
                        actorName = actor.displayName,
                        details = "Archived category '${cat.name}' (ID=${cat.id}) to preserve existing products & history",
                        isAlert = false
                    )
                }
            }
        }
        return result
    }

    /**
     * Reorders Product Master category folders via Drag-and-Drop or Up/Down arrows.
     * Updates only [ProductCategoryEntity.sortOrder] and [ProductCategoryEntity.updatedAtMs];
     * permanent category IDs, product IDs, stock balances, and historical transactions remain untouched.
     */
    suspend fun reorderCategories(
        orderedCategoryIds: List<Long>,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can reorder product category folders.")
        }
        if (orderedCategoryIds.isEmpty()) {
            return OperationResult.ValidationError("No category order specified.")
        }
        val updatedCategories = mutableListOf<ProductCategoryEntity>()
        val nowMs = System.currentTimeMillis()
        val result = db.withTransaction {
            val allCats = productCategoryDao.getAllOnce()
            if (allCats.isEmpty()) {
                return@withTransaction OperationResult.ValidationError("No categories found to reorder.")
            }
            val byId = allCats.associateBy { it.id }
            val explicitOrder = orderedCategoryIds.distinct().mapNotNull { byId[it] }
            val remaining = allCats.filter { cat -> explicitOrder.none { it.id == cat.id } }
            val finalOrder = explicitOrder + remaining
            finalOrder.forEachIndexed { idx, cat ->
                val newSortOrder = (idx + 1) * 10
                if (cat.sortOrder != newSortOrder) {
                    val updated = cat.copy(
                        sortOrder = newSortOrder,
                        updatedAtMs = nowMs
                    )
                    productCategoryDao.update(updated)
                    updatedCategories.add(updated)
                }
            }
            OperationResult.Success("Category folder order saved and synced across all screens.")
        }
        if (result is OperationResult.Success && updatedCategories.isNotEmpty()) {
            updatedCategories.forEach { cat ->
                cloudSync?.pushProductCategory(cat)
            }
            val orderSummary = updatedCategories.sortedBy { it.sortOrder }.joinToString(" → ") { it.name }
            logSecurityEvent(
                eventType = "CATEGORY_REORDERED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Updated category folder order: $orderSummary",
                isAlert = false
            )
        }
        return result
    }

    suspend fun addProduct(
        category: ProductCategory,
        name: String,
        cylinderSizeKg: String = "",
        categoryId: Long = category.defaultCategoryId,
        unit: String = "Cylinder",
        description: String = "",
        iconKey: String = "CYLINDER",
        isActive: Boolean = true,
        unitType: ProductUnitType = ProductUnitType.fromRaw(unit),
        actor: UserAccountEntity? = null
    ): OperationResult {
        if (actor != null && actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can add products.")
        }
        val cleanName = GasNamingSanitizer.sanitizeCompanyOrProductName(name).take(100)
        val cleanSize = cylinderSizeKg.trim().take(40)
        val defaultUnitLabel = when (unitType) {
            ProductUnitType.CYLINDER -> "Cylinder"
            ProductUnitType.PIECE -> "PCS"
            ProductUnitType.METER -> "M"
        }
        val cleanUnit = when (unitType) {
            ProductUnitType.PIECE -> "PCS"
            ProductUnitType.METER -> "M"
            ProductUnitType.CYLINDER -> unit.trim().take(30).ifBlank { defaultUnitLabel }
        }
        val cleanDesc = description.trim().take(240)
        val cleanIcon = iconKey.trim().uppercase(Locale.US).take(40).ifBlank { "CYLINDER" }
        if (cleanName.isEmpty()) {
            return OperationResult.ValidationError("Product name cannot be empty.")
        }
        // Strictly block Arab Gas / Emirates Gas from being added as separate LPG stock products
        val lowerName = cleanName.lowercase(Locale.US)
        if ((category == ProductCategory.COOKING_GAS || categoryId == 3L) &&
            (lowerName.contains("arab gas") || lowerName.contains("emirates gas"))
        ) {
            return OperationResult.ValidationError(
                "Arab Gas and Emirates Gas are empty-return company identifiers in LPG Exchange, not separate LPG stock products."
            )
        }
        val catEntity = productCategoryDao.getById(categoryId)
        val resolvedEnum = catEntity?.legacyEnum ?: category
        val resolvedCatId = catEntity?.id ?: categoryId
        val catLabel = catEntity?.name ?: resolvedEnum.displayName

        val existing = productDao.getAllProductsOnce()
        if (existing.any { it.categoryId == resolvedCatId && it.name.equals(cleanName, ignoreCase = true) }) {
            return OperationResult.ValidationError("$catLabel - $cleanName already exists.")
        }
        val nextSort = (existing.filter { it.categoryId == resolvedCatId }.maxOfOrNull { it.sortOrder }
            ?: ((catEntity?.sortOrder ?: resolvedEnum.sortOrder) * 100)) + 1
        val newProduct = ProductEntity(
            category = resolvedEnum,
            categoryId = resolvedCatId,
            name = cleanName,
            sortOrder = nextSort,
            isActive = isActive,
            cylinderSizeKg = cleanSize,
            unit = cleanUnit,
            description = cleanDesc,
            iconKey = cleanIcon,
            unitType = unitType
        )
        val newId = productDao.insert(newProduct)
        val savedProduct = newProduct.copy(id = newId)
        bonusEmergencyCoordinator.ensureDefaultProductRateForNewProduct(savedProduct)
        cloudSync?.pushProduct(savedProduct)
        return OperationResult.Success("Product '$cleanName' ($cleanUnit) added to $catLabel.")
    }

    suspend fun updateProduct(
        productId: Long,
        category: ProductCategory,
        name: String,
        cylinderSizeKg: String,
        isActive: Boolean,
        actor: UserAccountEntity,
        categoryId: Long? = null,
        unit: String? = null,
        description: String? = null,
        iconKey: String? = null,
        unitType: ProductUnitType? = null
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can edit gas products.")
        }
        val cleanName = GasNamingSanitizer.sanitizeCompanyOrProductName(name).take(100)
        val cleanSize = cylinderSizeKg.trim().take(40)
        if (cleanName.isEmpty()) {
            return OperationResult.ValidationError("Product name cannot be empty.")
        }
        var updatedProduct: ProductEntity? = null
        val result = db.withTransaction {
            val allProducts = productDao.getAllProductsOnce()
            val target = allProducts.firstOrNull { it.id == productId }
                ?: return@withTransaction OperationResult.ValidationError("Product not found.")
            val resolvedCatId = categoryId ?: if (category != target.category) category.defaultCategoryId else target.categoryId
            val catEntity = productCategoryDao.getById(resolvedCatId)
            val resolvedEnum = catEntity?.legacyEnum ?: category
            val catLabel = catEntity?.name ?: resolvedEnum.displayName
            val duplicate = allProducts.firstOrNull {
                it.id != productId && it.categoryId == resolvedCatId && it.name.equals(cleanName, ignoreCase = true)
            }
            if (duplicate != null) {
                return@withTransaction OperationResult.ValidationError("$catLabel - $cleanName already exists.")
            }
            val resolvedUnitType = unitType ?: if (unit != null) ProductUnitType.fromRaw(unit) else target.unitType
            val resolvedUnitLabel = when (resolvedUnitType) {
                ProductUnitType.PIECE -> "PCS"
                ProductUnitType.METER -> "M"
                ProductUnitType.CYLINDER -> unit?.trim()?.take(30)?.ifBlank { target.unit } ?: target.unit
            }
            val updated = target.copy(
                category = resolvedEnum,
                categoryId = resolvedCatId,
                name = cleanName,
                cylinderSizeKg = cleanSize,
                unit = resolvedUnitLabel,
                unitType = resolvedUnitType,
                description = description?.trim()?.take(240) ?: target.description,
                iconKey = iconKey?.trim()?.uppercase(Locale.US)?.take(40)?.ifBlank { target.iconKey } ?: target.iconKey,
                isActive = isActive
            )
            productDao.update(updated)
            updatedProduct = updated
            OperationResult.Success("Updated '$cleanName' ($catLabel • $resolvedUnitLabel).")
        }
        if (result is OperationResult.Success) {
            updatedProduct?.let { cloudSync?.pushProduct(it) }
        }
        return result
    }

    /**
     * Product deletion safety rule:
     * - Permanently delete ONLY products with zero stock (opening & current across store and vehicles)
     *   AND zero transaction history.
     * - Products with existing stock or transaction history MUST be marked Inactive instead,
     *   preserving all historical stock and transaction records.
     */
    suspend fun deleteOrDeactivateProduct(
        productId: Long,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can delete or deactivate products.")
        }
        var permanentlyDeleted = false
        var deactivatedEntity: ProductEntity? = null

        val result = db.withTransaction {
            val product = productDao.getProductById(productId)
                ?: return@withTransaction OperationResult.ValidationError("Product not found.")

            val txCount = txDao.countTransactionsForProduct(productId)
            val productOpenings = openingDao.getOpeningsForProduct(productId)
            val hasOpeningStock = productOpenings.any { it.openingFull != 0 || it.openingEmpty != 0 }

            val allOpenings = openingDao.getAllOpeningsOnce()
            val allTxs = txDao.getAllTransactionsOnce()
            val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(productId, allOpenings, allTxs)
            val vehicles = vehicleDao.getAllVehiclesOnce()
            val hasVehicleStock = vehicles.any { veh ->
                val (vFull, vEmpty) = StockCalculator.currentVehicleBalance(veh.id, productId, allOpenings, allTxs)
                vFull != 0 || vEmpty != 0
            }
            val hasAnyStockOrHistory = txCount > 0 || hasOpeningStock || storeFull != 0 || storeEmpty != 0 || hasVehicleStock

            if (!hasAnyStockOrHistory) {
                openingDao.deleteByProductId(productId)
                productDao.deleteById(productId)
                permanentlyDeleted = true
                OperationResult.Success("Permanently deleted '${product.name}' (no stock or transaction history).")
            } else {
                val inactive = product.copy(isActive = false)
                productDao.update(inactive)
                deactivatedEntity = inactive
                OperationResult.Success(
                    "'${product.name}' has existing stock or transaction history — marked Inactive to preserve all records."
                )
            }
        }

        if (result is OperationResult.Success && cloudSync != null) {
            if (permanentlyDeleted) {
                cloudSync.deleteProduct(productId)
            } else {
                deactivatedEntity?.let { cloudSync.pushProduct(it) }
            }
        }
        return result
    }

    /**
     * Admin-only Product Drag & Drop Ordering.
     * Persists updated sortOrder atomically in Room and syncs to cloud so Admin, Owner, and Staff
     * screens immediately display and retain the exact custom order across app restarts.
     */
    suspend fun reorderProducts(
        orderedProductIds: List<Long>,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can rearrange product display order.")
        }
        val cleanIds = orderedProductIds.distinct()
        if (cleanIds.isEmpty()) {
            return OperationResult.ValidationError("No products supplied for ordering.")
        }

        val updatedProducts = mutableListOf<ProductEntity>()
        val result = db.withTransaction {
            val allProducts = productDao.getAllProductsOnce()
            val byId = allProducts.associateBy { it.id }

            // Preserve ordering per category base if subset supplied, or assign contiguous order
            val orderedExisting = cleanIds.mapNotNull { byId[it] }
            if (orderedExisting.isEmpty()) {
                return@withTransaction OperationResult.ValidationError("Selected products not found.")
            }

            val categoriesPresent = orderedExisting.map { it.category }.distinct()
            if (categoriesPresent.size == 1) {
                val cat = categoriesPresent.first()
                val base = cat.sortOrder * 100
                orderedExisting.forEachIndexed { idx, prod ->
                    val newOrder = base + idx + 1
                    if (prod.sortOrder != newOrder) {
                        val updated = prod.copy(sortOrder = newOrder)
                        productDao.updateSortOrder(prod.id, newOrder)
                        updatedProducts.add(updated)
                    }
                }
            } else {
                // Global reorder across categories: assign sequential sortOrder within each category
                val perCategoryCounter = mutableMapOf<ProductCategory, Int>()
                orderedExisting.forEachIndexed { idx, prod ->
                    val count = (perCategoryCounter[prod.category] ?: 0) + 1
                    perCategoryCounter[prod.category] = count
                    val newOrder = idx + 1
                    if (prod.sortOrder != newOrder) {
                        val updated = prod.copy(sortOrder = newOrder)
                        productDao.updateSortOrder(prod.id, newOrder)
                        updatedProducts.add(updated)
                    }
                }
            }
            OperationResult.Success("Custom product order saved (${orderedExisting.size} products).")
        }

        if (result is OperationResult.Success && cloudSync != null) {
            updatedProducts.forEach { cloudSync.pushProduct(it) }
        }
        return result
    }

    suspend fun toggleProductActive(product: ProductEntity): OperationResult {
        val updated = product.copy(isActive = !product.isActive)
        productDao.update(updated)
        cloudSync?.pushProduct(updated)
        val status = if (updated.isActive) "activated" else "marked Inactive"
        return OperationResult.Success("${product.name} $status.")
    }

    /**
     * Different Gas Cylinder Return Management (Admin & Staff, NO Admin approval required).
     * Example: Deliver Oxygen Full (1) + Receive Argon Empty (1), or multiple gas types/quantities
     * in a single atomic transaction.
     *
     * Rules enforced:
     * - Deducts each delivered gas Full quantity strictly from its exact gas Full Stock.
     * - Adds each returned gas Empty quantity strictly to its exact returned gas Empty Stock.
     * - Never mixes gas categories.
     * - Updates stock immediately after save without requiring Admin approval.
     * - Prevents duplicate transactions and duplicate stock updates via unique [submissionKey].
     */
    suspend fun recordDifferentGasReturn(
        businessDate: String,
        deliveredItems: List<CustomerExchangeItem>,
        returnedItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        actor: UserAccountEntity,
        customerName: String,
        customerPhone: String,
        notes: String = "",
        submissionKey: String = java.util.UUID.randomUUID().toString(),
        returnedEmptyCompany: String = ""
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Read-only / Guest Demo accounts cannot record stock transactions.")
        }
        val cleanKey = submissionKey.trim().take(120)
        if (cleanKey.isEmpty()) {
            return OperationResult.ValidationError("Missing transaction key.")
        }
        val cleanCustomer = customerName.trim().take(120)
        if (cleanCustomer.isEmpty()) {
            return OperationResult.ValidationError("Please enter customer name.")
        }
        val cleanPhone = customerPhone.trim().take(40)
        val cleanNotes = notes.trim().take(240)
        val cleanReturnCompany = GasNamingSanitizer.sanitizeCompanyOrProductName(returnedEmptyCompany).take(60)

        val mergedDelivered = deliveredItems
            .filter { it.quantity > 0 }
            .groupBy { it.productId }
            .map { (pid, list) -> CustomerExchangeItem(pid, list.sumOf { it.quantity }) }

        val mergedReturned = returnedItems
            .filter { it.quantity > 0 }
            .groupBy { it.productId }
            .map { (pid, list) -> CustomerExchangeItem(pid, list.sumOf { it.quantity }) }

        if (mergedDelivered.isEmpty() && mergedReturned.isEmpty()) {
            return OperationResult.ValidationError("Enter at least one Full Cylinder OUT or Empty Cylinder IN quantity.")
        }
        for (item in mergedDelivered + mergedReturned) {
            if (item.quantity <= 0 || item.quantity > 100000) {
                return OperationResult.ValidationError("Cylinder quantity must be between 1 and 100,000.")
            }
        }

        val insertedTransactions = mutableListOf<StockTransactionEntity>()
        var successMessage = ""

        val localResult = db.withTransaction {
            // Strict idempotency check prevents duplicate saves & duplicate stock updates
            if (differentGasReturnDao.getBySubmissionKey(cleanKey) != null) {
                return@withTransaction OperationResult.ValidationError(
                    "Duplicate transaction prevented — this gas return was already saved."
                )
            }

            val vehicle = if (vehicleId != null) {
                vehicleDao.getVehicleById(vehicleId)
                    ?: return@withTransaction OperationResult.ValidationError("Selected vehicle not found.")
            } else {
                null
            }
            if (actor.role == UserRole.STAFF && vehicle == null) {
                return@withTransaction OperationResult.ValidationError("Staff must have an assigned vehicle for cylinder return.")
            }

            val productMap = mutableMapOf<Long, ProductEntity>()
            for (item in mergedDelivered + mergedReturned) {
                if (!productMap.containsKey(item.productId)) {
                    val prod = productDao.getProductById(item.productId)
                        ?: return@withTransaction OperationResult.ValidationError("Selected gas product not found.")
                    productMap[item.productId] = prod
                }
            }

            val activeMode = currentLedgerModeOnce()
            val openings = openingDao.getOpeningsByModeOnce(activeMode)
            val allTxs = txDao.getTransactionsByModeOnce(activeMode)
            val scopeLabel = vehicle?.name ?: "Main Store"

            // Strictly validate Full stock on every delivered gas product without mixing categories
            for (deliv in mergedDelivered) {
                val prod = productMap[deliv.productId]!!
                val (availFull, _) = if (vehicle != null) {
                    StockCalculator.currentVehicleBalance(vehicle.id, prod.id, openings, allTxs, operatingMode = activeMode)
                } else {
                    StockCalculator.currentStoreBalance(prod.id, openings, allTxs, operatingMode = activeMode)
                }
                if (availFull < deliv.quantity) {
                    return@withTransaction OperationResult.InsufficientStock(
                        title = "Insufficient ${if (vehicle != null) "Vehicle" else "Store"} Full Stock",
                        message = "$scopeLabel does not have enough Full ${prod.category.displayName} • ${prod.name}.\n\nAvailable Full: $availFull, Requested: ${deliv.quantity}"
                    )
                }
            }

            val nowMs = System.currentTimeMillis()
            var offsetMs = 0L

            val deliveredLines = mergedDelivered.map { item ->
                val p = productMap[item.productId]!!
                DifferentGasLineItem(
                    productId = p.id,
                    productName = p.name,
                    categoryName = p.category.displayName,
                    quantity = item.quantity
                )
            }
            val returnedLines = mergedReturned.map { item ->
                val p = productMap[item.productId]!!
                DifferentGasLineItem(
                    productId = p.id,
                    productName = p.name,
                    categoryName = p.category.displayName,
                    quantity = item.quantity
                )
            }

            val deliveredSummary = if (deliveredLines.isEmpty()) {
                "None"
            } else {
                deliveredLines.joinToString(", ") { "${it.productName} Full ×${it.quantity}" }
            }
            val returnedSummary = if (returnedLines.isEmpty()) {
                "None"
            } else {
                returnedLines.joinToString(", ") {
                    val coPrefix = if (cleanReturnCompany.isNotBlank()) "$cleanReturnCompany " else ""
                    "$coPrefix${it.productName} Empty ×${it.quantity}"
                }
            }
            val phoneTag = if (cleanPhone.isNotBlank()) " • Tel: $cleanPhone" else ""
            val coTag = if (cleanReturnCompany.isNotBlank()) " • Empty Co: $cleanReturnCompany" else ""
            val noteTag = if (cleanNotes.isNotBlank()) " • $cleanNotes" else ""

            val fullOutType = if (vehicle != null) {
                TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_OUT
            } else {
                TransactionType.STORE_CUSTOMER_CHANGE_FULL_OUT
            }
            val emptyInType = if (vehicle != null) {
                TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN
            } else {
                TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_IN
            }

            // 1. Deduct delivered Full quantity strictly from each delivered gas Full stock
            for (item in mergedDelivered) {
                val tx = StockTransactionEntity(
                    businessDate = businessDate,
                    timestamp = nowMs + offsetMs++,
                    type = fullOutType,
                    productId = item.productId,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    quantity = item.quantity,
                    customerName = cleanCustomer,
                    notes = "Diff Gas Return • Delivered vs ($returnedSummary)$phoneTag$noteTag".take(300),
                    remoteId = CloudSyncRepository.generateRemoteTxId(),
                    operatingMode = activeMode
                )
                val rowId = txDao.insert(tx)
                insertedTransactions.add(tx.copy(id = rowId))
            }

            // 2. Add returned Empty quantity strictly to each returned gas Empty stock
            for (item in mergedReturned) {
                val tx = StockTransactionEntity(
                    businessDate = businessDate,
                    timestamp = nowMs + offsetMs++,
                    type = emptyInType,
                    productId = item.productId,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    quantity = item.quantity,
                    customerName = cleanCustomer,
                    notes = "Diff Gas Return • Returned vs ($deliveredSummary)$coTag$phoneTag$noteTag".take(300),
                    remoteId = CloudSyncRepository.generateRemoteTxId(),
                    operatingMode = activeMode
                )
                val rowId = txDao.insert(tx)
                insertedTransactions.add(tx.copy(id = rowId))
            }

            // 3. Persist audit & history record (unique submissionKey guarantees no duplicates)
            val linkedRemoteIdsCsv = insertedTransactions.mapNotNull { it.remoteId }.joinToString(",")
            val returnRecord = DifferentGasReturnEntity(
                submissionKey = cleanKey,
                businessDate = businessDate,
                timestamp = nowMs,
                customerName = cleanCustomer,
                customerPhone = cleanPhone,
                staffId = actor.id,
                staffName = actor.displayName,
                vehicleId = vehicle?.id,
                vehicleName = vehicle?.name,
                deliveredSummary = deliveredSummary,
                returnedSummary = returnedSummary,
                deliveredItemsJson = serializeDifferentGasLineItems(deliveredLines),
                returnedItemsJson = serializeDifferentGasLineItems(returnedLines),
                totalDeliveredQty = deliveredLines.sumOf { it.quantity },
                totalReturnedQty = returnedLines.sumOf { it.quantity },
                notes = cleanNotes,
                linkedTxRemoteIds = linkedRemoteIdsCsv,
                updatedAtMs = nowMs,
                returnedEmptyCompany = cleanReturnCompany
            )
            differentGasReturnDao.insert(returnRecord)

            successMessage = "Saved Gas Exchange ($scopeLabel): Delivered $deliveredSummary | Returned $returnedSummary."
            OperationResult.Success(successMessage)
        }

        if (localResult is OperationResult.Success) {
            logSecurityEvent(
                eventType = "EXCHANGE_CREATED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = successMessage.take(300),
                isAlert = false
            )
            if (cloudSync != null && insertedTransactions.isNotEmpty()) {
                var anyFailed = false
                for (tx in insertedTransactions) {
                    if (cloudSync.pushTransaction(tx).isFailure) {
                        anyFailed = true
                    }
                }
                if (anyFailed) {
                    return OperationResult.Success("$successMessage Saved locally (will sync when online).")
                }
            }
        }
        return localResult
    }

    /**
     * Atomically edits an existing LPG / Different Gas Exchange record:
     * 1. Locates and reverses the previous linked stock transactions.
     * 2. Validates the corrected quantities against post-reversal stock (strictly preventing negative balances).
     * 3. Applies the corrected Full OUT and Empty IN stock movements exactly once.
     * 4. Updates the exchange history record and syncs deletions & new entries to Firestore.
     */
    suspend fun updateDifferentGasReturn(
        recordId: Long,
        deliveredItems: List<CustomerExchangeItem>,
        returnedItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        actor: UserAccountEntity,
        customerName: String,
        customerPhone: String,
        notes: String = "",
        returnedEmptyCompany: String = ""
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Read-only / Guest Demo accounts cannot edit gas exchanges.")
        }
        val cleanCustomer = customerName.trim().take(120)
        if (cleanCustomer.isEmpty()) {
            return OperationResult.ValidationError("Please enter customer name.")
        }
        val cleanPhone = customerPhone.trim().take(40)
        val cleanNotes = notes.trim().take(240)
        val cleanReturnCompany = GasNamingSanitizer.sanitizeCompanyOrProductName(returnedEmptyCompany).take(60)

        val mergedDelivered = deliveredItems
            .filter { it.quantity > 0 }
            .groupBy { it.productId }
            .map { (pid, list) -> CustomerExchangeItem(pid, list.sumOf { it.quantity }) }
        val mergedReturned = returnedItems
            .filter { it.quantity > 0 }
            .groupBy { it.productId }
            .map { (pid, list) -> CustomerExchangeItem(pid, list.sumOf { it.quantity }) }

        if (mergedDelivered.isEmpty() && mergedReturned.isEmpty()) {
            return OperationResult.ValidationError("Enter at least one Full Cylinder OUT or Empty Cylinder IN quantity.")
        }
        for (item in mergedDelivered + mergedReturned) {
            if (item.quantity <= 0 || item.quantity > 100000) {
                return OperationResult.ValidationError("Cylinder quantity must be between 1 and 100,000.")
            }
        }

        val deletedRemoteIds = mutableListOf<String>()
        val insertedTransactions = mutableListOf<StockTransactionEntity>()
        var summaryMsg = ""

        val localResult = db.withTransaction {
            val existing = differentGasReturnDao.getById(recordId)
                ?: return@withTransaction OperationResult.ValidationError("Exchange record not found.")
            if (actor.role == UserRole.STAFF && existing.staffId != actor.id) {
                return@withTransaction OperationResult.ValidationError("Staff can only edit their own exchange entries.")
            }

            val vehicle = if (vehicleId != null) {
                vehicleDao.getVehicleById(vehicleId)
                    ?: return@withTransaction OperationResult.ValidationError("Selected vehicle not found.")
            } else {
                null
            }
            if (actor.role == UserRole.STAFF && vehicle == null) {
                return@withTransaction OperationResult.ValidationError("Staff must have an assigned vehicle for cylinder exchange.")
            }

            val productMap = mutableMapOf<Long, ProductEntity>()
            for (item in mergedDelivered + mergedReturned) {
                if (!productMap.containsKey(item.productId)) {
                    val prod = productDao.getProductById(item.productId)
                        ?: return@withTransaction OperationResult.ValidationError("Selected gas product not found.")
                    productMap[item.productId] = prod
                }
            }

            val allTxs = txDao.getAllTransactionsOnce()
            val oldLinkedTxs = findLinkedTransactionsForReturn(existing, allTxs)
            val oldLinkedIds = oldLinkedTxs.map { it.id }.toSet()
            val baseTxsWithoutOld = allTxs.filter { it.id !in oldLinkedIds }
            val openings = openingDao.getAllOpeningsOnce()
            val scopeLabel = vehicle?.name ?: "Main Store"

            // Build candidate new transactions
            val nowMs = System.currentTimeMillis()
            var offsetMs = 0L
            val deliveredLines = mergedDelivered.map { item ->
                val p = productMap[item.productId]!!
                DifferentGasLineItem(p.id, p.name, p.category.displayName, item.quantity)
            }
            val returnedLines = mergedReturned.map { item ->
                val p = productMap[item.productId]!!
                DifferentGasLineItem(p.id, p.name, p.category.displayName, item.quantity)
            }
            val deliveredSummary = if (deliveredLines.isEmpty()) {
                "None"
            } else {
                deliveredLines.joinToString(", ") { "${it.productName} Full ×${it.quantity}" }
            }
            val returnedSummary = if (returnedLines.isEmpty()) {
                "None"
            } else {
                returnedLines.joinToString(", ") {
                    val coPrefix = if (cleanReturnCompany.isNotBlank()) "$cleanReturnCompany " else ""
                    "$coPrefix${it.productName} Empty ×${it.quantity}"
                }
            }
            val phoneTag = if (cleanPhone.isNotBlank()) " • Tel: $cleanPhone" else ""
            val coTag = if (cleanReturnCompany.isNotBlank()) " • Empty Co: $cleanReturnCompany" else ""
            val noteTag = if (cleanNotes.isNotBlank()) " • $cleanNotes" else ""

            val fullOutType = if (vehicle != null) TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_OUT else TransactionType.STORE_CUSTOMER_CHANGE_FULL_OUT
            val emptyInType = if (vehicle != null) TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN else TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_IN

            val candidateNewTxs = mutableListOf<StockTransactionEntity>()
            val targetMode = oldLinkedTxs.firstOrNull()?.operatingMode
                ?.let { StockCalculator.normalizeLedgerMode(it) }
                ?: currentLedgerModeOnce()
            for (item in mergedDelivered) {
                candidateNewTxs.add(
                    StockTransactionEntity(
                        businessDate = existing.businessDate,
                        timestamp = existing.timestamp + offsetMs++,
                        type = fullOutType,
                        productId = item.productId,
                        vehicleId = vehicle?.id,
                        vehicleName = vehicle?.name,
                        staffId = existing.staffId,
                        staffName = existing.staffName,
                        quantity = item.quantity,
                        customerName = cleanCustomer,
                        notes = "Diff Gas Return (Edited) • Delivered vs ($returnedSummary)$phoneTag$noteTag".take(300),
                        remoteId = CloudSyncRepository.generateRemoteTxId(),
                        operatingMode = targetMode
                    )
                )
            }
            for (item in mergedReturned) {
                candidateNewTxs.add(
                    StockTransactionEntity(
                        businessDate = existing.businessDate,
                        timestamp = existing.timestamp + offsetMs++,
                        type = emptyInType,
                        productId = item.productId,
                        vehicleId = vehicle?.id,
                        vehicleName = vehicle?.name,
                        staffId = existing.staffId,
                        staffName = existing.staffName,
                        quantity = item.quantity,
                        customerName = cleanCustomer,
                        notes = "Diff Gas Return (Edited) • Returned vs ($deliveredSummary)$coTag$phoneTag$noteTag".take(300),
                        remoteId = CloudSyncRepository.generateRemoteTxId(),
                        operatingMode = targetMode
                    )
                )
            }

            // Simulate post-edit balances across ALL affected products and scopes (old + new)
            val simulatedTxs = baseTxsWithoutOld + candidateNewTxs
            val affectedProducts = (oldLinkedTxs.map { it.productId } + candidateNewTxs.map { it.productId }).toSet()
            val affectedVehicleIds = (oldLinkedTxs.mapNotNull { it.vehicleId } + listOfNotNull(vehicle?.id)).toSet()

            for (pid in affectedProducts) {
                val (sFull, sEmpty) = StockCalculator.currentStoreBalance(pid, openings, simulatedTxs, operatingMode = targetMode)
                if (sFull < 0 || sEmpty < 0) {
                    val pName = productMap[pid]?.name ?: productDao.getProductById(pid)?.name ?: "Product"
                    return@withTransaction OperationResult.InsufficientStock(
                        title = "Negative Store Balance Prevented",
                        message = "Editing this exchange would make Main Store $pName negative (Full=$sFull, Empty=$sEmpty)."
                    )
                }
                for (vid in affectedVehicleIds) {
                    val (vFull, vEmpty) = StockCalculator.currentVehicleBalance(vid, pid, openings, simulatedTxs, operatingMode = targetMode)
                    if (vFull < 0 || vEmpty < 0) {
                        val pName = productMap[pid]?.name ?: productDao.getProductById(pid)?.name ?: "Product"
                        val vName = vehicleDao.getVehicleById(vid)?.name ?: "Vehicle"
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Negative Vehicle Balance Prevented",
                            message = "Editing this exchange would make $vName $pName negative (Full=$vFull, Empty=$vEmpty)."
                        )
                    }
                }
            }

            // Atomically reverse old transactions & insert corrected transactions once
            for (oldTx in oldLinkedTxs) {
                oldTx.remoteId?.let { deletedRemoteIds.add(it) }
                txDao.deleteById(oldTx.id)
            }
            for (newTx in candidateNewTxs) {
                val rowId = txDao.insert(newTx)
                insertedTransactions.add(newTx.copy(id = rowId))
            }

            val updatedRecord = existing.copy(
                customerName = cleanCustomer,
                customerPhone = cleanPhone,
                vehicleId = vehicle?.id,
                vehicleName = vehicle?.name,
                deliveredSummary = deliveredSummary,
                returnedSummary = returnedSummary,
                deliveredItemsJson = serializeDifferentGasLineItems(deliveredLines),
                returnedItemsJson = serializeDifferentGasLineItems(returnedLines),
                totalDeliveredQty = deliveredLines.sumOf { it.quantity },
                totalReturnedQty = returnedLines.sumOf { it.quantity },
                notes = cleanNotes,
                linkedTxRemoteIds = insertedTransactions.mapNotNull { it.remoteId }.joinToString(","),
                updatedAtMs = nowMs,
                returnedEmptyCompany = cleanReturnCompany
            )
            differentGasReturnDao.update(updatedRecord)
            summaryMsg = "Updated Gas Exchange ($scopeLabel): Delivered $deliveredSummary | Returned $returnedSummary."
            OperationResult.Success(summaryMsg)
        }

        if (localResult is OperationResult.Success) {
            logSecurityEvent(
                eventType = "EXCHANGE_EDITED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Record #$recordId: ${summaryMsg.take(260)}",
                isAlert = false
            )
            if (cloudSync != null) {
                deletedRemoteIds.forEach { cloudSync.deleteCloudTransaction(it) }
                insertedTransactions.forEach { cloudSync.pushTransaction(it) }
            }
        }
        return localResult
    }

    /**
     * Atomically deletes an LPG / Different Gas Exchange record and safely reverses its linked
     * stock movements while verifying no subsequent transaction becomes negative.
     */
    suspend fun deleteDifferentGasReturn(
        recordId: Long,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Read-only / Guest Demo accounts cannot delete gas exchanges.")
        }
        val deletedRemoteIds = mutableListOf<String>()

        val localResult = db.withTransaction {
            val existing = differentGasReturnDao.getById(recordId)
                ?: return@withTransaction OperationResult.ValidationError("Exchange record not found.")
            if (actor.role == UserRole.STAFF && existing.staffId != actor.id) {
                return@withTransaction OperationResult.ValidationError("Staff can only delete their own exchange entries.")
            }

            val allTxs = txDao.getAllTransactionsOnce()
            val oldLinkedTxs = findLinkedTransactionsForReturn(existing, allTxs)
            val oldLinkedIds = oldLinkedTxs.map { it.id }.toSet()
            val remainingTxs = allTxs.filter { it.id !in oldLinkedIds }
            val openings = openingDao.getAllOpeningsOnce()

            val affectedProducts = oldLinkedTxs.map { it.productId }.toSet()
            val affectedVehicleIds = oldLinkedTxs.mapNotNull { it.vehicleId }.toSet()
            val targetMode = oldLinkedTxs.firstOrNull()?.operatingMode
                ?.let { StockCalculator.normalizeLedgerMode(it) }
                ?: currentLedgerModeOnce()
            for (pid in affectedProducts) {
                val (sFull, sEmpty) = StockCalculator.currentStoreBalance(pid, openings, remainingTxs, operatingMode = targetMode)
                if (sFull < 0 || sEmpty < 0) {
                    return@withTransaction OperationResult.InsufficientStock(
                        title = "Cannot Reverse Exchange",
                        message = "Deleting this exchange would cause negative Store stock (Full=$sFull, Empty=$sEmpty) due to subsequent transactions."
                    )
                }
                for (vid in affectedVehicleIds) {
                    val (vFull, vEmpty) = StockCalculator.currentVehicleBalance(vid, pid, openings, remainingTxs, operatingMode = targetMode)
                    if (vFull < 0 || vEmpty < 0) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Cannot Reverse Exchange",
                            message = "Deleting this exchange would cause negative Vehicle stock (Full=$vFull, Empty=$vEmpty) due to subsequent transactions."
                        )
                    }
                }
            }

            for (oldTx in oldLinkedTxs) {
                oldTx.remoteId?.let { deletedRemoteIds.add(it) }
                txDao.deleteById(oldTx.id)
            }
            differentGasReturnDao.deleteById(existing.id)
            OperationResult.Success("Deleted Gas Exchange and reversed ${oldLinkedTxs.size} stock movement(s).")
        }

        if (localResult is OperationResult.Success) {
            logSecurityEvent(
                eventType = "EXCHANGE_DELETED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Deleted exchange record #$recordId and reversed ${deletedRemoteIds.size} movement(s).",
                isAlert = true
            )
            if (cloudSync != null) {
                deletedRemoteIds.forEach { cloudSync.deleteCloudTransaction(it) }
            }
        }
        return localResult
    }

    private fun findLinkedTransactionsForReturn(
        record: DifferentGasReturnEntity,
        allTxs: List<StockTransactionEntity>
    ): List<StockTransactionEntity> {
        val remoteIds = record.linkedTxRemoteIds
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        if (remoteIds.isNotEmpty()) {
            val matched = allTxs.filter { it.remoteId != null && it.remoteId in remoteIds }
            if (matched.isNotEmpty()) return matched
        }
        // Fallback for legacy V2.3 records created before linkedTxRemoteIds existed
        val allowedTypes = setOf(
            TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_OUT,
            TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN,
            TransactionType.STORE_CUSTOMER_CHANGE_FULL_OUT,
            TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_IN
        )
        return allTxs.filter { tx ->
            tx.type in allowedTypes &&
                tx.businessDate == record.businessDate &&
                tx.staffId == record.staffId &&
                tx.vehicleId == record.vehicleId &&
                tx.customerName.equals(record.customerName, ignoreCase = true) &&
                tx.notes.startsWith("Diff Gas Return") &&
                kotlin.math.abs(tx.timestamp - record.timestamp) <= 10_000L
        }
    }

    private fun serializeDifferentGasLineItems(items: List<DifferentGasLineItem>): String {
        val arr = org.json.JSONArray()
        items.forEach { line ->
            arr.put(org.json.JSONObject().apply {
                put("productId", line.productId)
                put("productName", line.productName)
                put("categoryName", line.categoryName)
                put("quantity", line.quantity)
            })
        }
        return arr.toString()
    }

    /**
     * Reactive Store Stock rows for a given date, isolated to active [operatingMode] ledger.
     */
    fun observeStoreStock(date: String, operatingMode: String? = null): Flow<List<StoreStockRow>> =
        combine(activeProductsFlow, openingsFlow, transactionsFlow, activeLedgerModeFlow) { products, openings, txs, activeMode ->
            val mode = operatingMode?.let { StockCalculator.normalizeLedgerMode(it) } ?: activeMode
            StockCalculator.calculateStoreRowsForDate(date, products, openings, txs, operatingMode = mode)
        }.flowOn(Dispatchers.Default)

    /**
     * Reactive Vehicle Stock rows for a specific vehicle and date, isolated to active [operatingMode] ledger.
     */
    fun observeVehicleStock(vehicleId: Long, date: String, operatingMode: String? = null): Flow<List<VehicleStockRow>> =
        combine(vehiclesFlow, activeProductsFlow, openingsFlow, transactionsFlow, activeLedgerModeFlow) { vehicles, products, openings, txs, activeMode ->
            val vehicle = vehicles.firstOrNull { it.id == vehicleId } ?: return@combine emptyList()
            val mode = operatingMode?.let { StockCalculator.normalizeLedgerMode(it) } ?: activeMode
            StockCalculator.calculateVehicleRowsForDate(date, vehicle, products, openings, txs, operatingMode = mode)
        }.flowOn(Dispatchers.Default)

    /**
     * Reactive Admin Dashboard Summary for a selected date, isolated to active [operatingMode] ledger.
     */
    fun observeDashboardSummary(date: String, operatingMode: String? = null): Flow<DashboardSummary> =
        combine(
            vehiclesFlow,
            activeProductsFlow,
            openingsFlow,
            transactionsFlow,
            activeLedgerModeFlow
        ) { vehicles, products, openings, txs, activeMode ->
            val mode = operatingMode?.let { StockCalculator.normalizeLedgerMode(it) } ?: activeMode
            val scopedTxs = StockCalculator.transactionsForMode(txs, mode)
            val storeRows = StockCalculator.calculateStoreRowsForDate(date, products, openings, scopedTxs, operatingMode = mode)
            val productMap = products.associateBy { it.id }

            val storeFull = storeRows.sumOf { it.storeFullBalance }
            val storeEmpty = storeRows.sumOf { it.storeEmptyBalance }
            val storeDamaged = storeRows.sumOf { it.damagedBalance }
            val todayFullPurchases = storeRows.sumOf { it.fullPurchases }
            val todayEmptyPurchases = storeRows.sumOf { it.emptyPurchases }
            val todayFullDispatch = storeRows.sumOf { it.fullDispatch }
            val todayEmptyDispatch = storeRows.sumOf { it.emptyDispatch }

            val vehicleOverviews = vehicles.map { vehicle ->
                val vRows = StockCalculator.calculateVehicleRowsForDate(
                    date = date,
                    vehicle = vehicle,
                    products = products,
                    openings = openings,
                    transactions = scopedTxs,
                    operatingMode = mode
                )
                VehicleOverview(
                    vehicle = vehicle,
                    totalOldFull = vRows.sumOf { it.oldFull },
                    totalFullReceived = vRows.sumOf { it.fullReceived },
                    totalFull = vRows.sumOf { it.totalFull },
                    totalCustomerSales = vRows.sumOf { it.customerSales },
                    totalFullBalance = vRows.sumOf { it.fullBalance },
                    totalOldEmpty = vRows.sumOf { it.oldEmpty },
                    totalCustomerEmptyReceived = vRows.sumOf { it.customerEmptyReceived },
                    totalEmptyReturnedToStore = vRows.sumOf { it.emptyReturnedToStore },
                    totalEmptyBalance = vRows.sumOf { it.emptyBalance },
                    totalComplaintReplaced = vRows.sumOf { it.complaintReplaced },
                    totalFullTransferredOut = vRows.sumOf { it.fullTransferredOut },
                    totalEmptyTransferredOut = vRows.sumOf { it.emptyTransferredOut },
                    totalFullReturnedToStore = vRows.sumOf { it.fullReturnedToStore },
                    totalDamagedBalance = vRows.sumOf { it.damagedBalance }
                )
            }

            val allVehiclesFull = vehicleOverviews.sumOf { it.totalFullBalance }
            val allVehiclesEmpty = vehicleOverviews.sumOf { it.totalEmptyBalance }
            val allVehiclesDamaged = vehicleOverviews.sumOf { it.totalDamagedBalance }
            val todaySales = vehicleOverviews.sumOf { it.totalCustomerSales }

            val dayTxs = scopedTxs
                .filter { it.businessDate == date }
                .mapNotNull { tx ->
                    val product = productMap[tx.productId] ?: return@mapNotNull null
                    TransactionDisplayItem(
                        transaction = tx,
                        productName = product.name,
                        productCategory = product.category
                    )
                }
            val recentTxs = dayTxs.take(30)
            val storeActivityTxs = dayTxs.filter { it.transaction.type.isStoreLevel }

            DashboardSummary(
                selectedDate = date,
                totalFullCylinders = storeFull + allVehiclesFull,
                totalEmptyCylinders = storeEmpty + allVehiclesEmpty,
                storeFullBalance = storeFull,
                storeEmptyBalance = storeEmpty,
                allVehiclesFullBalance = allVehiclesFull,
                allVehiclesEmptyBalance = allVehiclesEmpty,
                todayFullPurchases = todayFullPurchases,
                todayEmptyPurchases = todayEmptyPurchases,
                todayFullDispatch = todayFullDispatch,
                todayEmptyDispatch = todayEmptyDispatch,
                todaySales = todaySales,
                vehicleOverviews = vehicleOverviews,
                recentTransactions = recentTxs,
                pendingDeliveryCylinders = allVehiclesFull,
                activeDeliveryVehiclesCount = vehicleOverviews.count { it.totalFullBalance > 0 },
                todayStoreActivityCount = storeActivityTxs.size,
                recentStoreActivity = storeActivityTxs.take(6),
                storeDamagedBalance = storeDamaged,
                allVehiclesDamagedBalance = allVehiclesDamaged
            )
        }.flowOn(Dispatchers.Default)

    /**
     * Records a stock transaction atomically while strictly preventing negative stock.
     */
    suspend fun recordTransaction(
        businessDate: String,
        type: TransactionType,
        productId: Long,
        vehicleId: Long?,
        actor: UserAccountEntity,
        quantity: Int,
        notes: String,
        purchaseCompanyName: String = "",
        customerName: String = "",
        idempotencyKey: String? = null,
        timestampOverrideMs: Long? = null,
        operatingMode: String? = null
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Read-only / Guest Demo accounts cannot modify stock.")
        }
        if (quantity <= 0 || quantity > 100000) {
            return OperationResult.ValidationError("Quantity must be between 1 and 100,000.")
        }

        val sanitizedKey = idempotencyKey?.trim()
            ?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            ?.take(120)
            ?.takeIf { it.isNotBlank() }
        val remoteId = sanitizedKey ?: CloudSyncRepository.generateRemoteTxId()
        var insertedEntity: StockTransactionEntity? = null
        var productNameLabel = ""

        val localResult = db.withTransaction {
            if (sanitizedKey != null && txDao.getTransactionByRemoteId(remoteId) != null) {
                return@withTransaction OperationResult.ValidationError(
                    "Duplicate transaction blocked: this operation was already recorded."
                )
            }
            val product = productDao.getProductById(productId)
                ?: return@withTransaction OperationResult.ValidationError("Selected product not found.")

            val vehicle = if (vehicleId != null) {
                vehicleDao.getVehicleById(vehicleId)
                    ?: return@withTransaction OperationResult.ValidationError("Selected vehicle not found.")
            } else {
                null
            }

            if (type.isVehicleLevel && vehicle == null) {
                return@withTransaction OperationResult.ValidationError("Please select a vehicle for this transaction.")
            }

            val activeMode = operatingMode?.let { StockCalculator.normalizeLedgerMode(it) } ?: currentLedgerModeOnce()
            val openings = openingDao.getOpeningsByModeOnce(activeMode)
            val allTxs = txDao.getTransactionsByModeOnce(activeMode)

            val (liveStoreFull, liveStoreEmpty) = StockCalculator.currentStoreBalance(
                productId = productId,
                openings = openings,
                transactions = allTxs,
                operatingMode = activeMode
            )
            val (liveVehicleFull, liveVehicleEmpty) = if (vehicle != null) {
                StockCalculator.currentVehicleBalance(
                    vehicleId = vehicle.id,
                    productId = productId,
                    openings = openings,
                    transactions = allTxs,
                    operatingMode = activeMode
                )
            } else {
                0 to 0
            }
            val liveStoreDamaged = StockCalculator.currentStoreDamagedBalance(productId, allTxs, operatingMode = activeMode)
            val liveVehicleDamaged = if (vehicle != null) {
                StockCalculator.currentVehicleDamagedBalance(vehicle.id, productId, allTxs, operatingMode = activeMode)
            } else {
                0
            }

            val productLabel = "${product.category.displayName} • ${product.name}"
            productNameLabel = product.name

            when (type) {
                TransactionType.VEHICLE_FULL_RECEIVED -> {
                    if (liveStoreFull < quantity) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Insufficient Store Full Stock",
                            message = "Cannot dispatch $quantity × $productLabel to ${vehicle!!.name}.\n\nAvailable Store Full Balance: $liveStoreFull"
                        )
                    }
                }
                TransactionType.STORE_FULL_DISPATCH_DIRECT,
                TransactionType.STORE_CUSTOMER_CHANGE_FULL_OUT,
                TransactionType.STORE_ADJUST_FULL_OUT -> {
                    if (liveStoreFull < quantity) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Insufficient Store Full Stock",
                            message = "Cannot dispatch/deduct $quantity × $productLabel.\n\nAvailable Store Full Balance: $liveStoreFull"
                        )
                    }
                }
                TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE,
                TransactionType.STORE_EMPTY_DISPATCH,
                TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_OUT,
                TransactionType.STORE_ADJUST_EMPTY_OUT -> {
                    if (liveStoreEmpty < quantity) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Insufficient Store Empty Stock",
                            message = "Cannot dispatch/replace $quantity × $productLabel empty cylinders.\n\nAvailable Store Empty Balance: $liveStoreEmpty"
                        )
                    }
                }
                TransactionType.STORE_DAMAGED_REMOVE -> {
                    if (liveStoreDamaged < quantity) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Insufficient Store Damaged Stock",
                            message = "Cannot resolve $quantity damaged $productLabel cylinders.\n\nTracked Store Damaged Balance: $liveStoreDamaged"
                        )
                    }
                }
                TransactionType.VEHICLE_FULL_RETURN_TO_STORE,
                TransactionType.VEHICLE_CUSTOMER_SALE,
                TransactionType.VEHICLE_NEW_CUSTOMER_SALE,
                TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE,
                TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_OUT,
                TransactionType.VEHICLE_TRANSFER_FULL_OUT,
                TransactionType.VEHICLE_ADJUST_FULL_OUT -> {
                    if (liveVehicleFull < quantity) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Insufficient Vehicle Full Stock",
                            message = "${vehicle!!.name} does not have enough full cylinders for $productLabel.\n\nAvailable Vehicle Full Balance: $liveVehicleFull, Requested: $quantity"
                        )
                    }
                }
                TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,
                TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_OUT,
                TransactionType.VEHICLE_TRANSFER_EMPTY_OUT,
                TransactionType.VEHICLE_ADJUST_EMPTY_OUT -> {
                    if (liveVehicleEmpty < quantity) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Insufficient Vehicle Empty Stock",
                            message = "${vehicle!!.name} cannot move $quantity empty $productLabel cylinders.\n\nAvailable Vehicle Empty Balance: $liveVehicleEmpty"
                        )
                    }
                }
                TransactionType.VEHICLE_DAMAGED_REMOVE -> {
                    if (liveVehicleDamaged < quantity) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Insufficient Vehicle Damaged Stock",
                            message = "${vehicle!!.name} cannot resolve $quantity damaged $productLabel cylinders.\n\nTracked Vehicle Damaged Balance: $liveVehicleDamaged"
                        )
                    }
                }
                else -> Unit
            }

            val resolvedMode = operatingMode?.let { StockCalculator.normalizeLedgerMode(it) } ?: currentLedgerModeOnce()
            val newEntity = StockTransactionEntity(
                businessDate = businessDate,
                timestamp = timestampOverrideMs ?: System.currentTimeMillis(),
                type = type,
                productId = productId,
                vehicleId = vehicle?.id,
                vehicleName = vehicle?.name,
                staffId = actor.id,
                staffName = actor.displayName,
                quantity = quantity,
                purchaseCompanyName = GasNamingSanitizer.sanitizeCompanyOrProductName(purchaseCompanyName).take(120),
                customerName = customerName.trim().take(120),
                notes = notes.trim().take(300),
                remoteId = remoteId,
                operatingMode = resolvedMode
            )
            val rowId = txDao.insert(newEntity)
            insertedEntity = newEntity.copy(id = rowId)
            OperationResult.Success("Recorded $quantity × $productNameLabel (${type.label}).")
        }

        val txToSync = insertedEntity
        if (localResult is OperationResult.Success && txToSync != null) {
            if (txToSync.purchaseCompanyName.isNotBlank()) {
                ensureSupplierSavedFromPurchase(txToSync.purchaseCompanyName)
            }
            if (cloudSync != null) {
                val cloudResult = cloudSync.pushTransaction(txToSync)
                if (cloudResult.isFailure) {
                    return OperationResult.Success(
                        "Saved $quantity × $productNameLabel locally (will sync when online)."
                    )
                }
            }
        }
        return localResult
    }

    /**
     * Atomically records a batch of transactions across multiple products/categories in one database
     * transaction while strictly preventing negative stock on any Store or Vehicle cylinder balance.
     */
    suspend fun recordBatchTransactions(
        businessDate: String,
        type: TransactionType,
        vehicleId: Long?,
        actor: UserAccountEntity,
        items: List<BatchProductEntry>,
        notes: String = "",
        purchaseCompanyName: String = "",
        customerName: String = "",
        idempotencyKey: String? = null
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Read-only / Guest Demo accounts cannot modify stock.")
        }
        val mergedItems = items
            .filter { it.quantity > 0 || it.emptyCollectedNow > 0 }
            .groupBy { it.productId }
            .map { (prodId, entries) ->
                BatchProductEntry(
                    productId = prodId,
                    quantity = entries.sumOf { it.quantity },
                    emptyCollectedNow = entries.sumOf { it.emptyCollectedNow }
                )
            }
        if (mergedItems.isEmpty()) {
            return OperationResult.ValidationError("Select at least one product with quantity greater than 0.")
        }
        for (entry in mergedItems) {
            if (entry.quantity <= 0 || entry.quantity > 100000) {
                return OperationResult.ValidationError("Each product quantity must be between 1 and 100,000.")
            }
            if (entry.emptyCollectedNow < 0 || entry.emptyCollectedNow > 100000) {
                return OperationResult.ValidationError("Collected empty quantity must be between 0 and 100,000.")
            }
        }

        val sanitizedBatchKey = idempotencyKey?.trim()
            ?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            ?.take(96)
            ?.takeIf { it.isNotBlank() }
        val insertedEntities = mutableListOf<StockTransactionEntity>()
        var summaryMessage = ""

        val localResult = db.withTransaction {
            if (sanitizedBatchKey != null) {
                val firstExpectedRemoteId = "${sanitizedBatchKey}_0"
                if (txDao.getTransactionByRemoteId(firstExpectedRemoteId) != null) {
                    return@withTransaction OperationResult.ValidationError(
                        "Duplicate batch transaction blocked: this operation was already recorded."
                    )
                }
            }
            val vehicle = if (vehicleId != null) {
                vehicleDao.getVehicleById(vehicleId)
                    ?: return@withTransaction OperationResult.ValidationError("Selected vehicle not found.")
            } else {
                null
            }
            if (type.isVehicleLevel && vehicle == null) {
                return@withTransaction OperationResult.ValidationError("Please select a vehicle for this transaction.")
            }

            val activeMode = currentLedgerModeOnce()
            val openings = openingDao.getOpeningsByModeOnce(activeMode)
            val allTxs = txDao.getTransactionsByModeOnce(activeMode)
            val cleanCompany = GasNamingSanitizer.sanitizeCompanyOrProductName(purchaseCompanyName).take(120)
            val cleanCustomer = customerName.trim().take(120)
            val cleanNotes = notes.trim().take(300)
            val nowMs = System.currentTimeMillis()
            var offsetMs = 0L

            val validatedEntries = mutableListOf<Pair<ProductEntity, BatchProductEntry>>()
            for (entry in mergedItems) {
                val product = productDao.getProductById(entry.productId)
                    ?: return@withTransaction OperationResult.ValidationError("Selected product (ID ${entry.productId}) not found.")
                val productLabel = "${product.category.displayName} • ${product.name}"

                val (liveStoreFull, liveStoreEmpty) = StockCalculator.currentStoreBalance(
                    productId = product.id,
                    openings = openings,
                    transactions = allTxs,
                    operatingMode = activeMode
                )
                val (liveVehicleFull, liveVehicleEmpty) = if (vehicle != null) {
                    StockCalculator.currentVehicleBalance(
                        vehicleId = vehicle.id,
                        productId = product.id,
                        openings = openings,
                        transactions = allTxs,
                        operatingMode = activeMode
                    )
                } else {
                    0 to 0
                }

                when (type) {
                    TransactionType.VEHICLE_FULL_RECEIVED -> {
                        if (liveStoreFull < entry.quantity) {
                            return@withTransaction OperationResult.InsufficientStock(
                                title = "Insufficient Store Full Stock",
                                message = "Cannot dispatch ${entry.quantity} × $productLabel to ${vehicle!!.name}.\n\nAvailable Store Full Balance: $liveStoreFull"
                            )
                        }
                    }
                    TransactionType.STORE_FULL_DISPATCH_DIRECT,
                    TransactionType.STORE_CUSTOMER_CHANGE_FULL_OUT,
                    TransactionType.STORE_ADJUST_FULL_OUT -> {
                        if (liveStoreFull < entry.quantity) {
                            return@withTransaction OperationResult.InsufficientStock(
                                title = "Insufficient Store Full Stock",
                                message = "Cannot dispatch/deduct ${entry.quantity} × $productLabel.\n\nAvailable Store Full Balance: $liveStoreFull"
                            )
                        }
                    }
                    TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE,
                    TransactionType.STORE_EMPTY_DISPATCH,
                    TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_OUT,
                    TransactionType.STORE_ADJUST_EMPTY_OUT -> {
                        if (liveStoreEmpty < entry.quantity) {
                            return@withTransaction OperationResult.InsufficientStock(
                                title = "Insufficient Store Empty Stock",
                                message = "Cannot dispatch/replace ${entry.quantity} × $productLabel empty cylinders.\n\nAvailable Store Empty Balance: $liveStoreEmpty"
                            )
                        }
                    }
                    TransactionType.VEHICLE_FULL_RETURN_TO_STORE,
                    TransactionType.VEHICLE_CUSTOMER_SALE,
                    TransactionType.VEHICLE_NEW_CUSTOMER_SALE,
                    TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE,
                    TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_OUT,
                    TransactionType.VEHICLE_TRANSFER_FULL_OUT,
                    TransactionType.VEHICLE_ADJUST_FULL_OUT -> {
                        if (liveVehicleFull < entry.quantity) {
                            return@withTransaction OperationResult.InsufficientStock(
                                title = "Insufficient Vehicle Full Stock",
                                message = "${vehicle!!.name} does not have enough full cylinders for $productLabel.\n\nAvailable Vehicle Full Balance: $liveVehicleFull, Requested: ${entry.quantity}"
                            )
                        }
                    }
                    TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,
                    TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_OUT,
                    TransactionType.VEHICLE_TRANSFER_EMPTY_OUT,
                    TransactionType.VEHICLE_ADJUST_EMPTY_OUT -> {
                        if (liveVehicleEmpty < entry.quantity) {
                            return@withTransaction OperationResult.InsufficientStock(
                                title = "Insufficient Vehicle Empty Stock",
                                message = "${vehicle!!.name} cannot move ${entry.quantity} empty $productLabel cylinders.\n\nAvailable Vehicle Empty Balance: $liveVehicleEmpty"
                            )
                        }
                    }
                    else -> Unit
                }

                validatedEntries.add(product to entry)
            }

            validatedEntries.forEachIndexed { idx, (product, entry) ->
                val itemRemoteId = if (sanitizedBatchKey != null) {
                    "${sanitizedBatchKey}_$idx"
                } else {
                    CloudSyncRepository.generateRemoteTxId()
                }
                val newEntity = StockTransactionEntity(
                    businessDate = businessDate,
                    timestamp = nowMs + offsetMs++,
                    type = type,
                    productId = product.id,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    quantity = entry.quantity,
                    purchaseCompanyName = cleanCompany,
                    customerName = cleanCustomer,
                    notes = cleanNotes,
                    remoteId = itemRemoteId,
                    operatingMode = activeMode
                )
                val rowId = txDao.insert(newEntity)
                insertedEntities.add(newEntity.copy(id = rowId))

                if (type == TransactionType.VEHICLE_CUSTOMER_SALE && entry.emptyCollectedNow > 0 && vehicle != null) {
                    val emptyEntity = StockTransactionEntity(
                        businessDate = businessDate,
                        timestamp = nowMs + offsetMs++,
                        type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                        productId = product.id,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        quantity = entry.emptyCollectedNow,
                        purchaseCompanyName = "",
                        customerName = cleanCustomer,
                        notes = cleanNotes,
                        remoteId = CloudSyncRepository.generateRemoteTxId(),
                        operatingMode = activeMode
                    )
                    val empRowId = txDao.insert(emptyEntity)
                    insertedEntities.add(emptyEntity.copy(id = empRowId))
                }
            }

            val totalQty = mergedItems.sumOf { it.quantity }
            summaryMessage = if (validatedEntries.size == 1) {
                val prodName = validatedEntries.first().first.name
                "Recorded $totalQty × $prodName (${type.label})."
            } else {
                "Saved ${validatedEntries.size} products ($totalQty total cylinders) for ${type.label}."
            }
            OperationResult.Success(summaryMessage)
        }

        if (localResult is OperationResult.Success && insertedEntities.isNotEmpty()) {
            val purchaseCompany = insertedEntities.firstOrNull { it.purchaseCompanyName.isNotBlank() }?.purchaseCompanyName
            if (!purchaseCompany.isNullOrBlank()) {
                ensureSupplierSavedFromPurchase(purchaseCompany)
            }
            if (cloudSync != null) {
                val batchSyncResult = cloudSync.pushTransactionsBatchAtomic(insertedEntities)
                if (batchSyncResult.isFailure) {
                    return OperationResult.Success("$summaryMessage Saved locally (will sync when online).")
                }
            }
        }
        return localResult
    }

    /**
     * Atomically records Customer Product Change (Full -> Full, Empty -> Empty) or Customer Empty Return
     * for either a Vehicle (Staff or Admin) or the Main Store (Admin, vehicleId == null).
     * Strictly prevents negative balances on the outgoing cylinder product.
     */
    suspend fun recordCustomerProductChange(
        businessDate: String,
        mode: CustomerChangeMode,
        returnedProductId: Long,
        givenProductId: Long?,
        vehicleId: Long?,
        actor: UserAccountEntity,
        quantity: Int,
        customerName: String = "",
        notes: String = ""
    ): OperationResult {
        if (quantity <= 0 || quantity > 100000) {
            return OperationResult.ValidationError("Quantity must be between 1 and 100,000.")
        }
        val givenList = if (mode == CustomerChangeMode.RETURN_EMPTY) {
            emptyList()
        } else {
            val targetGivenId = givenProductId
                ?: return OperationResult.ValidationError("Please select the replacement product to give to the customer.")
            listOf(CustomerExchangeItem(targetGivenId, quantity))
        }
        return recordMultiCustomerProductChange(
            businessDate = businessDate,
            mode = mode,
            returnedItems = listOf(CustomerExchangeItem(returnedProductId, quantity)),
            givenItems = givenList,
            vehicleId = vehicleId,
            actor = actor,
            customerName = customerName,
            notes = notes
        )
    }

    /**
     * Atomically records multi-product Customer Cylinder Exchange (Full -> Full, Empty -> Empty)
     * or multi-product Customer Return Empty across any categories for either Vehicle or Main Store.
     */
    suspend fun recordMultiCustomerProductChange(
        businessDate: String,
        mode: CustomerChangeMode,
        returnedItems: List<CustomerExchangeItem>,
        givenItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        actor: UserAccountEntity,
        customerName: String = "",
        notes: String = ""
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Read-only / Guest Demo accounts cannot modify stock.")
        }
        val mergedReturned = returnedItems
            .filter { it.quantity > 0 }
            .groupBy { it.productId }
            .map { (prodId, items) -> CustomerExchangeItem(prodId, items.sumOf { it.quantity }) }

        val mergedGiven = if (mode == CustomerChangeMode.RETURN_EMPTY) {
            emptyList()
        } else {
            givenItems
                .filter { it.quantity > 0 }
                .groupBy { it.productId }
                .map { (prodId, items) -> CustomerExchangeItem(prodId, items.sumOf { it.quantity }) }
        }

        if (mergedReturned.isEmpty()) {
            return OperationResult.ValidationError("Select at least one returned cylinder with quantity greater than 0.")
        }
        for (item in mergedReturned + mergedGiven) {
            if (item.quantity <= 0 || item.quantity > 100000) {
                return OperationResult.ValidationError("Each cylinder quantity must be between 1 and 100,000.")
            }
        }
        if (mode != CustomerChangeMode.RETURN_EMPTY && mergedGiven.isEmpty()) {
            return OperationResult.ValidationError("Select at least one replacement cylinder to give to the customer.")
        }

        val cleanCustomer = customerName.trim().take(120)
        val cleanNote = notes.trim()
        val noteSuffix = if (cleanNote.isNotBlank()) " • $cleanNote" else ""
        val insertedEntities = mutableListOf<StockTransactionEntity>()
        var summaryMessage = ""

        val localResult = db.withTransaction {
            val vehicle = if (vehicleId != null) {
                vehicleDao.getVehicleById(vehicleId)
                    ?: return@withTransaction OperationResult.ValidationError("Selected vehicle not found.")
            } else {
                null
            }
            val scopeLabel = vehicle?.name ?: "Main Store"

            val productMap = mutableMapOf<Long, ProductEntity>()
            for (item in mergedReturned + mergedGiven) {
                if (!productMap.containsKey(item.productId)) {
                    val prod = productDao.getProductById(item.productId)
                        ?: return@withTransaction OperationResult.ValidationError("Product (ID ${item.productId}) not found.")
                    productMap[item.productId] = prod
                }
            }

            val activeMode = currentLedgerModeOnce()
            if (mode == CustomerChangeMode.RETURN_EMPTY) {
                val returnType = if (vehicle != null) {
                    TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER
                } else {
                    TransactionType.STORE_EMPTY_FROM_CUSTOMER
                }
                val nowMs = System.currentTimeMillis()
                mergedReturned.forEachIndexed { idx, item ->
                    val entity = StockTransactionEntity(
                        businessDate = businessDate,
                        timestamp = nowMs + idx,
                        type = returnType,
                        productId = item.productId,
                        vehicleId = vehicle?.id,
                        vehicleName = vehicle?.name,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        quantity = item.quantity,
                        customerName = cleanCustomer,
                        notes = buildString {
                            append("Customer Return Empty")
                            if (cleanNote.isNotBlank()) append(" • $cleanNote")
                        }.take(300),
                        remoteId = CloudSyncRepository.generateRemoteTxId(),
                        operatingMode = activeMode
                    )
                    val id = txDao.insert(entity)
                    insertedEntities.add(entity.copy(id = id))
                }
                val totalRet = mergedReturned.sumOf { it.quantity }
                summaryMessage = if (mergedReturned.size == 1) {
                    val prodName = productMap[mergedReturned.first().productId]?.name ?: "Cylinder"
                    "Customer Return Empty ($scopeLabel): $totalRet × $prodName."
                } else {
                    "Customer Return Empty ($scopeLabel): ${mergedReturned.size} products ($totalRet empty)."
                }
                return@withTransaction OperationResult.Success(summaryMessage)
            }

            val openings = openingDao.getOpeningsByModeOnce(activeMode)
            val allTxs = txDao.getTransactionsByModeOnce(activeMode)
            val returnedByProduct = mergedReturned.associate { it.productId to it.quantity }

            for (item in mergedGiven) {
                val givenProd = productMap[item.productId]!!
                val (availFull, availEmpty) = if (vehicle != null) {
                    StockCalculator.currentVehicleBalance(
                        vehicleId = vehicle.id,
                        productId = givenProd.id,
                        openings = openings,
                        transactions = allTxs,
                        operatingMode = activeMode
                    )
                } else {
                    StockCalculator.currentStoreBalance(
                        productId = givenProd.id,
                        openings = openings,
                        transactions = allTxs,
                        operatingMode = activeMode
                    )
                }
                val sameReturnedQty = returnedByProduct[givenProd.id] ?: 0
                val givenLabel = "${givenProd.category.displayName} • ${givenProd.name}"

                if (mode == CustomerChangeMode.FULL_TO_FULL) {
                    val effectiveAvail = availFull + sameReturnedQty
                    if (effectiveAvail < item.quantity) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Insufficient Full Stock",
                            message = "$scopeLabel does not have ${item.quantity} Full $givenLabel to give in Full → Full exchange.\n\nAvailable Full: $availFull"
                        )
                    }
                } else if (mode == CustomerChangeMode.EMPTY_TO_EMPTY) {
                    val effectiveAvail = availEmpty + sameReturnedQty
                    if (effectiveAvail < item.quantity) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Insufficient Empty Stock",
                            message = "$scopeLabel does not have ${item.quantity} Empty $givenLabel to give in Empty → Empty exchange.\n\nAvailable Empty: $availEmpty"
                        )
                    }
                }
            }

            val (inType, outType, modeTag) = when {
                mode == CustomerChangeMode.FULL_TO_FULL && vehicle != null -> Triple(
                    TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_IN,
                    TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_OUT,
                    "Full→Full Change"
                )
                mode == CustomerChangeMode.FULL_TO_FULL && vehicle == null -> Triple(
                    TransactionType.STORE_CUSTOMER_CHANGE_FULL_IN,
                    TransactionType.STORE_CUSTOMER_CHANGE_FULL_OUT,
                    "Store Full→Full Change"
                )
                mode == CustomerChangeMode.EMPTY_TO_EMPTY && vehicle != null -> Triple(
                    TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN,
                    TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_OUT,
                    "Empty→Empty Change"
                )
                else -> Triple(
                    TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_IN,
                    TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_OUT,
                    "Store Empty→Empty Change"
                )
            }

            val retDesc = mergedReturned.joinToString(", ") { "${it.quantity}×${productMap[it.productId]?.name ?: ""}" }
            val givDesc = mergedGiven.joinToString(", ") { "${it.quantity}×${productMap[it.productId]?.name ?: ""}" }
            val nowMs = System.currentTimeMillis()
            var offsetMs = 0L

            mergedReturned.forEach { item ->
                val prod = productMap[item.productId]!!
                val inEntity = StockTransactionEntity(
                    businessDate = businessDate,
                    timestamp = nowMs + offsetMs++,
                    type = inType,
                    productId = prod.id,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    quantity = item.quantity,
                    customerName = cleanCustomer,
                    notes = "$modeTag: In $retDesc → Out $givDesc$noteSuffix".take(300),
                    remoteId = CloudSyncRepository.generateRemoteTxId(),
                    operatingMode = activeMode
                )
                val inId = txDao.insert(inEntity)
                insertedEntities.add(inEntity.copy(id = inId))
            }

            mergedGiven.forEach { item ->
                val prod = productMap[item.productId]!!
                val outEntity = StockTransactionEntity(
                    businessDate = businessDate,
                    timestamp = nowMs + offsetMs++,
                    type = outType,
                    productId = prod.id,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    quantity = item.quantity,
                    customerName = cleanCustomer,
                    notes = "$modeTag: Out $givDesc ← In $retDesc$noteSuffix".take(300),
                    remoteId = CloudSyncRepository.generateRemoteTxId(),
                    operatingMode = activeMode
                )
                val outId = txDao.insert(outEntity)
                insertedEntities.add(outEntity.copy(id = outId))
            }

            val totalIn = mergedReturned.sumOf { it.quantity }
            val totalOut = mergedGiven.sumOf { it.quantity }
            summaryMessage = if (mergedReturned.size == 1 && mergedGiven.size == 1) {
                "$modeTag ($scopeLabel): $retDesc → $givDesc."
            } else {
                "$modeTag ($scopeLabel): In ${mergedReturned.size} items ($totalIn cyl) → Out ${mergedGiven.size} items ($totalOut cyl)."
            }
            OperationResult.Success(summaryMessage)
        }

        if (localResult is OperationResult.Success && cloudSync != null && insertedEntities.isNotEmpty()) {
            var anySyncFailed = false
            for (tx in insertedEntities) {
                if (cloudSync.pushTransaction(tx).isFailure) {
                    anySyncFailed = true
                }
            }
            if (anySyncFailed) {
                return OperationResult.Success("$summaryMessage Saved locally (will sync when online).")
            }
        }
        return localResult
    }

    /**
     * Records Customer Sale and optional immediate Customer Empty Return atomically.
     */
    suspend fun recordCustomerSaleWithEmpty(
        businessDate: String,
        productId: Long,
        vehicleId: Long,
        actor: UserAccountEntity,
        saleQty: Int,
        emptyCollectedNow: Int,
        customerName: String,
        notes: String
    ): OperationResult {
        val saleRes = recordTransaction(
            businessDate = businessDate,
            type = TransactionType.VEHICLE_CUSTOMER_SALE,
            productId = productId,
            vehicleId = vehicleId,
            actor = actor,
            quantity = saleQty,
            notes = notes,
            customerName = customerName
        )
        if (saleRes !is OperationResult.Success || emptyCollectedNow <= 0) {
            return saleRes
        }
        val emptyRes = recordTransaction(
            businessDate = businessDate,
            type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
            productId = productId,
            vehicleId = vehicleId,
            actor = actor,
            quantity = emptyCollectedNow,
            notes = notes,
            customerName = customerName
        )
        return if (emptyRes is OperationResult.Success) {
            val pendingDelta = saleQty - emptyCollectedNow
            val pendingSuffix = when {
                pendingDelta > 0 -> " • Pending +$pendingDelta empty"
                pendingDelta < 0 -> " • Extra ${-pendingDelta} empty settled"
                else -> " • Settled"
            }
            OperationResult.Success("Recorded Sale $saleQty & Empty Collected $emptyCollectedNow$pendingSuffix.")
        } else {
            emptyRes
        }
    }

    /**
     * Atomically transfers Full and/or Empty cylinders directly from [sourceVehicleId] to [targetVehicleId].
     * Supports optional Extra Full / Extra Empty cylinders collected and auto-sums total movement:
     * - When no extra cylinders are entered, records standard transfer note with no extra mention.
     * - When extra cylinders are entered, auto-sums Base + Extra and records explicit extra details.
     */
    suspend fun transferBetweenVehicles(
        businessDate: String,
        sourceVehicleId: Long,
        targetVehicleId: Long,
        productId: Long,
        fullQuantity: Int,
        emptyQuantity: Int,
        actor: UserAccountEntity,
        notes: String = "",
        extraFullQuantity: Int = 0,
        extraEmptyQuantity: Int = 0
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Read-only / Guest Demo accounts cannot transfer stock.")
        }
        if (sourceVehicleId == targetVehicleId) {
            return OperationResult.ValidationError("Source and destination vehicles must be different.")
        }
        if (fullQuantity < 0 || emptyQuantity < 0 || extraFullQuantity < 0 || extraEmptyQuantity < 0) {
            return OperationResult.ValidationError("Cylinder quantities cannot be negative.")
        }
        val totalFull = fullQuantity + extraFullQuantity
        val totalEmpty = emptyQuantity + extraEmptyQuantity
        if ((totalFull + totalEmpty) <= 0) {
            return OperationResult.ValidationError("Enter at least 1 Full or Empty cylinder to transfer.")
        }
        if (totalFull > 100000 || totalEmpty > 100000) {
            return OperationResult.ValidationError("Transfer quantity must be 100,000 or less.")
        }

        val insertedEntities = mutableListOf<StockTransactionEntity>()
        var summaryMessage = ""

        val localResult = db.withTransaction {
            val product = productDao.getProductById(productId)
                ?: return@withTransaction OperationResult.ValidationError("Selected product not found.")
            val sourceVehicle = vehicleDao.getVehicleById(sourceVehicleId)
                ?: return@withTransaction OperationResult.ValidationError("Source vehicle not found.")
            val targetVehicle = vehicleDao.getVehicleById(targetVehicleId)
                ?: return@withTransaction OperationResult.ValidationError("Destination vehicle not found.")

            val activeMode = currentLedgerModeOnce()
            val openings = openingDao.getOpeningsByModeOnce(activeMode)
            val allTxs = txDao.getTransactionsByModeOnce(activeMode)
            val (liveSourceFull, liveSourceEmpty) = StockCalculator.currentVehicleBalance(
                vehicleId = sourceVehicle.id,
                productId = product.id,
                openings = openings,
                transactions = allTxs,
                operatingMode = activeMode
            )

            val productLabel = "${product.category.displayName} • ${product.name}"
            if (totalFull > liveSourceFull) {
                return@withTransaction OperationResult.InsufficientStock(
                    title = "Insufficient Vehicle Full Stock",
                    message = "${sourceVehicle.name} does not have $totalFull Full $productLabel cylinders to transfer.\n\nAvailable Full: $liveSourceFull"
                )
            }
            if (totalEmpty > liveSourceEmpty) {
                return@withTransaction OperationResult.InsufficientStock(
                    title = "Insufficient Vehicle Empty Stock",
                    message = "${sourceVehicle.name} does not have $totalEmpty Empty $productLabel cylinders to transfer.\n\nAvailable Empty: $liveSourceEmpty"
                )
            }

            val cleanNote = notes.trim()
            val hasExtraFull = extraFullQuantity > 0
            val hasExtraEmpty = extraEmptyQuantity > 0
            val fullExtraSuffix = if (hasExtraFull) " (Base $fullQuantity + Extra $extraFullQuantity = $totalFull)" else ""
            val emptyExtraSuffix = if (hasExtraEmpty) " (Base $emptyQuantity + Extra $extraEmptyQuantity = $totalEmpty)" else ""
            val noteSuffix = if (cleanNote.isNotBlank()) " • $cleanNote" else ""
            val nowMs = System.currentTimeMillis()

            suspend fun insertPair(
                outType: TransactionType,
                inType: TransactionType,
                label: String,
                qty: Int,
                extraTag: String,
                offsetMs: Long
            ) {
                val outEntity = StockTransactionEntity(
                    businessDate = businessDate,
                    timestamp = nowMs + offsetMs,
                    type = outType,
                    productId = product.id,
                    vehicleId = sourceVehicle.id,
                    vehicleName = sourceVehicle.name,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    quantity = qty,
                    notes = "Transfer $label → ${targetVehicle.name}$extraTag$noteSuffix".take(300),
                    remoteId = CloudSyncRepository.generateRemoteTxId(),
                    operatingMode = activeMode
                )
                val outId = txDao.insert(outEntity)
                insertedEntities.add(outEntity.copy(id = outId))

                val inEntity = StockTransactionEntity(
                    businessDate = businessDate,
                    timestamp = nowMs + offsetMs + 1L,
                    type = inType,
                    productId = product.id,
                    vehicleId = targetVehicle.id,
                    vehicleName = targetVehicle.name,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    quantity = qty,
                    notes = "Transfer $label ← ${sourceVehicle.name}$extraTag$noteSuffix".take(300),
                    remoteId = CloudSyncRepository.generateRemoteTxId(),
                    operatingMode = activeMode
                )
                val inId = txDao.insert(inEntity)
                insertedEntities.add(inEntity.copy(id = inId))
            }

            if (totalFull > 0) {
                insertPair(
                    outType = TransactionType.VEHICLE_TRANSFER_FULL_OUT,
                    inType = TransactionType.VEHICLE_TRANSFER_FULL_IN,
                    label = "Full",
                    qty = totalFull,
                    extraTag = fullExtraSuffix,
                    offsetMs = 0L
                )
            }
            if (totalEmpty > 0) {
                insertPair(
                    outType = TransactionType.VEHICLE_TRANSFER_EMPTY_OUT,
                    inType = TransactionType.VEHICLE_TRANSFER_EMPTY_IN,
                    label = "Empty",
                    qty = totalEmpty,
                    extraTag = emptyExtraSuffix,
                    offsetMs = 2L
                )
            }

            val parts = buildList {
                if (totalFull > 0) {
                    add(if (hasExtraFull) "$totalFull Full (+$extraFullQuantity Extra)" else "$totalFull Full")
                }
                if (totalEmpty > 0) {
                    add(if (hasExtraEmpty) "$totalEmpty Empty (+$extraEmptyQuantity Extra)" else "$totalEmpty Empty")
                }
            }.joinToString(" & ")
            summaryMessage = "Transferred $parts ${product.name}: ${sourceVehicle.name} → ${targetVehicle.name}."
            OperationResult.Success(summaryMessage)
        }

        if (localResult is OperationResult.Success && cloudSync != null && insertedEntities.isNotEmpty()) {
            var anySyncFailed = false
            for (tx in insertedEntities) {
                if (cloudSync.pushTransaction(tx).isFailure) {
                    anySyncFailed = true
                }
            }
            if (anySyncFailed) {
                return OperationResult.Success("$summaryMessage Saved locally (will sync when online).")
            }
        }
        return localResult
    }

    fun observeAttendanceByDate(date: String): Flow<List<StaffAttendanceEntity>> =
        attendanceDao.observeAttendanceByDate(date)

    suspend fun getAttendanceForStaffAndDate(date: String, staffId: Long): StaffAttendanceEntity? =
        attendanceDao.getForStaffAndDate(date, staffId)

    suspend fun upsertStaffAttendance(entity: StaffAttendanceEntity): StaffAttendanceEntity {
        val rowId = attendanceDao.upsert(entity)
        val saved = entity.copy(id = if (entity.id > 0L) entity.id else rowId)
        cloudSync?.upsertStaffAttendance(saved)
        return saved
    }

    suspend fun getPendingStoreTransferById(id: Long): PendingStoreTransferEntity? =
        pendingStoreTransferDao.getById(id)

    suspend fun createPendingStoreTransfer(entity: PendingStoreTransferEntity): PendingStoreTransferEntity {
        val rowId = pendingStoreTransferDao.upsert(entity)
        val saved = entity.copy(id = rowId)
        cloudSync?.createPendingStoreTransfer(saved)
        return saved
    }

    suspend fun updatePendingStoreTransferStatus(
        entity: PendingStoreTransferEntity,
        newStatus: String,
        reviewedAtMs: Long,
        reviewedBy: String,
        reviewNotes: String
    ): PendingStoreTransferEntity {
        pendingStoreTransferDao.updateStatus(
            id = entity.id,
            status = newStatus,
            reviewedAtMs = reviewedAtMs,
            reviewedBy = reviewedBy,
            reviewNotes = reviewNotes
        )
        val updated = entity.copy(
            status = newStatus,
            reviewedAtMs = reviewedAtMs,
            reviewedBy = reviewedBy,
            reviewNotes = reviewNotes
        )
        cloudSync?.updatePendingStoreTransferStatus(updated)
        return updated
    }

    suspend fun createAppNotification(entity: AppNotificationEntity): AppNotificationEntity {
        val dedupeWindowMs = 5L * 60L * 1000L
        val sinceMs = (entity.createdAtMs - dedupeWindowMs).coerceAtLeast(0L)
        val existingByRemote = if (entity.remoteId.isNotBlank()) notificationDao.getByRemoteId(entity.remoteId) else null
        if (existingByRemote != null) return existingByRemote
        val recentDuplicate = notificationDao.findRecentDuplicate(
            title = entity.title,
            message = entity.message,
            sinceMs = sinceMs
        )
        if (recentDuplicate != null) return recentDuplicate

        val rowId = notificationDao.upsert(entity)
        val saved = entity.copy(id = if (entity.id > 0L) entity.id else rowId)
        cloudSync?.createAppNotification(saved)
        return saved
    }

    suspend fun markNotificationRead(id: Long) {
        notificationDao.markRead(id)
    }

    suspend fun markAllNotificationsRead() {
        notificationDao.markAllRead()
    }

    suspend fun sendChatMessage(entity: ChatMessageEntity): ChatMessageEntity {
        val rowId = chatMessageDao.insertIgnore(entity)
        val saved = entity.copy(id = if (rowId > 0L) rowId else entity.id)
        cloudSync?.createChatMessage(saved)
        return saved
    }

    suspend fun getVehicleById(vehicleId: Long): VehicleEntity? =
        vehicleDao.getVehicleById(vehicleId)

    suspend fun getProductById(productId: Long): ProductEntity? =
        productDao.getProductById(productId)

    /**
     * Admin-only: sets desired Opening Full & Opening Empty for Store or a Vehicle on [date],
     * automatically calculating base opening offset and preventing negative balances.
     */
    suspend fun setOpeningStockForDate(
        scope: String,
        vehicleId: Long,
        productId: Long,
        date: String,
        desiredOpeningFull: Int,
        desiredOpeningEmpty: Int,
        admin: UserAccountEntity
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can modify opening stock.")
        }
        if (desiredOpeningFull < 0 || desiredOpeningEmpty < 0) {
            return OperationResult.ValidationError("Opening stock cannot be negative.")
        }

        return db.withTransaction {
            val activeMode = currentLedgerModeOnce()
            val allTxs = txDao.getTransactionsByModeOnce(activeMode)
            val existingBase = openingDao.getOpening(scope, vehicleId, productId, activeMode)

            var priorFull = 0
            var priorEmpty = 0
            var futureOrTodayFull = 0
            var futureOrTodayEmpty = 0

            for (tx in allTxs) {
                if (tx.productId != productId) continue
                if (scope == StockCalculator.SCOPE_VEHICLE && tx.vehicleId != vehicleId) continue

                val df = if (scope == StockCalculator.SCOPE_STORE) StockCalculator.storeFullDelta(tx)
                else StockCalculator.vehicleFullDelta(tx)
                val de = if (scope == StockCalculator.SCOPE_STORE) StockCalculator.storeEmptyDelta(tx)
                else StockCalculator.vehicleEmptyDelta(tx)

                if (tx.businessDate < date) {
                    priorFull += df
                    priorEmpty += de
                } else {
                    futureOrTodayFull += df
                    futureOrTodayEmpty += de
                }
            }

            val projectedEndFull = desiredOpeningFull + futureOrTodayFull
            val projectedEndEmpty = desiredOpeningEmpty + futureOrTodayEmpty
            if (projectedEndFull < 0 || projectedEndEmpty < 0) {
                return@withTransaction OperationResult.InsufficientStock(
                    title = "Negative Balance Prevented",
                    message = "Setting opening stock to Full=$desiredOpeningFull, Empty=$desiredOpeningEmpty would make current balance negative (Projected Full=$projectedEndFull, Empty=$projectedEndEmpty)."
                )
            }

            val newBaseFull = desiredOpeningFull - priorFull
            val newBaseEmpty = desiredOpeningEmpty - priorEmpty

            val savedOpening = OpeningStockEntity(
                id = existingBase?.id ?: 0L,
                scope = scope,
                vehicleId = vehicleId,
                productId = productId,
                openingFull = newBaseFull,
                openingEmpty = newBaseEmpty,
                updatedAt = System.currentTimeMillis(),
                updatedBy = admin.displayName,
                operatingMode = activeMode
            )
            openingDao.upsert(savedOpening)
            cloudSync?.pushOpeningStock(savedOpening)
            OperationResult.Success("Opening stock updated.")
        }
    }

    /**
     * Admin-only: deletes a transaction if doing so does not cause negative balances.
     */
    suspend fun deleteTransaction(transactionId: Long, admin: UserAccountEntity): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can delete transactions.")
        }
        var deletedRemoteId: String? = null
        val localResult = db.withTransaction {
            val target = txDao.getTransactionById(transactionId)
                ?: return@withTransaction OperationResult.ValidationError("Transaction not found.")
            val targetMode = StockCalculator.normalizeLedgerMode(target.operatingMode)

            val openings = openingDao.getOpeningsByModeOnce(targetMode)
            val remainingTxs = txDao.getTransactionsByModeOnce(targetMode).filter { it.id != transactionId }

            val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(
                productId = target.productId,
                openings = openings,
                transactions = remainingTxs,
                operatingMode = targetMode
            )
            if (storeFull < 0 || storeEmpty < 0) {
                return@withTransaction OperationResult.InsufficientStock(
                    title = "Cannot Delete Transaction",
                    message = "Deleting this entry would result in negative Store stock (Full=$storeFull, Empty=$storeEmpty) due to subsequent dispatches."
                )
            }

            if (target.vehicleId != null) {
                val (vFull, vEmpty) = StockCalculator.currentVehicleBalance(
                    vehicleId = target.vehicleId,
                    productId = target.productId,
                    openings = openings,
                    transactions = remainingTxs,
                    operatingMode = targetMode
                )
                if (vFull < 0 || vEmpty < 0) {
                    return@withTransaction OperationResult.InsufficientStock(
                        title = "Cannot Delete Transaction",
                        message = "Deleting this entry would result in negative stock on ${target.vehicleName} (Full=$vFull, Empty=$vEmpty)."
                    )
                }
            }

            deletedRemoteId = target.remoteId
            txDao.deleteById(transactionId)
            OperationResult.Success("Transaction deleted.")
        }
        if (localResult is OperationResult.Success && deletedRemoteId != null) {
            cloudSync?.deleteCloudTransaction(deletedRemoteId!!)
        }
        return localResult
    }

    /**
     * Admin-only: edits an existing transaction (product, quantity, supplier company, customer name, notes)
     * while strictly enforcing the negative-stock guard across all subsequent transactions.
     */
    suspend fun updateTransaction(
        transactionId: Long,
        newProductId: Long,
        newQuantity: Int,
        newPurchaseCompanyName: String,
        newCustomerName: String,
        newNotes: String,
        admin: UserAccountEntity
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can edit transactions.")
        }
        if (newQuantity <= 0 || newQuantity > 100000) {
            return OperationResult.ValidationError("Quantity must be between 1 and 100,000.")
        }

        var updatedEntity: StockTransactionEntity? = null
        val localResult = db.withTransaction {
            val existing = txDao.getTransactionById(transactionId)
                ?: return@withTransaction OperationResult.ValidationError("Transaction not found.")
            productDao.getProductById(newProductId)
                ?: return@withTransaction OperationResult.ValidationError("Selected product not found.")

            val candidate = existing.copy(
                productId = newProductId,
                quantity = newQuantity,
                purchaseCompanyName = GasNamingSanitizer.sanitizeCompanyOrProductName(newPurchaseCompanyName).take(120),
                customerName = newCustomerName.trim().take(120),
                notes = newNotes.trim().take(300)
            )
            val targetMode = StockCalculator.normalizeLedgerMode(existing.operatingMode)
            val openings = openingDao.getOpeningsByModeOnce(targetMode)
            val simulatedTxs = txDao.getTransactionsByModeOnce(targetMode).map { tx ->
                if (tx.id == transactionId) candidate else tx
            }

            val affectedProductIds = setOf(existing.productId, newProductId)
            for (pId in affectedProductIds) {
                val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(
                    productId = pId,
                    openings = openings,
                    transactions = simulatedTxs,
                    operatingMode = targetMode
                )
                if (storeFull < 0 || storeEmpty < 0) {
                    return@withTransaction OperationResult.InsufficientStock(
                        title = "Invalid Edit (Negative Store Stock)",
                        message = "Editing this entry would cause negative Store balance (Full=$storeFull, Empty=$storeEmpty)."
                    )
                }
                if (candidate.vehicleId != null) {
                    val (vFull, vEmpty) = StockCalculator.currentVehicleBalance(
                        vehicleId = candidate.vehicleId,
                        productId = pId,
                        openings = openings,
                        transactions = simulatedTxs,
                        operatingMode = targetMode
                    )
                    if (vFull < 0 || vEmpty < 0) {
                        return@withTransaction OperationResult.InsufficientStock(
                            title = "Invalid Edit (Negative Vehicle Stock)",
                            message = "Editing this entry would cause negative stock on ${candidate.vehicleName ?: "vehicle"} (Full=$vFull, Empty=$vEmpty)."
                        )
                    }
                }
            }

            txDao.update(candidate)
            updatedEntity = candidate
            OperationResult.Success("Transaction updated successfully.")
        }

        val toPush = updatedEntity
        if (localResult is OperationResult.Success && toPush != null && cloudSync != null) {
            val cloudRes = cloudSync.pushTransactionUpdate(toPush)
            if (cloudRes.isFailure) {
                return OperationResult.Success("Updated locally (will sync when online).")
            }
        }
        return localResult
    }

    fun observeCustomerPendingBalances(vehicleIdFilter: Long? = null): Flow<List<CustomerPendingRow>> =
        combine(activeModeTransactionsFlow, allProductsFlow, vehiclesFlow) { txs, products, vehicles ->
            val productMap = products.associateBy { it.id }
            val vehicleMap = vehicles.associateBy { it.id }

            val relevantTypes = setOf(
                TransactionType.VEHICLE_CUSTOMER_SALE,
                TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                TransactionType.CUSTOMER_EMPTY_PENDING_ADD,
                TransactionType.STORE_FULL_DISPATCH_DIRECT,
                TransactionType.STORE_EMPTY_INWARD,
                TransactionType.STORE_EMPTY_FROM_CUSTOMER
            )

            val grouped = linkedMapOf<String, MutableList<StockTransactionEntity>>()
            for (tx in txs) {
                if (tx.type !in relevantTypes) continue
                if (vehicleIdFilter != null && tx.vehicleId != vehicleIdFilter) continue
                val cleanCustomer = tx.customerName.trim()
                if (cleanCustomer.isEmpty()) continue
                grouped.getOrPut(cleanCustomer.lowercase(Locale.US)) { mutableListOf() }.add(tx)
            }

            grouped.values.map { list ->
                val sorted = list.sortedWith(
                    compareBy<StockTransactionEntity> { it.businessDate }
                        .thenBy { it.timestamp }
                        .thenBy { it.id }
                )
                val latest = sorted.last()
                val displayName = latest.customerName.trim()
                val fullSold = sorted.filter {
                    it.type == TransactionType.VEHICLE_CUSTOMER_SALE ||
                        it.type == TransactionType.STORE_FULL_DISPATCH_DIRECT
                }.sumOf { it.quantity }
                val emptyCollected = sorted.filter {
                    it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER ||
                        it.type == TransactionType.STORE_EMPTY_INWARD ||
                        it.type == TransactionType.STORE_EMPTY_FROM_CUSTOMER
                }.sumOf { it.quantity }
                val manualPending = sorted.filter {
                    it.type == TransactionType.CUSTOMER_EMPTY_PENDING_ADD
                }.sumOf { it.quantity }

                val pendingBalance = fullSold + manualPending - emptyCollected
                val latestVehicleId = latest.vehicleId
                val latestVehicleName = latest.vehicleName
                    ?: latestVehicleId?.let { vehicleMap[it]?.name }
                    ?: "Store"
                val latestProd = productMap[latest.productId]

                CustomerPendingRow(
                    customerName = displayName,
                    primaryVehicleId = latestVehicleId,
                    primaryVehicleName = latestVehicleName,
                    fullSold = fullSold,
                    emptyCollected = emptyCollected,
                    manualPendingAdded = manualPending,
                    pendingEmptyBalance = pendingBalance,
                    lastActivityDate = latest.businessDate,
                    lastProductId = latest.productId,
                    lastProductName = latestProd?.let { "${it.category.shortCode} - ${it.name}" } ?: ""
                )
            }.sortedWith(
                compareByDescending<CustomerPendingRow> { it.pendingEmptyBalance > 0 }
                    .thenByDescending { it.pendingEmptyBalance }
                    .thenByDescending { it.lastActivityDate }
                    .thenBy { it.customerName.lowercase(Locale.US) }
            )
        }.flowOn(Dispatchers.Default)

    // --- Report Queries ---

    fun observeMonthlySalesReport(yearMonth: String): Flow<List<MonthlyDailySaleRow>> =
        activeModeTransactionsFlow.combine(activeProductsFlow) { txs, _ ->
            val monthTxs = txs.filter { it.businessDate.startsWith(yearMonth) }
            monthTxs.groupBy { it.businessDate }
                .entries
                .sortedBy { it.key }
                .map { (date, dayList) ->
                    MonthlyDailySaleRow(
                        date = date,
                        totalSold = dayList.filter {
                            it.type == TransactionType.VEHICLE_CUSTOMER_SALE ||
                                it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE
                        }.sumOf { it.quantity },
                        totalPurchases = dayList.filter {
                            it.type == TransactionType.STORE_PURCHASE_FULL ||
                                it.type == TransactionType.STORE_PURCHASE_EMPTY ||
                                it.type == TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE
                        }.sumOf { it.quantity },
                        totalDispatch = dayList.filter {
                            it.type == TransactionType.VEHICLE_FULL_RECEIVED ||
                                it.type == TransactionType.STORE_FULL_DISPATCH_DIRECT
                        }.sumOf { it.quantity },
                        totalEmptyReturned = dayList.filter {
                            it.type == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
                        }.sumOf { it.quantity }
                    )
                }
        }.flowOn(Dispatchers.Default)

    fun observeProductWiseSales(yearMonth: String): Flow<List<ProductSalesRow>> =
        combine(activeProductsFlow, activeModeTransactionsFlow) { products, txs ->
            val monthTxs = txs.filter { it.businessDate.startsWith(yearMonth) }
            products.map { product ->
                val pTxs = monthTxs.filter { it.productId == product.id }
                ProductSalesRow(
                    product = product,
                    totalSold = pTxs.filter {
                        it.type == TransactionType.VEHICLE_CUSTOMER_SALE ||
                            it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE
                    }.sumOf { it.quantity },
                    emptyCollected = pTxs.filter { it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER }
                        .sumOf { it.quantity }
                )
            }
        }.flowOn(Dispatchers.Default)

    fun observeStaffWiseSales(yearMonth: String, asOfDate: String): Flow<List<StaffSalesRow>> =
        combine(vehiclesFlow, activeProductsFlow, openingsFlow, transactionsFlow, activeLedgerModeFlow) { vehicles, products, openings, txs, activeMode ->
            val scopedTxs = StockCalculator.transactionsForMode(txs, activeMode)
            val monthTxs = scopedTxs.filter { it.businessDate.startsWith(yearMonth) }
            vehicles.map { vehicle ->
                val vMonthTxs = monthTxs.filter { it.vehicleId == vehicle.id }
                val vTodayRows = StockCalculator.calculateVehicleRowsForDate(
                    date = asOfDate,
                    vehicle = vehicle,
                    products = products,
                    openings = openings,
                    transactions = scopedTxs,
                    operatingMode = activeMode
                )
                StaffSalesRow(
                    vehicle = vehicle,
                    totalFullReceived = vMonthTxs.filter { it.type == TransactionType.VEHICLE_FULL_RECEIVED }
                        .sumOf { it.quantity },
                    totalSold = vMonthTxs.filter {
                        it.type == TransactionType.VEHICLE_CUSTOMER_SALE ||
                            it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE
                    }.sumOf { it.quantity },
                    totalEmptyCollected = vMonthTxs.filter { it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER }
                        .sumOf { it.quantity },
                    totalEmptyReturned = vMonthTxs.filter { it.type == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE }
                        .sumOf { it.quantity },
                    closingFullBalance = vTodayRows.sumOf { it.fullBalance },
                    closingEmptyBalance = vTodayRows.sumOf { it.emptyBalance }
                )
            }
        }.flowOn(Dispatchers.Default)

    fun observeCompanyStockReport(asOfDate: String): Flow<List<CompanyStockRow>> =
        combine(vehiclesFlow, activeProductsFlow, openingsFlow, transactionsFlow, activeLedgerModeFlow) { vehicles, products, openings, txs, activeMode ->
            val scopedTxs = StockCalculator.transactionsForMode(txs, activeMode)
            val storeRows = StockCalculator.calculateStoreRowsForDate(asOfDate, products, openings, scopedTxs, operatingMode = activeMode)
                .associateBy { it.product.id }
            val vehicleRowsByProduct = mutableMapOf<Long, MutableList<VehicleStockRow>>()
            for (vehicle in vehicles) {
                val rows = StockCalculator.calculateVehicleRowsForDate(asOfDate, vehicle, products, openings, scopedTxs, operatingMode = activeMode)
                for (row in rows) {
                    vehicleRowsByProduct.getOrPut(row.product.id) { mutableListOf() }.add(row)
                }
            }
            val newCustOutByProduct = scopedTxs
                .filter {
                    it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE &&
                        it.businessDate <= asOfDate
                }
                .groupBy { it.productId }
                .mapValues { (_, list) -> list.sumOf { it.quantity } }

            products.map { product ->
                val store = storeRows[product.id]
                val vRows = vehicleRowsByProduct[product.id].orEmpty()
                val sFull = store?.storeFullBalance ?: 0
                val vFull = vRows.sumOf { it.fullBalance }
                val sEmpty = store?.storeEmptyBalance ?: 0
                val vEmpty = vRows.sumOf { it.emptyBalance }
                CompanyStockRow(
                    product = product,
                    storeFull = sFull,
                    vehiclesFull = vFull,
                    totalFull = sFull + vFull,
                    storeEmpty = sEmpty,
                    vehiclesEmpty = vEmpty,
                    totalEmpty = sEmpty + vEmpty,
                    newCustomerSoldOut = newCustOutByProduct[product.id] ?: 0
                )
            }
        }.flowOn(Dispatchers.Default)

    // --- Corporate Security: UAE (+971) Authorized Mobiles, Devices & Audit Logs ---

    suspend fun findAuthorizedMobileByPhone(rawPhone: String): AuthorizedMobileEntity? {
        val normalized = UaePhoneValidator.normalizeUaePhone(rawPhone) ?: return null
        return authorizedMobileDao.getByPhone(normalized)
    }

    suspend fun getStaffPermissionsForUser(staffUserId: Long): Set<StaffFeaturePermission> {
        val mobile = authorizedMobileDao.getActiveByStaffUserId(staffUserId)
            ?: return StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS
        return StaffFeaturePermission.parseCsv(mobile.allowedFeaturesCsv)
    }

    /**
     * Admin-only individual Staff permission configuration.
     * Takes effect immediately via Room Flow & syncs to cloud without requiring app reinstall.
     */
    suspend fun updateStaffFeaturePermissions(
        actor: UserAccountEntity,
        targetStaffUserId: Long,
        allowedFeatures: Set<StaffFeaturePermission>
    ): OperationResult {
        val decision = enforceRoleAccess(
            actor = actor,
            module = com.example.security.AppModule.ROLE_MANAGEMENT,
            action = com.example.security.AppAction.CONFIGURE,
            reference = "staff_permissions:$targetStaffUserId"
        )
        if (decision is com.example.security.AccessDecision.Denied) {
            return OperationResult.ValidationError(decision.reason)
        }
        val targetStaff = userDao.getUserById(targetStaffUserId)
            ?: return OperationResult.ValidationError("Staff account not found.")
        if (targetStaff.role != UserRole.STAFF) {
            return OperationResult.ValidationError("Individual Staff permissions can only be assigned to Staff accounts.")
        }

        val nowMs = System.currentTimeMillis()
        val csv = StaffFeaturePermission.toCsv(allowedFeatures)
        val savedEntity = db.withTransaction {
            val existing = authorizedMobileDao.getActiveByStaffUserId(targetStaffUserId)
            if (existing != null) {
                val updated = existing.copy(
                    displayName = targetStaff.displayName,
                    allowedFeaturesCsv = csv,
                    updatedAtMs = nowMs
                )
                authorizedMobileDao.upsert(updated)
                updated
            } else {
                // Deterministic valid UAE synthetic identifier when Staff has not registered a +971 mobile yet
                val suffix = (targetStaffUserId % 100_000L).toString().padStart(5, '0')
                val syntheticPhone = "+9715000$suffix"
                val existingByPhone = authorizedMobileDao.getByPhone(syntheticPhone)
                val entity = AuthorizedMobileEntity(
                    id = existingByPhone?.id ?: 0L,
                    phoneE164 = syntheticPhone,
                    displayName = targetStaff.displayName,
                    role = UserRole.STAFF,
                    staffUserId = targetStaffUserId,
                    allowedFeaturesCsv = csv,
                    isActive = true,
                    isProtectedOwner = false,
                    createdAtMs = existingByPhone?.createdAtMs ?: nowMs,
                    updatedAtMs = nowMs,
                    firstTimeRegEnabled = true
                )
                val rowId = authorizedMobileDao.upsert(entity)
                entity.copy(id = if (entity.id > 0L) entity.id else rowId)
            }
        }
        cloudSync?.pushAuthorizedMobile(savedEntity)
        logSecurityEvent(
            eventType = "STAFF_PERMISSIONS_UPDATED",
            role = actor.role.name,
            actorName = "${actor.displayName} (ID:${actor.id})",
            phoneE164 = savedEntity.phoneE164,
            deviceLabel = "RBAC Permission Manager",
            details = "Updated permissions for ${targetStaff.displayName} (ID:${targetStaff.id}): ${allowedFeatures.size}/${StaffFeaturePermission.entries.size} enabled [ref=staff_perm_${targetStaff.id}]",
            isAlert = false
        )
        return OperationResult.Success("Permissions updated for ${targetStaff.displayName} (${allowedFeatures.size} enabled).")
    }

    /**
     * Centralized backend RBAC gate with automatic Audit Log recording on any unauthorized attempt.
     */
    suspend fun enforceRoleAccess(
        actor: UserAccountEntity?,
        module: com.example.security.AppModule,
        action: com.example.security.AppAction,
        reference: String = "",
        staffPermissionsOverride: Set<StaffFeaturePermission>? = null,
        supervisorPermissionsOverride: Set<com.example.data.model.SupervisorPermission>? = null
    ): com.example.security.AccessDecision {
        val staffPerms = when {
            staffPermissionsOverride != null -> staffPermissionsOverride
            actor?.role == UserRole.STAFF -> getStaffPermissionsForUser(actor.id)
            else -> emptySet()
        }
        val supPerms = when {
            supervisorPermissionsOverride != null -> supervisorPermissionsOverride
            actor?.role == UserRole.SUPERVISOR ->
                enterprise4Coordinator.getEffectiveSupervisorPermissions(actor.id)
            else -> emptySet()
        }
        val decision = com.example.security.RoleBasedAccessEngine.authorize(
            actor = actor,
            module = module,
            action = action,
            staffPermissions = staffPerms,
            supervisorPermissions = supPerms
        )
        if (decision is com.example.security.AccessDecision.Denied) {
            logSecurityEvent(
                eventType = decision.auditEventType,
                role = actor?.role?.name ?: "UNAUTHENTICATED",
                actorName = actor?.let { "${it.displayName} (ID:${it.id})" } ?: "Unknown",
                deviceLabel = module.label,
                details = "Denied ${action.name} on ${module.label}${if (reference.isNotBlank()) " [ref=$reference]" else ""}: ${decision.reason}",
                isAlert = true
            )
        }
        return decision
    }

    /**
     * Centralized backend route-access guard (blocks direct-route bypass to Admin Settings / PIN Setup / Security).
     */
    suspend fun enforceRouteAccess(
        actor: UserAccountEntity?,
        routeName: String
    ): com.example.security.AccessDecision {
        val staffPerms = if (actor?.role == UserRole.STAFF) getStaffPermissionsForUser(actor.id) else emptySet()
        val supPerms = if (actor?.role == UserRole.SUPERVISOR) enterprise4Coordinator.getEffectiveSupervisorPermissions(actor.id) else emptySet()
        val decision = com.example.security.RoleBasedAccessEngine.authorizeRoute(
            actor = actor,
            routeName = routeName,
            staffPermissions = staffPerms,
            supervisorPermissions = supPerms
        )
        if (decision is com.example.security.AccessDecision.Denied) {
            logSecurityEvent(
                eventType = decision.auditEventType,
                role = actor?.role?.name ?: "UNAUTHENTICATED",
                actorName = actor?.let { "${it.displayName} (ID:${it.id})" } ?: "Unknown",
                deviceLabel = "Direct Route Guard",
                details = "Blocked direct route '$routeName': ${decision.reason}",
                isAlert = true
            )
        }
        return decision
    }

    /**
     * Admin-only registration & management of UAE (+971) authorized mobile numbers.
     * Enforces strict Protected Owner immutability: Admin can NEVER alter, demote,
     * deactivate, or overwrite an existing Protected Owner mobile record.
     */
    suspend fun upsertAuthorizedMobile(
        phoneRaw: String,
        displayName: String,
        role: UserRole,
        staffUserId: Long?,
        allowedFeatures: Set<StaffFeaturePermission>,
        isActive: Boolean,
        isProtectedOwner: Boolean,
        actor: UserAccountEntity,
        mobileId: Long? = null,
        firstTimeRegEnabled: Boolean = true
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can manage authorized UAE mobile numbers.")
        }
        val normalizedPhone = UaePhoneValidator.normalizeUaePhone(phoneRaw)
            ?: return OperationResult.ValidationError("Enter a valid UAE mobile number (+971 5X XXX XXXX).")
        val cleanName = displayName.trim().take(100)
        if (cleanName.isEmpty()) {
            return OperationResult.ValidationError("Display name is required.")
        }

        val nowMs = System.currentTimeMillis()
        var savedEntity: AuthorizedMobileEntity? = null
        var replacedOldPhone: String? = null
        val result = db.withTransaction {
            val existingById = mobileId?.let { authorizedMobileDao.getById(it) }
            val existingByPhone = authorizedMobileDao.getByPhone(normalizedPhone)
            val existing = existingById ?: existingByPhone
            if (existing != null && existing.isProtectedOwner) {
                return@withTransaction OperationResult.ValidationError(
                    "Protected Owner account cannot be modified, demoted, or deactivated by Admin."
                )
            }
            if (existingById != null && existingByPhone != null && existingByPhone.id != existingById.id) {
                return@withTransaction OperationResult.ValidationError(
                    "Mobile ${UaePhoneValidator.formatDisplay(normalizedPhone)} is already registered to ${existingByPhone.displayName}."
                )
            }
            val phoneChanged = existingById != null && existingById.phoneE164 != normalizedPhone
            if (phoneChanged) {
                replacedOldPhone = existingById!!.phoneE164
            }
            val effectiveProtectedOwner = if (role == UserRole.OWNER_VIEW) isProtectedOwner else false
            val featuresCsv = if (role == UserRole.STAFF) {
                StaffFeaturePermission.toCsv(allowedFeatures.ifEmpty { setOf(StaffFeaturePermission.MY_VEHICLE_STOCK) })
            } else {
                StaffFeaturePermission.ALL_DEFAULT_CSV
            }
            val entity = AuthorizedMobileEntity(
                id = existing?.id ?: 0L,
                phoneE164 = normalizedPhone,
                displayName = cleanName,
                role = role,
                staffUserId = if (role == UserRole.STAFF) staffUserId else null,
                allowedFeaturesCsv = featuresCsv,
                isActive = isActive,
                isProtectedOwner = effectiveProtectedOwner,
                createdAtMs = existing?.createdAtMs ?: nowMs,
                updatedAtMs = nowMs,
                firstTimeRegEnabled = firstTimeRegEnabled,
                isRegistered = if (phoneChanged) false else (existing?.isRegistered ?: false),
                otpVerifiedAtMs = if (phoneChanged) 0L else (existing?.otpVerifiedAtMs ?: 0L),
                registeredDeviceId = if (phoneChanged) "" else (existing?.registeredDeviceId ?: ""),
                failedLoginAttempts = existing?.failedLoginAttempts ?: 0,
                lockedUntilMs = existing?.lockedUntilMs ?: 0L
            )
            val rowId = authorizedMobileDao.upsert(entity)
            savedEntity = entity.copy(id = if (entity.id > 0L) entity.id else rowId)
            OperationResult.Success("Authorized ${UaePhoneValidator.formatDisplay(normalizedPhone)} ($cleanName • ${role.name}).")
        }

        if (result is OperationResult.Success && savedEntity != null) {
            replacedOldPhone?.let { cloudSync?.deleteAuthorizedMobile(it) }
            cloudSync?.pushAuthorizedMobile(savedEntity!!)
            logSecurityEvent(
                eventType = "MOBILE_ACCESS_UPDATED",
                role = actor.role.name,
                actorName = actor.displayName,
                phoneE164 = savedEntity!!.phoneE164,
                deviceLabel = "",
                details = "Authorized ${savedEntity!!.displayName} (${savedEntity!!.role.name}, active=${savedEntity!!.isActive}, firstTimeReg=${savedEntity!!.firstTimeRegEnabled})",
                isAlert = false
            )
        }
        return result
    }

    suspend fun markMobileRegistered(
        mobileId: Long,
        deviceId: String,
        otpVerifiedAtMs: Long = System.currentTimeMillis()
    ) {
        val nowMs = System.currentTimeMillis()
        authorizedMobileDao.updateRegistrationStatus(
            id = mobileId,
            isRegistered = true,
            otpVerifiedAtMs = otpVerifiedAtMs,
            deviceId = deviceId.take(120),
            updatedAtMs = nowMs
        )
        authorizedMobileDao.updateLoginAttempts(
            id = mobileId,
            attempts = 0,
            lockedUntilMs = 0L,
            updatedAtMs = nowMs
        )
        authorizedMobileDao.getById(mobileId)?.let { updated ->
            cloudSync?.pushAuthorizedMobile(updated)
        }
    }

    suspend fun recordMobilePinFailure(mobileId: Long): Pair<Int, Long> {
        val existing = authorizedMobileDao.getById(mobileId) ?: return 0 to 0L
        val nowMs = System.currentTimeMillis()
        val nextAttempts = existing.failedLoginAttempts + 1
        val lockedUntil = if (nextAttempts >= MAX_PIN_ATTEMPTS) nowMs + PIN_LOCKOUT_MS else 0L
        authorizedMobileDao.updateLoginAttempts(
            id = mobileId,
            attempts = nextAttempts,
            lockedUntilMs = lockedUntil,
            updatedAtMs = nowMs
        )
        if (lockedUntil > nowMs) {
            logSecurityEvent(
                eventType = "PIN_LOCKOUT",
                role = existing.role.name,
                actorName = existing.displayName,
                phoneE164 = existing.phoneE164,
                details = "Account temporarily locked for 15 minutes after $nextAttempts failed PIN attempts.",
                isAlert = true
            )
        }
        return nextAttempts to lockedUntil
    }

    suspend fun resetMobilePinFailures(mobileId: Long) {
        authorizedMobileDao.updateLoginAttempts(
            id = mobileId,
            attempts = 0,
            lockedUntilMs = 0L,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun getRegisteredDeviceById(deviceId: String): RegisteredDeviceEntity? =
        registeredDeviceDao.getByDeviceId(deviceId)

    suspend fun deleteAuthorizedMobile(mobileId: Long, actor: UserAccountEntity): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can remove authorized mobile numbers.")
        }
        var deletedPhone: String? = null
        val result = db.withTransaction {
            val existing = authorizedMobileDao.getById(mobileId)
                ?: return@withTransaction OperationResult.ValidationError("Authorized mobile record not found.")
            if (existing.isProtectedOwner) {
                return@withTransaction OperationResult.ValidationError(
                    "Protected Owner mobile number cannot be deleted or overridden by Admin."
                )
            }
            deletedPhone = existing.phoneE164
            authorizedMobileDao.deleteById(mobileId)
            OperationResult.Success("Removed authorized mobile ${UaePhoneValidator.formatDisplay(existing.phoneE164)}.")
        }
        if (result is OperationResult.Success && deletedPhone != null) {
            cloudSync?.deleteAuthorizedMobile(deletedPhone!!)
            logSecurityEvent(
                eventType = "MOBILE_ACCESS_REMOVED",
                role = actor.role.name,
                actorName = actor.displayName,
                phoneE164 = deletedPhone!!,
                deviceLabel = "",
                details = "Removed authorized UAE mobile $deletedPhone",
                isAlert = true
            )
        }
        return result
    }

    suspend fun registerOrTouchDevice(
        deviceId: String,
        deviceLabel: String,
        phoneE164: String,
        userId: Long,
        displayName: String,
        role: UserRole
    ): RegisteredDeviceEntity {
        val nowMs = System.currentTimeMillis()
        val existing = registeredDeviceDao.getByDeviceId(deviceId)
        val entity = RegisteredDeviceEntity(
            id = existing?.id ?: 0L,
            deviceId = deviceId.take(100),
            deviceLabel = deviceLabel.take(120),
            phoneE164 = phoneE164.take(30),
            userId = userId,
            displayName = displayName.take(100),
            role = role,
            sessionVersion = (existing?.sessionVersion ?: 0L) + 1L,
            isRevoked = false,
            lastActiveMs = nowMs,
            registeredAtMs = existing?.registeredAtMs ?: nowMs
        )
        val rowId = registeredDeviceDao.upsert(entity)
        val saved = entity.copy(id = if (entity.id > 0L) entity.id else rowId)
        if (role != UserRole.OWNER_VIEW) {
            cloudSync?.pushRegisteredDevice(saved)
        }
        return saved
    }

    suspend fun isDeviceRevoked(deviceId: String): Boolean {
        return registeredDeviceDao.getByDeviceId(deviceId)?.isRevoked == true
    }

    suspend fun revokeDevice(deviceId: String, actor: UserAccountEntity): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can revoke registered devices.")
        }
        val existing = registeredDeviceDao.getByDeviceId(deviceId)
            ?: return OperationResult.ValidationError("Device not found.")
        val nowMs = System.currentTimeMillis()
        registeredDeviceDao.revokeDevice(deviceId)
        authorizedMobileDao.clearRegistrationForDevice(deviceId, nowMs)
        val updated = existing.copy(isRevoked = true, sessionVersion = existing.sessionVersion + 1L)
        cloudSync?.pushRegisteredDevice(updated)
        logSecurityEvent(
            eventType = "DEVICE_REVOKED",
            role = actor.role.name,
            actorName = actor.displayName,
            phoneE164 = existing.phoneE164,
            deviceLabel = existing.deviceLabel,
            details = "Revoked device ${existing.deviceLabel} (${existing.displayName}); mobile OTP + PIN re-registration required.",
            isAlert = true
        )
        return OperationResult.Success("Revoked device ${existing.deviceLabel}. Mobile + OTP + PIN required on next login.")
    }

    suspend fun logoutAllDevices(actor: UserAccountEntity): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can sign out all registered devices.")
        }
        val activeDevices = registeredDeviceDao.getAllOnce().filter { !it.isRevoked }
        val nowMs = System.currentTimeMillis()
        registeredDeviceDao.revokeAllDevices()
        authorizedMobileDao.clearAllRegistrations(nowMs)
        activeDevices.forEach { dev ->
            cloudSync?.pushRegisteredDevice(dev.copy(isRevoked = true, sessionVersion = dev.sessionVersion + 1L))
        }
        logSecurityEvent(
            eventType = "LOGOUT_ALL_DEVICES",
            role = actor.role.name,
            actorName = actor.displayName,
            phoneE164 = "",
            deviceLabel = "All Devices (${activeDevices.size})",
            details = "Admin terminated all active device sessions (${activeDevices.size}); mobile OTP + PIN re-registration required.",
            isAlert = true
        )
        return OperationResult.Success("Signed out all ${activeDevices.size} registered device(s).")
    }

    suspend fun logSecurityEvent(
        eventType: String,
        role: String,
        actorName: String,
        phoneE164: String = "",
        deviceLabel: String = "",
        details: String = "",
        isAlert: Boolean = false
    ) {
        val entity = SecurityAuditLogEntity(
            eventType = eventType.take(60),
            role = role.take(30),
            actorName = actorName.take(100),
            phoneE164 = phoneE164.take(30),
            deviceLabel = deviceLabel.take(120),
            details = details.take(300),
            isAlert = isAlert,
            timestampMs = System.currentTimeMillis()
        )
        securityAuditLogDao.insert(entity)
        if (role != UserRole.OWNER_VIEW.name) {
            cloudSync?.pushSecurityAuditLog(entity)
        }
    }

    // ---- Shared Purchase Company / Supplier Master (Full Cylinder Purchase + Purchase Empty) ----

    suspend fun addSupplier(
        companyName: String,
        contactPerson: String = "",
        mobileNumber: String = "",
        whatsAppNumber: String = "",
        email: String = "",
        address: String = "",
        trnVatNumber: String = "",
        notes: String = "",
        actor: UserAccountEntity
    ): Pair<OperationResult, SupplierEntity?> {
        if (actor.role != UserRole.ADMIN) {
            logSecurityEvent(
                eventType = "SUPPLIER_UNAUTHORIZED_ATTEMPT",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Blocked unauthorized supplier create attempt for '${companyName.trim().take(60)}'",
                isAlert = true
            )
            return OperationResult.ValidationError("Only Admin can create or manage suppliers.") to null
        }
        val cleanName = GasNamingSanitizer.sanitizeCompanyOrProductName(companyName.trim()).take(120)
        if (cleanName.isBlank()) {
            return OperationResult.ValidationError("Company Name is required.") to null
        }
        val existing = supplierDao.findByNameIgnoreCase(cleanName)
        if (existing != null) {
            return OperationResult.ValidationError("Supplier \"${existing.companyName}\" already exists.") to null
        }
        val now = System.currentTimeMillis()
        val entity = SupplierEntity(
            companyName = cleanName,
            contactPerson = contactPerson.trim().take(100),
            mobileNumber = mobileNumber.trim().take(32),
            whatsAppNumber = whatsAppNumber.trim().take(32),
            email = email.trim().take(120),
            address = address.trim().take(240),
            trnVatNumber = trnVatNumber.trim().take(60),
            notes = notes.trim().take(300),
            isActive = true,
            createdAtMs = now,
            updatedAtMs = now
        )
        return try {
            val newId = supplierDao.insert(entity)
            val saved = entity.copy(id = newId)
            logSecurityEvent(
                eventType = "SUPPLIER_CREATED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Created supplier '${saved.companyName}' (ID ${saved.id})"
            )
            OperationResult.Success("Supplier \"${saved.companyName}\" saved.") to saved
        } catch (e: Exception) {
            OperationResult.ValidationError("Could not save supplier: ${e.message ?: "Duplicate company name"}") to null
        }
    }

    /**
     * Updates supplier master metadata ONLY.
     * Deliberately NEVER rewrites historical stock_transactions.purchaseCompanyName snapshots.
     */
    suspend fun updateSupplier(
        supplierId: Long,
        companyName: String,
        contactPerson: String,
        mobileNumber: String,
        whatsAppNumber: String,
        email: String,
        address: String,
        trnVatNumber: String,
        notes: String,
        isActive: Boolean,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            logSecurityEvent(
                eventType = "SUPPLIER_UNAUTHORIZED_ATTEMPT",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Blocked unauthorized supplier edit attempt for ID $supplierId",
                isAlert = true
            )
            return OperationResult.ValidationError("Only Admin can edit supplier details.")
        }
        val current = supplierDao.getById(supplierId)
            ?: return OperationResult.ValidationError("Supplier record not found.")
        val cleanName = GasNamingSanitizer.sanitizeCompanyOrProductName(companyName.trim()).take(120)
        if (cleanName.isBlank()) {
            return OperationResult.ValidationError("Company Name is required.")
        }
        val conflict = supplierDao.findByNameIgnoreCase(cleanName)
        if (conflict != null && conflict.id != supplierId) {
            return OperationResult.ValidationError("Another supplier named \"${conflict.companyName}\" already exists.")
        }
        val updated = current.copy(
            companyName = cleanName,
            contactPerson = contactPerson.trim().take(100),
            mobileNumber = mobileNumber.trim().take(32),
            whatsAppNumber = whatsAppNumber.trim().take(32),
            email = email.trim().take(120),
            address = address.trim().take(240),
            trnVatNumber = trnVatNumber.trim().take(60),
            notes = notes.trim().take(300),
            isActive = isActive,
            updatedAtMs = System.currentTimeMillis()
        )
        supplierDao.update(updated)
        logSecurityEvent(
            eventType = "SUPPLIER_UPDATED",
            role = actor.role.name,
            actorName = actor.displayName,
            details = "Updated supplier '${updated.companyName}' (ID ${updated.id}, active=${updated.isActive})"
        )
        return OperationResult.Success("Supplier \"${updated.companyName}\" updated (historical purchase snapshots preserved).")
    }

    suspend fun toggleSupplierActive(
        supplierId: Long,
        isActive: Boolean,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            logSecurityEvent(
                eventType = "SUPPLIER_UNAUTHORIZED_ATTEMPT",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Blocked unauthorized supplier status change attempt for ID $supplierId",
                isAlert = true
            )
            return OperationResult.ValidationError("Only Admin can manage supplier status.")
        }
        val current = supplierDao.getById(supplierId)
            ?: return OperationResult.ValidationError("Supplier record not found.")
        supplierDao.update(current.copy(isActive = isActive, updatedAtMs = System.currentTimeMillis()))
        val label = if (isActive) "restored" else "archived"
        logSecurityEvent(
            eventType = if (isActive) "SUPPLIER_RESTORED" else "SUPPLIER_ARCHIVED",
            role = actor.role.name,
            actorName = actor.displayName,
            details = "${label.replaceFirstChar { it.uppercase() }} supplier '${current.companyName}' (ID $supplierId)"
        )
        return OperationResult.Success("Supplier \"${current.companyName}\" $label.")
    }

    /**
     * Admin-only safe delete/archive for Supplier Master.
     * - If the supplier has ANY linked purchase transactions, safely archives (isActive = false)
     *   so historical purchase records are never deleted or corrupted.
     * - If the supplier has 0 linked purchase transactions, deletes the unused supplier record.
     */
    suspend fun deleteOrArchiveSupplier(
        supplierId: Long,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            logSecurityEvent(
                eventType = "SUPPLIER_UNAUTHORIZED_ATTEMPT",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Blocked unauthorized supplier delete/archive attempt for ID $supplierId",
                isAlert = true
            )
            return OperationResult.ValidationError("Only Admin can delete or archive suppliers.")
        }
        val current = supplierDao.getById(supplierId)
            ?: return OperationResult.ValidationError("Supplier record not found.")
        val linkedPurchaseCount = txDao.countPurchaseTransactionsForCompany(current.companyName)
        return if (linkedPurchaseCount > 0) {
            supplierDao.update(current.copy(isActive = false, updatedAtMs = System.currentTimeMillis()))
            logSecurityEvent(
                eventType = "SUPPLIER_ARCHIVED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Safely archived supplier '${current.companyName}' (ID $supplierId) — $linkedPurchaseCount linked purchase record(s) preserved."
            )
            OperationResult.Success(
                "Supplier \"${current.companyName}\" safely archived ($linkedPurchaseCount linked purchase record(s) preserved)."
            )
        } else {
            supplierDao.deleteById(supplierId)
            logSecurityEvent(
                eventType = "SUPPLIER_DELETED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Deleted unused supplier '${current.companyName}' (ID $supplierId; 0 linked purchases)."
            )
            OperationResult.Success("Supplier \"${current.companyName}\" deleted.")
        }
    }

    // ---- Customizable Report Folder Order List (Admin-only writes, persistent across restarts & updates) ----

    suspend fun getAllReportFoldersOnce(): List<ReportFolderEntity> = reportFolderDao.getAllFoldersOnce()

    suspend fun saveReportFolderOrder(
        orderedFolderKeys: List<String>,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            logSecurityEvent(
                eventType = "REPORT_FOLDER_UNAUTHORIZED_ATTEMPT",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Blocked unauthorized report folder reorder attempt",
                isAlert = true
            )
            return OperationResult.ValidationError("Only Admin can customize report folder order.")
        }
        if (orderedFolderKeys.isEmpty()) {
            return OperationResult.ValidationError("Report folder order cannot be empty.")
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = reportFolderDao.getAllFoldersOnce()
            val existingMap = existing.associateBy { it.folderKey }
            val seen = mutableSetOf<String>()
            var orderIndex = 0
            orderedFolderKeys.forEach { key ->
                if (key in existingMap && seen.add(key)) {
                    reportFolderDao.updateSortOrder(key, orderIndex++, now)
                }
            }
            existing
                .filter { it.folderKey !in seen }
                .sortedBy { it.sortOrder }
                .forEach { remaining ->
                    reportFolderDao.updateSortOrder(remaining.folderKey, orderIndex++, now)
                }
        }
        logSecurityEvent(
            eventType = "REPORT_FOLDER_ORDER_SAVED",
            role = actor.role.name,
            actorName = actor.displayName,
            details = "Saved custom report folder order (${orderedFolderKeys.size} folders; first=${orderedFolderKeys.firstOrNull().orEmpty()})"
        )
        return OperationResult.Success("Report folder order saved permanently.")
    }

    suspend fun addCustomReportFolder(
        title: String,
        subtitle: String,
        reportType: ReportType,
        iconKey: String = reportType.name,
        actor: UserAccountEntity
    ): Pair<OperationResult, ReportFolderEntity?> {
        if (actor.role != UserRole.ADMIN) {
            logSecurityEvent(
                eventType = "REPORT_FOLDER_UNAUTHORIZED_ATTEMPT",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Blocked unauthorized report folder create attempt for '${title.trim().take(60)}'",
                isAlert = true
            )
            return OperationResult.ValidationError("Only Admin can add report folders.") to null
        }
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isBlank()) {
            return OperationResult.ValidationError("Folder title is required.") to null
        }
        val existing = reportFolderDao.getAllFoldersOnce()
        if (existing.any { it.title.trim().equals(cleanTitle, ignoreCase = true) }) {
            return OperationResult.ValidationError("A report folder named \"$cleanTitle\" already exists.") to null
        }
        val now = System.currentTimeMillis()
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val folder = ReportFolderEntity(
            folderKey = "CUSTOM_${reportType.name}_$now",
            title = cleanTitle,
            subtitle = subtitle.trim().ifBlank { reportType.subtitle }.take(160),
            reportTypeName = reportType.name,
            iconKey = iconKey.trim().ifBlank { reportType.name }.take(60),
            sortOrder = nextOrder,
            isVisible = true,
            isSystemDefault = false,
            updatedAtMs = now
        )
        reportFolderDao.upsert(folder)
        logSecurityEvent(
            eventType = "REPORT_FOLDER_CREATED",
            role = actor.role.name,
            actorName = actor.displayName,
            details = "Created custom report folder '${folder.title}' (${reportType.name})"
        )
        return OperationResult.Success("Report folder \"${folder.title}\" added.") to folder
    }

    suspend fun updateReportFolder(
        folderKey: String,
        title: String,
        subtitle: String,
        isVisible: Boolean,
        actor: UserAccountEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            logSecurityEvent(
                eventType = "REPORT_FOLDER_UNAUTHORIZED_ATTEMPT",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Blocked unauthorized report folder update attempt for '$folderKey'",
                isAlert = true
            )
            return OperationResult.ValidationError("Only Admin can edit, hide, or restore report folders.")
        }
        val current = reportFolderDao.getByKey(folderKey)
            ?: return OperationResult.ValidationError("Report folder not found.")
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isBlank()) {
            return OperationResult.ValidationError("Folder title is required.")
        }
        val allFolders = reportFolderDao.getAllFoldersOnce()
        val duplicate = allFolders.firstOrNull {
            it.folderKey != folderKey && it.title.trim().equals(cleanTitle, ignoreCase = true)
        }
        if (duplicate != null) {
            return OperationResult.ValidationError("Another report folder named \"${duplicate.title}\" already exists.")
        }
        val updated = current.copy(
            title = cleanTitle,
            subtitle = subtitle.trim().take(160),
            isVisible = isVisible,
            updatedAtMs = System.currentTimeMillis()
        )
        reportFolderDao.upsert(updated)
        val visibilityLabel = when {
            current.isVisible && !isVisible -> "hidden"
            !current.isVisible && isVisible -> "restored"
            else -> "updated"
        }
        logSecurityEvent(
            eventType = "REPORT_FOLDER_UPDATED",
            role = actor.role.name,
            actorName = actor.displayName,
            details = "${visibilityLabel.replaceFirstChar { it.uppercase() }} report folder '${updated.title}' (key=$folderKey, visible=$isVisible)"
        )
        return OperationResult.Success("Report folder \"${updated.title}\" $visibilityLabel.")
    }

    suspend fun ensureSupplierSavedFromPurchase(companyName: String) {
        val cleanName = GasNamingSanitizer.sanitizeCompanyOrProductName(companyName.trim()).take(120)
        if (cleanName.isBlank()) return
        if (supplierDao.findByNameIgnoreCase(cleanName) == null) {
            val now = System.currentTimeMillis()
            runCatching {
                supplierDao.insert(
                    SupplierEntity(
                        companyName = cleanName,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )
            }
        }
    }

    val qrCoordinator: QrInventoryCoordinator by lazy {
        QrInventoryCoordinator(db, this)
    }

    // =========================================================================
    // MANUAL STOCK LOCK, ADMIN PERMISSION CONTROL & AUDIT LOG (SECTION 14)
    // =========================================================================

    /**
     * Checks whether manual stock entry/adjustment is currently unlocked for [userId].
     * DEFAULT STATE IS STRICTLY LOCKED (returns false when no active grant exists or expired).
     */
    suspend fun isManualStockUnlockedFor(
        userId: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val perm = manualStockDao.getPermissionForUser(userId) ?: return false
        if (!perm.isUnlocked) return false
        if (perm.expiresAtMs > 0L && nowMs > perm.expiresAtMs) return false
        return true
    }

    /**
     * Admin-only: explicitly unlocks manual stock entry/adjustment for a Staff member (or Admin override)
     * with reason and full audit logging.
     */
    suspend fun grantManualStockPermission(
        admin: UserAccountEntity,
        targetUserId: Long,
        reason: String,
        durationMinutes: Long = 0L
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can unlock Manual Stock Entry permissions.")
        }
        val target = userDao.getUserById(targetUserId)
            ?: return OperationResult.ValidationError("Target user account not found.")
        if (target.role.isReadOnlyRole || target.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Read-only / Owner / Guest accounts cannot be granted manual stock entry permission.")
        }
        val cleanReason = reason.trim().ifBlank { "Admin authorized manual stock adjustment" }.take(240)
        val now = System.currentTimeMillis()
        val expiresAt = if (durationMinutes > 0L) now + (durationMinutes * 60_000L) else 0L
        val auditCode = "MUNLOCK-${now}-${targetUserId}"
        db.withTransaction {
            manualStockDao.upsertPermission(
                ManualStockPermissionEntity(
                    targetUserId = target.id,
                    targetUserName = target.displayName,
                    targetUserRole = target.role.name,
                    isUnlocked = true,
                    grantedByAdminId = admin.id,
                    grantedByAdminName = admin.displayName,
                    grantReason = cleanReason,
                    grantedAtMs = now,
                    expiresAtMs = expiresAt,
                    revokedByAdminName = "",
                    revokedAtMs = 0L,
                    updatedAtMs = now
                )
            )
            manualStockDao.insertAuditLogIgnore(
                ManualStockAuditLogEntity(
                    auditCode = auditCode,
                    eventKind = "PERMISSION_GRANTED",
                    grantedByAdminId = admin.id,
                    grantedByAdminName = admin.displayName,
                    usedByUserId = target.id,
                    usedByName = target.displayName,
                    usedByRole = target.role.name,
                    operationType = "MANUAL_STOCK_UNLOCK",
                    locationLabel = "System Permission",
                    reason = cleanReason,
                    businessDate = todayIsoDate(),
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success(
            "Manual Stock Entry UNLOCKED for ${target.displayName} by ${admin.displayName}."
        )
    }

    /**
     * Admin-only: immediately locks/revokes manual stock entry permission for [targetUserId].
     */
    suspend fun revokeManualStockPermission(
        admin: UserAccountEntity,
        targetUserId: Long,
        reason: String = "Locked by Admin"
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can lock Manual Stock Entry permissions.")
        }
        val target = userDao.getUserById(targetUserId)
            ?: return OperationResult.ValidationError("Target user account not found.")
        val existing = manualStockDao.getPermissionForUser(targetUserId)
        val cleanReason = reason.trim().ifBlank { "Locked by Admin" }.take(240)
        val now = System.currentTimeMillis()
        val auditCode = "MLOCK-${now}-${targetUserId}"
        db.withTransaction {
            manualStockDao.upsertPermission(
                (existing ?: ManualStockPermissionEntity(
                    targetUserId = target.id,
                    targetUserName = target.displayName,
                    targetUserRole = target.role.name
                )).copy(
                    isUnlocked = false,
                    revokedByAdminName = admin.displayName,
                    revokedAtMs = now,
                    updatedAtMs = now
                )
            )
            manualStockDao.insertAuditLogIgnore(
                ManualStockAuditLogEntity(
                    auditCode = auditCode,
                    eventKind = "PERMISSION_REVOKED",
                    grantedByAdminId = admin.id,
                    grantedByAdminName = admin.displayName,
                    usedByUserId = target.id,
                    usedByName = target.displayName,
                    usedByRole = target.role.name,
                    operationType = "MANUAL_STOCK_LOCK",
                    locationLabel = "System Permission",
                    reason = cleanReason,
                    businessDate = todayIsoDate(),
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success("Manual Stock Entry LOCKED for ${target.displayName}.")
    }

    /**
     * Checks live DB permission for Staff Manual Entry, including optional granular operation scope.
     * Always returns FALSE by default (LOCKED). Rechecked before EVERY transaction save and offline sync.
     */
    suspend fun isStaffManualOperationAllowed(
        userId: Long,
        operationCode: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val user = userDao.getUserById(userId) ?: return false
        if (!user.isActive || user.role.isReadOnlyRole || user.role == UserRole.GUEST) return false
        if (user.role == UserRole.ADMIN) return true
        val perm = manualStockDao.getPermissionForUser(userId) ?: return false
        if (!perm.isUnlocked) return false
        if (perm.expiresAtMs > 0L && nowMs > perm.expiresAtMs) return false
        if (!operationCode.isNullOrBlank() && perm.allowedOperationsCsv.isNotBlank()) {
            val allowedSet = perm.allowedOperationsCsv
                .split(",")
                .map { it.trim().uppercase(Locale.US) }
                .filter { it.isNotEmpty() }
                .toSet()
            if (allowedSet.isNotEmpty() && operationCode.trim().uppercase(Locale.US) !in allowedSet) {
                return false
            }
        }
        return true
    }

    /**
     * Admin Password Access Control for `STAFF MANUAL ENTRY ACCESS` (v9.5.0 Section 6).
     *
     * Rules enforced on backend:
     * - ONLY Admin can unlock or lock Staff Manual Entry (Owner & Staff strictly blocked & audit-logged).
     * - Unlocking REQUIRES valid Admin Password verification against salted PBKDF2 hash (NEVER plain text).
     * - Locking works immediately and revokes all Staff manual operations.
     * - Every change is recorded in both `ManualStockAuditLogEntity` (Staff Access History) and `SecurityAuditLogEntity`
     *   with User ID, Role, Device Info, and Timestamp.
     */
    suspend fun verifyAdminPasswordAndSetStaffManualAccess(
        actor: UserAccountEntity,
        rawAdminPassword: String,
        configuredAdminPasswordHash: String,
        targetStaffId: Long,
        enableManualEntry: Boolean,
        allowedOperationsCsv: String = com.example.data.local.StaffManualOperationScope.ALL_CSV,
        reason: String = "",
        durationMinutes: Long = 0L,
        deviceInfo: String = "Android"
    ): OperationResult {
        val now = System.currentTimeMillis()
        if (!actor.isActive || actor.role != UserRole.ADMIN) {
            logSecurityEvent(
                eventType = "STAFF_MANUAL_ACCESS_UNAUTHORIZED",
                role = actor.role.name,
                actorName = "${actor.displayName} (ID:${actor.id})",
                deviceLabel = deviceInfo,
                details = "Blocked ${actor.role.displayLabel} attempt to ${if (enableManualEntry) "UNLOCK" else "LOCK"} Staff Manual Entry Access.",
                isAlert = true
            )
            return OperationResult.ValidationError("Only Admin can change Staff Manual Entry Access settings.")
        }

        val target = userDao.getUserById(targetStaffId)
            ?: return OperationResult.ValidationError("Selected Staff account not found.")
        if (target.role.isReadOnlyRole || target.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Owner / Read-Only / Guest accounts cannot be granted manual entry access.")
        }

        // Immediate Lock path (no password friction required for emergency lock, or password also accepted)
        if (!enableManualEntry) {
            return lockStaffManualEntryImmediately(
                actor = actor,
                targetStaffId = targetStaffId,
                reason = reason.ifBlank { "Locked immediately by Admin" },
                deviceInfo = deviceInfo
            )
        }

        // Unlock path: MANDATORY salted Admin Password verification (never plain-text)
        val cleanSecret = rawAdminPassword.trim()
        if (cleanSecret.isEmpty()) {
            return OperationResult.ValidationError("Admin Password verification is required to unlock Staff Manual Entry.")
        }

        val passwordVerified = kotlinx.coroutines.withContext(Dispatchers.Default) {
            val matchesConfiguredPassword = configuredAdminPasswordHash.isNotBlank() &&
                AdminCredentialCrypto.verifyPassword(cleanSecret, configuredAdminPasswordHash)
            val matchesAdminAccountPin = configuredAdminPasswordHash.isBlank() && verifyUserPin(actor, cleanSecret)
            matchesConfiguredPassword || matchesAdminAccountPin
        }

        if (!passwordVerified) {
            logSecurityEvent(
                eventType = "STAFF_MANUAL_ACCESS_PASSWORD_FAILED",
                role = actor.role.name,
                actorName = "${actor.displayName} (ID:${actor.id})",
                deviceLabel = deviceInfo,
                details = "Invalid Admin Password entered while attempting to unlock Staff Manual Entry for ${target.displayName} (ID:${target.id}).",
                isAlert = true
            )
            return OperationResult.ValidationError("Invalid Admin Password. Staff Manual Entry remains LOCKED.")
        }

        val cleanReason = reason.trim().ifBlank { "Admin password-verified Staff manual entry unlock" }.take(240)
        val cleanScopes = allowedOperationsCsv.trim()
            .ifBlank { com.example.data.local.StaffManualOperationScope.ALL_CSV }
        val expiresAt = if (durationMinutes > 0L) now + (durationMinutes * 60_000L) else 0L
        val auditCode = "MUNLOCK-PW-$now-$targetStaffId"

        db.withTransaction {
            manualStockDao.upsertPermission(
                ManualStockPermissionEntity(
                    targetUserId = target.id,
                    targetUserName = target.displayName,
                    targetUserRole = target.role.name,
                    isUnlocked = true,
                    allowedOperationsCsv = cleanScopes,
                    grantedByAdminId = actor.id,
                    grantedByAdminName = actor.displayName,
                    grantReason = cleanReason,
                    grantedAtMs = now,
                    expiresAtMs = expiresAt,
                    revokedByAdminName = "",
                    revokedAtMs = 0L,
                    deviceInfo = deviceInfo,
                    updatedAtMs = now
                )
            )
            manualStockDao.insertAuditLogIgnore(
                ManualStockAuditLogEntity(
                    auditCode = auditCode,
                    eventKind = "PERMISSION_GRANTED",
                    grantedByAdminId = actor.id,
                    grantedByAdminName = actor.displayName,
                    usedByUserId = target.id,
                    usedByName = target.displayName,
                    usedByRole = target.role.name,
                    operationType = "STAFF_MANUAL_ENTRY_UNLOCKED",
                    locationLabel = "Admin Security Settings",
                    reason = "$cleanReason [Allowed: $cleanScopes]",
                    deviceInfo = deviceInfo,
                    businessDate = todayIsoDate(),
                    timestampMs = now
                )
            )
            securityAuditLogDao.insert(
                SecurityAuditLogEntity(
                    eventType = "STAFF_MANUAL_ACCESS_UNLOCKED",
                    role = actor.role.name,
                    actorName = "${actor.displayName} (ID:${actor.id})",
                    deviceLabel = deviceInfo,
                    details = "Admin verified password and UNLOCKED Staff Manual Entry for ${target.displayName} (ID:${target.id}). Scopes: $cleanScopes. Reason: $cleanReason",
                    isAlert = false,
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success("Staff Manual Entry UNLOCKED for ${target.displayName} (Admin Password Verified).")
    }

    /**
     * Immediately locks Staff Manual Entry for [targetStaffId] (Admin-only).
     */
    suspend fun lockStaffManualEntryImmediately(
        actor: UserAccountEntity,
        targetStaffId: Long,
        reason: String = "Locked immediately by Admin",
        deviceInfo: String = "Android"
    ): OperationResult {
        val now = System.currentTimeMillis()
        if (!actor.isActive || actor.role != UserRole.ADMIN) {
            logSecurityEvent(
                eventType = "STAFF_MANUAL_ACCESS_UNAUTHORIZED",
                role = actor.role.name,
                actorName = "${actor.displayName} (ID:${actor.id})",
                deviceLabel = deviceInfo,
                details = "Blocked ${actor.role.displayLabel} attempt to lock Staff Manual Entry.",
                isAlert = true
            )
            return OperationResult.ValidationError("Only Admin can lock Staff Manual Entry Access.")
        }
        val target = userDao.getUserById(targetStaffId)
            ?: return OperationResult.ValidationError("Selected Staff account not found.")
        val existing = manualStockDao.getPermissionForUser(targetStaffId)
        val cleanReason = reason.trim().ifBlank { "Locked immediately by Admin" }.take(240)
        val auditCode = "MLOCK-IMM-$now-$targetStaffId"

        db.withTransaction {
            manualStockDao.upsertPermission(
                (existing ?: ManualStockPermissionEntity(
                    targetUserId = target.id,
                    targetUserName = target.displayName,
                    targetUserRole = target.role.name
                )).copy(
                    isUnlocked = false,
                    allowedOperationsCsv = "",
                    revokedByAdminName = actor.displayName,
                    revokedAtMs = now,
                    deviceInfo = deviceInfo,
                    updatedAtMs = now
                )
            )
            manualStockDao.insertAuditLogIgnore(
                ManualStockAuditLogEntity(
                    auditCode = auditCode,
                    eventKind = "PERMISSION_REVOKED",
                    grantedByAdminId = actor.id,
                    grantedByAdminName = actor.displayName,
                    usedByUserId = target.id,
                    usedByName = target.displayName,
                    usedByRole = target.role.name,
                    operationType = "STAFF_MANUAL_ENTRY_LOCKED",
                    locationLabel = "Admin Security Settings",
                    reason = cleanReason,
                    deviceInfo = deviceInfo,
                    businessDate = todayIsoDate(),
                    timestampMs = now
                )
            )
            securityAuditLogDao.insert(
                SecurityAuditLogEntity(
                    eventType = "STAFF_MANUAL_ACCESS_LOCKED",
                    role = actor.role.name,
                    actorName = "${actor.displayName} (ID:${actor.id})",
                    deviceLabel = deviceInfo,
                    details = "Admin LOCKED Staff Manual Entry immediately for ${target.displayName} (ID:${target.id}). Reason: $cleanReason",
                    isAlert = false,
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success("Staff Manual Entry LOCKED for ${target.displayName}.")
    }

    /**
     * Strictly gated Manual Stock Entry & Adjustment path (Section 14).
     * - Locked by default for ALL users (including Staff and Admin manual overrides) until Admin explicitly unlocks.
     * - Records blocked attempts AND every executed manual change with grantedBy, usedBy, oldQty, newQty, reason, timestamp.
     */
    suspend fun recordManualStockTransaction(
        businessDate: String,
        type: TransactionType,
        productId: Long,
        vehicleId: Long?,
        actor: UserAccountEntity,
        quantity: Int,
        reason: String,
        purchaseCompanyName: String = "",
        customerName: String = ""
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Owner View / Supervisor / Guest accounts are strictly read-only.")
        }
        val now = System.currentTimeMillis()
        val perm = manualStockDao.getPermissionForUser(actor.id)
        val unlocked = perm != null && perm.isUnlocked && (perm.expiresAtMs == 0L || now <= perm.expiresAtMs)
        val product = productDao.getProductById(productId)
        val vehicle = vehicleId?.let { vehicleDao.getVehicleById(it) }
        val locationLabel = vehicle?.let { "Vehicle: ${it.name}" } ?: "Main Store"

        if (!unlocked) {
            manualStockDao.insertAuditLogIgnore(
                ManualStockAuditLogEntity(
                    auditCode = "MBLOCK-${now}-${actor.id}-${(100..999).random()}",
                    eventKind = "BLOCKED_ATTEMPT",
                    usedByUserId = actor.id,
                    usedByName = actor.displayName,
                    usedByRole = actor.role.name,
                    operationType = type.name,
                    productId = productId,
                    productName = product?.name.orEmpty(),
                    locationLabel = locationLabel,
                    deltaQuantity = quantity,
                    reason = "Blocked: Manual stock entry is locked by default. Use QR Scan or request Admin unlock.",
                    businessDate = businessDate,
                    timestampMs = now
                )
            )
            return OperationResult.ValidationError(
                "Manual Stock Entry is LOCKED by default. Use Smart Batch QR / Smart Exchange, or ask Admin to grant Manual Stock Unlock permission."
            )
        }

        val cleanReason = reason.trim().ifBlank { perm.grantReason.ifBlank { "Authorized manual stock adjustment" } }.take(240)
        val openingsBefore = openingDao.getAllOpeningsOnce()
        val txsBefore = txDao.getAllTransactionsOnce()
        val isEmptyMetric = type in setOf(
            TransactionType.STORE_PURCHASE_EMPTY,
            TransactionType.STORE_EMPTY_INWARD,
            TransactionType.STORE_EMPTY_FROM_CUSTOMER,
            TransactionType.STORE_EMPTY_DISPATCH,
            TransactionType.STORE_ADJUST_EMPTY_IN,
            TransactionType.STORE_ADJUST_EMPTY_OUT,
            TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
            TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,
            TransactionType.VEHICLE_ADJUST_EMPTY_IN,
            TransactionType.VEHICLE_ADJUST_EMPTY_OUT
        )
        val oldQty = if (vehicle != null) {
            val (vf, ve) = StockCalculator.currentVehicleBalance(vehicle.id, productId, openingsBefore, txsBefore)
            if (isEmptyMetric) ve else vf
        } else {
            val (sf, se) = StockCalculator.currentStoreBalance(productId, openingsBefore, txsBefore)
            if (isEmptyMetric) se else sf
        }

        val txResult = recordTransaction(
            businessDate = businessDate,
            type = type,
            productId = productId,
            vehicleId = vehicleId,
            actor = actor,
            quantity = quantity,
            notes = "[MANUAL UNLOCKED by ${perm.grantedByAdminName}] $cleanReason".trim(),
            purchaseCompanyName = purchaseCompanyName,
            customerName = customerName
        )
        if (txResult !is OperationResult.Success) {
            return txResult
        }

        val txsAfter = txDao.getAllTransactionsOnce()
        val newQty = if (vehicle != null) {
            val (vf, ve) = StockCalculator.currentVehicleBalance(vehicle.id, productId, openingsBefore, txsAfter)
            if (isEmptyMetric) ve else vf
        } else {
            val (sf, se) = StockCalculator.currentStoreBalance(productId, openingsBefore, txsAfter)
            if (isEmptyMetric) se else sf
        }

        manualStockDao.insertAuditLogIgnore(
            ManualStockAuditLogEntity(
                auditCode = "MCHG-${now}-${actor.id}-${(100..999).random()}",
                eventKind = "MANUAL_STOCK_CHANGE",
                grantedByAdminId = perm.grantedByAdminId,
                grantedByAdminName = perm.grantedByAdminName,
                usedByUserId = actor.id,
                usedByName = actor.displayName,
                usedByRole = actor.role.name,
                operationType = type.name,
                productId = productId,
                productName = product?.name.orEmpty(),
                locationLabel = locationLabel,
                oldQuantity = oldQty,
                newQuantity = newQty,
                deltaQuantity = newQty - oldQty,
                reason = cleanReason,
                businessDate = businessDate,
                timestampMs = now
            )
        )
        return txResult
    }

    // =========================================================================
    // LIVE 8-BUCKET AUTOMATED STOCK RECONCILIATION (SECTION 16)
    // =========================================================================

    /**
     * Computes live separate balances across all 8 automated operational stock buckets:
     * 1. Main Store Full Stock
     * 2. Main Store Empty Stock
     * 3. Vehicle Full Stock (all active fleet vehicles)
     * 4. Vehicle Empty Stock (all active fleet vehicles)
     * 5. Customer Delivered Full Cylinders
     * 6. Customer Empty Pending
     * 7. Staff Empty Receive Pending (SCANNED – EMPTY IN VEHICLE – STORE RECEIVE PENDING)
     * 8. Supplier Returned Empty
     */
    suspend fun computeAutomatedStockSummary(): AutomatedStockSummary {
        val products = productDao.getAllProductsOnce().filter { it.isActive }
        val vehicles = vehicleDao.getAllVehiclesOnce().filter { it.isActive }
        val openings = openingDao.getAllOpeningsOnce()
        val txs = txDao.getAllTransactionsOnce()
        val activeCustomerPending = db.qrSmartDao().getAllCustomerEmptyPendingOnce()
            .filter { it.emptyPendingQty > 0 && it.status != "CLEARED" }
            .sumOf { it.emptyPendingQty }
        val activeStaffEmptyPending = db.pendingEmptyReturnDao().getAllOnce()
            .count { it.status == com.example.data.model.PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name }

        var storeFull = 0
        var storeEmpty = 0
        var vehFull = 0
        var vehEmpty = 0

        for (p in products) {
            val (sf, se) = StockCalculator.currentStoreBalance(p.id, openings, txs)
            storeFull += sf
            storeEmpty += se
            for (v in vehicles) {
                val (vf, ve) = StockCalculator.currentVehicleBalance(v.id, p.id, openings, txs)
                vehFull += vf
                vehEmpty += ve
            }
        }

        val customerDelivered = txs.filter {
            it.type == TransactionType.VEHICLE_CUSTOMER_SALE ||
                it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE ||
                it.type == TransactionType.STORE_FULL_DISPATCH_DIRECT
        }.sumOf { it.quantity }

        val supplierReturnedEmpty = txs.filter {
            it.type == TransactionType.STORE_EMPTY_DISPATCH
        }.sumOf { it.quantity }

        return AutomatedStockSummary(
            mainStoreFull = storeFull,
            mainStoreEmpty = storeEmpty,
            vehicleFull = vehFull,
            vehicleEmpty = vehEmpty,
            customerDeliveredFull = customerDelivered,
            customerEmptyPending = activeCustomerPending,
            staffEmptyReceivePending = activeStaffEmptyPending,
            supplierReturnedEmpty = supplierReturnedEmpty
        )
    }

    // =========================================================================
    // ADMIN PIN VERIFICATION (RATE-LIMITED) & PERMISSION-BASED VEHICLE OPERATIONS
    // =========================================================================

    sealed class AdminPinCheckResult {
        data object Verified : AdminPinCheckResult()
        data object NotConfigured : AdminPinCheckResult()
        data class LockedOut(val remainingSeconds: Long) : AdminPinCheckResult()
        data class InvalidPin(val attemptsUsed: Int, val maxAttempts: Int) : AdminPinCheckResult()
    }

    /**
     * Verifies the configured Admin Security PIN (salted PBKDF2 hash) with retry limits & temporary lockout.
     * Never records actual PIN values in any log or error message.
     */
    suspend fun verifyConfiguredAdminPin(
        inputPin: String,
        configuredPinHash: String,
        failedAttempts: Int,
        lockoutUntilMs: Long,
        actionLabel: String,
        requestedByActor: UserAccountEntity?,
        maxAttempts: Int = 5,
        nowMs: Long = System.currentTimeMillis()
    ): AdminPinCheckResult {
        if (configuredPinHash.isBlank()) {
            logSecurityEvent(
                eventType = "ADMIN_PIN_NOT_CONFIGURED_BLOCK",
                role = requestedByActor?.role?.name ?: "UNKNOWN",
                actorName = requestedByActor?.let { "${it.displayName} (ID:${it.id})" } ?: "Unknown",
                deviceLabel = "Admin PIN Auth",
                details = "Restricted action '$actionLabel' safely blocked because Admin PIN is not yet configured.",
                isAlert = false
            )
            return AdminPinCheckResult.NotConfigured
        }
        if (lockoutUntilMs > nowMs) {
            val remainingSec = ((lockoutUntilMs - nowMs) + 999L) / 1000L
            logSecurityEvent(
                eventType = "ADMIN_PIN_LOCKED_OUT",
                role = requestedByActor?.role?.name ?: "UNKNOWN",
                actorName = requestedByActor?.let { "${it.displayName} (ID:${it.id})" } ?: "Unknown",
                deviceLabel = "Admin PIN Auth",
                details = "Blocked attempt on '$actionLabel' during active Admin PIN lockout (${remainingSec}s remaining).",
                isAlert = true
            )
            return AdminPinCheckResult.LockedOut(remainingSec)
        }
        val cleanPin = inputPin.trim()
        val matched = cleanPin.isNotEmpty() && kotlinx.coroutines.withContext(Dispatchers.Default) {
            AdminCredentialCrypto.verifyPassword(cleanPin, configuredPinHash)
        }
        if (!matched) {
            val nextAttempts = failedAttempts + 1
            logSecurityEvent(
                eventType = "ADMIN_PIN_VERIFY_FAILED",
                role = requestedByActor?.role?.name ?: "UNKNOWN",
                actorName = requestedByActor?.let { "${it.displayName} (ID:${it.id})" } ?: "Unknown",
                deviceLabel = "Admin PIN Auth",
                details = "Failed Admin PIN verification for '$actionLabel' (attempt $nextAttempts/$maxAttempts).",
                isAlert = true
            )
            return AdminPinCheckResult.InvalidPin(nextAttempts, maxAttempts)
        }
        logSecurityEvent(
            eventType = "ADMIN_PIN_VERIFIED",
            role = requestedByActor?.role?.name ?: UserRole.ADMIN.name,
            actorName = requestedByActor?.let { "${it.displayName} (ID:${it.id})" } ?: "Admin",
            deviceLabel = "Admin PIN Auth",
            details = "Admin PIN verified for restricted action '$actionLabel'.",
            isAlert = false
        )
        return AdminPinCheckResult.Verified
    }

    /**
     * Verifies an Admin PIN against the existing active Admin account PIN system (PBKDF2 hash).
     * Never modifies existing accounts or PINs. Logs both verified and failed attempts to security audit log.
     */
    suspend fun verifyAdminPinForVehicleOps(
        adminPin: String,
        actionLabel: String,
        requestedByActor: UserAccountEntity? = null
    ): Pair<UserAccountEntity?, String?> {
        val cleanPin = adminPin.trim()
        if (cleanPin.isEmpty()) {
            return null to "Enter your Admin PIN to authorize '$actionLabel'."
        }
        val activeAdmins = userDao.getAllUsersOnce().filter { it.role == UserRole.ADMIN && it.isActive }
        val matchedAdmin = kotlinx.coroutines.withContext(Dispatchers.Default) {
            activeAdmins.firstOrNull { verifyUserPin(it, cleanPin) }
        }
        if (matchedAdmin == null) {
            logSecurityEvent(
                eventType = "ADMIN_VEHICLE_OPS_PIN_FAILED",
                role = requestedByActor?.role?.name ?: UserRole.STAFF.name,
                actorName = requestedByActor?.let { "${it.displayName} (ID:${it.id})" } ?: "Unknown",
                deviceLabel = "Admin PIN Auth",
                details = "Invalid Admin PIN attempt for '$actionLabel'",
                isAlert = true
            )
            return null to "Invalid Admin PIN."
        }
        logSecurityEvent(
            eventType = "ADMIN_VEHICLE_OPS_PIN_VERIFIED",
            role = UserRole.ADMIN.name,
            actorName = "${matchedAdmin.displayName} (ID:${matchedAdmin.id})",
            deviceLabel = "Admin PIN Auth",
            details = buildString {
                append("Admin PIN verified for '$actionLabel'")
                if (requestedByActor != null && requestedByActor.id != matchedAdmin.id) {
                    append(" on ${requestedByActor.displayName} (${requestedByActor.role.name}) session")
                }
            },
            isAlert = false
        )
        return matchedAdmin to null
    }

    private fun requiredModuleForVehicleOpLabel(operationLabel: String): com.example.security.AppModule {
        val norm = operationLabel.lowercase()
        return when {
            "full return" in norm -> com.example.security.AppModule.FULL_RETURN_TO_STORE
            "customer change" in norm || "customer exchange" in norm -> com.example.security.AppModule.CUSTOMER_EXCHANGE
            "industrial" in norm -> com.example.security.AppModule.INDUSTRIAL_GAS_EXCHANGE
            "different gas" in norm || "lpg" in norm -> com.example.security.AppModule.LPG_EXCHANGE
            "history" in norm -> com.example.security.AppModule.EXCHANGE_HISTORY
            else -> com.example.security.AppModule.QUICK_CYLINDER_ENTRIES
        }
    }

    /**
     * Centralized permission-based authorization for Vehicle Operations:
     * - Owner View / Supervisor / Guest: strictly read-only (blocked from write operations).
     * - Admin: full access (optional Admin PIN verification if explicitly provided).
     * - Staff: allowed DIRECTLY without Admin PIN when Admin has granted the corresponding Staff permission,
     *          recording the logged-in Staff ID on the transaction and audit log.
     *          Denied on the backend if the Staff member does not have that permission.
     */
    suspend fun authorizeAdminOnlyVehicleQuickOperation(
        actor: UserAccountEntity,
        operationLabel: String,
        adminPin: String? = null,
        businessDate: String = todayIsoDate()
    ): Pair<UserAccountEntity?, OperationResult.ValidationError?> {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            logSecurityEvent(
                eventType = "UNAUTHORIZED_ACCESS_ATTEMPT",
                role = actor.role.name,
                actorName = "${actor.displayName} (ID:${actor.id})",
                deviceLabel = "Vehicle Operations",
                details = "Blocked read-only/guest attempt on '$operationLabel'",
                isAlert = false
            )
            return null to OperationResult.ValidationError(
                "Owner View / Supervisor / Guest accounts are strictly read-only and cannot modify Vehicle Operations."
            )
        }
        if (actor.role == UserRole.ADMIN) {
            if (!adminPin.isNullOrBlank()) {
                val (verified, err) = verifyAdminPinForVehicleOps(adminPin, operationLabel, actor)
                if (verified == null) {
                    return null to OperationResult.ValidationError(err ?: "Invalid Admin PIN.")
                }
                return verified to null
            }
            return actor to null
        }

        // Staff role: check Admin-assigned permission via centralized RBAC engine (NO Admin PIN required when authorized!)
        val requiredModule = requiredModuleForVehicleOpLabel(operationLabel)
        val decision = enforceRoleAccess(
            actor = actor,
            module = requiredModule,
            action = com.example.security.AppAction.CREATE,
            reference = "$businessDate:$operationLabel"
        )
        if (decision is com.example.security.AccessDecision.Allowed) {
            return actor to null
        }

        // Staff does NOT have permission — only allow override if an explicit valid Admin PIN was supplied
        if (!adminPin.isNullOrBlank()) {
            val (verifiedAdmin, err) = verifyAdminPinForVehicleOps(adminPin, operationLabel, actor)
            if (verifiedAdmin != null) {
                return verifiedAdmin to null
            }
            return null to OperationResult.ValidationError(err ?: "Invalid Admin PIN.")
        }

        val deniedReason = (decision as com.example.security.AccessDecision.Denied).reason
        return null to OperationResult.ValidationError(deniedReason)
    }

    /**
     * Backend access check for Exchange History in Vehicle Operations:
     * - Admin: allowed.
     * - Owner View: read-only allowed.
     * - Staff: allowed DIRECTLY without Admin PIN when EXCHANGE_HISTORY / MY_ACTIVITY_HISTORY is granted by Admin;
     *          otherwise denied on the backend with Audit Log entry.
     */
    suspend fun verifyVehicleExchangeHistoryAccess(
        actor: UserAccountEntity,
        adminPin: String? = null
    ): OperationResult {
        if (actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Guest Demo cannot access live Exchange History.")
        }
        if (actor.role.isReadOnlyRole) {
            return OperationResult.Success("Owner View read-only Exchange History access granted.")
        }
        if (actor.role == UserRole.ADMIN) {
            return OperationResult.Success("Admin Exchange History access granted.")
        }
        val decision = enforceRoleAccess(
            actor = actor,
            module = com.example.security.AppModule.EXCHANGE_HISTORY,
            action = com.example.security.AppAction.VIEW,
            reference = "vehicle_exchange_history"
        )
        if (decision is com.example.security.AccessDecision.Allowed) {
            return OperationResult.Success("Exchange History access granted for Staff ${actor.displayName}.")
        }
        if (!adminPin.isNullOrBlank()) {
            val (verifiedAdmin, err) = verifyAdminPinForVehicleOps(adminPin, "Exchange History", actor)
            if (verifiedAdmin != null) {
                return OperationResult.Success("Exchange History authorized by Admin ${verifiedAdmin.displayName}.")
            }
            return OperationResult.ValidationError(err ?: "Invalid Admin PIN.")
        }
        return OperationResult.ValidationError((decision as com.example.security.AccessDecision.Denied).reason)
    }

    /**
     * Admin-only backend execution for Vehicle Quick Cylinder Entries #1–#7:
     * Receive Full from Store, Customer Sale, Empty Received (Customer), Return Empty to Store,
     * New Customer Full Set, Complaint Replace, Full Return to Store.
     */
    suspend fun executeAdminVehicleQuickTransaction(
        businessDate: String,
        type: TransactionType,
        productId: Long,
        vehicleId: Long?,
        actor: UserAccountEntity,
        quantity: Int,
        notes: String = "",
        purchaseCompanyName: String = "",
        customerName: String = "",
        emptyCollectedNow: Int = 0,
        adminPin: String? = null
    ): OperationResult {
        val (authorizedAdmin, error) = authorizeAdminOnlyVehicleQuickOperation(
            actor = actor,
            operationLabel = type.label,
            adminPin = adminPin,
            businessDate = businessDate
        )
        if (error != null || authorizedAdmin == null) {
            return error ?: OperationResult.ValidationError("Admin authentication required.")
        }

        val auditNote = buildString {
            append("[ADMIN VEHICLE OP: ${authorizedAdmin.displayName}]")
            if (notes.isNotBlank()) append(" ${notes.trim()}")
        }
        val result = if (type == TransactionType.VEHICLE_CUSTOMER_SALE && emptyCollectedNow > 0 && vehicleId != null) {
            recordCustomerSaleWithEmpty(
                businessDate = businessDate,
                productId = productId,
                vehicleId = vehicleId,
                actor = authorizedAdmin,
                saleQty = quantity,
                emptyCollectedNow = emptyCollectedNow,
                customerName = customerName,
                notes = auditNote
            )
        } else {
            recordTransaction(
                businessDate = businessDate,
                type = type,
                productId = productId,
                vehicleId = vehicleId,
                actor = authorizedAdmin,
                quantity = quantity,
                notes = auditNote,
                purchaseCompanyName = purchaseCompanyName,
                customerName = customerName
            )
        }
        if (result is OperationResult.Success) {
            val product = productDao.getProductById(productId)
            val vehicle = vehicleId?.let { vehicleDao.getVehicleById(it) }
            logSecurityEvent(
                eventType = "ADMIN_VEHICLE_QUICK_OP_EXECUTED",
                role = UserRole.ADMIN.name,
                actorName = authorizedAdmin.displayName,
                deviceLabel = vehicle?.name ?: "Vehicle Operations",
                details = "Admin executed ${type.label}: qty=$quantity x ${product?.name ?: productId}${if (customerName.isNotBlank()) " | customer=$customerName" else ""}",
                isAlert = false
            )
        }
        return result
    }

    /**
     * Admin-only backend execution for multi-product batch Quick Cylinder Entries (#1–#7).
     */
    suspend fun executeAdminVehicleQuickBatchTransactions(
        businessDate: String,
        type: TransactionType,
        items: List<BatchProductEntry>,
        vehicleId: Long?,
        actor: UserAccountEntity,
        notes: String = "",
        purchaseCompanyName: String = "",
        customerName: String = "",
        adminPin: String? = null
    ): OperationResult {
        val (authorizedAdmin, error) = authorizeAdminOnlyVehicleQuickOperation(
            actor = actor,
            operationLabel = "${type.label} (Batch)",
            adminPin = adminPin,
            businessDate = businessDate
        )
        if (error != null || authorizedAdmin == null) {
            return error ?: OperationResult.ValidationError("Admin authentication required.")
        }
        val auditNote = buildString {
            append("[ADMIN VEHICLE OP: ${authorizedAdmin.displayName}]")
            if (notes.isNotBlank()) append(" ${notes.trim()}")
        }
        val result = recordBatchTransactions(
            businessDate = businessDate,
            type = type,
            vehicleId = vehicleId,
            actor = authorizedAdmin,
            items = items,
            notes = auditNote,
            purchaseCompanyName = purchaseCompanyName,
            customerName = customerName
        )
        if (result is OperationResult.Success) {
            val vehicle = vehicleId?.let { vehicleDao.getVehicleById(it) }
            val totalQty = items.sumOf { it.quantity }
            logSecurityEvent(
                eventType = "ADMIN_VEHICLE_QUICK_OP_EXECUTED",
                role = UserRole.ADMIN.name,
                actorName = authorizedAdmin.displayName,
                deviceLabel = vehicle?.name ?: "Vehicle Operations",
                details = "Admin executed ${type.label} batch: ${items.size} items (total qty=$totalQty)",
                isAlert = false
            )
        }
        return result
    }

    /**
     * Admin-only backend execution for Operation #8: Customer Change (Full / Empty).
     */
    suspend fun executeAdminVehicleQuickCustomerChange(
        businessDate: String,
        mode: CustomerChangeMode,
        returnedProductId: Long,
        givenProductId: Long?,
        vehicleId: Long?,
        actor: UserAccountEntity,
        quantity: Int,
        customerName: String = "",
        notes: String = "",
        adminPin: String? = null
    ): OperationResult {
        val (authorizedAdmin, error) = authorizeAdminOnlyVehicleQuickOperation(
            actor = actor,
            operationLabel = "Customer Change (${mode.shortLabel})",
            adminPin = adminPin,
            businessDate = businessDate
        )
        if (error != null || authorizedAdmin == null) {
            return error ?: OperationResult.ValidationError("Admin authentication required.")
        }
        val auditNote = buildString {
            append("[ADMIN VEHICLE OP: ${authorizedAdmin.displayName}]")
            if (notes.isNotBlank()) append(" ${notes.trim()}")
        }
        val result = recordCustomerProductChange(
            businessDate = businessDate,
            mode = mode,
            returnedProductId = returnedProductId,
            givenProductId = givenProductId,
            vehicleId = vehicleId,
            actor = authorizedAdmin,
            quantity = quantity,
            customerName = customerName,
            notes = auditNote
        )
        if (result is OperationResult.Success) {
            val vehicle = vehicleId?.let { vehicleDao.getVehicleById(it) }
            logSecurityEvent(
                eventType = "ADMIN_VEHICLE_QUICK_OP_EXECUTED",
                role = UserRole.ADMIN.name,
                actorName = authorizedAdmin.displayName,
                deviceLabel = vehicle?.name ?: "Vehicle Operations",
                details = "Admin executed Customer Change (${mode.shortLabel}): qty=$quantity | customer=$customerName",
                isAlert = false
            )
        }
        return result
    }

    /**
     * Admin-only backend execution for multi-item Operation #8: Customer Change (Full / Empty).
     */
    suspend fun executeAdminVehicleQuickMultiCustomerChange(
        businessDate: String,
        mode: CustomerChangeMode,
        returnedItems: List<CustomerExchangeItem>,
        givenItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        actor: UserAccountEntity,
        customerName: String = "",
        notes: String = "",
        adminPin: String? = null
    ): OperationResult {
        val (authorizedAdmin, error) = authorizeAdminOnlyVehicleQuickOperation(
            actor = actor,
            operationLabel = "Customer Change Multi (${mode.shortLabel})",
            adminPin = adminPin,
            businessDate = businessDate
        )
        if (error != null || authorizedAdmin == null) {
            return error ?: OperationResult.ValidationError("Admin authentication required.")
        }
        val auditNote = buildString {
            append("[ADMIN VEHICLE OP: ${authorizedAdmin.displayName}]")
            if (notes.isNotBlank()) append(" ${notes.trim()}")
        }
        val result = recordMultiCustomerProductChange(
            businessDate = businessDate,
            mode = mode,
            returnedItems = returnedItems,
            givenItems = givenItems,
            vehicleId = vehicleId,
            actor = authorizedAdmin,
            customerName = customerName,
            notes = auditNote
        )
        if (result is OperationResult.Success) {
            val vehicle = vehicleId?.let { vehicleDao.getVehicleById(it) }
            logSecurityEvent(
                eventType = "ADMIN_VEHICLE_QUICK_OP_EXECUTED",
                role = UserRole.ADMIN.name,
                actorName = authorizedAdmin.displayName,
                deviceLabel = vehicle?.name ?: "Vehicle Operations",
                details = "Admin executed Multi Customer Change (${mode.shortLabel}): returned=${returnedItems.sumOf { it.quantity }}, given=${givenItems.sumOf { it.quantity }}",
                isAlert = false
            )
        }
        return result
    }

    /**
     * Admin-only backend execution for Operation #9: LPG & Industrial Gas Exchange.
     */
    suspend fun executeAdminVehicleQuickGasExchange(
        businessDate: String,
        deliveredItems: List<CustomerExchangeItem>,
        returnedItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        actor: UserAccountEntity,
        customerName: String,
        customerPhone: String,
        notes: String = "",
        submissionKey: String = java.util.UUID.randomUUID().toString(),
        returnedEmptyCompany: String = "",
        adminPin: String? = null
    ): OperationResult {
        val (authorizedAdmin, error) = authorizeAdminOnlyVehicleQuickOperation(
            actor = actor,
            operationLabel = "LPG & Industrial Gas Exchange",
            adminPin = adminPin,
            businessDate = businessDate
        )
        if (error != null || authorizedAdmin == null) {
            return error ?: OperationResult.ValidationError("Admin authentication required.")
        }
        val auditNote = buildString {
            append("[ADMIN VEHICLE OP: ${authorizedAdmin.displayName}]")
            if (notes.isNotBlank()) append(" ${notes.trim()}")
        }
        val result = recordDifferentGasReturn(
            businessDate = businessDate,
            deliveredItems = deliveredItems,
            returnedItems = returnedItems,
            vehicleId = vehicleId,
            actor = authorizedAdmin,
            customerName = customerName,
            customerPhone = customerPhone,
            notes = auditNote,
            submissionKey = submissionKey,
            returnedEmptyCompany = returnedEmptyCompany
        )
        if (result is OperationResult.Success) {
            val vehicle = vehicleId?.let { vehicleDao.getVehicleById(it) }
            logSecurityEvent(
                eventType = "ADMIN_VEHICLE_QUICK_OP_EXECUTED",
                role = UserRole.ADMIN.name,
                actorName = authorizedAdmin.displayName,
                deviceLabel = vehicle?.name ?: "Vehicle Operations",
                details = "Admin executed LPG & Industrial Gas Exchange: delivered=${deliveredItems.sumOf { it.quantity }}, returned=${returnedItems.sumOf { it.quantity }}, brand=${returnedEmptyCompany.ifBlank { "Standard" }}",
                isAlert = false
            )
        }
        return result
    }

    /**
     * Admin-only backend execution for Operation #11: Vehicle -> Vehicle Transfer (Full & Empty).
     */
    suspend fun executeAdminVehicleQuickTransfer(
        businessDate: String,
        sourceVehicleId: Long,
        targetVehicleId: Long,
        productId: Long,
        fullQuantity: Int,
        emptyQuantity: Int,
        actor: UserAccountEntity,
        notes: String = "",
        extraFullQuantity: Int = 0,
        extraEmptyQuantity: Int = 0,
        adminPin: String? = null
    ): OperationResult {
        val (authorizedAdmin, error) = authorizeAdminOnlyVehicleQuickOperation(
            actor = actor,
            operationLabel = "Vehicle -> Vehicle Transfer (Full & Empty)",
            adminPin = adminPin,
            businessDate = businessDate
        )
        if (error != null || authorizedAdmin == null) {
            return error ?: OperationResult.ValidationError("Admin authentication required.")
        }
        val auditNote = buildString {
            append("[ADMIN VEHICLE OP: ${authorizedAdmin.displayName}]")
            if (notes.isNotBlank()) append(" ${notes.trim()}")
        }
        val result = transferBetweenVehicles(
            businessDate = businessDate,
            sourceVehicleId = sourceVehicleId,
            targetVehicleId = targetVehicleId,
            productId = productId,
            fullQuantity = fullQuantity,
            emptyQuantity = emptyQuantity,
            actor = authorizedAdmin,
            notes = auditNote,
            extraFullQuantity = extraFullQuantity,
            extraEmptyQuantity = extraEmptyQuantity
        )
        if (result is OperationResult.Success) {
            val src = vehicleDao.getVehicleById(sourceVehicleId)
            val dst = vehicleDao.getVehicleById(targetVehicleId)
            val prod = productDao.getProductById(productId)
            logSecurityEvent(
                eventType = "ADMIN_VEHICLE_QUICK_OP_EXECUTED",
                role = UserRole.ADMIN.name,
                actorName = authorizedAdmin.displayName,
                deviceLabel = "${src?.name ?: sourceVehicleId} -> ${dst?.name ?: targetVehicleId}",
                details = "Admin executed Vehicle Transfer: ${prod?.name ?: productId} (Full=${fullQuantity + extraFullQuantity}, Empty=${emptyQuantity + extraEmptyQuantity})",
                isAlert = false
            )
        }
        return result
    }

    companion object {
        const val MAX_PIN_ATTEMPTS = 5
        const val PIN_LOCKOUT_MS = 15 * 60 * 1000L // 15 minutes

        fun todayIsoDate(): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return sdf.format(Date())
        }

        fun currentYearMonth(): String {
            val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
            return sdf.format(Date())
        }
    }
}

