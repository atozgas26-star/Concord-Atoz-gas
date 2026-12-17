package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.auth.AdminCredentialCrypto
import com.example.data.model.ProductCategory
import com.example.data.model.ReportType
import com.example.data.model.UserRole
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Database(
    entities = [
        UserAccountEntity::class,
        VehicleEntity::class,
        ProductCategoryEntity::class,
        ProductEntity::class,
        OpeningStockEntity::class,
        StockTransactionEntity::class,
        StaffAttendanceEntity::class,
        PendingStoreTransferEntity::class,
        AppNotificationEntity::class,
        ChatMessageEntity::class,
        DifferentGasReturnEntity::class,
        AuthorizedMobileEntity::class,
        RegisteredDeviceEntity::class,
        SecurityAuditLogEntity::class,
        SupplierEntity::class,
        ReportFolderEntity::class,
        CylinderQrEntity::class,
        CylinderQrScanLogEntity::class,
        QrSerialStateEntity::class,
        QrSerialBatchEntity::class,
        QrStickerItemEntity::class,
        QrRegistrationRequestEntity::class,
        PendingEmptyReturnEntity::class,
        InvalidQrScanAlertEntity::class,
        StaffDutyScheduleEntity::class,
        EmergencyOrderEntity::class,
        EmergencyOrderResponseEntity::class,
        EmergencyDeliveryClaimEntity::class,
        BonusRuleConfigEntity::class,
        ProductBonusRateEntity::class,
        BonusRuleAuditLogEntity::class,
        CylinderCoinLedgerEntity::class,
        VehicleCoinTransactionEntity::class,
        MonthlyRewardApprovalEntity::class,
        NotificationDeliveryRecordEntity::class,
        QrReplacementHistoryEntity::class,
        JinuRefillOrderEntity::class,
        CustomerEmptyPendingRecordEntity::class,
        OldEmptyCollectionEntity::class,
        QrSmartAuditEventEntity::class,
        ManualStockPermissionEntity::class,
        ManualStockAuditLogEntity::class,
        UserDashboardLayoutEntity::class,
        SadEmptyReminderConfigEntity::class,
        SadEmptyReminderLogEntity::class,
        StaffGpsLocationEntity::class,
        StaffTrackingSessionEntity::class,
        GpsTrackingConfigEntity::class,
        GpsConnectivityAlertEntity::class,
        FleetVehicleProfileEntity::class,
        FleetGeofenceEntity::class,
        FleetGeofenceEventEntity::class,
        FleetDispatchAssignmentEntity::class,
        FleetFuelEntryEntity::class,
        FleetMaintenanceEntity::class,
        FleetExpenseEntity::class,
        FleetIncidentEntity::class,
        FleetShiftHandoverEntity::class,
        FleetSmartNotificationEntity::class,
        FleetSettingsEntity::class,
        OfflineGpsSyncQueueEntity::class,
        CustomerProfileEntity::class,
        CustomerFeedbackEntity::class,
        CustomerOrderEntity::class,
        CustomerOrderItemEntity::class,
        CustomerNotificationTemplateEntity::class,
        CustomerNotificationLogEntity::class,
        LoyaltyReferralConfigEntity::class,
        LoyaltyRewardLedgerEntity::class,
        VatConfigEntity::class,
        EnterpriseInvoiceEntity::class,
        EnterpriseInvoiceItemEntity::class,
        EnterprisePaymentEntity::class,
        EnterpriseExpenseEntity::class,
        SupplierPayableEntity::class,
        AccountingAccountEntity::class,
        AccountingJournalEntity::class,
        AccountingEntryEntity::class,
        EnterpriseAuditLogEntity::class,
        SupervisorPermissionConfigEntity::class,
        StaffQrBatchEntryEntity::class,
        VehicleQrTransferEntity::class,
        AdminStoreOpBatchEntity::class,
        VehicleEmptyReturnBatchEntity::class,
        VehicleEmptyReturnItemEntity::class,
        PurchaseQrBatchEntity::class,
        PurchaseQrItemEntity::class,
        SupplierEmptyReturnBatchEntity::class,
        SupplierEmptyReturnItemEntity::class,
        AntiTheftSecurityAlertEntity::class,
        VehicleClosingVerificationEntity::class,
        PermanentCylinderAuditEntity::class,
        OfflineQrScanQueueEntity::class,
        VehicleTransferHandshakeEntity::class,
        SmartExchangeDirectSaleEntity::class,
        SmartQrMovementLedgerEntity::class,
        SmartQrPendingFullReturnEntity::class,
        SmartQrOfflineQueueEntity::class,
        CustomerMergeAuditEntity::class,
        SmartQrPendingEmptyStoreReturnEntity::class,
        SivanPurchaseBatchEntity::class,
        SivanPurchaseItemEntity::class,
        SivanDistributionRecordEntity::class,
        SmartAnomalyAlertEntity::class,
        DailyStockReconciliationEntity::class,
        SmartLowStockThresholdEntity::class,
        CentralSmartAuditLogEntity::class,
        AdminManualSaleEntity::class,
        AdminManualSaleItemEntity::class,
        AdminManualStockAdjustmentEntity::class,
        AdminManualSaleAuditLogEntity::class,
        AppOperatingModeConfigEntity::class,
        DailyManualStaffEntryEntity::class,
        DailyManualReturnSubmissionEntity::class,
        DailyManualEntryAuditLogEntity::class,
        ManualPurchaseEntity::class,
        ManualOpeningStockSnapshotEntity::class,
        ManualTripEntity::class,
        ManualTripItemEntity::class,
        ManualCustomerPendingEntity::class,
        ManualPendingClearanceEntity::class,
        ManualVehicleTransferEntity::class,
        ManualCustomerExchangeEntity::class,
        ManualComplaintReplacementEntity::class,
        ManualQuarantineStockEntity::class,
        ManualVehicleComplaintStockEntity::class,
        ManualAllowedExchangeComboEntity::class,
        ManualOldEmptyCollectionEntity::class,
        ManualFinalClosingEntity::class,
        ResetSnapshotBackupEntity::class
    ],
    version = 36,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class ConcordDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun productCategoryDao(): ProductCategoryDao
    abstract fun productDao(): ProductDao
    abstract fun openingStockDao(): OpeningStockDao
    abstract fun transactionDao(): TransactionDao
    abstract fun staffAttendanceDao(): StaffAttendanceDao
    abstract fun pendingStoreTransferDao(): PendingStoreTransferDao
    abstract fun appNotificationDao(): AppNotificationDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun differentGasReturnDao(): DifferentGasReturnDao
    abstract fun authorizedMobileDao(): AuthorizedMobileDao
    abstract fun registeredDeviceDao(): RegisteredDeviceDao
    abstract fun securityAuditLogDao(): SecurityAuditLogDao
    abstract fun supplierDao(): SupplierDao
    abstract fun reportFolderDao(): ReportFolderDao
    abstract fun qrCylinderDao(): QrCylinderDao
    abstract fun qrScanLogDao(): QrScanLogDao
    abstract fun qrSerialDao(): QrSerialDao
    abstract fun qrRegistrationRequestDao(): QrRegistrationRequestDao
    abstract fun pendingEmptyReturnDao(): PendingEmptyReturnDao
    abstract fun invalidQrScanAlertDao(): InvalidQrScanAlertDao
    abstract fun staffDutyScheduleDao(): StaffDutyScheduleDao
    abstract fun emergencyOrderDao(): EmergencyOrderDao
    abstract fun bonusAndCoinDao(): BonusAndCoinDao
    abstract fun notificationDeliveryDao(): NotificationDeliveryDao
    abstract fun qrSmartDao(): QrSmartDao
    abstract fun staffQrBatchDao(): StaffQrBatchDao
    abstract fun vehicleQrTransferDao(): VehicleQrTransferDao
    abstract fun adminStoreOpBatchDao(): AdminStoreOpBatchDao
    abstract fun vehicleEmptyReturnDao(): VehicleEmptyReturnDao
    abstract fun purchaseAndSupplierReturnDao(): PurchaseAndSupplierReturnDao
    abstract fun manualStockControlDao(): ManualStockControlDao
    abstract fun nextUpdateDao(): NextUpdateDao
    abstract fun smartFleetDao(): SmartFleetDao
    abstract fun enterprise4Dao(): Enterprise4Dao
    abstract fun antiTheftDao(): AntiTheftDao
    abstract fun smartExchangeDirectSaleDao(): SmartExchangeDirectSaleDao
    abstract fun smartQrScanMasterDao(): SmartQrScanMasterDao
    abstract fun customerMasterDao(): CustomerMasterDao
    abstract fun sivanPurchaseDao(): SivanPurchaseDao
    abstract fun biSecurityDao(): BusinessIntelligenceSecurityDao
    abstract fun adminManualSalesDao(): AdminManualSalesDao
    abstract fun dailyManualSalesDao(): DailyManualSalesDao
    abstract fun manualOperationsDao(): ManualOperationsDao

    suspend fun ensureSeeded() = seedMutex.withLock {
        val preCheckUsers = userDao().getAllUsersOnce()
        val precomputedAdminHash: String?
        val precomputedStaffHashes: Map<String, String>
        val precomputedLegacyUpgrades: List<Pair<Long, String>>
        if (preCheckUsers.isEmpty()) {
            val staffPinSpecs = listOf(
                "nadeem" to "1001",
                "fazalamin" to "1002",
                "fawad" to "1003",
                "ragavan" to "1004",
                "sivan" to "1005",
                "jinu" to "1006",
                "sajan" to "1007"
            )
            precomputedAdminHash = AdminCredentialCrypto.hashSeedPin("1725")
            kotlinx.coroutines.yield()
            val map = LinkedHashMap<String, String>(staffPinSpecs.size)
            for ((uname, rawPin) in staffPinSpecs) {
                map[uname] = AdminCredentialCrypto.hashSeedPin(rawPin)
                kotlinx.coroutines.yield()
            }
            precomputedStaffHashes = map
            precomputedLegacyUpgrades = emptyList()
        } else {
            precomputedAdminHash = null
            precomputedStaffHashes = emptyMap()
            val upgrades = mutableListOf<Pair<Long, String>>()
            for (user in preCheckUsers) {
                if (user.pinHash.isBlank() && user.pin.isNotBlank()) {
                    upgrades.add(user.id to AdminCredentialCrypto.hashSeedPin(user.pin))
                    kotlinx.coroutines.yield()
                }
            }
            precomputedLegacyUpgrades = upgrades
        }

        withTransaction {
            val existingUsers = userDao().getAllUsersOnce()
            val existingCategories = productCategoryDao().getAllOnce()
            val existingProducts = productDao().getAllProductsOnce()

            // 1. Seed initial users with salted PBKDF2 PIN hashes (never storing plain-text PINs)
            if (existingUsers.isEmpty()) {
                val adminId = userDao().insert(
                    UserAccountEntity(
                        username = "admin_ragavan",
                        displayName = "Ragavan",
                        role = UserRole.ADMIN,
                        pin = "",
                        pinHash = precomputedAdminHash ?: AdminCredentialCrypto.hashSeedPin("1725")
                    )
                )
                check(adminId > 0)

                val staffSpecs = listOf(
                    Triple("nadeem", "Nadeem", "1001") to "NADEEM",
                    Triple("fazalamin", "Fazalamin", "1002") to "FAZALAMIN",
                    Triple("fawad", "Fawad", "1003") to "FAWAD",
                    Triple("ragavan", "Ragavan", "1004") to "RAGAVAN",
                    Triple("sivan", "Sivan", "1005") to "SIVAN",
                    Triple("jinu", "Jinu", "1006") to "JINU",
                    Triple("sajan", "SAJAN", "1007") to "SAJAN"
                )

                val vehicles = mutableListOf<VehicleEntity>()
                for ((staffTriple, vehicleName) in staffSpecs) {
                    val (username, displayName, rawPin) = staffTriple
                    val userId = userDao().insert(
                        UserAccountEntity(
                            username = username,
                            displayName = displayName,
                            role = UserRole.STAFF,
                            pin = "",
                            pinHash = precomputedStaffHashes[username] ?: AdminCredentialCrypto.hashSeedPin(rawPin)
                        )
                    )
                    vehicles.add(
                        VehicleEntity(
                            name = vehicleName,
                            staffUserId = userId,
                            isActive = true
                        )
                    )
                }
                vehicleDao().insertAll(vehicles)
            } else {
                // Transparently upgrade any legacy plain-text PINs into salted PBKDF2 hashes while preserving exact PINs
                val precomputedById = precomputedLegacyUpgrades.toMap()
                existingUsers.forEach { user ->
                    if (user.pinHash.isBlank() && user.pin.isNotBlank()) {
                        val saltedHash = precomputedById[user.id] ?: AdminCredentialCrypto.hashSeedPin(user.pin)
                        userDao().updatePinHash(user.id, saltedHash)
                    }
                }
            }

            // 2. Ensure the 4 permanent system Product Master category folders exist
            val defaultCategories = listOf(
                ProductCategoryEntity(
                    id = 1L,
                    code = "INDUSTRIAL_GAS",
                    name = "INDUSTRIAL GAS – REGULAR",
                    description = "Regular Industrial Cylinders (Oxygen, Acetylene, Argon, Argon Mix, CO2 20/30 KG, Nitrogen)",
                    iconKey = "INDUSTRIAL",
                    categoryType = "INDUSTRIAL",
                    legacyEnum = ProductCategory.INDUSTRIAL_GAS,
                    sortOrder = 1,
                    isActive = true,
                    isSystemDefault = true
                ),
                ProductCategoryEntity(
                    id = 2L,
                    code = "CUTTING_GAS",
                    name = "CUTTING GAS",
                    description = "Cutting Gas Cylinders (MCG 22 KG & MCG 44 KG)",
                    iconKey = "CUTTING",
                    categoryType = "CUTTING",
                    legacyEnum = ProductCategory.MCG_CUTTING_GAS,
                    sortOrder = 2,
                    isActive = true,
                    isSystemDefault = true
                ),
                ProductCategoryEntity(
                    id = 3L,
                    code = "COOKING_GAS",
                    name = "LPG GAS",
                    description = "LPG Cylinders (11 KG, 22 KG, 44 KG) — Arab Gas & Emirates Gas tracked as empty return companies",
                    iconKey = "LPG",
                    categoryType = "LPG",
                    legacyEnum = ProductCategory.COOKING_GAS,
                    sortOrder = 3,
                    isActive = true,
                    isSystemDefault = true
                ),
                ProductCategoryEntity(
                    id = 4L,
                    code = "SMALL_48_CFT",
                    name = "INDUSTRIAL GAS – 48 CFT SMALL",
                    description = "Independent 48 CFT Small Industrial Cylinders & CO2 5 KG",
                    iconKey = "SMALL_48",
                    categoryType = "SMALL_48",
                    legacyEnum = ProductCategory.SMALL_48_CFT,
                    sortOrder = 4,
                    isActive = true,
                    isSystemDefault = true
                )
            )
            if (existingCategories.isEmpty()) {
                productCategoryDao().insertAll(defaultCategories)
            } else {
                val existingCodes = existingCategories.map { it.code }.toSet()
                defaultCategories.filter { it.code !in existingCodes }.forEach { cat ->
                    runCatching { productCategoryDao().insert(cat) }
                }
            }

            // 3. Ensure initial 4-folder Product Master catalog (preserving all existing IDs & stock balances)
            if (existingProducts.isEmpty()) {
                val seededProducts = listOf(
                    // 1. INDUSTRIAL GAS – REGULAR (7 active products)
                    ProductEntity(category = ProductCategory.INDUSTRIAL_GAS, categoryId = 1L, name = "Oxygen", sortOrder = 101, cylinderSizeKg = "47L", unit = "Cylinder", description = "Regular Industrial Oxygen"),
                    ProductEntity(category = ProductCategory.INDUSTRIAL_GAS, categoryId = 1L, name = "Acetylene", sortOrder = 102, cylinderSizeKg = "40L", unit = "Cylinder", description = "Regular Industrial Acetylene"),
                    ProductEntity(category = ProductCategory.INDUSTRIAL_GAS, categoryId = 1L, name = "Argon", sortOrder = 103, cylinderSizeKg = "47L", unit = "Cylinder", description = "Regular Industrial Argon"),
                    ProductEntity(category = ProductCategory.INDUSTRIAL_GAS, categoryId = 1L, name = "Argon Mix", sortOrder = 104, cylinderSizeKg = "47L", unit = "Cylinder", description = "Regular Industrial Argon Mix"),
                    ProductEntity(category = ProductCategory.INDUSTRIAL_GAS, categoryId = 1L, name = "CO2 20 KG", sortOrder = 105, cylinderSizeKg = "20 KG", unit = "KG", description = "Regular Industrial CO2 20 KG"),
                    ProductEntity(category = ProductCategory.INDUSTRIAL_GAS, categoryId = 1L, name = "CO2 30 KG", sortOrder = 106, cylinderSizeKg = "30 KG", unit = "KG", description = "Regular Industrial CO2 30 KG"),
                    ProductEntity(category = ProductCategory.INDUSTRIAL_GAS, categoryId = 1L, name = "Nitrogen", sortOrder = 107, cylinderSizeKg = "47L", unit = "Cylinder", description = "Regular Industrial Nitrogen"),

                    // 2. CUTTING GAS (MCG 22 KG & MCG 44 KG)
                    ProductEntity(category = ProductCategory.MCG_CUTTING_GAS, categoryId = 2L, name = "MCG 22 KG", sortOrder = 201, cylinderSizeKg = "22 KG", unit = "KG", description = "Cutting Gas MCG 22 KG", iconKey = "CUTTING"),
                    ProductEntity(category = ProductCategory.MCG_CUTTING_GAS, categoryId = 2L, name = "MCG 44 KG", sortOrder = 202, cylinderSizeKg = "44 KG", unit = "KG", description = "Cutting Gas MCG 44 KG", iconKey = "CUTTING"),

                    // 3. LPG GAS — strictly 11 KG, 22 KG, 44 KG (Arab Gas & Emirates Gas are empty-return company identifiers only)
                    ProductEntity(category = ProductCategory.COOKING_GAS, categoryId = 3L, name = "11 KG", sortOrder = 301, cylinderSizeKg = "11 KG", unit = "KG", description = "LPG Cooking Cylinder 11 KG", iconKey = "LPG"),
                    ProductEntity(category = ProductCategory.COOKING_GAS, categoryId = 3L, name = "22 KG", sortOrder = 302, cylinderSizeKg = "22 KG", unit = "KG", description = "LPG Cooking Cylinder 22 KG", iconKey = "LPG"),
                    ProductEntity(category = ProductCategory.COOKING_GAS, categoryId = 3L, name = "44 KG", sortOrder = 303, cylinderSizeKg = "44 KG", unit = "KG", description = "LPG Cooking Cylinder 44 KG", iconKey = "LPG"),

                    // 4. INDUSTRIAL GAS – 48 CFT SMALL (6 independent small products)
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "Oxygen 48 CFT", sortOrder = 401, cylinderSizeKg = "48 CFT", unit = "CFT", description = "Small 48 CFT Oxygen", iconKey = "SMALL_48"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "Acetylene 48 CFT", sortOrder = 402, cylinderSizeKg = "48 CFT", unit = "CFT", description = "Small 48 CFT Acetylene", iconKey = "SMALL_48"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "Argon 48 CFT", sortOrder = 403, cylinderSizeKg = "48 CFT", unit = "CFT", description = "Small 48 CFT Argon", iconKey = "SMALL_48"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "Argon Mix 48 CFT", sortOrder = 404, cylinderSizeKg = "48 CFT", unit = "CFT", description = "Small 48 CFT Argon Mix", iconKey = "SMALL_48"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "CO2 5 KG", sortOrder = 405, cylinderSizeKg = "5 KG", unit = "KG", description = "Small CO2 5 KG Cylinder", iconKey = "SMALL_48"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "Nitrogen 48 CFT", sortOrder = 406, cylinderSizeKg = "48 CFT", unit = "CFT", description = "Small 48 CFT Nitrogen", iconKey = "SMALL_48")
                )
                productDao().insertAll(seededProducts)
            } else {
                // Preserve existing IDs while ensuring Cutting Gas (MCG 22 KG / MCG 44 KG),
                // LPG (11/22/44 KG), and all six 48 CFT Small products exist and are active,
                // and standalone Arab/Emirates LPG product rows remain inactive.
                val existingNormalized = existingProducts.map {
                    it.category to it.name.replace(" ", "").lowercase()
                }.toSet()
                val requiredCoreProducts = listOf(
                    ProductEntity(category = ProductCategory.MCG_CUTTING_GAS, categoryId = 2L, name = "MCG 22 KG", sortOrder = 201, cylinderSizeKg = "22 KG", unit = "KG", iconKey = "CUTTING"),
                    ProductEntity(category = ProductCategory.MCG_CUTTING_GAS, categoryId = 2L, name = "MCG 44 KG", sortOrder = 202, cylinderSizeKg = "44 KG", unit = "KG", iconKey = "CUTTING"),
                    ProductEntity(category = ProductCategory.COOKING_GAS, categoryId = 3L, name = "11 KG", sortOrder = 301, cylinderSizeKg = "11 KG", unit = "KG", iconKey = "LPG"),
                    ProductEntity(category = ProductCategory.COOKING_GAS, categoryId = 3L, name = "22 KG", sortOrder = 302, cylinderSizeKg = "22 KG", unit = "KG", iconKey = "LPG"),
                    ProductEntity(category = ProductCategory.COOKING_GAS, categoryId = 3L, name = "44 KG", sortOrder = 303, cylinderSizeKg = "44 KG", unit = "KG", iconKey = "LPG"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "Oxygen 48 CFT", sortOrder = 401, cylinderSizeKg = "48 CFT", unit = "CFT", iconKey = "SMALL_48"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "Acetylene 48 CFT", sortOrder = 402, cylinderSizeKg = "48 CFT", unit = "CFT", iconKey = "SMALL_48"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "Argon 48 CFT", sortOrder = 403, cylinderSizeKg = "48 CFT", unit = "CFT", iconKey = "SMALL_48"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "Argon Mix 48 CFT", sortOrder = 404, cylinderSizeKg = "48 CFT", unit = "CFT", iconKey = "SMALL_48"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "CO2 5 KG", sortOrder = 405, cylinderSizeKg = "5 KG", unit = "KG", iconKey = "SMALL_48"),
                    ProductEntity(category = ProductCategory.SMALL_48_CFT, categoryId = 4L, name = "Nitrogen 48 CFT", sortOrder = 406, cylinderSizeKg = "48 CFT", unit = "CFT", iconKey = "SMALL_48")
                )
                requiredCoreProducts.forEach { req ->
                    val normKey = req.category to req.name.replace(" ", "").lowercase()
                    val alt48Key = req.category to req.name.replace(" 48 CFT", "", ignoreCase = true).replace(" ", "").lowercase()
                    if (normKey !in existingNormalized && alt48Key !in existingNormalized) {
                        runCatching { productDao().insert(req) }
                    }
                }
                existingProducts.forEach { prod ->
                    val isLegacyBrandLpg = prod.category == ProductCategory.COOKING_GAS && (
                        prod.name.startsWith("Arab Gas", ignoreCase = true) ||
                            prod.name.startsWith("Emirates Gas", ignoreCase = true)
                        )
                    if (isLegacyBrandLpg && prod.isActive) {
                        runCatching { productDao().update(prod.copy(isActive = false)) }
                    } else if (prod.categoryId <= 0L) {
                        runCatching { productDao().update(prod.copy(categoryId = prod.category.defaultCategoryId)) }
                    }
                }
            }

            // 4. Seed default Report Folder Order List ONLY if empty (never resets Admin's saved custom order on update/restart)
            val existingReportFolders = reportFolderDao().getAllFoldersOnce()
            if (existingReportFolders.isEmpty()) {
                val now = System.currentTimeMillis()
                val defaults = defaultReportFolders(now)
                reportFolderDao().insertAllIgnore(defaults)
            } else {
                // Non-destructively append any newly introduced ReportType not yet present, preserving saved sortOrder
                val existingKeys = existingReportFolders.map { it.folderKey }.toSet()
                val maxOrder = existingReportFolders.maxOfOrNull { it.sortOrder } ?: -1
                val now = System.currentTimeMillis()
                val missing = defaultReportFolders(now)
                    .filter { it.folderKey !in existingKeys }
                    .mapIndexed { idx, folder -> folder.copy(sortOrder = maxOrder + 1 + idx) }
                if (missing.isNotEmpty()) {
                    reportFolderDao().insertAllIgnore(missing)
                }
            }

            // 5. Non-destructively initialize central QR serial counter, Bonus Rules & product-wise rates
            val nowMs = System.currentTimeMillis()
            if (qrSerialDao().getSerialStateOnce() == null) {
                val maxSerial = qrSerialDao().getMaxAllocatedSerialNumber()
                qrSerialDao().upsertSerialState(
                    QrSerialStateEntity(
                        id = 1,
                        prefix = "CAG",
                        lastAllocatedSerial = maxSerial,
                        totalGenerated = maxSerial,
                        totalPrinted = 0,
                        totalReprinted = 0,
                        updatedAtMs = nowMs
                    )
                )
            }
            if (adminManualSalesDao().getOperatingModeOnce() == null) {
                adminManualSalesDao().upsertOperatingMode(
                    AppOperatingModeConfigEntity(
                        id = 1,
                        operatingMode = AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS.name,
                        updatedByAdminId = 0L,
                        updatedByAdminName = "System",
                        updatedAtMs = nowMs,
                        reason = "Default temporary manual operations mode"
                    )
                )
            }
            if (bonusAndCoinDao().getBonusConfigOnce() == null) {
                bonusAndCoinDao().upsertBonusConfig(
                    BonusRuleConfigEntity(
                        id = 1,
                        coinToAedRate = 0.25,
                        emergencyBonusEnabled = true,
                        emergencyDutyCoins = 1.0,
                        emergencyOffDutyCoins = 2.0,
                        emptyCollectionBonusEnabled = true,
                        emptyCollectionCoinsPerCylinder = 0.10,
                        fullDeliveryEmptyReturnEnabled = true,
                        defaultNewProductFullReturnCoins = 0.20,
                        salesPerformanceBonusEnabled = false,
                        effectiveFromMs = nowMs,
                        updatedByAdminName = "System",
                        updatedAtMs = nowMs
                    )
                )
            }
            val currentProducts = productDao().getAllProductsOnce()
            val defaultRateItems = currentProducts.map { prod ->
                val isOxygenOrNitrogen = prod.name.equals("Oxygen", ignoreCase = true) ||
                    prod.name.equals("Nitrogen", ignoreCase = true)
                ProductBonusRateEntity(
                    productId = prod.id,
                    productName = prod.name,
                    gasCategory = prod.category.name,
                    coinRate = if (isOxygenOrNitrogen) 0.10 else 0.20,
                    isEligible = true,
                    effectiveFromMs = nowMs,
                    updatedByAdminName = "System",
                    updatedAtMs = nowMs
                )
            }
            if (defaultRateItems.isNotEmpty()) {
                bonusAndCoinDao().insertProductRatesIgnore(defaultRateItems)
            }
            val existingScheduleIds = staffDutyScheduleDao().getAllSchedulesOnce().map { it.staffUserId }.toSet()
            userDao().getAllUsersOnce()
                .filter { it.role == UserRole.STAFF && it.id !in existingScheduleIds }
                .forEach { staff ->
                    staffDutyScheduleDao().upsert(
                        StaffDutyScheduleEntity(
                            staffUserId = staff.id,
                            staffName = staff.displayName,
                            updatedByAdminName = "System",
                            updatedAtMs = nowMs
                        )
                    )
                }

            // 6. Non-destructively initialize Smart Fleet 3.0 settings, Umm Al Quwain store geofence, and vehicle profiles
            if (smartFleetDao().getFleetSettingsOnce() == null) {
                smartFleetDao().upsertFleetSettings(
                    FleetSettingsEntity(
                        id = 1,
                        storeName = "C&A GAS Main Store — Umm Al Quwain",
                        storeLat = 25.5647,
                        storeLng = 55.5552,
                        updatedBy = "System",
                        updatedAtMs = nowMs
                    )
                )
            }
            smartFleetDao().insertGeofenceIgnore(
                FleetGeofenceEntity(
                    zoneKey = "uaq_main_store_default",
                    name = "C&A GAS Main Store (Umm Al Quwain)",
                    zoneType = "COMPANY_STORE",
                    latitude = 25.5647,
                    longitude = 55.5552,
                    radiusMeters = 250.0,
                    isActive = true,
                    cooldownMinutes = 10,
                    createdBy = "System",
                    updatedAtMs = nowMs
                )
            )
            val allVehicles = vehicleDao().getAllVehiclesOnce()
            if (allVehicles.isNotEmpty()) {
                val defaultProfiles = allVehicles.map { v ->
                    FleetVehicleProfileEntity(
                        vehicleId = v.id,
                        registrationNumber = "UAQ-${1000 + v.id}",
                        vehicleStatus = "AVAILABLE",
                        updatedBy = "System",
                        updatedAtMs = nowMs
                    )
                }
                smartFleetDao().insertVehicleProfilesIgnore(defaultProfiles)
            }

            // 10. Non-destructive Enterprise 4.0 defaults (UAE VAT 5%, Loyalty, 11-account Chart of Accounts, 6-lang Templates)
            enterprise4Dao().insertVatConfigIfMissing(VatConfigEntity(updatedAtMs = nowMs))
            enterprise4Dao().insertLoyaltyConfigIfMissing(LoyaltyReferralConfigEntity(updatedAtMs = nowMs))
            com.example.data.repository.Enterprise4Coordinator.defaultChartOfAccounts().forEach {
                enterprise4Dao().insertAccountingAccountIfMissing(it)
            }
            com.example.data.repository.Enterprise4Coordinator.defaultNotificationTemplates(nowMs).forEach {
                enterprise4Dao().insertNotificationTemplateIfMissing(it)
            }

            // 11. Non-destructive Smart Low Stock Alert default thresholds (v11.2.0 — never overwrites Admin edits)
            if (biSecurityDao().getAllLowStockThresholdsOnce().isEmpty()) {
                val defaults = listOf(
                    SmartLowStockThresholdEntity(
                        thresholdKey = "BRAND:ARAB_GAS",
                        scopeType = LowStockThresholdScope.BRAND,
                        targetName = "Arab Gas",
                        gasCategory = ProductCategory.COOKING_GAS.name,
                        minFullQty = 10,
                        minEmptyQty = 5,
                        updatedAtMs = nowMs
                    ),
                    SmartLowStockThresholdEntity(
                        thresholdKey = "BRAND:EMIRATES_GAS",
                        scopeType = LowStockThresholdScope.BRAND,
                        targetName = "Emirates Gas",
                        gasCategory = ProductCategory.COOKING_GAS.name,
                        minFullQty = 10,
                        minEmptyQty = 5,
                        updatedAtMs = nowMs
                    ),
                    SmartLowStockThresholdEntity(
                        thresholdKey = "CATEGORY:INDUSTRIAL_GAS",
                        scopeType = LowStockThresholdScope.CATEGORY,
                        targetName = "Industrial Gas",
                        gasCategory = ProductCategory.INDUSTRIAL_GAS.name,
                        minFullQty = 10,
                        minEmptyQty = 5,
                        updatedAtMs = nowMs
                    ),
                    SmartLowStockThresholdEntity(
                        thresholdKey = "CATEGORY:SMALL_48_CFT",
                        scopeType = LowStockThresholdScope.CATEGORY,
                        targetName = "Industrial Gas (48 CFT Small)",
                        gasCategory = ProductCategory.SMALL_48_CFT.name,
                        minFullQty = 6,
                        minEmptyQty = 3,
                        updatedAtMs = nowMs
                    ),
                    SmartLowStockThresholdEntity(
                        thresholdKey = "CATEGORY:MCG_CUTTING_GAS",
                        scopeType = LowStockThresholdScope.CATEGORY,
                        targetName = "MCG",
                        gasCategory = ProductCategory.MCG_CUTTING_GAS.name,
                        minFullQty = 5,
                        minEmptyQty = 3,
                        updatedAtMs = nowMs
                    )
                )
                defaults.forEach { biSecurityDao().insertThresholdIgnore(it) }
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: ConcordDatabase? = null

        private val seedMutex = Mutex()

        private fun addColumnIfMissing(
            db: SupportSQLiteDatabase,
            table: String,
            column: String,
            sqlTypeAndDefault: String
        ) {
            var exists = false
            db.query("PRAGMA table_info($table)").use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0 && cursor.getString(nameIdx).equals(column, ignoreCase = true)) {
                        exists = true
                        break
                    }
                }
            }
            if (!exists) {
                db.execSQL("ALTER TABLE $table ADD COLUMN $column $sqlTypeAndDefault")
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "stock_transactions", "remoteId", "TEXT DEFAULT NULL")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_stock_transactions_remoteId ON stock_transactions(remoteId)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "stock_transactions", "purchaseCompanyName", "TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "stock_transactions", "customerName", "TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS staff_attendance (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        remoteId TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleName TEXT NOT NULL,
                        dutyStartMs INTEGER NOT NULL,
                        lunchOutMs INTEGER NOT NULL,
                        lunchInMs INTEGER NOT NULL,
                        dutyCloseMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_staff_attendance_businessDate_staffId ON staff_attendance(businessDate, staffId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_staff_attendance_remoteId ON staff_attendance(remoteId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pending_store_transfers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        remoteId TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        direction TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        productCategory TEXT NOT NULL,
                        quantity INTEGER NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        status TEXT NOT NULL,
                        requestedAtMs INTEGER NOT NULL,
                        reviewedAtMs INTEGER NOT NULL,
                        reviewedBy TEXT NOT NULL,
                        reviewNotes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_pending_store_transfers_remoteId ON pending_store_transfers(remoteId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_store_transfers_status ON pending_store_transfers(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_store_transfers_businessDate ON pending_store_transfers(businessDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS app_notifications (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        remoteId TEXT NOT NULL,
                        targetScope TEXT NOT NULL,
                        targetStaffId INTEGER NOT NULL,
                        category TEXT NOT NULL,
                        title TEXT NOT NULL,
                        message TEXT NOT NULL,
                        isUrgent INTEGER NOT NULL,
                        isRead INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_app_notifications_remoteId ON app_notifications(remoteId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_app_notifications_createdAtMs ON app_notifications(createdAtMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_app_notifications_targetScope ON app_notifications(targetScope)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_messages (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        remoteId TEXT NOT NULL,
                        channel TEXT NOT NULL,
                        senderId INTEGER NOT NULL,
                        senderName TEXT NOT NULL,
                        senderRole TEXT NOT NULL,
                        message TEXT NOT NULL,
                        isImportant INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_chat_messages_remoteId ON chat_messages(remoteId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_channel ON chat_messages(channel)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_createdAtMs ON chat_messages(createdAtMs)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "products", "cylinderSizeKg", "TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS different_gas_returns (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        submissionKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        customerName TEXT NOT NULL,
                        customerPhone TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER,
                        vehicleName TEXT,
                        deliveredSummary TEXT NOT NULL,
                        returnedSummary TEXT NOT NULL,
                        deliveredItemsJson TEXT NOT NULL,
                        returnedItemsJson TEXT NOT NULL,
                        totalDeliveredQty INTEGER NOT NULL,
                        totalReturnedQty INTEGER NOT NULL,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_different_gas_returns_submissionKey ON different_gas_returns(submissionKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_different_gas_returns_businessDate ON different_gas_returns(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_different_gas_returns_staffId ON different_gas_returns(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_different_gas_returns_customerName ON different_gas_returns(customerName)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Extend different_gas_returns for atomic edit/delete stock reversal
                addColumnIfMissing(db, "different_gas_returns", "linkedTxRemoteIds", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "different_gas_returns", "updatedAtMs", "INTEGER NOT NULL DEFAULT 0")

                // 2. Authorized UAE (+971) mobile allowlist & staff permissions
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS authorized_mobiles (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        phoneE164 TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        role TEXT NOT NULL,
                        staffUserId INTEGER,
                        allowedFeaturesCsv TEXT NOT NULL,
                        isActive INTEGER NOT NULL,
                        isProtectedOwner INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_authorized_mobiles_phoneE164 ON authorized_mobiles(phoneE164)")

                // 3. Registered devices & remote session revocation
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS registered_devices (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        deviceId TEXT NOT NULL,
                        deviceLabel TEXT NOT NULL,
                        phoneE164 TEXT NOT NULL,
                        userId INTEGER NOT NULL,
                        displayName TEXT NOT NULL,
                        role TEXT NOT NULL,
                        sessionVersion INTEGER NOT NULL,
                        isRevoked INTEGER NOT NULL,
                        lastActiveMs INTEGER NOT NULL,
                        registeredAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_registered_devices_deviceId ON registered_devices(deviceId)")

                // 4. Security & login activity audit trail
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS security_audit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventType TEXT NOT NULL,
                        role TEXT NOT NULL,
                        actorName TEXT NOT NULL,
                        phoneE164 TEXT NOT NULL,
                        deviceLabel TEXT NOT NULL,
                        details TEXT NOT NULL,
                        isAlert INTEGER NOT NULL,
                        timestampMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_security_audit_logs_timestampMs ON security_audit_logs(timestampMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_security_audit_logs_eventType ON security_audit_logs(eventType)")

                // 5. Sanitize any accidental legacy naming typos (never Arabic Gas or Emergency Gas)
                db.execSQL("UPDATE products SET name = REPLACE(name, 'Arabic Gas', 'Arab Gas') WHERE name LIKE '%Arabic Gas%'")
                db.execSQL("UPDATE products SET name = REPLACE(name, 'Emergency Gas', 'Emirates Gas') WHERE name LIKE '%Emergency Gas%'")
                db.execSQL("UPDATE stock_transactions SET purchaseCompanyName = REPLACE(purchaseCompanyName, 'Arabic Gas', 'Arab Gas') WHERE purchaseCompanyName LIKE '%Arabic Gas%'")
                db.execSQL("UPDATE stock_transactions SET purchaseCompanyName = REPLACE(purchaseCompanyName, 'Emergency Gas', 'Emirates Gas') WHERE purchaseCompanyName LIKE '%Emergency Gas%'")

                // 6. Seed exact Arab Gas, Emirates Gas, MCG & Cutting Gas entries without touching existing stock
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('COOKING_GAS', 'Arab Gas 11kg', 304, 1, '11 KG')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('COOKING_GAS', 'Arab Gas 22kg', 305, 1, '22 KG')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('COOKING_GAS', 'Arab Gas 44kg', 306, 1, '44 KG')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('COOKING_GAS', 'Emirates Gas 11kg', 307, 1, '11 KG')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('COOKING_GAS', 'Emirates Gas 22kg', 308, 1, '22 KG')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('COOKING_GAS', 'Emirates Gas 44kg', 309, 1, '44 KG')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('MCG_CUTTING_GAS', 'MCG 22kg', 403, 1, '22 KG')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('MCG_CUTTING_GAS', 'MCG 44kg', 404, 1, '44 KG')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('MCG_CUTTING_GAS', 'Cutting Gas', 405, 1, 'Cutting Gas')")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Track LPG Empty Return Company (Arab Gas / Emirates Gas) explicitly on exchange records
                addColumnIfMissing(db, "different_gas_returns", "returnedEmptyCompany", "TEXT NOT NULL DEFAULT ''")

                // 2. Retire MCG & Cutting Gas from active product catalog while preserving historical records
                db.execSQL("UPDATE products SET isActive = 0 WHERE category = 'MCG_CUTTING_GAS'")

                // 3. Keep LPG products strictly 11kg, 22kg, 44kg; retire standalone Arab/Emirates LPG product rows
                db.execSQL("UPDATE products SET isActive = 0 WHERE category = 'COOKING_GAS' AND (name LIKE 'Arab Gas%' OR name LIKE 'Emirates Gas%')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('COOKING_GAS', '11kg', 301, 1, '11 KG')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('COOKING_GAS', '22kg', 302, 1, '22 KG')")
                db.execSQL("INSERT OR IGNORE INTO products (category, name, sortOrder, isActive, cylinderSizeKg) VALUES ('COOKING_GAS', '44kg', 303, 1, '44 KG')")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()

                // 1. Dynamic Product Master Category Folders table with permanent IDs
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS product_categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        code TEXT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        iconKey TEXT NOT NULL DEFAULT 'INDUSTRIAL',
                        categoryType TEXT NOT NULL DEFAULT 'INDUSTRIAL',
                        legacyEnum TEXT NOT NULL DEFAULT 'INDUSTRIAL_GAS',
                        sortOrder INTEGER NOT NULL DEFAULT 100,
                        isActive INTEGER NOT NULL DEFAULT 1,
                        isSystemDefault INTEGER NOT NULL DEFAULT 0,
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_product_categories_code ON product_categories(code)")

                // Seed the 4 permanent system folders (never overwriting custom edits)
                db.execSQL("INSERT OR IGNORE INTO product_categories (id, code, name, description, iconKey, categoryType, legacyEnum, sortOrder, isActive, isSystemDefault, createdAtMs, updatedAtMs) VALUES (1, 'INDUSTRIAL_GAS', 'INDUSTRIAL GAS – REGULAR', 'Regular Industrial Cylinders', 'INDUSTRIAL', 'INDUSTRIAL', 'INDUSTRIAL_GAS', 1, 1, 1, $now, $now)")
                db.execSQL("INSERT OR IGNORE INTO product_categories (id, code, name, description, iconKey, categoryType, legacyEnum, sortOrder, isActive, isSystemDefault, createdAtMs, updatedAtMs) VALUES (2, 'CUTTING_GAS', 'CUTTING GAS', 'Cutting Gas Cylinders (MCG 22 KG & MCG 44 KG)', 'CUTTING', 'CUTTING', 'MCG_CUTTING_GAS', 2, 1, 1, $now, $now)")
                db.execSQL("INSERT OR IGNORE INTO product_categories (id, code, name, description, iconKey, categoryType, legacyEnum, sortOrder, isActive, isSystemDefault, createdAtMs, updatedAtMs) VALUES (3, 'COOKING_GAS', 'LPG GAS', 'LPG 11 KG, 22 KG & 44 KG', 'LPG', 'LPG', 'COOKING_GAS', 3, 1, 1, $now, $now)")
                db.execSQL("INSERT OR IGNORE INTO product_categories (id, code, name, description, iconKey, categoryType, legacyEnum, sortOrder, isActive, isSystemDefault, createdAtMs, updatedAtMs) VALUES (4, 'SMALL_48_CFT', 'INDUSTRIAL GAS – 48 CFT SMALL', 'Independent 48 CFT Small Industrial Cylinders & CO2 5 KG', 'SMALL_48', 'SMALL_48', 'SMALL_48_CFT', 4, 1, 1, $now, $now)")

                // 2. Extend products table non-destructively (preserving every existing product ID & balance)
                addColumnIfMissing(db, "products", "categoryId", "INTEGER NOT NULL DEFAULT 1")
                addColumnIfMissing(db, "products", "unit", "TEXT NOT NULL DEFAULT 'Cylinder'")
                addColumnIfMissing(db, "products", "description", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "products", "iconKey", "TEXT NOT NULL DEFAULT 'CYLINDER'")

                // Link every existing product to its permanent Category ID
                db.execSQL("UPDATE products SET categoryId = 1, iconKey = 'INDUSTRIAL' WHERE category = 'INDUSTRIAL_GAS'")
                db.execSQL("UPDATE products SET categoryId = 2, unit = 'KG', iconKey = 'CUTTING' WHERE category = 'MCG_CUTTING_GAS'")
                db.execSQL("UPDATE products SET categoryId = 3, unit = 'KG', iconKey = 'LPG' WHERE category = 'COOKING_GAS'")
                db.execSQL("UPDATE products SET categoryId = 4, unit = 'CFT', iconKey = 'SMALL_48' WHERE category = 'SMALL_48_CFT'")

                // Upgrade existing 48 CFT Small names in-place (preserving product IDs & historical stock!)
                db.execSQL("UPDATE products SET name = 'Oxygen 48 CFT', cylinderSizeKg = '48 CFT', unit = 'CFT', isActive = 1 WHERE category = 'SMALL_48_CFT' AND LOWER(name) = 'oxygen'")
                db.execSQL("UPDATE products SET name = 'Acetylene 48 CFT', cylinderSizeKg = '48 CFT', unit = 'CFT', isActive = 1 WHERE category = 'SMALL_48_CFT' AND LOWER(name) = 'acetylene'")
                db.execSQL("UPDATE products SET name = 'Argon 48 CFT', cylinderSizeKg = '48 CFT', unit = 'CFT', isActive = 1 WHERE category = 'SMALL_48_CFT' AND LOWER(name) = 'argon'")
                db.execSQL("UPDATE products SET name = 'Argon Mix 48 CFT', cylinderSizeKg = '48 CFT', unit = 'CFT', isActive = 1 WHERE category = 'SMALL_48_CFT' AND LOWER(name) = 'argon mix'")
                db.execSQL("UPDATE products SET name = 'CO2 5 KG', cylinderSizeKg = '5 KG', unit = 'KG', isActive = 1 WHERE category = 'SMALL_48_CFT' AND LOWER(REPLACE(name, ' ', '')) = 'co25kg'")
                db.execSQL("UPDATE products SET name = 'Nitrogen 48 CFT', cylinderSizeKg = '48 CFT', unit = 'CFT', isActive = 1 WHERE category = 'SMALL_48_CFT' AND LOWER(name) = 'nitrogen'")

                // Ensure all 6 48 CFT Small products exist if any were missing
                db.execSQL("INSERT OR IGNORE INTO products (category, categoryId, name, sortOrder, isActive, cylinderSizeKg, unit, description, iconKey) VALUES ('SMALL_48_CFT', 4, 'Oxygen 48 CFT', 401, 1, '48 CFT', 'CFT', 'Small 48 CFT Oxygen', 'SMALL_48')")
                db.execSQL("INSERT OR IGNORE INTO products (category, categoryId, name, sortOrder, isActive, cylinderSizeKg, unit, description, iconKey) VALUES ('SMALL_48_CFT', 4, 'Acetylene 48 CFT', 402, 1, '48 CFT', 'CFT', 'Small 48 CFT Acetylene', 'SMALL_48')")
                db.execSQL("INSERT OR IGNORE INTO products (category, categoryId, name, sortOrder, isActive, cylinderSizeKg, unit, description, iconKey) VALUES ('SMALL_48_CFT', 4, 'Argon 48 CFT', 403, 1, '48 CFT', 'CFT', 'Small 48 CFT Argon', 'SMALL_48')")
                db.execSQL("INSERT OR IGNORE INTO products (category, categoryId, name, sortOrder, isActive, cylinderSizeKg, unit, description, iconKey) VALUES ('SMALL_48_CFT', 4, 'Argon Mix 48 CFT', 404, 1, '48 CFT', 'CFT', 'Small 48 CFT Argon Mix', 'SMALL_48')")
                db.execSQL("INSERT OR IGNORE INTO products (category, categoryId, name, sortOrder, isActive, cylinderSizeKg, unit, description, iconKey) VALUES ('SMALL_48_CFT', 4, 'CO2 5 KG', 405, 1, '5 KG', 'KG', 'Small CO2 5 KG Cylinder', 'SMALL_48')")
                db.execSQL("INSERT OR IGNORE INTO products (category, categoryId, name, sortOrder, isActive, cylinderSizeKg, unit, description, iconKey) VALUES ('SMALL_48_CFT', 4, 'Nitrogen 48 CFT', 406, 1, '48 CFT', 'CFT', 'Small 48 CFT Nitrogen', 'SMALL_48')")

                // Reactivate CUTTING GAS MCG 22 KG & MCG 44 KG (preserving existing IDs if present)
                db.execSQL("UPDATE products SET name = 'MCG 22 KG', cylinderSizeKg = '22 KG', unit = 'KG', isActive = 1, categoryId = 2 WHERE category = 'MCG_CUTTING_GAS' AND LOWER(REPLACE(name, ' ', '')) = 'mcg22kg'")
                db.execSQL("UPDATE products SET name = 'MCG 44 KG', cylinderSizeKg = '44 KG', unit = 'KG', isActive = 1, categoryId = 2 WHERE category = 'MCG_CUTTING_GAS' AND LOWER(REPLACE(name, ' ', '')) = 'mcg44kg'")
                db.execSQL("INSERT OR IGNORE INTO products (category, categoryId, name, sortOrder, isActive, cylinderSizeKg, unit, description, iconKey) VALUES ('MCG_CUTTING_GAS', 2, 'MCG 22 KG', 201, 1, '22 KG', 'KG', 'Cutting Gas MCG 22 KG', 'CUTTING')")
                db.execSQL("INSERT OR IGNORE INTO products (category, categoryId, name, sortOrder, isActive, cylinderSizeKg, unit, description, iconKey) VALUES ('MCG_CUTTING_GAS', 2, 'MCG 44 KG', 202, 1, '44 KG', 'KG', 'Cutting Gas MCG 44 KG', 'CUTTING')")

                // 3. Extend user_accounts with salted PBKDF2 pinHash (plain PINs hashed on next ensureSeeded)
                addColumnIfMissing(db, "user_accounts", "pinHash", "TEXT NOT NULL DEFAULT ''")

                // 4. Extend authorized_mobiles with first-time registration, OTP verification & lockout tracking
                addColumnIfMissing(db, "authorized_mobiles", "firstTimeRegEnabled", "INTEGER NOT NULL DEFAULT 1")
                addColumnIfMissing(db, "authorized_mobiles", "isRegistered", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "authorized_mobiles", "otpVerifiedAtMs", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "authorized_mobiles", "registeredDeviceId", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "authorized_mobiles", "failedLoginAttempts", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "authorized_mobiles", "lockedUntilMs", "INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructive upgrade: add ProductUnitType column while preserving 100% of existing
                // products, stock balances, transactions, categories, PINs, and accounts.
                addColumnIfMissing(db, "products", "unitType", "TEXT NOT NULL DEFAULT 'CYLINDER'")
                db.execSQL(
                    "UPDATE products SET unitType = 'PIECE' WHERE UPPER(TRIM(unit)) IN ('PCS', 'PIECE', 'PIECES', 'PC')"
                )
                db.execSQL(
                    "UPDATE products SET unitType = 'METER' WHERE UPPER(TRIM(unit)) IN ('M', 'METER', 'METERS', 'MTR', 'METRE')"
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS suppliers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyName TEXT NOT NULL,
                        contactPerson TEXT NOT NULL DEFAULT '',
                        mobileNumber TEXT NOT NULL DEFAULT '',
                        whatsAppNumber TEXT NOT NULL DEFAULT '',
                        email TEXT NOT NULL DEFAULT '',
                        address TEXT NOT NULL DEFAULT '',
                        trnVatNumber TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        isActive INTEGER NOT NULL DEFAULT 1,
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_suppliers_companyName ON suppliers(companyName)")
                // Non-destructively populate Supplier Master from any historical purchase company names
                // without modifying or deleting any historical stock_transactions records.
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO suppliers (companyName, createdAtMs, updatedAtMs)
                    SELECT TRIM(purchaseCompanyName), $now, $now
                    FROM stock_transactions
                    WHERE id IN (
                        SELECT MIN(id)
                        FROM stock_transactions
                        WHERE TRIM(purchaseCompanyName) != ''
                        GROUP BY LOWER(TRIM(purchaseCompanyName))
                    )
                    """.trimIndent()
                )
            }
        }

        fun defaultReportFolders(nowMs: Long = System.currentTimeMillis()): List<ReportFolderEntity> {
            return ReportType.entries.mapIndexed { index, reportType ->
                ReportFolderEntity(
                    folderKey = reportType.name,
                    title = reportType.title,
                    subtitle = reportType.subtitle,
                    reportTypeName = reportType.name,
                    iconKey = reportType.name,
                    sortOrder = index,
                    isVisible = true,
                    isSystemDefault = true,
                    updatedAtMs = nowMs
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS report_folders (
                        folderKey TEXT PRIMARY KEY NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT NOT NULL DEFAULT '',
                        reportTypeName TEXT NOT NULL,
                        iconKey TEXT NOT NULL DEFAULT 'FOLDER',
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        isVisible INTEGER NOT NULL DEFAULT 1,
                        isSystemDefault INTEGER NOT NULL DEFAULT 1,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                defaultReportFolders(now).forEach { folder ->
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO report_folders
                        (folderKey, title, subtitle, reportTypeName, iconKey, sortOrder, isVisible, isSystemDefault, updatedAtMs)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                        arrayOf<Any>(
                            folder.folderKey,
                            folder.title,
                            folder.subtitle,
                            folder.reportTypeName,
                            folder.iconKey,
                            folder.sortOrder,
                            if (folder.isVisible) 1 else 0,
                            if (folder.isSystemDefault) 1 else 0,
                            folder.updatedAtMs
                        )
                    )
                }
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cylinder_qr_registry (
                        qrCodeId TEXT PRIMARY KEY NOT NULL,
                        companyName TEXT NOT NULL DEFAULT 'C&A GAS',
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        cylinderSize TEXT NOT NULL DEFAULT '',
                        gasCategory TEXT NOT NULL DEFAULT 'INDUSTRIAL_GAS',
                        fillStatus TEXT NOT NULL DEFAULT 'FULL',
                        locationType TEXT NOT NULL DEFAULT 'MAIN_STORE',
                        vehicleId INTEGER,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        customerName TEXT NOT NULL DEFAULT '',
                        supplierName TEXT NOT NULL DEFAULT '',
                        isPendingEmptyReturn INTEGER NOT NULL DEFAULT 0,
                        isActive INTEGER NOT NULL DEFAULT 1,
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0,
                        lastOperationSummary TEXT NOT NULL DEFAULT 'Registered'
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_qr_registry_productId ON cylinder_qr_registry(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_qr_registry_locationType ON cylinder_qr_registry(locationType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_qr_registry_vehicleId ON cylinder_qr_registry(vehicleId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cylinder_qr_scan_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        scanSessionKey TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        operationCode TEXT NOT NULL,
                        operationTitle TEXT NOT NULL,
                        role TEXT NOT NULL,
                        actorId INTEGER NOT NULL,
                        actorName TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        beforeStatus TEXT NOT NULL,
                        afterStatus TEXT NOT NULL,
                        stockMovementSummary TEXT NOT NULL,
                        linkedTransactionId INTEGER,
                        counterpartyName TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_cylinder_qr_scan_logs_scanSessionKey ON cylinder_qr_scan_logs(scanSessionKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_qr_scan_logs_qrCodeId ON cylinder_qr_scan_logs(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_qr_scan_logs_businessDate ON cylinder_qr_scan_logs(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_qr_scan_logs_timestampMs ON cylinder_qr_scan_logs(timestampMs)")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS qr_serial_state (
                        id INTEGER PRIMARY KEY NOT NULL,
                        prefix TEXT NOT NULL DEFAULT 'CAG',
                        lastAllocatedSerial INTEGER NOT NULL DEFAULT 0,
                        totalGenerated INTEGER NOT NULL DEFAULT 0,
                        totalPrinted INTEGER NOT NULL DEFAULT 0,
                        totalReprinted INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO qr_serial_state (id, prefix, lastAllocatedSerial, totalGenerated, totalPrinted, totalReprinted, updatedAtMs) VALUES (1, 'CAG', 0, 0, 0, 0, $now)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS qr_serial_batches (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        batchCode TEXT NOT NULL,
                        startSerial INTEGER NOT NULL,
                        endSerial INTEGER NOT NULL,
                        startQrId TEXT NOT NULL,
                        endQrId TEXT NOT NULL,
                        quantity INTEGER NOT NULL,
                        isReprint INTEGER NOT NULL DEFAULT 0,
                        reprintQrId TEXT NOT NULL DEFAULT '',
                        stickerWidthMm REAL NOT NULL DEFAULT 40.0,
                        stickerHeightMm REAL NOT NULL DEFAULT 40.0,
                        pageSize TEXT NOT NULL DEFAULT 'A4',
                        rowsPerPage INTEGER NOT NULL DEFAULT 6,
                        colsPerPage INTEGER NOT NULL DEFAULT 4,
                        marginMm REAL NOT NULL DEFAULT 10.0,
                        horizontalSpacingMm REAL NOT NULL DEFAULT 5.0,
                        verticalSpacingMm REAL NOT NULL DEFAULT 5.0,
                        createdByAdminId INTEGER NOT NULL DEFAULT 0,
                        createdByAdminName TEXT NOT NULL DEFAULT 'Admin',
                        pdfFilePath TEXT NOT NULL DEFAULT '',
                        createdAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_qr_serial_batches_batchCode ON qr_serial_batches(batchCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_serial_batches_createdAtMs ON qr_serial_batches(createdAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS qr_sticker_inventory (
                        qrCodeId TEXT PRIMARY KEY NOT NULL,
                        serialNumber INTEGER NOT NULL,
                        batchCode TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'UNUSED',
                        printCount INTEGER NOT NULL DEFAULT 0,
                        reprintCount INTEGER NOT NULL DEFAULT 0,
                        assignedProductId INTEGER,
                        assignedProductName TEXT NOT NULL DEFAULT '',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_qr_sticker_inventory_serialNumber ON qr_sticker_inventory(serialNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_sticker_inventory_status ON qr_sticker_inventory(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_sticker_inventory_batchCode ON qr_sticker_inventory(batchCode)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS qr_registration_requests (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        requestKey TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        gasCategory TEXT NOT NULL,
                        brandCompany TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        cylinderSize TEXT NOT NULL,
                        physicalLocation TEXT NOT NULL,
                        vehicleId INTEGER,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        scannedAtMs INTEGER NOT NULL DEFAULT 0,
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        reviewedByAdminName TEXT NOT NULL DEFAULT '',
                        reviewedAtMs INTEGER NOT NULL DEFAULT 0,
                        rejectionReason TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_qr_registration_requests_requestKey ON qr_registration_requests(requestKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_registration_requests_qrCodeId ON qr_registration_requests(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_registration_requests_status ON qr_registration_requests(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_registration_requests_scannedAtMs ON qr_registration_requests(scannedAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pending_empty_returns (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        holdKey TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        gasCategory TEXT NOT NULL,
                        brandCompany TEXT NOT NULL DEFAULT 'C&A GAS',
                        cylinderSize TEXT NOT NULL DEFAULT '',
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        customerName TEXT NOT NULL DEFAULT '',
                        businessDate TEXT NOT NULL,
                        linkedIssueLedgerId INTEGER,
                        status TEXT NOT NULL DEFAULT 'PENDING_STORE_RECEIVING',
                        returnedAtMs INTEGER NOT NULL DEFAULT 0,
                        receivedByStoreActorId INTEGER NOT NULL DEFAULT 0,
                        receivedByStoreActorName TEXT NOT NULL DEFAULT '',
                        receivedAtMs INTEGER NOT NULL DEFAULT 0,
                        linkedReceiveTxId INTEGER,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_pending_empty_returns_holdKey ON pending_empty_returns(holdKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_empty_returns_qrCodeId ON pending_empty_returns(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_empty_returns_status ON pending_empty_returns(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_empty_returns_staffId ON pending_empty_returns(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_empty_returns_vehicleId ON pending_empty_returns(vehicleId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS invalid_qr_scan_alerts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        incidentCode TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        qrCodeId TEXT NOT NULL,
                        productId INTEGER NOT NULL DEFAULT 0,
                        productName TEXT NOT NULL DEFAULT '',
                        gasCategory TEXT NOT NULL DEFAULT '',
                        brandCompany TEXT NOT NULL DEFAULT '',
                        cylinderSize TEXT NOT NULL DEFAULT '',
                        expectedStatus TEXT NOT NULL,
                        actualStatus TEXT NOT NULL,
                        currentLocation TEXT NOT NULL DEFAULT '',
                        scanAttemptType TEXT NOT NULL,
                        rejectionMessage TEXT NOT NULL,
                        resultSummary TEXT NOT NULL DEFAULT 'Rejected – No Stock Change',
                        notificationDeliveryStatus TEXT NOT NULL DEFAULT 'DELIVERED',
                        reviewStatus TEXT NOT NULL DEFAULT 'OPEN',
                        reviewedByAdminName TEXT NOT NULL DEFAULT '',
                        reviewedAtMs INTEGER NOT NULL DEFAULT 0,
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_invalid_qr_scan_alerts_incidentCode ON invalid_qr_scan_alerts(incidentCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_invalid_qr_scan_alerts_qrCodeId ON invalid_qr_scan_alerts(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_invalid_qr_scan_alerts_staffId ON invalid_qr_scan_alerts(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_invalid_qr_scan_alerts_reviewStatus ON invalid_qr_scan_alerts(reviewStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_invalid_qr_scan_alerts_timestampMs ON invalid_qr_scan_alerts(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS staff_duty_schedules (
                        staffUserId INTEGER PRIMARY KEY NOT NULL,
                        staffName TEXT NOT NULL DEFAULT '',
                        dutyStartTime TEXT NOT NULL DEFAULT '08:00',
                        dutyEndTime TEXT NOT NULL DEFAULT '18:00',
                        breakStartTime TEXT NOT NULL DEFAULT '13:00',
                        breakEndTime TEXT NOT NULL DEFAULT '14:00',
                        weeklyOffDaysCsv TEXT NOT NULL DEFAULT 'SUNDAY',
                        leaveDatesCsv TEXT NOT NULL DEFAULT '',
                        holidayDatesCsv TEXT NOT NULL DEFAULT '',
                        otherOffDutyNotes TEXT NOT NULL DEFAULT '',
                        reminderLeadMinutes INTEGER NOT NULL DEFAULT 10,
                        remindersEnabled INTEGER NOT NULL DEFAULT 1,
                        soundEnabled INTEGER NOT NULL DEFAULT 1,
                        updatedByAdminName TEXT NOT NULL DEFAULT 'Admin',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS emergency_orders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        orderCode TEXT NOT NULL,
                        createdByUserId INTEGER NOT NULL,
                        createdByName TEXT NOT NULL,
                        createdByRole TEXT NOT NULL,
                        message TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'ACTIVE',
                        activeRecipientCount INTEGER NOT NULL DEFAULT 0,
                        completedByStaffId INTEGER,
                        completedByStaffName TEXT NOT NULL DEFAULT '',
                        completedAtMs INTEGER NOT NULL DEFAULT 0,
                        createdAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_emergency_orders_orderCode ON emergency_orders(orderCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_emergency_orders_status ON emergency_orders(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_emergency_orders_createdAtMs ON emergency_orders(createdAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS emergency_order_responses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        orderId INTEGER NOT NULL,
                        orderCode TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        notificationStatus TEXT NOT NULL DEFAULT 'SENT',
                        sentAtMs INTEGER NOT NULL DEFAULT 0,
                        deliveredAtMs INTEGER NOT NULL DEFAULT 0,
                        viewedAtMs INTEGER NOT NULL DEFAULT 0,
                        responseStatus TEXT NOT NULL DEFAULT 'NO_RESPONSE',
                        staffMessage TEXT NOT NULL DEFAULT '',
                        availabilityNote TEXT NOT NULL DEFAULT '',
                        estimatedCompletionTime TEXT NOT NULL DEFAULT '',
                        isNextShiftOption INTEGER NOT NULL DEFAULT 0,
                        respondedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_emergency_order_responses_orderId_staffId ON emergency_order_responses(orderId, staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_emergency_order_responses_staffId ON emergency_order_responses(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_emergency_order_responses_responseStatus ON emergency_order_responses(responseStatus)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS emergency_delivery_claims (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        orderId INTEGER NOT NULL,
                        orderCode TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        customerName TEXT NOT NULL DEFAULT '',
                        billNumber TEXT NOT NULL,
                        normalizedBillNumber TEXT NOT NULL,
                        billPhotoUri TEXT NOT NULL,
                        deliveredAtMs INTEGER NOT NULL DEFAULT 0,
                        isOffDutyCompletion INTEGER NOT NULL DEFAULT 0,
                        dutyEvaluationNote TEXT NOT NULL DEFAULT '',
                        calculatedRewardCoins REAL NOT NULL DEFAULT 1.0,
                        claimStatus TEXT NOT NULL DEFAULT 'PENDING_VERIFICATION',
                        verificationNote TEXT NOT NULL DEFAULT '',
                        reviewedByAdminName TEXT NOT NULL DEFAULT '',
                        reviewedAtMs INTEGER NOT NULL DEFAULT 0,
                        linkedCoinTxId INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_emergency_delivery_claims_orderId ON emergency_delivery_claims(orderId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_emergency_delivery_claims_normalizedBillNumber ON emergency_delivery_claims(normalizedBillNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_emergency_delivery_claims_staffId ON emergency_delivery_claims(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_emergency_delivery_claims_claimStatus ON emergency_delivery_claims(claimStatus)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bonus_rule_config (
                        id INTEGER PRIMARY KEY NOT NULL,
                        coinToAedRate REAL NOT NULL DEFAULT 0.25,
                        emergencyBonusEnabled INTEGER NOT NULL DEFAULT 1,
                        emergencyDutyCoins REAL NOT NULL DEFAULT 1.0,
                        emergencyOffDutyCoins REAL NOT NULL DEFAULT 2.0,
                        emptyCollectionBonusEnabled INTEGER NOT NULL DEFAULT 1,
                        emptyCollectionCoinsPerCylinder REAL NOT NULL DEFAULT 0.10,
                        fullDeliveryEmptyReturnEnabled INTEGER NOT NULL DEFAULT 1,
                        defaultNewProductFullReturnCoins REAL NOT NULL DEFAULT 0.20,
                        salesPerformanceBonusEnabled INTEGER NOT NULL DEFAULT 0,
                        effectiveFromMs INTEGER NOT NULL DEFAULT 0,
                        updatedByAdminName TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO bonus_rule_config (id, coinToAedRate, emergencyBonusEnabled, emergencyDutyCoins, emergencyOffDutyCoins, emptyCollectionBonusEnabled, emptyCollectionCoinsPerCylinder, fullDeliveryEmptyReturnEnabled, defaultNewProductFullReturnCoins, salesPerformanceBonusEnabled, effectiveFromMs, updatedByAdminName, updatedAtMs) VALUES (1, 0.25, 1, 1.0, 2.0, 1, 0.10, 1, 0.20, 0, $now, 'System', $now)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS product_bonus_rates (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        gasCategory TEXT NOT NULL,
                        coinRate REAL NOT NULL DEFAULT 0.20,
                        isEligible INTEGER NOT NULL DEFAULT 1,
                        effectiveFromMs INTEGER NOT NULL DEFAULT 0,
                        updatedByAdminName TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_product_bonus_rates_productId ON product_bonus_rates(productId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bonus_rule_audit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        adminId INTEGER NOT NULL,
                        adminName TEXT NOT NULL,
                        ruleKey TEXT NOT NULL,
                        previousValue TEXT NOT NULL,
                        newValue TEXT NOT NULL,
                        changeReason TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bonus_rule_audit_logs_timestampMs ON bonus_rule_audit_logs(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cylinder_coin_ledger (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        ledgerKey TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        returnedEmptyQrCodeId TEXT NOT NULL DEFAULT '',
                        linkedIssueTxId INTEGER,
                        linkedDeliveryTxId INTEGER,
                        linkedHoldReturnId INTEGER,
                        linkedStoreReceiveTxId INTEGER,
                        linkedPositiveCoinTxId INTEGER,
                        businessDate TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        gasCategory TEXT NOT NULL,
                        cylinderSize TEXT NOT NULL DEFAULT '',
                        provisionalNegativeCoins REAL NOT NULL,
                        settledPositiveCoins REAL NOT NULL DEFAULT 0.0,
                        stage TEXT NOT NULL DEFAULT 'FULL_ISSUED_NEGATIVE_PENDING',
                        isNegativeCleared INTEGER NOT NULL DEFAULT 0,
                        issuedAtMs INTEGER NOT NULL DEFAULT 0,
                        deliveredAtMs INTEGER NOT NULL DEFAULT 0,
                        returnedAtMs INTEGER NOT NULL DEFAULT 0,
                        storeReceivedAtMs INTEGER NOT NULL DEFAULT 0,
                        settledAtMs INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_cylinder_coin_ledger_ledgerKey ON cylinder_coin_ledger(ledgerKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_coin_ledger_qrCodeId ON cylinder_coin_ledger(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_coin_ledger_returnedEmptyQrCodeId ON cylinder_coin_ledger(returnedEmptyQrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_coin_ledger_stage ON cylinder_coin_ledger(stage)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_coin_ledger_staffId ON cylinder_coin_ledger(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cylinder_coin_ledger_vehicleId ON cylinder_coin_ledger(vehicleId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vehicle_coin_transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idempotencyKey TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        rewardCategory TEXT NOT NULL,
                        coinsDelta REAL NOT NULL,
                        productId INTEGER,
                        productName TEXT NOT NULL DEFAULT '',
                        qrCodeId TEXT NOT NULL DEFAULT '',
                        referenceId TEXT NOT NULL DEFAULT '',
                        businessDate TEXT NOT NULL,
                        yearMonth TEXT NOT NULL,
                        approvalStatus TEXT NOT NULL DEFAULT 'APPROVED',
                        approvedByAdminName TEXT NOT NULL DEFAULT 'System Verified',
                        reasonOrNotes TEXT NOT NULL DEFAULT '',
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicle_coin_transactions_idempotencyKey ON vehicle_coin_transactions(idempotencyKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_coin_transactions_vehicleId ON vehicle_coin_transactions(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_coin_transactions_staffId ON vehicle_coin_transactions(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_coin_transactions_rewardCategory ON vehicle_coin_transactions(rewardCategory)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_coin_transactions_yearMonth ON vehicle_coin_transactions(yearMonth)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_coin_transactions_timestampMs ON vehicle_coin_transactions(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS monthly_reward_approvals (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        yearMonth TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        totalCoins REAL NOT NULL,
                        appliedCoinToAedRate REAL NOT NULL,
                        totalAedAmount REAL NOT NULL,
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        approvedByAdminName TEXT NOT NULL DEFAULT '',
                        approvalNotes TEXT NOT NULL DEFAULT '',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_monthly_reward_approvals_yearMonth_vehicleId ON monthly_reward_approvals(yearMonth, vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_monthly_reward_approvals_yearMonth ON monthly_reward_approvals(yearMonth)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS notification_delivery_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        dedupKey TEXT NOT NULL,
                        notificationType TEXT NOT NULL,
                        recipientScope TEXT NOT NULL,
                        recipientUserId INTEGER NOT NULL DEFAULT 0,
                        recipientName TEXT NOT NULL DEFAULT '',
                        title TEXT NOT NULL,
                        body TEXT NOT NULL,
                        deliveryStatus TEXT NOT NULL DEFAULT 'DELIVERED',
                        retryCount INTEGER NOT NULL DEFAULT 0,
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        deliveredAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_notification_delivery_records_dedupKey ON notification_delivery_records(dedupKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notification_delivery_records_deliveryStatus ON notification_delivery_records(deliveryStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notification_delivery_records_createdAtMs ON notification_delivery_records(createdAtMs)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Extend cylinder_qr_registry non-destructively for permanent identity & replacement lineage
                addColumnIfMissing(db, "cylinder_qr_registry", "cylinderIdentityId", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "cylinder_qr_registry", "replacedByQrCodeId", "TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE cylinder_qr_registry SET cylinderIdentityId = qrCodeId WHERE cylinderIdentityId = ''")

                // 2. Extend qr_serial_batches & qr_sticker_inventory for Staff-wise A4 allocation + 2 extra spares
                addColumnIfMissing(db, "qr_serial_batches", "allocatedToStaffId", "INTEGER DEFAULT NULL")
                addColumnIfMissing(db, "qr_serial_batches", "allocatedToStaffName", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "qr_serial_batches", "spareCountIncluded", "INTEGER NOT NULL DEFAULT 0")

                addColumnIfMissing(db, "qr_sticker_inventory", "allocatedToStaffId", "INTEGER DEFAULT NULL")
                addColumnIfMissing(db, "qr_sticker_inventory", "allocatedToStaffName", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "qr_sticker_inventory", "isSpareSticker", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "qr_sticker_inventory", "replacedByQrId", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "qr_sticker_inventory", "retiredReason", "TEXT NOT NULL DEFAULT ''")

                // 3. Damaged QR Sticker Replacement History (Full & Empty cylinders)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS qr_replacement_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        replacementCode TEXT NOT NULL,
                        cylinderIdentityId TEXT NOT NULL,
                        oldQrCodeId TEXT NOT NULL,
                        newQrCodeId TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        brandCompany TEXT NOT NULL,
                        cylinderSize TEXT NOT NULL,
                        fillStatus TEXT NOT NULL,
                        locationType TEXT NOT NULL,
                        locationLabel TEXT NOT NULL,
                        oldQrReadable INTEGER NOT NULL DEFAULT 1,
                        requiresAdminVerification INTEGER NOT NULL DEFAULT 0,
                        status TEXT NOT NULL DEFAULT 'COMPLETED',
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        verifiedByAdminName TEXT NOT NULL DEFAULT '',
                        verifiedAtMs INTEGER NOT NULL DEFAULT 0,
                        reason TEXT NOT NULL DEFAULT 'Damaged QR sticker replaced',
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_qr_replacement_history_replacementCode ON qr_replacement_history(replacementCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_replacement_history_cylinderIdentityId ON qr_replacement_history(cylinderIdentityId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_replacement_history_oldQrCodeId ON qr_replacement_history(oldQrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_replacement_history_newQrCodeId ON qr_replacement_history(newQrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_replacement_history_status ON qr_replacement_history(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_replacement_history_timestampMs ON qr_replacement_history(timestampMs)")

                // 4. Dedicated JINU – REFILLING orders table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS jinu_refill_orders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        refillOrderKey TEXT NOT NULL,
                        refillBatchCode TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        cylinderIdentityId TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        brandCompany TEXT NOT NULL DEFAULT 'C&A GAS',
                        cylinderSize TEXT NOT NULL DEFAULT '',
                        supplierPlantName TEXT NOT NULL DEFAULT 'Refill Plant',
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        issuedAtMs INTEGER NOT NULL DEFAULT 0,
                        returnedAtMs INTEGER NOT NULL DEFAULT 0,
                        returnedByStaffId INTEGER NOT NULL DEFAULT 0,
                        returnedByStaffName TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'SENT_FOR_REFILL',
                        issueTxId INTEGER,
                        returnTxId INTEGER,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_jinu_refill_orders_refillOrderKey ON jinu_refill_orders(refillOrderKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jinu_refill_orders_qrCodeId ON jinu_refill_orders(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jinu_refill_orders_status ON jinu_refill_orders(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jinu_refill_orders_staffId ON jinu_refill_orders(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jinu_refill_orders_issuedAtMs ON jinu_refill_orders(issuedAtMs)")

                // 5. Customer Empty Cylinder Pending Tracker
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS customer_empty_pending_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        recordKey TEXT NOT NULL,
                        exchangeBatchCode TEXT NOT NULL,
                        customerName TEXT NOT NULL,
                        customerPhone TEXT NOT NULL DEFAULT '',
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        brandCompany TEXT NOT NULL DEFAULT 'C&A GAS',
                        cylinderSize TEXT NOT NULL DEFAULT '',
                        fullDeliveredQty INTEGER NOT NULL,
                        emptyReceivedQty INTEGER NOT NULL,
                        emptyPendingQty INTEGER NOT NULL,
                        deliveredQrIdsCsv TEXT NOT NULL DEFAULT '',
                        returnedQrIdsCsv TEXT NOT NULL DEFAULT '',
                        vehicleId INTEGER,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'OPEN',
                        notes TEXT NOT NULL DEFAULT '',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_customer_empty_pending_records_recordKey ON customer_empty_pending_records(recordKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_empty_pending_records_customerName ON customer_empty_pending_records(customerName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_empty_pending_records_status ON customer_empty_pending_records(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_empty_pending_records_staffId ON customer_empty_pending_records(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_empty_pending_records_createdAtMs ON customer_empty_pending_records(createdAtMs)")

                // 6. Dedicated OLD EMPTY COLLECTOR records
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS old_empty_collections (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        collectionKey TEXT NOT NULL,
                        collectionBatchCode TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        cylinderIdentityId TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        brandCompany TEXT NOT NULL DEFAULT 'C&A GAS',
                        cylinderSize TEXT NOT NULL DEFAULT '',
                        sourceCustomerName TEXT NOT NULL DEFAULT '',
                        sourcePhone TEXT NOT NULL DEFAULT '',
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        registrationType TEXT NOT NULL DEFAULT 'EXISTING_QR',
                        verificationStatus TEXT NOT NULL DEFAULT 'PENDING_VERIFICATION',
                        processedByAdminName TEXT NOT NULL DEFAULT '',
                        processedAtMs INTEGER NOT NULL DEFAULT 0,
                        linkedStoreInwardTxId INTEGER,
                        notes TEXT NOT NULL DEFAULT '',
                        collectedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_old_empty_collections_collectionKey ON old_empty_collections(collectionKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_old_empty_collections_qrCodeId ON old_empty_collections(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_old_empty_collections_verificationStatus ON old_empty_collections(verificationStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_old_empty_collections_staffId ON old_empty_collections(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_old_empty_collections_collectedAtMs ON old_empty_collections(collectedAtMs)")

                // 7. Complete Traceable QR Smart Audit Events
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS qr_smart_audit_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventKey TEXT NOT NULL,
                        transactionId TEXT NOT NULL DEFAULT '',
                        cylinderIdentityId TEXT NOT NULL DEFAULT '',
                        activeQrCodeId TEXT NOT NULL DEFAULT '',
                        relatedQrCodeId TEXT NOT NULL DEFAULT '',
                        eventType TEXT NOT NULL,
                        actorId INTEGER NOT NULL,
                        actorName TEXT NOT NULL,
                        actorRole TEXT NOT NULL,
                        previousStatus TEXT NOT NULL DEFAULT '',
                        newStatus TEXT NOT NULL DEFAULT '',
                        previousLocation TEXT NOT NULL DEFAULT '',
                        newLocation TEXT NOT NULL DEFAULT '',
                        details TEXT NOT NULL,
                        businessDate TEXT NOT NULL DEFAULT '',
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_qr_smart_audit_events_eventKey ON qr_smart_audit_events(eventKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_smart_audit_events_cylinderIdentityId ON qr_smart_audit_events(cylinderIdentityId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_smart_audit_events_activeQrCodeId ON qr_smart_audit_events(activeQrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_smart_audit_events_eventType ON qr_smart_audit_events(eventType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_qr_smart_audit_events_timestampMs ON qr_smart_audit_events(timestampMs)")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS manual_stock_permissions (
                        targetUserId INTEGER PRIMARY KEY NOT NULL,
                        targetUserName TEXT NOT NULL DEFAULT '',
                        targetUserRole TEXT NOT NULL DEFAULT 'STAFF',
                        isUnlocked INTEGER NOT NULL DEFAULT 0,
                        grantedByAdminId INTEGER NOT NULL DEFAULT 0,
                        grantedByAdminName TEXT NOT NULL DEFAULT '',
                        grantReason TEXT NOT NULL DEFAULT '',
                        grantedAtMs INTEGER NOT NULL DEFAULT 0,
                        expiresAtMs INTEGER NOT NULL DEFAULT 0,
                        revokedByAdminName TEXT NOT NULL DEFAULT '',
                        revokedAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_manual_stock_permissions_isUnlocked ON manual_stock_permissions(isUnlocked)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_manual_stock_permissions_updatedAtMs ON manual_stock_permissions(updatedAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS manual_stock_audit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        auditCode TEXT NOT NULL,
                        eventKind TEXT NOT NULL DEFAULT 'MANUAL_STOCK_CHANGE',
                        grantedByAdminId INTEGER NOT NULL DEFAULT 0,
                        grantedByAdminName TEXT NOT NULL DEFAULT '',
                        usedByUserId INTEGER NOT NULL,
                        usedByName TEXT NOT NULL,
                        usedByRole TEXT NOT NULL,
                        operationType TEXT NOT NULL,
                        productId INTEGER NOT NULL DEFAULT 0,
                        productName TEXT NOT NULL DEFAULT '',
                        locationLabel TEXT NOT NULL DEFAULT '',
                        oldQuantity INTEGER NOT NULL DEFAULT 0,
                        newQuantity INTEGER NOT NULL DEFAULT 0,
                        deltaQuantity INTEGER NOT NULL DEFAULT 0,
                        reason TEXT NOT NULL DEFAULT '',
                        businessDate TEXT NOT NULL DEFAULT '',
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_manual_stock_audit_logs_auditCode ON manual_stock_audit_logs(auditCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_manual_stock_audit_logs_usedByUserId ON manual_stock_audit_logs(usedByUserId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_manual_stock_audit_logs_timestampMs ON manual_stock_audit_logs(timestampMs)")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_dashboard_layouts (
                        userId INTEGER PRIMARY KEY NOT NULL,
                        role TEXT NOT NULL,
                        orderedWidgetKeysCsv TEXT NOT NULL,
                        hiddenWidgetKeysCsv TEXT NOT NULL DEFAULT '',
                        layoutStyle TEXT NOT NULL DEFAULT 'STANDARD',
                        pinnedQuickActionsCsv TEXT NOT NULL DEFAULT '',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sad_empty_reminder_config (
                        id INTEGER PRIMARY KEY NOT NULL,
                        enabled INTEGER NOT NULL DEFAULT 1,
                        frequencyHours INTEGER NOT NULL DEFAULT 24,
                        enableWhereIsEmpty INTEGER NOT NULL DEFAULT 1,
                        enableDontForget INTEGER NOT NULL DEFAULT 1,
                        enableStillMissing INTEGER NOT NULL DEFAULT 1,
                        quietStartHour INTEGER NOT NULL DEFAULT 22,
                        quietEndHour INTEGER NOT NULL DEFAULT 7,
                        updatedBy TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sad_empty_reminder_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        dedupeKey TEXT NOT NULL,
                        customerKey TEXT NOT NULL,
                        customerName TEXT NOT NULL,
                        brandTag TEXT NOT NULL DEFAULT '',
                        pendingCount INTEGER NOT NULL,
                        templateType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        message TEXT NOT NULL,
                        languageCode TEXT NOT NULL DEFAULT 'en',
                        targetStaffId INTEGER NOT NULL DEFAULT 0,
                        isCleared INTEGER NOT NULL DEFAULT 0,
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        clearedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sad_empty_reminder_logs_dedupeKey ON sad_empty_reminder_logs(dedupeKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sad_empty_reminder_logs_customerKey ON sad_empty_reminder_logs(customerKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sad_empty_reminder_logs_targetStaffId ON sad_empty_reminder_logs(targetStaffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sad_empty_reminder_logs_isCleared ON sad_empty_reminder_logs(isCleared)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS staff_gps_locations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        pointKey TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        employeeCode TEXT NOT NULL DEFAULT '',
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        businessDate TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        accuracyMeters REAL NOT NULL DEFAULT 0,
                        speedMps REAL NOT NULL DEFAULT 0,
                        bearing REAL NOT NULL DEFAULT 0,
                        dutyStatus TEXT NOT NULL DEFAULT 'ON_DUTY',
                        deliveryStatus TEXT NOT NULL DEFAULT 'ACTIVE_ROUTE',
                        trackingState TEXT NOT NULL DEFAULT 'LIVE',
                        provider TEXT NOT NULL DEFAULT 'GPS',
                        recordedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_staff_gps_locations_pointKey ON staff_gps_locations(pointKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_staff_gps_locations_staffId_businessDate ON staff_gps_locations(staffId, businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_staff_gps_locations_recordedAtMs ON staff_gps_locations(recordedAtMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_staff_gps_locations_vehicleId ON staff_gps_locations(vehicleId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS staff_tracking_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sessionKey TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        businessDate TEXT NOT NULL,
                        isActive INTEGER NOT NULL DEFAULT 0,
                        startedAtMs INTEGER NOT NULL DEFAULT 0,
                        stoppedAtMs INTEGER NOT NULL DEFAULT 0,
                        stopReason TEXT NOT NULL DEFAULT '',
                        continueDuringLunch INTEGER NOT NULL DEFAULT 0,
                        lastHeartbeatMs INTEGER NOT NULL DEFAULT 0,
                        lastTrackingState TEXT NOT NULL DEFAULT 'OFFLINE',
                        privacyNoticeAcknowledgedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_staff_tracking_sessions_sessionKey ON staff_tracking_sessions(sessionKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_staff_tracking_sessions_staffId_businessDate ON staff_tracking_sessions(staffId, businessDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS gps_tracking_config (
                        id INTEGER PRIMARY KEY NOT NULL,
                        trackingEnabledDuringDuty INTEGER NOT NULL DEFAULT 1,
                        continueThroughLunchBreak INTEGER NOT NULL DEFAULT 0,
                        updateIntervalSeconds INTEGER NOT NULL DEFAULT 30,
                        staleThresholdMinutes INTEGER NOT NULL DEFAULT 5,
                        offlineAlertMinutes INTEGER NOT NULL DEFAULT 15,
                        retentionDays INTEGER NOT NULL DEFAULT 90,
                        updatedBy TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS gps_connectivity_alerts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        alertKey TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        alertType TEXT NOT NULL,
                        message TEXT NOT NULL,
                        isResolved INTEGER NOT NULL DEFAULT 0,
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        resolvedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_gps_connectivity_alerts_alertKey ON gps_connectivity_alerts(alertKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_gps_connectivity_alerts_staffId ON gps_connectivity_alerts(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_gps_connectivity_alerts_isResolved ON gps_connectivity_alerts(isResolved)")
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_vehicle_profiles (
                        vehicleId INTEGER PRIMARY KEY NOT NULL,
                        registrationNumber TEXT NOT NULL DEFAULT '',
                        vehicleStatus TEXT NOT NULL DEFAULT 'AVAILABLE',
                        insuranceExpiryDate TEXT NOT NULL DEFAULT '',
                        registrationExpiryDate TEXT NOT NULL DEFAULT '',
                        odometerKm REAL NOT NULL DEFAULT 0,
                        nextServiceDueDate TEXT NOT NULL DEFAULT '',
                        nextServiceOdometerKm REAL NOT NULL DEFAULT 0,
                        telematicsHardwareConnected INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT '',
                        updatedBy TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_geofences (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        zoneKey TEXT NOT NULL,
                        name TEXT NOT NULL,
                        zoneType TEXT NOT NULL DEFAULT 'AUTHORIZED_DELIVERY',
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        radiusMeters REAL NOT NULL DEFAULT 250,
                        isActive INTEGER NOT NULL DEFAULT 1,
                        cooldownMinutes INTEGER NOT NULL DEFAULT 10,
                        createdBy TEXT NOT NULL DEFAULT 'Admin',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fleet_geofences_zoneKey ON fleet_geofences(zoneKey)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_geofence_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventKey TEXT NOT NULL,
                        geofenceId INTEGER NOT NULL,
                        geofenceName TEXT NOT NULL,
                        zoneType TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        eventType TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        accuracyMeters REAL NOT NULL DEFAULT 0,
                        recordedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fleet_geofence_events_eventKey ON fleet_geofence_events(eventKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_geofence_events_geofenceId_staffId ON fleet_geofence_events(geofenceId, staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_geofence_events_recordedAtMs ON fleet_geofence_events(recordedAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_dispatch_assignments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        assignmentKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        customerName TEXT NOT NULL,
                        customerPhone TEXT NOT NULL DEFAULT '',
                        customerAddress TEXT NOT NULL DEFAULT '',
                        customerLat REAL,
                        customerLng REAL,
                        productSummary TEXT NOT NULL,
                        priority TEXT NOT NULL DEFAULT 'NORMAL',
                        sequenceOrder INTEGER NOT NULL DEFAULT 1,
                        assignedStaffId INTEGER NOT NULL DEFAULT 0,
                        assignedStaffName TEXT NOT NULL DEFAULT '',
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        proofPhotoUri TEXT NOT NULL DEFAULT '',
                        signaturePointsJson TEXT NOT NULL DEFAULT '',
                        customerOtpCode TEXT NOT NULL DEFAULT '',
                        customerOtpVerified INTEGER NOT NULL DEFAULT 0,
                        deliveryLat REAL,
                        deliveryLng REAL,
                        completedAtMs INTEGER NOT NULL DEFAULT 0,
                        failedReason TEXT NOT NULL DEFAULT '',
                        customerFeedback TEXT NOT NULL DEFAULT '',
                        customerRating INTEGER NOT NULL DEFAULT 0,
                        linkedStockTxRef TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        createdBy TEXT NOT NULL DEFAULT 'Admin',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fleet_dispatch_assignments_assignmentKey ON fleet_dispatch_assignments(assignmentKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_dispatch_assignments_businessDate ON fleet_dispatch_assignments(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_dispatch_assignments_assignedStaffId ON fleet_dispatch_assignments(assignedStaffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_dispatch_assignments_status ON fleet_dispatch_assignments(status)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_fuel_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        entryKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        staffId INTEGER NOT NULL DEFAULT 0,
                        staffName TEXT NOT NULL DEFAULT '',
                        liters REAL NOT NULL,
                        totalAed REAL NOT NULL,
                        pricePerLiterAed REAL NOT NULL,
                        odometerKm REAL NOT NULL,
                        receiptUri TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        recordedBy TEXT NOT NULL DEFAULT '',
                        recordedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fleet_fuel_entries_entryKey ON fleet_fuel_entries(entryKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_fuel_entries_vehicleId ON fleet_fuel_entries(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_fuel_entries_businessDate ON fleet_fuel_entries(businessDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_maintenance_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        recordKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        recordType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        notes TEXT NOT NULL DEFAULT '',
                        costAed REAL NOT NULL DEFAULT 0,
                        odometerKm REAL NOT NULL DEFAULT 0,
                        nextDueDate TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'OPEN',
                        checklistPassed INTEGER NOT NULL DEFAULT 1,
                        recordedBy TEXT NOT NULL DEFAULT '',
                        recordedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fleet_maintenance_records_recordKey ON fleet_maintenance_records(recordKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_maintenance_records_vehicleId ON fleet_maintenance_records(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_maintenance_records_status ON fleet_maintenance_records(status)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_expenses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        expenseKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        category TEXT NOT NULL,
                        amountAed REAL NOT NULL,
                        description TEXT NOT NULL,
                        receiptUri TEXT NOT NULL DEFAULT '',
                        recordedBy TEXT NOT NULL DEFAULT '',
                        recordedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fleet_expenses_expenseKey ON fleet_expenses(expenseKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_expenses_vehicleId ON fleet_expenses(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_expenses_businessDate ON fleet_expenses(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_expenses_category ON fleet_expenses(category)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_incidents (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        incidentKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        incidentType TEXT NOT NULL,
                        severity TEXT NOT NULL DEFAULT 'CRITICAL',
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        latitude REAL,
                        longitude REAL,
                        accuracyMeters REAL NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT '',
                        photoUri TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'OPEN',
                        acknowledgedBy TEXT NOT NULL DEFAULT '',
                        acknowledgedAtMs INTEGER NOT NULL DEFAULT 0,
                        resolvedBy TEXT NOT NULL DEFAULT '',
                        resolvedAtMs INTEGER NOT NULL DEFAULT 0,
                        resolutionNotes TEXT NOT NULL DEFAULT '',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fleet_incidents_incidentKey ON fleet_incidents(incidentKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_incidents_status ON fleet_incidents(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_incidents_severity ON fleet_incidents(severity)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_incidents_staffId ON fleet_incidents(staffId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_shift_handovers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        handoverKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        startShiftLat REAL,
                        startShiftLng REAL,
                        endShiftLat REAL,
                        endShiftLng REAL,
                        vehicleHandoverConfirmed INTEGER NOT NULL DEFAULT 0,
                        driverSafetyChecklistPassed INTEGER NOT NULL DEFAULT 0,
                        cylinderLoadSafetyPassed INTEGER NOT NULL DEFAULT 0,
                        odometerStartKm REAL NOT NULL DEFAULT 0,
                        odometerEndKm REAL NOT NULL DEFAULT 0,
                        handoverNotes TEXT NOT NULL DEFAULT '',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fleet_shift_handovers_handoverKey ON fleet_shift_handovers(handoverKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_shift_handovers_staffId_businessDate ON fleet_shift_handovers(staffId, businessDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_smart_notifications (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        dedupeKey TEXT NOT NULL,
                        priority TEXT NOT NULL,
                        category TEXT NOT NULL,
                        title TEXT NOT NULL,
                        message TEXT NOT NULL,
                        targetRole TEXT NOT NULL DEFAULT 'ALL',
                        targetStaffId INTEGER NOT NULL DEFAULT 0,
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        isRead INTEGER NOT NULL DEFAULT 0,
                        createdAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fleet_smart_notifications_dedupeKey ON fleet_smart_notifications(dedupeKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_smart_notifications_priority ON fleet_smart_notifications(priority)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_smart_notifications_isRead ON fleet_smart_notifications(isRead)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fleet_smart_notifications_createdAtMs ON fleet_smart_notifications(createdAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fleet_settings (
                        id INTEGER PRIMARY KEY NOT NULL,
                        storeName TEXT NOT NULL DEFAULT 'C&A GAS Main Store — Umm Al Quwain',
                        storeLat REAL NOT NULL DEFAULT 25.5647,
                        storeLng REAL NOT NULL DEFAULT 55.5552,
                        movingIntervalSeconds INTEGER NOT NULL DEFAULT 30,
                        stationaryIntervalSeconds INTEGER NOT NULL DEFAULT 180,
                        prolongedStopMinutes INTEGER NOT NULL DEFAULT 20,
                        routeDeviationMeters INTEGER NOT NULL DEFAULT 500,
                        speedAlertKmh INTEGER NOT NULL DEFAULT 100,
                        minAccuracyMeters REAL NOT NULL DEFAULT 65,
                        geofenceCooldownMinutes INTEGER NOT NULL DEFAULT 10,
                        requireCustomerOtp INTEGER NOT NULL DEFAULT 0,
                        emergencyContactPrimary TEXT NOT NULL DEFAULT '+971 6 765 0000',
                        emergencyContactPolice TEXT NOT NULL DEFAULT '999',
                        emergencyContactCivilDefense TEXT NOT NULL DEFAULT '997',
                        retentionDays INTEGER NOT NULL DEFAULT 90,
                        updatedBy TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS offline_gps_sync_queue (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        pointKey TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        businessDate TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        accuracyMeters REAL NOT NULL DEFAULT 0,
                        speedMps REAL NOT NULL DEFAULT 0,
                        bearing REAL NOT NULL DEFAULT 0,
                        batteryPercent INTEGER NOT NULL DEFAULT -1,
                        isMockLocation INTEGER NOT NULL DEFAULT 0,
                        eventTrigger TEXT NOT NULL DEFAULT 'PERIODIC',
                        recordedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0,
                        syncedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_offline_gps_sync_queue_pointKey ON offline_gps_sync_queue(pointKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_offline_gps_sync_queue_syncedToCloud ON offline_gps_sync_queue(syncedToCloud)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_offline_gps_sync_queue_staffId_businessDate ON offline_gps_sync_queue(staffId, businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_offline_gps_sync_queue_recordedAtMs ON offline_gps_sync_queue(recordedAtMs)")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_customers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        customerCode TEXT NOT NULL,
                        name TEXT NOT NULL,
                        mobileNumber TEXT NOT NULL,
                        normalizedMobile TEXT NOT NULL,
                        whatsappNumber TEXT NOT NULL DEFAULT '',
                        email TEXT NOT NULL DEFAULT '',
                        address TEXT NOT NULL DEFAULT '',
                        latitude REAL,
                        longitude REAL,
                        category TEXT NOT NULL DEFAULT 'RESIDENTIAL',
                        status TEXT NOT NULL DEFAULT 'ACTIVE',
                        deliveryArea TEXT NOT NULL DEFAULT 'Umm Al Quwain',
                        deliveryInstructions TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        customerTrn TEXT NOT NULL DEFAULT '',
                        creditLimitAed REAL NOT NULL DEFAULT 0.0,
                        outstandingBalanceAed REAL NOT NULL DEFAULT 0.0,
                        referralCode TEXT NOT NULL,
                        referredByCustomerId INTEGER,
                        cashbackBalanceAed REAL NOT NULL DEFAULT 0.0,
                        loyaltyPoints INTEGER NOT NULL DEFAULT 0,
                        createdBy TEXT NOT NULL DEFAULT 'Admin',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_customers_customerCode ON enterprise_customers(customerCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_customers_normalizedMobile ON enterprise_customers(normalizedMobile)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_customers_category ON enterprise_customers(category)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_customers_status ON enterprise_customers(status)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_customers_referralCode ON enterprise_customers(referralCode)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_customer_feedback (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        feedbackKey TEXT NOT NULL,
                        customerId INTEGER NOT NULL,
                        customerName TEXT NOT NULL,
                        entryType TEXT NOT NULL DEFAULT 'FEEDBACK',
                        rating INTEGER NOT NULL DEFAULT 5,
                        message TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'OPEN',
                        resolutionNotes TEXT NOT NULL DEFAULT '',
                        recordedBy TEXT NOT NULL DEFAULT 'Admin',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        resolvedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_customer_feedback_feedbackKey ON enterprise_customer_feedback(feedbackKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_customer_feedback_customerId ON enterprise_customer_feedback(customerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_customer_feedback_entryType ON enterprise_customer_feedback(entryType)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_orders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        orderNumber TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        customerId INTEGER NOT NULL,
                        customerName TEXT NOT NULL,
                        customerMobile TEXT NOT NULL DEFAULT '',
                        customerAddress TEXT NOT NULL DEFAULT '',
                        customerLat REAL,
                        customerLng REAL,
                        status TEXT NOT NULL DEFAULT 'NEW_ORDER',
                        isUrgent INTEGER NOT NULL DEFAULT 0,
                        scheduledDeliveryDate TEXT NOT NULL DEFAULT '',
                        deliveryInstructions TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        itemsSummary TEXT NOT NULL DEFAULT '',
                        totalCylinders INTEGER NOT NULL DEFAULT 0,
                        taxMode TEXT NOT NULL DEFAULT 'EXCLUSIVE',
                        vatRatePercent REAL NOT NULL DEFAULT 5.0,
                        subtotalAed REAL NOT NULL DEFAULT 0.0,
                        discountAed REAL NOT NULL DEFAULT 0.0,
                        deliveryChargeAed REAL NOT NULL DEFAULT 0.0,
                        deliveryChargeTaxable INTEGER NOT NULL DEFAULT 1,
                        vatAmountAed REAL NOT NULL DEFAULT 0.0,
                        grandTotalAed REAL NOT NULL DEFAULT 0.0,
                        assignedStaffId INTEGER NOT NULL DEFAULT 0,
                        assignedStaffName TEXT NOT NULL DEFAULT '',
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        linkedDispatchKey TEXT NOT NULL DEFAULT '',
                        linkedInvoiceNumber TEXT NOT NULL DEFAULT '',
                        cancelReason TEXT NOT NULL DEFAULT '',
                        createdBy TEXT NOT NULL DEFAULT 'Admin',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_orders_orderNumber ON enterprise_orders(orderNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_orders_customerId ON enterprise_orders(customerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_orders_status ON enterprise_orders(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_orders_assignedStaffId ON enterprise_orders(assignedStaffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_orders_businessDate ON enterprise_orders(businessDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_order_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        orderId INTEGER NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        categoryName TEXT NOT NULL DEFAULT '',
                        quantity INTEGER NOT NULL,
                        unitPriceAed REAL NOT NULL,
                        lineTotalAed REAL NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_order_items_orderId ON enterprise_order_items(orderId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_order_items_productId ON enterprise_order_items(productId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_notification_templates (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventCode TEXT NOT NULL,
                        title TEXT NOT NULL,
                        templateEn TEXT NOT NULL,
                        templateAr TEXT NOT NULL,
                        templateMl TEXT NOT NULL,
                        templateTa TEXT NOT NULL,
                        templateHi TEXT NOT NULL,
                        templatePs TEXT NOT NULL,
                        isActive INTEGER NOT NULL DEFAULT 1,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_notification_templates_eventCode ON enterprise_notification_templates(eventCode)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_notification_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        logKey TEXT NOT NULL,
                        customerId INTEGER NOT NULL,
                        customerName TEXT NOT NULL,
                        eventCode TEXT NOT NULL,
                        languageCode TEXT NOT NULL,
                        channel TEXT NOT NULL DEFAULT 'WHATSAPP_TEMPLATE',
                        renderedMessage TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'QUEUED',
                        sentBy TEXT NOT NULL DEFAULT 'System',
                        createdAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_notification_logs_logKey ON enterprise_notification_logs(logKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_notification_logs_customerId ON enterprise_notification_logs(customerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_notification_logs_createdAtMs ON enterprise_notification_logs(createdAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_loyalty_config (
                        id INTEGER PRIMARY KEY NOT NULL,
                        programEnabled INTEGER NOT NULL DEFAULT 1,
                        referrerRewardAed REAL NOT NULL DEFAULT 10.0,
                        newCustomerRewardAed REAL NOT NULL DEFAULT 5.0,
                        minimumOrderAmountAed REAL NOT NULL DEFAULT 50.0,
                        cashbackExpiryDays INTEGER NOT NULL DEFAULT 90,
                        maxRewardPerCustomerAed REAL NOT NULL DEFAULT 500.0,
                        pointsPer10Aed INTEGER NOT NULL DEFAULT 1,
                        updatedBy TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_loyalty_ledger (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        dedupeKey TEXT NOT NULL,
                        customerId INTEGER NOT NULL,
                        customerName TEXT NOT NULL,
                        rewardType TEXT NOT NULL,
                        cashbackDeltaAed REAL NOT NULL DEFAULT 0.0,
                        pointsDelta INTEGER NOT NULL DEFAULT 0,
                        referenceId TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        recordedBy TEXT NOT NULL DEFAULT 'System',
                        createdAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_loyalty_ledger_dedupeKey ON enterprise_loyalty_ledger(dedupeKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_loyalty_ledger_customerId ON enterprise_loyalty_ledger(customerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_loyalty_ledger_createdAtMs ON enterprise_loyalty_ledger(createdAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_vat_config (
                        id INTEGER PRIMARY KEY NOT NULL,
                        companyName TEXT NOT NULL DEFAULT 'C&A GAS — Industrial & LPG Distribution',
                        companyAddress TEXT NOT NULL DEFAULT 'Umm Al Quwain, United Arab Emirates',
                        companyPhone TEXT NOT NULL DEFAULT '+971 6 765 0000',
                        companyTrn TEXT NOT NULL DEFAULT '100000000000003',
                        defaultVatRatePercent REAL NOT NULL DEFAULT 5.0,
                        deliveryChargeTaxable INTEGER NOT NULL DEFAULT 1,
                        defaultTaxMode TEXT NOT NULL DEFAULT 'EXCLUSIVE',
                        invoicePrefix TEXT NOT NULL DEFAULT 'CA-INV',
                        creditNotePrefix TEXT NOT NULL DEFAULT 'CA-CN',
                        nextInvoiceSequence INTEGER NOT NULL DEFAULT 1001,
                        nextCreditNoteSequence INTEGER NOT NULL DEFAULT 101,
                        updatedBy TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_invoices (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        invoiceNumber TEXT NOT NULL,
                        dedupeKey TEXT NOT NULL,
                        orderId INTEGER,
                        orderNumber TEXT NOT NULL DEFAULT '',
                        customerId INTEGER NOT NULL,
                        customerName TEXT NOT NULL,
                        customerMobile TEXT NOT NULL DEFAULT '',
                        customerAddress TEXT NOT NULL DEFAULT '',
                        customerTrn TEXT NOT NULL DEFAULT '',
                        invoiceType TEXT NOT NULL DEFAULT 'CASH',
                        taxMode TEXT NOT NULL DEFAULT 'EXCLUSIVE',
                        invoiceDate TEXT NOT NULL,
                        dueDate TEXT NOT NULL,
                        subtotalAed REAL NOT NULL,
                        discountAed REAL NOT NULL DEFAULT 0.0,
                        deliveryChargeAed REAL NOT NULL DEFAULT 0.0,
                        deliveryChargeTaxable INTEGER NOT NULL DEFAULT 1,
                        taxableAmountAed REAL NOT NULL,
                        vatRatePercent REAL NOT NULL DEFAULT 5.0,
                        vatAmountAed REAL NOT NULL,
                        grandTotalAed REAL NOT NULL,
                        paidAmountAed REAL NOT NULL DEFAULT 0.0,
                        balanceDueAed REAL NOT NULL,
                        paymentStatus TEXT NOT NULL DEFAULT 'UNPAID',
                        staffId INTEGER NOT NULL DEFAULT 0,
                        staffName TEXT NOT NULL DEFAULT '',
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        referenceInvoiceNumber TEXT NOT NULL DEFAULT '',
                        cancelReason TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        createdBy TEXT NOT NULL DEFAULT 'Admin',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_invoices_invoiceNumber ON enterprise_invoices(invoiceNumber)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_invoices_dedupeKey ON enterprise_invoices(dedupeKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_invoices_customerId ON enterprise_invoices(customerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_invoices_invoiceDate ON enterprise_invoices(invoiceDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_invoices_paymentStatus ON enterprise_invoices(paymentStatus)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_invoice_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        invoiceId INTEGER NOT NULL,
                        productId INTEGER NOT NULL DEFAULT 0,
                        productName TEXT NOT NULL,
                        quantity INTEGER NOT NULL,
                        unitPriceAed REAL NOT NULL,
                        lineTotalAed REAL NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_invoice_items_invoiceId ON enterprise_invoice_items(invoiceId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_payments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        paymentRef TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        invoiceId INTEGER NOT NULL,
                        invoiceNumber TEXT NOT NULL,
                        customerId INTEGER NOT NULL,
                        customerName TEXT NOT NULL,
                        amountAed REAL NOT NULL,
                        method TEXT NOT NULL DEFAULT 'CASH',
                        isRefund INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT '',
                        recordedBy TEXT NOT NULL DEFAULT 'Admin',
                        recordedByRole TEXT NOT NULL DEFAULT 'ADMIN',
                        recordedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_payments_paymentRef ON enterprise_payments(paymentRef)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_payments_invoiceId ON enterprise_payments(invoiceId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_payments_customerId ON enterprise_payments(customerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_payments_businessDate ON enterprise_payments(businessDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_expenses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        expenseKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        category TEXT NOT NULL,
                        description TEXT NOT NULL,
                        netAmountAed REAL NOT NULL,
                        vatAmountAed REAL NOT NULL DEFAULT 0.0,
                        totalAmountAed REAL NOT NULL,
                        paymentMethod TEXT NOT NULL DEFAULT 'CASH',
                        receiptUri TEXT NOT NULL DEFAULT '',
                        approvalStatus TEXT NOT NULL DEFAULT 'APPROVED',
                        enteredBy TEXT NOT NULL DEFAULT 'Admin',
                        approvedBy TEXT NOT NULL DEFAULT '',
                        recordedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_expenses_expenseKey ON enterprise_expenses(expenseKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_expenses_businessDate ON enterprise_expenses(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_expenses_category ON enterprise_expenses(category)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_expenses_approvalStatus ON enterprise_expenses(approvalStatus)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_supplier_payables (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        purchaseInvoiceNo TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        supplierName TEXT NOT NULL,
                        itemsSummary TEXT NOT NULL,
                        netAmountAed REAL NOT NULL,
                        vatAmountAed REAL NOT NULL,
                        totalAmountAed REAL NOT NULL,
                        paidAmountAed REAL NOT NULL DEFAULT 0.0,
                        status TEXT NOT NULL DEFAULT 'UNPAID',
                        linkedStockTxRef TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        recordedBy TEXT NOT NULL DEFAULT 'Admin',
                        recordedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_supplier_payables_purchaseInvoiceNo ON enterprise_supplier_payables(purchaseInvoiceNo)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_supplier_payables_supplierName ON enterprise_supplier_payables(supplierName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_supplier_payables_businessDate ON enterprise_supplier_payables(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_supplier_payables_status ON enterprise_supplier_payables(status)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS accounting_accounts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        accountCode TEXT NOT NULL,
                        accountName TEXT NOT NULL,
                        accountType TEXT NOT NULL,
                        normalBalance TEXT NOT NULL,
                        isSystemAccount INTEGER NOT NULL DEFAULT 1,
                        isActive INTEGER NOT NULL DEFAULT 1
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_accounting_accounts_accountCode ON accounting_accounts(accountCode)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS accounting_journals (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        journalNumber TEXT NOT NULL,
                        dedupeKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        description TEXT NOT NULL,
                        sourceType TEXT NOT NULL,
                        sourceRef TEXT NOT NULL DEFAULT '',
                        totalDebitAed REAL NOT NULL,
                        totalCreditAed REAL NOT NULL,
                        reversalOfJournalId INTEGER,
                        createdBy TEXT NOT NULL DEFAULT 'System',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_accounting_journals_journalNumber ON accounting_journals(journalNumber)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_accounting_journals_dedupeKey ON accounting_journals(dedupeKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_journals_businessDate ON accounting_journals(businessDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS accounting_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        journalId INTEGER NOT NULL,
                        businessDate TEXT NOT NULL,
                        accountCode TEXT NOT NULL,
                        accountName TEXT NOT NULL,
                        debitAed REAL NOT NULL DEFAULT 0.0,
                        creditAed REAL NOT NULL DEFAULT 0.0,
                        lineMemo TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_entries_journalId ON accounting_entries(journalId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_entries_accountCode ON accounting_entries(accountCode)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS enterprise_audit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        auditKey TEXT NOT NULL,
                        actorUserId INTEGER NOT NULL,
                        actorName TEXT NOT NULL,
                        actorRole TEXT NOT NULL,
                        actionType TEXT NOT NULL,
                        recordType TEXT NOT NULL,
                        recordId TEXT NOT NULL,
                        previousValue TEXT NOT NULL DEFAULT '',
                        newValue TEXT NOT NULL DEFAULT '',
                        reason TEXT NOT NULL DEFAULT '',
                        deviceInfo TEXT NOT NULL DEFAULT 'Android',
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_enterprise_audit_logs_auditKey ON enterprise_audit_logs(auditKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_audit_logs_actionType ON enterprise_audit_logs(actionType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_audit_logs_recordType ON enterprise_audit_logs(recordType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_enterprise_audit_logs_timestampMs ON enterprise_audit_logs(timestampMs)")
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS supervisor_permissions (
                        supervisorUserId INTEGER NOT NULL PRIMARY KEY,
                        supervisorUsername TEXT NOT NULL DEFAULT '',
                        supervisorDisplayName TEXT NOT NULL DEFAULT '',
                        grantedPermissionsCsv TEXT NOT NULL DEFAULT '',
                        updatedByAdminName TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS staff_qr_batch_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        batchKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        operationType TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        targetVehicleId INTEGER,
                        targetVehicleName TEXT NOT NULL DEFAULT '',
                        customerName TEXT NOT NULL DEFAULT '',
                        customerPhone TEXT NOT NULL DEFAULT '',
                        lpgReturnCompany TEXT NOT NULL DEFAULT '',
                        totalProducts INTEGER NOT NULL,
                        totalQuantity INTEGER NOT NULL,
                        itemsSummary TEXT NOT NULL,
                        itemsJson TEXT NOT NULL DEFAULT '[]',
                        discrepancySummary TEXT NOT NULL DEFAULT '',
                        hasDiscrepancy INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT '',
                        syncStatus TEXT NOT NULL DEFAULT 'PENDING',
                        syncError TEXT NOT NULL DEFAULT '',
                        remoteId TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_staff_qr_batch_entries_batchKey ON staff_qr_batch_entries(batchKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_staff_qr_batch_entries_businessDate ON staff_qr_batch_entries(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_staff_qr_batch_entries_staffId ON staff_qr_batch_entries(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_staff_qr_batch_entries_syncStatus ON staff_qr_batch_entries(syncStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_staff_qr_batch_entries_timestampMs ON staff_qr_batch_entries(timestampMs)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_staff_qr_batch_entries_remoteId ON staff_qr_batch_entries(remoteId)")
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vehicle_qr_transfers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        transferKey TEXT NOT NULL,
                        referenceNumber TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        fromVehicleId INTEGER NOT NULL,
                        fromVehicleName TEXT NOT NULL,
                        toVehicleId INTEGER NOT NULL,
                        toVehicleName TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        staffRole TEXT NOT NULL,
                        entryMode TEXT NOT NULL DEFAULT 'QR_SCAN',
                        totalProducts INTEGER NOT NULL,
                        totalFromFullSent INTEGER NOT NULL,
                        totalFromEmptyReceived INTEGER NOT NULL,
                        totalToFullReceived INTEGER NOT NULL,
                        totalToEmptySent INTEGER NOT NULL,
                        scannedQrCount INTEGER NOT NULL DEFAULT 0,
                        summaryText TEXT NOT NULL,
                        itemsJson TEXT NOT NULL DEFAULT '[]',
                        hasVariance INTEGER NOT NULL DEFAULT 0,
                        varianceSummary TEXT NOT NULL DEFAULT '',
                        usedAdminOverride INTEGER NOT NULL DEFAULT 0,
                        overrideReason TEXT NOT NULL DEFAULT '',
                        correctedFromRef TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        syncStatus TEXT NOT NULL DEFAULT 'PENDING',
                        syncError TEXT NOT NULL DEFAULT '',
                        remoteId TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicle_qr_transfers_transferKey ON vehicle_qr_transfers(transferKey)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicle_qr_transfers_referenceNumber ON vehicle_qr_transfers(referenceNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_qr_transfers_businessDate ON vehicle_qr_transfers(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_qr_transfers_fromVehicleId ON vehicle_qr_transfers(fromVehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_qr_transfers_toVehicleId ON vehicle_qr_transfers(toVehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_qr_transfers_staffId ON vehicle_qr_transfers(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_qr_transfers_syncStatus ON vehicle_qr_transfers(syncStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_qr_transfers_timestampMs ON vehicle_qr_transfers(timestampMs)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicle_qr_transfers_remoteId ON vehicle_qr_transfers(remoteId)")
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS admin_store_op_batches (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        batchKey TEXT NOT NULL,
                        referenceNumber TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        operationType TEXT NOT NULL,
                        actorId INTEGER NOT NULL,
                        actorName TEXT NOT NULL,
                        actorRole TEXT NOT NULL,
                        deviceInfo TEXT NOT NULL DEFAULT 'Android',
                        sourceLabel TEXT NOT NULL DEFAULT 'Main Store',
                        destinationLabel TEXT NOT NULL DEFAULT 'Main Store',
                        vehicleId INTEGER,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        partyName TEXT NOT NULL DEFAULT '',
                        entryMode TEXT NOT NULL DEFAULT 'MIXED',
                        totalProducts INTEGER NOT NULL,
                        totalFullQty INTEGER NOT NULL,
                        totalEmptyQty INTEGER NOT NULL,
                        exchangeBalanceQty INTEGER NOT NULL DEFAULT 0,
                        scannedQrCount INTEGER NOT NULL DEFAULT 0,
                        summaryText TEXT NOT NULL,
                        itemsJson TEXT NOT NULL DEFAULT '[]',
                        notes TEXT NOT NULL DEFAULT '',
                        syncStatus TEXT NOT NULL DEFAULT 'PENDING',
                        syncError TEXT NOT NULL DEFAULT '',
                        remoteId TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_admin_store_op_batches_batchKey ON admin_store_op_batches(batchKey)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_admin_store_op_batches_referenceNumber ON admin_store_op_batches(referenceNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_store_op_batches_operationType ON admin_store_op_batches(operationType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_store_op_batches_businessDate ON admin_store_op_batches(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_store_op_batches_syncStatus ON admin_store_op_batches(syncStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_store_op_batches_timestampMs ON admin_store_op_batches(timestampMs)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_admin_store_op_batches_remoteId ON admin_store_op_batches(remoteId)")

                // Non-destructive columns for v9.5.0 Staff Manual Entry Access controls & Device Audit Trail
                runCatching {
                    db.execSQL("ALTER TABLE manual_stock_permissions ADD COLUMN allowedOperationsCsv TEXT NOT NULL DEFAULT ''")
                }
                runCatching {
                    db.execSQL("ALTER TABLE manual_stock_permissions ADD COLUMN deviceInfo TEXT NOT NULL DEFAULT 'Android'")
                }
                runCatching {
                    db.execSQL("ALTER TABLE manual_stock_audit_logs ADD COLUMN deviceInfo TEXT NOT NULL DEFAULT 'Android'")
                }
            }
        }

        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vehicle_empty_return_batches (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        returnKey TEXT NOT NULL,
                        referenceNumber TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        submittedAtMs INTEGER NOT NULL DEFAULT 0,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        staffRole TEXT NOT NULL,
                        entryMode TEXT NOT NULL DEFAULT 'QR_SCAN',
                        totalScannedQty INTEGER NOT NULL,
                        acceptedQty INTEGER NOT NULL DEFAULT 0,
                        rejectedQty INTEGER NOT NULL DEFAULT 0,
                        pendingQty INTEGER NOT NULL DEFAULT 0,
                        productSummary TEXT NOT NULL,
                        brandSummary TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        adminReceiverId INTEGER,
                        adminReceiverName TEXT NOT NULL DEFAULT '',
                        confirmedAtMs INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT '',
                        deviceInfo TEXT NOT NULL DEFAULT 'Android',
                        syncStatus TEXT NOT NULL DEFAULT 'PENDING',
                        syncError TEXT NOT NULL DEFAULT '',
                        remoteId TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicle_empty_return_batches_returnKey ON vehicle_empty_return_batches(returnKey)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicle_empty_return_batches_referenceNumber ON vehicle_empty_return_batches(referenceNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_empty_return_batches_businessDate ON vehicle_empty_return_batches(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_empty_return_batches_status ON vehicle_empty_return_batches(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_empty_return_batches_vehicleId ON vehicle_empty_return_batches(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_empty_return_batches_staffId ON vehicle_empty_return_batches(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_empty_return_batches_submittedAtMs ON vehicle_empty_return_batches(submittedAtMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_empty_return_batches_syncStatus ON vehicle_empty_return_batches(syncStatus)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicle_empty_return_batches_remoteId ON vehicle_empty_return_batches(remoteId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vehicle_empty_return_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        returnKey TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        brandName TEXT NOT NULL,
                        cylinderSize TEXT NOT NULL DEFAULT '',
                        cylinderFillStatus TEXT NOT NULL DEFAULT 'EMPTY',
                        decision TEXT NOT NULL DEFAULT 'PENDING',
                        verifiedByAdminQrScan INTEGER NOT NULL DEFAULT 0,
                        rejectionReason TEXT NOT NULL DEFAULT '',
                        decidedAtMs INTEGER NOT NULL DEFAULT 0,
                        decidedByAdminId INTEGER,
                        decidedByAdminName TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_empty_return_items_returnKey ON vehicle_empty_return_items(returnKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_empty_return_items_qrCodeId ON vehicle_empty_return_items(qrCodeId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicle_empty_return_items_returnKey_qrCodeId ON vehicle_empty_return_items(returnKey, qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_empty_return_items_productId ON vehicle_empty_return_items(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_empty_return_items_decision ON vehicle_empty_return_items(decision)")
            }
        }

        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Safe non-destructive upgrade: support both EMPTY and FULL two-phase Vehicle -> Store returns
                // while preserving 100% of existing v9.6.0 Empty Return batches (default 'EMPTY').
                addColumnIfMissing(db, "vehicle_empty_return_batches", "returnKind", "TEXT NOT NULL DEFAULT 'EMPTY'")
            }
        }

        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Safe non-destructive v9.8.0 migration: Admin Purchase QR batches & Empty Cylinder Return to Supplier
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS purchase_qr_batches (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        batchKey TEXT NOT NULL,
                        referenceNumber TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        supplierId INTEGER,
                        supplierName TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        brandName TEXT NOT NULL,
                        conditionStatus TEXT NOT NULL,
                        scannedCount INTEGER NOT NULL,
                        acceptedCount INTEGER NOT NULL,
                        rejectedCount INTEGER NOT NULL DEFAULT 0,
                        duplicateCount INTEGER NOT NULL DEFAULT 0,
                        qrSerialsCsv TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        actorId INTEGER NOT NULL,
                        actorName TEXT NOT NULL,
                        actorRole TEXT NOT NULL DEFAULT 'ADMIN',
                        linkedTransactionId INTEGER,
                        syncStatus TEXT NOT NULL DEFAULT 'PENDING',
                        syncError TEXT NOT NULL DEFAULT '',
                        remoteId TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_purchase_qr_batches_batchKey ON purchase_qr_batches(batchKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_qr_batches_businessDate ON purchase_qr_batches(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_qr_batches_supplierName ON purchase_qr_batches(supplierName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_qr_batches_productId ON purchase_qr_batches(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_qr_batches_syncStatus ON purchase_qr_batches(syncStatus)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS purchase_qr_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        batchKey TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        brandName TEXT NOT NULL,
                        conditionStatus TEXT NOT NULL,
                        outcome TEXT NOT NULL DEFAULT 'ACCEPTED',
                        reason TEXT NOT NULL DEFAULT '',
                        scannedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_qr_items_batchKey ON purchase_qr_items(batchKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_qr_items_qrCodeId ON purchase_qr_items(qrCodeId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_purchase_qr_items_batchKey_qrCodeId ON purchase_qr_items(batchKey, qrCodeId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS supplier_empty_return_batches (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        returnKey TEXT NOT NULL,
                        returnReference TEXT NOT NULL,
                        originalPurchaseRef TEXT NOT NULL DEFAULT '',
                        businessDate TEXT NOT NULL,
                        preparedAtMs INTEGER NOT NULL DEFAULT 0,
                        handoverConfirmedAtMs INTEGER NOT NULL DEFAULT 0,
                        supplierId INTEGER,
                        supplierName TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        brandName TEXT NOT NULL,
                        cylinderCondition TEXT NOT NULL DEFAULT 'EMPTY',
                        returnReason TEXT NOT NULL,
                        plannedQty INTEGER NOT NULL DEFAULT 0,
                        handoverScannedQty INTEGER NOT NULL DEFAULT 0,
                        qrSerialsCsv TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'PREPARED',
                        preparedById INTEGER NOT NULL,
                        preparedByName TEXT NOT NULL,
                        verifiedById INTEGER NOT NULL DEFAULT 0,
                        verifiedByName TEXT NOT NULL DEFAULT '',
                        supplierReceivedByName TEXT NOT NULL DEFAULT '',
                        linkedTransactionId INTEGER,
                        notes TEXT NOT NULL DEFAULT '',
                        syncStatus TEXT NOT NULL DEFAULT 'PENDING',
                        syncError TEXT NOT NULL DEFAULT '',
                        remoteId TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_supplier_empty_return_batches_returnKey ON supplier_empty_return_batches(returnKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_empty_return_batches_returnReference ON supplier_empty_return_batches(returnReference)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_empty_return_batches_businessDate ON supplier_empty_return_batches(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_empty_return_batches_supplierName ON supplier_empty_return_batches(supplierName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_empty_return_batches_productId ON supplier_empty_return_batches(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_empty_return_batches_status ON supplier_empty_return_batches(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_empty_return_batches_syncStatus ON supplier_empty_return_batches(syncStatus)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS supplier_empty_return_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        returnKey TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        brandName TEXT NOT NULL,
                        scannedAtMs INTEGER NOT NULL DEFAULT 0,
                        verifiedByName TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_empty_return_items_returnKey ON supplier_empty_return_items(returnKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_empty_return_items_qrCodeId ON supplier_empty_return_items(qrCodeId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_supplier_empty_return_items_returnKey_qrCodeId ON supplier_empty_return_items(returnKey, qrCodeId)")
            }
        }

        val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Safe non-destructive v10.0.0 migration: Smart QR Anti-Theft & Cylinder Accountability System V1
                // Preserves 100% of existing cylinder_qr_registry rows, QR serial numbers, and transaction history.
                addColumnIfMissing(db, "cylinder_qr_registry", "physicalSerialNumber", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "cylinder_qr_registry", "responsibleStaffId", "INTEGER DEFAULT NULL")
                addColumnIfMissing(db, "cylinder_qr_registry", "responsibleStaffName", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "cylinder_qr_registry", "lastTransactionRef", "TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS anti_theft_security_alerts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        alertKey TEXT NOT NULL,
                        alertType TEXT NOT NULL,
                        severity TEXT NOT NULL DEFAULT 'HIGH',
                        businessDate TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL DEFAULT '',
                        expectedInfo TEXT NOT NULL DEFAULT '',
                        scannedInfo TEXT NOT NULL DEFAULT '',
                        productId INTEGER NOT NULL DEFAULT 0,
                        productName TEXT NOT NULL DEFAULT '',
                        brandName TEXT NOT NULL DEFAULT '',
                        staffId INTEGER NOT NULL DEFAULT 0,
                        staffName TEXT NOT NULL DEFAULT '',
                        vehicleId INTEGER DEFAULT NULL,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        locationLabel TEXT NOT NULL DEFAULT '',
                        details TEXT NOT NULL,
                        isResolved INTEGER NOT NULL DEFAULT 0,
                        resolvedByAdminName TEXT NOT NULL DEFAULT '',
                        resolvedNotes TEXT NOT NULL DEFAULT '',
                        resolvedAtMs INTEGER NOT NULL DEFAULT 0,
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_anti_theft_security_alerts_alertKey ON anti_theft_security_alerts(alertKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_anti_theft_security_alerts_alertType ON anti_theft_security_alerts(alertType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_anti_theft_security_alerts_businessDate ON anti_theft_security_alerts(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_anti_theft_security_alerts_staffId ON anti_theft_security_alerts(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_anti_theft_security_alerts_vehicleId ON anti_theft_security_alerts(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_anti_theft_security_alerts_productId ON anti_theft_security_alerts(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_anti_theft_security_alerts_isResolved ON anti_theft_security_alerts(isResolved)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_anti_theft_security_alerts_timestampMs ON anti_theft_security_alerts(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vehicle_closing_verifications (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        closingKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        openingFullQty INTEGER NOT NULL DEFAULT 0,
                        openingEmptyQty INTEGER NOT NULL DEFAULT 0,
                        fullReceivedQty INTEGER NOT NULL DEFAULT 0,
                        fullDeliveredQty INTEGER NOT NULL DEFAULT 0,
                        emptyCollectedQty INTEGER NOT NULL DEFAULT 0,
                        authorizedTransferNetFull INTEGER NOT NULL DEFAULT 0,
                        authorizedTransferNetEmpty INTEGER NOT NULL DEFAULT 0,
                        damagedQty INTEGER NOT NULL DEFAULT 0,
                        expectedFullQty INTEGER NOT NULL DEFAULT 0,
                        expectedEmptyQty INTEGER NOT NULL DEFAULT 0,
                        physicalScannedFullQty INTEGER NOT NULL DEFAULT 0,
                        physicalScannedEmptyQty INTEGER NOT NULL DEFAULT 0,
                        fullDifference INTEGER NOT NULL DEFAULT 0,
                        emptyDifference INTEGER NOT NULL DEFAULT 0,
                        scannedFullQrCsv TEXT NOT NULL DEFAULT '',
                        scannedEmptyQrCsv TEXT NOT NULL DEFAULT '',
                        missingQrIdsCsv TEXT NOT NULL DEFAULT '',
                        unexpectedQrIdsCsv TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'VERIFIED_MATCH',
                        investigationNote TEXT NOT NULL DEFAULT '',
                        verifiedByAdminId INTEGER NOT NULL DEFAULT 0,
                        verifiedByAdminName TEXT NOT NULL DEFAULT '',
                        verifiedAtMs INTEGER NOT NULL DEFAULT 0,
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicle_closing_verifications_closingKey ON vehicle_closing_verifications(closingKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_closing_verifications_businessDate ON vehicle_closing_verifications(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_closing_verifications_vehicleId ON vehicle_closing_verifications(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_closing_verifications_staffId ON vehicle_closing_verifications(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_closing_verifications_status ON vehicle_closing_verifications(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_closing_verifications_timestampMs ON vehicle_closing_verifications(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS permanent_cylinder_audit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        auditKey TEXT NOT NULL,
                        transactionRef TEXT NOT NULL,
                        originalAuditKey TEXT NOT NULL DEFAULT '',
                        isAdminCorrection INTEGER NOT NULL DEFAULT 0,
                        correctionReason TEXT NOT NULL DEFAULT '',
                        operationType TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        physicalSerialNumber TEXT NOT NULL DEFAULT '',
                        productId INTEGER NOT NULL DEFAULT 0,
                        productName TEXT NOT NULL DEFAULT '',
                        brandName TEXT NOT NULL DEFAULT '',
                        staffId INTEGER NOT NULL DEFAULT 0,
                        staffName TEXT NOT NULL DEFAULT '',
                        adminId INTEGER NOT NULL DEFAULT 0,
                        adminName TEXT NOT NULL DEFAULT '',
                        previousLocation TEXT NOT NULL DEFAULT '',
                        newLocation TEXT NOT NULL DEFAULT '',
                        previousStatus TEXT NOT NULL DEFAULT '',
                        newStatus TEXT NOT NULL DEFAULT '',
                        vehicleId INTEGER DEFAULT NULL,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        customerName TEXT NOT NULL DEFAULT '',
                        deviceInfo TEXT NOT NULL DEFAULT 'Android Device',
                        deliveryProofRef TEXT NOT NULL DEFAULT '',
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_permanent_cylinder_audit_logs_auditKey ON permanent_cylinder_audit_logs(auditKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_permanent_cylinder_audit_logs_transactionRef ON permanent_cylinder_audit_logs(transactionRef)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_permanent_cylinder_audit_logs_qrCodeId ON permanent_cylinder_audit_logs(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_permanent_cylinder_audit_logs_businessDate ON permanent_cylinder_audit_logs(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_permanent_cylinder_audit_logs_staffId ON permanent_cylinder_audit_logs(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_permanent_cylinder_audit_logs_vehicleId ON permanent_cylinder_audit_logs(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_permanent_cylinder_audit_logs_timestampMs ON permanent_cylinder_audit_logs(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS offline_qr_scan_queue (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        pendingTxId TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        operationType TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        physicalSerialInput TEXT NOT NULL DEFAULT '',
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER DEFAULT NULL,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        targetVehicleId INTEGER DEFAULT NULL,
                        customerName TEXT NOT NULL DEFAULT '',
                        expectedProductId INTEGER DEFAULT NULL,
                        expectedBrand TEXT NOT NULL DEFAULT '',
                        expectedFillStatus TEXT NOT NULL DEFAULT '',
                        receiverAckOrOtp TEXT NOT NULL DEFAULT '',
                        deviceInfo TEXT NOT NULL DEFAULT 'Android Device',
                        syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                        conflictReason TEXT NOT NULL DEFAULT '',
                        queuedAtMs INTEGER NOT NULL DEFAULT 0,
                        processedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_offline_qr_scan_queue_pendingTxId ON offline_qr_scan_queue(pendingTxId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_offline_qr_scan_queue_syncStatus ON offline_qr_scan_queue(syncStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_offline_qr_scan_queue_qrCodeId ON offline_qr_scan_queue(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_offline_qr_scan_queue_businessDate ON offline_qr_scan_queue(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_offline_qr_scan_queue_queuedAtMs ON offline_qr_scan_queue(queuedAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vehicle_transfer_handshakes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        handshakeKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        sourceVehicleId INTEGER NOT NULL,
                        sourceVehicleName TEXT NOT NULL,
                        sourceVehicleQrScanned INTEGER NOT NULL DEFAULT 0,
                        destVehicleId INTEGER NOT NULL,
                        destVehicleName TEXT NOT NULL,
                        destVehicleQrScanned INTEGER NOT NULL DEFAULT 0,
                        cylinderQrIdsCsv TEXT NOT NULL,
                        sourceStaffId INTEGER NOT NULL,
                        sourceStaffName TEXT NOT NULL,
                        sourceStaffConfirmed INTEGER NOT NULL DEFAULT 0,
                        receivingStaffId INTEGER NOT NULL,
                        receivingStaffName TEXT NOT NULL,
                        receivingStaffConfirmed INTEGER NOT NULL DEFAULT 0,
                        status TEXT NOT NULL DEFAULT 'AWAITING_CONFIRMATIONS',
                        linkedTransactionRef TEXT NOT NULL DEFAULT '',
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicle_transfer_handshakes_handshakeKey ON vehicle_transfer_handshakes(handshakeKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_transfer_handshakes_businessDate ON vehicle_transfer_handshakes(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_transfer_handshakes_sourceVehicleId ON vehicle_transfer_handshakes(sourceVehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_transfer_handshakes_destVehicleId ON vehicle_transfer_handshakes(destVehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_transfer_handshakes_status ON vehicle_transfer_handshakes(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vehicle_transfer_handshakes_timestampMs ON vehicle_transfer_handshakes(timestampMs)")
            }
        }

        val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                fun hasColumn(table: String, col: String): Boolean {
                    db.query("PRAGMA table_info($table)").use { cursor ->
                        val nameIdx = cursor.getColumnIndex("name")
                        while (cursor.moveToNext()) {
                            if (nameIdx >= 0 && cursor.getString(nameIdx).equals(col, ignoreCase = true)) {
                                return true
                            }
                        }
                    }
                    return false
                }
                if (!hasColumn("cylinder_qr_registry", "lifecycleStatus")) {
                    db.execSQL("ALTER TABLE cylinder_qr_registry ADD COLUMN lifecycleStatus TEXT NOT NULL DEFAULT ''")
                }
                if (!hasColumn("cylinder_qr_registry", "ownerCustomerName")) {
                    db.execSQL("ALTER TABLE cylinder_qr_registry ADD COLUMN ownerCustomerName TEXT NOT NULL DEFAULT ''")
                }
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS smart_exchange_direct_sales (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        transactionId TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        customerName TEXT NOT NULL,
                        customerPhone TEXT NOT NULL DEFAULT '',
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        brandCompany TEXT NOT NULL DEFAULT 'C&A GAS',
                        cylinderSize TEXT NOT NULL DEFAULT '',
                        quantity INTEGER NOT NULL,
                        qrCodeIdsCsv TEXT NOT NULL,
                        unitSalePrice REAL NOT NULL,
                        totalAmount REAL NOT NULL,
                        paymentMethod TEXT NOT NULL,
                        paymentStatus TEXT NOT NULL,
                        sourceVehicleId INTEGER DEFAULT NULL,
                        sourceLocationLabel TEXT NOT NULL DEFAULT 'Main Store',
                        actorId INTEGER NOT NULL,
                        actorName TEXT NOT NULL,
                        actorRole TEXT NOT NULL,
                        notes TEXT NOT NULL DEFAULT '',
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_smart_exchange_direct_sales_transactionId ON smart_exchange_direct_sales(transactionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_exchange_direct_sales_businessDate ON smart_exchange_direct_sales(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_exchange_direct_sales_customerName ON smart_exchange_direct_sales(customerName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_exchange_direct_sales_timestampMs ON smart_exchange_direct_sales(timestampMs)")
            }
        }

        val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS smart_qr_movement_ledger (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idempotencyKey TEXT NOT NULL,
                        transactionId TEXT NOT NULL,
                        operationType TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        qrCodeIdsCsv TEXT NOT NULL,
                        productSummary TEXT NOT NULL,
                        brandSummary TEXT NOT NULL,
                        fromLocationType TEXT NOT NULL DEFAULT '',
                        fromVehicleId INTEGER DEFAULT NULL,
                        fromVehicleName TEXT NOT NULL DEFAULT '',
                        toLocationType TEXT NOT NULL DEFAULT '',
                        toVehicleId INTEGER DEFAULT NULL,
                        toVehicleName TEXT NOT NULL DEFAULT '',
                        customerName TEXT NOT NULL DEFAULT '',
                        fullTransferredQty INTEGER NOT NULL DEFAULT 0,
                        emptyTransferredQty INTEGER NOT NULL DEFAULT 0,
                        expectedFullQty INTEGER NOT NULL DEFAULT 0,
                        expectedEmptyQty INTEGER NOT NULL DEFAULT 0,
                        extraFullQty INTEGER NOT NULL DEFAULT 0,
                        extraEmptyQty INTEGER NOT NULL DEFAULT 0,
                        shortageFullQty INTEGER NOT NULL DEFAULT 0,
                        shortageEmptyQty INTEGER NOT NULL DEFAULT 0,
                        sourceFullBefore INTEGER NOT NULL DEFAULT 0,
                        sourceFullAfter INTEGER NOT NULL DEFAULT 0,
                        sourceEmptyBefore INTEGER NOT NULL DEFAULT 0,
                        sourceEmptyAfter INTEGER NOT NULL DEFAULT 0,
                        destFullBefore INTEGER NOT NULL DEFAULT 0,
                        destFullAfter INTEGER NOT NULL DEFAULT 0,
                        destEmptyBefore INTEGER NOT NULL DEFAULT 0,
                        destEmptyAfter INTEGER NOT NULL DEFAULT 0,
                        status TEXT NOT NULL DEFAULT 'COMPLETED',
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        staffRole TEXT NOT NULL,
                        confirmedByAdminId INTEGER DEFAULT NULL,
                        confirmedByAdminName TEXT NOT NULL DEFAULT '',
                        confirmedAtMs INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_smart_qr_movement_ledger_idempotencyKey ON smart_qr_movement_ledger(idempotencyKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_movement_ledger_transactionId ON smart_qr_movement_ledger(transactionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_movement_ledger_operationType ON smart_qr_movement_ledger(operationType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_movement_ledger_businessDate ON smart_qr_movement_ledger(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_movement_ledger_status ON smart_qr_movement_ledger(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_movement_ledger_timestampMs ON smart_qr_movement_ledger(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS smart_qr_pending_full_returns (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        returnKey TEXT NOT NULL,
                        transactionId TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        brandCompany TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        sourceVehicleId INTEGER NOT NULL,
                        sourceVehicleName TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        submittedByUserId INTEGER NOT NULL,
                        submittedByUserName TEXT NOT NULL,
                        submittedAtMs INTEGER NOT NULL DEFAULT 0,
                        status TEXT NOT NULL DEFAULT 'PENDING_STORE_CONFIRM',
                        confirmedByUserId INTEGER DEFAULT NULL,
                        confirmedByUserName TEXT NOT NULL DEFAULT '',
                        confirmedAtMs INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_smart_qr_pending_full_returns_returnKey ON smart_qr_pending_full_returns(returnKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_pending_full_returns_qrCodeId ON smart_qr_pending_full_returns(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_pending_full_returns_status ON smart_qr_pending_full_returns(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_pending_full_returns_sourceVehicleId ON smart_qr_pending_full_returns(sourceVehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_pending_full_returns_businessDate ON smart_qr_pending_full_returns(businessDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS smart_qr_offline_queue (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idempotencyKey TEXT NOT NULL,
                        operationType TEXT NOT NULL,
                        qrCodeIdsCsv TEXT NOT NULL,
                        sourceVehicleId INTEGER DEFAULT NULL,
                        targetVehicleId INTEGER DEFAULT NULL,
                        customerName TEXT NOT NULL DEFAULT '',
                        expectedFullQty INTEGER NOT NULL DEFAULT 0,
                        expectedEmptyQty INTEGER NOT NULL DEFAULT 0,
                        expectedProductId INTEGER DEFAULT NULL,
                        expectedBrand TEXT NOT NULL DEFAULT '',
                        businessDate TEXT NOT NULL,
                        actorId INTEGER NOT NULL,
                        actorName TEXT NOT NULL,
                        actorRole TEXT NOT NULL,
                        notes TEXT NOT NULL DEFAULT '',
                        syncStatus TEXT NOT NULL DEFAULT 'QUEUED',
                        conflictReason TEXT NOT NULL DEFAULT '',
                        queuedAtMs INTEGER NOT NULL DEFAULT 0,
                        syncedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_smart_qr_offline_queue_idempotencyKey ON smart_qr_offline_queue(idempotencyKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_offline_queue_syncStatus ON smart_qr_offline_queue(syncStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_offline_queue_businessDate ON smart_qr_offline_queue(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_offline_queue_queuedAtMs ON smart_qr_offline_queue(queuedAtMs)")
            }
        }

        val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                fun addColumnIfMissing(table: String, column: String, sqlTypeAndDefault: String) {
                    var exists = false
                    db.query("PRAGMA table_info($table)").use { cursor ->
                        val nameIdx = cursor.getColumnIndex("name")
                        while (cursor.moveToNext()) {
                            if (nameIdx >= 0 && cursor.getString(nameIdx).equals(column, ignoreCase = true)) {
                                exists = true
                                break
                            }
                        }
                    }
                    if (!exists) {
                        db.execSQL("ALTER TABLE $table ADD COLUMN $column $sqlTypeAndDefault")
                    }
                }

                // 1. Enhance enterprise_customers (Customer Master) non-destructively
                addColumnIfMissing("enterprise_customers", "lastDeliveryAtMs", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing("enterprise_customers", "mergedIntoCustomerId", "INTEGER DEFAULT NULL")

                // 2. Link permanent Customer ID & Customer Code onto stock transactions, pending empties, and Smart QR ledger/offline queue
                addColumnIfMissing("stock_transactions", "customerId", "INTEGER DEFAULT NULL")
                addColumnIfMissing("stock_transactions", "customerCode", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing("customer_empty_pending_records", "customerId", "INTEGER DEFAULT NULL")
                addColumnIfMissing("customer_empty_pending_records", "customerCode", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing("smart_qr_movement_ledger", "customerId", "INTEGER DEFAULT NULL")
                addColumnIfMissing("smart_qr_movement_ledger", "customerCode", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing("smart_qr_offline_queue", "customerId", "INTEGER DEFAULT NULL")
                addColumnIfMissing("smart_qr_offline_queue", "customerCode", "TEXT NOT NULL DEFAULT ''")

                // 3. Immutable Customer Duplicate Merge Audit table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS customer_merge_audit (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        mergeKey TEXT NOT NULL,
                        primaryCustomerId INTEGER NOT NULL,
                        primaryCustomerCode TEXT NOT NULL,
                        primaryCustomerName TEXT NOT NULL,
                        mergedCustomerId INTEGER NOT NULL,
                        mergedCustomerCode TEXT NOT NULL,
                        mergedCustomerName TEXT NOT NULL,
                        relinkedTransactionsCount INTEGER NOT NULL DEFAULT 0,
                        relinkedLedgerCount INTEGER NOT NULL DEFAULT 0,
                        relinkedPendingCount INTEGER NOT NULL DEFAULT 0,
                        relinkedOrdersCount INTEGER NOT NULL DEFAULT 0,
                        adminId INTEGER NOT NULL,
                        adminName TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_customer_merge_audit_mergeKey ON customer_merge_audit(mergeKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_merge_audit_primaryCustomerId ON customer_merge_audit(primaryCustomerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_merge_audit_mergedCustomerId ON customer_merge_audit(mergedCustomerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_merge_audit_timestampMs ON customer_merge_audit(timestampMs)")

                // 4. 2-Phase Empty Return Store Queue (Vehicle Empty -> Pending Store Receipt -> Store Confirm)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS smart_qr_pending_empty_store_returns (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        returnKey TEXT NOT NULL,
                        transactionId TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        brandCompany TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        sourceVehicleId INTEGER NOT NULL,
                        sourceVehicleName TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        submittedByUserId INTEGER NOT NULL,
                        submittedByUserName TEXT NOT NULL,
                        submittedAtMs INTEGER NOT NULL DEFAULT 0,
                        status TEXT NOT NULL DEFAULT 'PENDING_STORE_RECEIPT',
                        confirmedByUserId INTEGER DEFAULT NULL,
                        confirmedByUserName TEXT NOT NULL DEFAULT '',
                        confirmedAtMs INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_smart_qr_pending_empty_store_returns_returnKey ON smart_qr_pending_empty_store_returns(returnKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_pending_empty_store_returns_qrCodeId ON smart_qr_pending_empty_store_returns(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_pending_empty_store_returns_status ON smart_qr_pending_empty_store_returns(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_pending_empty_store_returns_sourceVehicleId ON smart_qr_pending_empty_store_returns(sourceVehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_qr_pending_empty_store_returns_businessDate ON smart_qr_pending_empty_store_returns(businessDate)")
            }
        }

        val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sivan_purchase_batches (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        batchKey TEXT NOT NULL,
                        purchaseReference TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        sivanStaffId INTEGER NOT NULL,
                        sivanStaffName TEXT NOT NULL,
                        vehicleId INTEGER DEFAULT NULL,
                        vehicleName TEXT NOT NULL DEFAULT 'SIVAN',
                        brandName TEXT NOT NULL,
                        cylinderSize TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        scannedCount INTEGER NOT NULL,
                        acceptedCount INTEGER NOT NULL DEFAULT 0,
                        duplicateCount INTEGER NOT NULL DEFAULT 0,
                        pendingCount INTEGER NOT NULL DEFAULT 0,
                        missingCount INTEGER NOT NULL DEFAULT 0,
                        rejectedCount INTEGER NOT NULL DEFAULT 0,
                        distributedCount INTEGER NOT NULL DEFAULT 0,
                        qrSerialsCsv TEXT NOT NULL DEFAULT '',
                        acceptedQrSerialsCsv TEXT NOT NULL DEFAULT '',
                        missingQrSerialsCsv TEXT NOT NULL DEFAULT '',
                        rejectedQrSerialsCsv TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'PENDING_STORE_RECEIVING',
                        receivedByUserId INTEGER DEFAULT NULL,
                        receivedByUserName TEXT NOT NULL DEFAULT '',
                        receivedAtMs INTEGER NOT NULL DEFAULT 0,
                        adminVerifiedById INTEGER DEFAULT NULL,
                        adminVerifiedByName TEXT NOT NULL DEFAULT '',
                        adminVerifiedAtMs INTEGER NOT NULL DEFAULT 0,
                        linkedPurchaseTxId INTEGER DEFAULT NULL,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sivan_purchase_batches_batchKey ON sivan_purchase_batches(batchKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_purchase_batches_purchaseReference ON sivan_purchase_batches(purchaseReference)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_purchase_batches_businessDate ON sivan_purchase_batches(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_purchase_batches_status ON sivan_purchase_batches(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_purchase_batches_brandName ON sivan_purchase_batches(brandName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_purchase_batches_timestampMs ON sivan_purchase_batches(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sivan_purchase_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        batchKey TEXT NOT NULL,
                        qrCodeId TEXT NOT NULL,
                        brandName TEXT NOT NULL,
                        cylinderSize TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        scanOutcome TEXT NOT NULL DEFAULT 'PENDING_STORE_RECEIVING',
                        reason TEXT NOT NULL DEFAULT '',
                        scannedAtMs INTEGER NOT NULL DEFAULT 0,
                        confirmedAtMs INTEGER NOT NULL DEFAULT 0,
                        distributedToVehicleId INTEGER DEFAULT NULL,
                        distributedToStaffName TEXT NOT NULL DEFAULT '',
                        distributedAtMs INTEGER NOT NULL DEFAULT 0,
                        linkedDistributionTxId INTEGER DEFAULT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_purchase_items_batchKey ON sivan_purchase_items(batchKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_purchase_items_qrCodeId ON sivan_purchase_items(qrCodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_purchase_items_scanOutcome ON sivan_purchase_items(scanOutcome)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sivan_purchase_items_batchKey_qrCodeId ON sivan_purchase_items(batchKey, qrCodeId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sivan_distribution_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        distributionKey TEXT NOT NULL,
                        batchKey TEXT NOT NULL,
                        purchaseReference TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        brandName TEXT NOT NULL,
                        cylinderSize TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        targetStaffUserId INTEGER DEFAULT NULL,
                        targetStaffName TEXT NOT NULL,
                        targetVehicleId INTEGER NOT NULL,
                        targetVehicleName TEXT NOT NULL,
                        quantity INTEGER NOT NULL,
                        qrSerialsCsv TEXT NOT NULL DEFAULT '',
                        adminUserId INTEGER NOT NULL,
                        adminUserName TEXT NOT NULL,
                        linkedTransferTxId INTEGER DEFAULT NULL,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sivan_distribution_records_distributionKey ON sivan_distribution_records(distributionKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_distribution_records_batchKey ON sivan_distribution_records(batchKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_distribution_records_targetVehicleId ON sivan_distribution_records(targetVehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_distribution_records_businessDate ON sivan_distribution_records(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sivan_distribution_records_timestampMs ON sivan_distribution_records(timestampMs)")
            }
        }

        val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS smart_anomaly_alerts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        alertKey TEXT NOT NULL,
                        alertType TEXT NOT NULL,
                        severity TEXT NOT NULL DEFAULT 'HIGH',
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        staffId INTEGER NOT NULL DEFAULT 0,
                        staffName TEXT NOT NULL DEFAULT '',
                        vehicleId INTEGER DEFAULT NULL,
                        vehicleName TEXT NOT NULL DEFAULT '',
                        qrSerialNumber TEXT NOT NULL DEFAULT '',
                        productName TEXT NOT NULL DEFAULT '',
                        gasCategory TEXT NOT NULL DEFAULT '',
                        previousStockSummary TEXT NOT NULL DEFAULT '',
                        currentStockSummary TEXT NOT NULL DEFAULT '',
                        details TEXT NOT NULL,
                        verificationStatus TEXT NOT NULL DEFAULT 'PENDING_INVESTIGATION',
                        verifiedByAdminId INTEGER NOT NULL DEFAULT 0,
                        verifiedByAdminName TEXT NOT NULL DEFAULT '',
                        investigationNotes TEXT NOT NULL DEFAULT '',
                        verifiedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_smart_anomaly_alerts_alertKey ON smart_anomaly_alerts(alertKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_anomaly_alerts_alertType ON smart_anomaly_alerts(alertType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_anomaly_alerts_businessDate ON smart_anomaly_alerts(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_anomaly_alerts_staffId ON smart_anomaly_alerts(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_anomaly_alerts_vehicleId ON smart_anomaly_alerts(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_anomaly_alerts_verificationStatus ON smart_anomaly_alerts(verificationStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_anomaly_alerts_timestampMs ON smart_anomaly_alerts(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS daily_stock_reconciliations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        reconciliationKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        scope TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL DEFAULT 0,
                        vehicleName TEXT NOT NULL DEFAULT 'Main Store',
                        groupType TEXT NOT NULL,
                        groupName TEXT NOT NULL,
                        gasCategory TEXT NOT NULL DEFAULT '',
                        brandName TEXT NOT NULL DEFAULT '',
                        openingFull INTEGER NOT NULL DEFAULT 0,
                        receivedFull INTEGER NOT NULL DEFAULT 0,
                        transfersInFull INTEGER NOT NULL DEFAULT 0,
                        deliveriesFull INTEGER NOT NULL DEFAULT 0,
                        transfersOutFull INTEGER NOT NULL DEFAULT 0,
                        expectedClosingFull INTEGER NOT NULL DEFAULT 0,
                        recordedClosingFull INTEGER NOT NULL DEFAULT 0,
                        discrepancyFull INTEGER NOT NULL DEFAULT 0,
                        openingEmpty INTEGER NOT NULL DEFAULT 0,
                        receivedEmpty INTEGER NOT NULL DEFAULT 0,
                        transfersInEmpty INTEGER NOT NULL DEFAULT 0,
                        deliveriesEmpty INTEGER NOT NULL DEFAULT 0,
                        transfersOutEmpty INTEGER NOT NULL DEFAULT 0,
                        expectedClosingEmpty INTEGER NOT NULL DEFAULT 0,
                        recordedClosingEmpty INTEGER NOT NULL DEFAULT 0,
                        discrepancyEmpty INTEGER NOT NULL DEFAULT 0,
                        hasDiscrepancy INTEGER NOT NULL DEFAULT 0,
                        verificationStatus TEXT NOT NULL DEFAULT 'PENDING_ADMIN_VERIFICATION',
                        verifiedByAdminId INTEGER NOT NULL DEFAULT 0,
                        verifiedByAdminName TEXT NOT NULL DEFAULT '',
                        verificationNotes TEXT NOT NULL DEFAULT '',
                        verifiedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_daily_stock_reconciliations_reconciliationKey ON daily_stock_reconciliations(reconciliationKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_stock_reconciliations_businessDate ON daily_stock_reconciliations(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_stock_reconciliations_scope ON daily_stock_reconciliations(scope)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_stock_reconciliations_vehicleId ON daily_stock_reconciliations(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_stock_reconciliations_hasDiscrepancy ON daily_stock_reconciliations(hasDiscrepancy)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_stock_reconciliations_verificationStatus ON daily_stock_reconciliations(verificationStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_stock_reconciliations_timestampMs ON daily_stock_reconciliations(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS smart_low_stock_thresholds (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        thresholdKey TEXT NOT NULL,
                        scopeType TEXT NOT NULL,
                        targetName TEXT NOT NULL,
                        gasCategory TEXT NOT NULL DEFAULT '',
                        productId INTEGER NOT NULL DEFAULT 0,
                        minFullQty INTEGER NOT NULL DEFAULT 5,
                        minEmptyQty INTEGER NOT NULL DEFAULT 3,
                        isEnabled INTEGER NOT NULL DEFAULT 1,
                        updatedByAdminId INTEGER NOT NULL DEFAULT 0,
                        updatedByAdminName TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_smart_low_stock_thresholds_thresholdKey ON smart_low_stock_thresholds(thresholdKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_low_stock_thresholds_scopeType ON smart_low_stock_thresholds(scopeType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_smart_low_stock_thresholds_productId ON smart_low_stock_thresholds(productId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS central_smart_audit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        auditKey TEXT NOT NULL,
                        userId INTEGER NOT NULL,
                        userName TEXT NOT NULL,
                        userRole TEXT NOT NULL,
                        actionPerformed TEXT NOT NULL,
                        qrSerialNumber TEXT NOT NULL DEFAULT '',
                        productName TEXT NOT NULL DEFAULT '',
                        gasCategory TEXT NOT NULL DEFAULT '',
                        vehicleName TEXT NOT NULL DEFAULT '',
                        customerName TEXT NOT NULL DEFAULT '',
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        previousValue TEXT NOT NULL DEFAULT '',
                        newValue TEXT NOT NULL DEFAULT '',
                        transactionRef TEXT NOT NULL DEFAULT '',
                        verificationStatus TEXT NOT NULL DEFAULT 'RECORDED'
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_central_smart_audit_logs_auditKey ON central_smart_audit_logs(auditKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_central_smart_audit_logs_businessDate ON central_smart_audit_logs(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_central_smart_audit_logs_userId ON central_smart_audit_logs(userId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_central_smart_audit_logs_userRole ON central_smart_audit_logs(userRole)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_central_smart_audit_logs_actionPerformed ON central_smart_audit_logs(actionPerformed)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_central_smart_audit_logs_qrSerialNumber ON central_smart_audit_logs(qrSerialNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_central_smart_audit_logs_timestampMs ON central_smart_audit_logs(timestampMs)")
            }
        }

        val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS admin_manual_sales (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        saleKey TEXT NOT NULL,
                        saleReference TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        saleTimestampMs INTEGER NOT NULL,
                        staffId INTEGER NOT NULL,
                        staffName TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        customerId INTEGER DEFAULT NULL,
                        customerCode TEXT NOT NULL DEFAULT '',
                        customerName TEXT NOT NULL,
                        customerPhone TEXT NOT NULL DEFAULT '',
                        totalFullDelivered INTEGER NOT NULL DEFAULT 0,
                        totalEmptyCollected INTEGER NOT NULL DEFAULT 0,
                        totalAmountAed REAL NOT NULL DEFAULT 0.0,
                        amountReceivedAed REAL NOT NULL DEFAULT 0.0,
                        outstandingBalanceAed REAL NOT NULL DEFAULT 0.0,
                        paymentMethod TEXT NOT NULL DEFAULT 'CASH',
                        notes TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'ACTIVE',
                        adminOverrideUsed INTEGER NOT NULL DEFAULT 0,
                        adminOverrideReason TEXT NOT NULL DEFAULT '',
                        cancellationOrCorrectionReason TEXT NOT NULL DEFAULT '',
                        correctedFromSaleId INTEGER DEFAULT NULL,
                        replacedBySaleId INTEGER DEFAULT NULL,
                        itemCount INTEGER NOT NULL DEFAULT 0,
                        itemsSummary TEXT NOT NULL DEFAULT '',
                        createdByAdminId INTEGER NOT NULL,
                        createdByAdminName TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedByAdminId INTEGER NOT NULL,
                        updatedByAdminName TEXT NOT NULL,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_admin_manual_sales_saleKey ON admin_manual_sales(saleKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_businessDate ON admin_manual_sales(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_staffId ON admin_manual_sales(staffId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_vehicleId ON admin_manual_sales(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_customerId ON admin_manual_sales(customerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_customerName ON admin_manual_sales(customerName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_status ON admin_manual_sales(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_saleTimestampMs ON admin_manual_sales(saleTimestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS admin_manual_sale_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        saleId INTEGER NOT NULL,
                        saleKey TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        gasCategory TEXT NOT NULL,
                        brandName TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        fullDeliveredQty INTEGER NOT NULL DEFAULT 0,
                        emptyCollectedQty INTEGER NOT NULL DEFAULT 0,
                        unitSellingPriceAed REAL NOT NULL DEFAULT 0.0,
                        lineTotalAed REAL NOT NULL DEFAULT 0.0,
                        linkedFullTxId INTEGER DEFAULT NULL,
                        linkedEmptyTxId INTEGER DEFAULT NULL,
                        isActive INTEGER NOT NULL DEFAULT 1
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sale_items_saleId ON admin_manual_sale_items(saleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sale_items_saleKey ON admin_manual_sale_items(saleKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sale_items_businessDate ON admin_manual_sale_items(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sale_items_gasCategory ON admin_manual_sale_items(gasCategory)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sale_items_productId ON admin_manual_sale_items(productId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS admin_manual_stock_adjustments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        adjustmentKey TEXT NOT NULL,
                        referenceNumber TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        scope TEXT NOT NULL,
                        vehicleId INTEGER DEFAULT NULL,
                        vehicleName TEXT NOT NULL DEFAULT 'Main Store',
                        gasCategory TEXT NOT NULL,
                        brandName TEXT NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        fullDelta INTEGER NOT NULL DEFAULT 0,
                        emptyDelta INTEGER NOT NULL DEFAULT 0,
                        previousFull INTEGER NOT NULL DEFAULT 0,
                        newFull INTEGER NOT NULL DEFAULT 0,
                        previousEmpty INTEGER NOT NULL DEFAULT 0,
                        newEmpty INTEGER NOT NULL DEFAULT 0,
                        reason TEXT NOT NULL,
                        adminOverrideUsed INTEGER NOT NULL DEFAULT 0,
                        adminId INTEGER NOT NULL,
                        adminName TEXT NOT NULL,
                        linkedFullTxId INTEGER DEFAULT NULL,
                        linkedEmptyTxId INTEGER DEFAULT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_admin_manual_stock_adjustments_adjustmentKey ON admin_manual_stock_adjustments(adjustmentKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_stock_adjustments_businessDate ON admin_manual_stock_adjustments(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_stock_adjustments_scope ON admin_manual_stock_adjustments(scope)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_stock_adjustments_vehicleId ON admin_manual_stock_adjustments(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_stock_adjustments_gasCategory ON admin_manual_stock_adjustments(gasCategory)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_stock_adjustments_productId ON admin_manual_stock_adjustments(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_stock_adjustments_timestampMs ON admin_manual_stock_adjustments(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS admin_manual_sales_audit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        auditKey TEXT NOT NULL,
                        saleId INTEGER DEFAULT NULL,
                        saleReference TEXT NOT NULL DEFAULT '',
                        actionType TEXT NOT NULL,
                        adminId INTEGER NOT NULL,
                        adminName TEXT NOT NULL,
                        actorRole TEXT NOT NULL,
                        businessDate TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL DEFAULT 0,
                        previousValuesJson TEXT NOT NULL DEFAULT '',
                        updatedValuesJson TEXT NOT NULL DEFAULT '',
                        reason TEXT NOT NULL DEFAULT '',
                        overrideUsed INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_admin_manual_sales_audit_logs_auditKey ON admin_manual_sales_audit_logs(auditKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_audit_logs_saleId ON admin_manual_sales_audit_logs(saleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_audit_logs_actionType ON admin_manual_sales_audit_logs(actionType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_audit_logs_adminId ON admin_manual_sales_audit_logs(adminId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_audit_logs_businessDate ON admin_manual_sales_audit_logs(businessDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_manual_sales_audit_logs_timestampMs ON admin_manual_sales_audit_logs(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS app_operating_mode_config (
                        id INTEGER PRIMARY KEY NOT NULL,
                        operatingMode TEXT NOT NULL DEFAULT 'TEMPORARY_MANUAL_OPERATIONS',
                        updatedByAdminId INTEGER NOT NULL DEFAULT 0,
                        updatedByAdminName TEXT NOT NULL DEFAULT 'System',
                        updatedAtMs INTEGER NOT NULL DEFAULT 0,
                        reason TEXT NOT NULL DEFAULT 'Default temporary manual operations mode'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO app_operating_mode_config
                    (id, operatingMode, updatedByAdminId, updatedByAdminName, updatedAtMs, reason)
                    VALUES (1, 'TEMPORARY_MANUAL_OPERATIONS', 0, 'System', 0, 'Default temporary manual operations mode')
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_manual_staff_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entryKey` TEXT NOT NULL,
                        `submissionGroupKey` TEXT NOT NULL,
                        `entryKind` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `staffId` INTEGER NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `brand` TEXT NOT NULL,
                        `gasType` TEXT NOT NULL,
                        `productId` INTEGER,
                        `productName` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `linkedTransactionId` INTEGER,
                        `createdByAdminId` INTEGER NOT NULL,
                        `createdByAdminName` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedByAdminId` INTEGER NOT NULL,
                        `updatedByAdminName` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_manual_staff_entries_entryKey` ON `daily_manual_staff_entries` (`entryKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_staff_entries_submissionGroupKey` ON `daily_manual_staff_entries` (`submissionGroupKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_staff_entries_entryKind` ON `daily_manual_staff_entries` (`entryKind`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_staff_entries_businessDate` ON `daily_manual_staff_entries` (`businessDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_staff_entries_staffId` ON `daily_manual_staff_entries` (`staffId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_staff_entries_category` ON `daily_manual_staff_entries` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_staff_entries_linkedTransactionId` ON `daily_manual_staff_entries` (`linkedTransactionId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_manual_return_submissions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `submissionKey` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `staffId` INTEGER NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `totalEmptyQty` INTEGER NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `editCount` INTEGER NOT NULL,
                        `createdByAdminId` INTEGER NOT NULL,
                        `createdByAdminName` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedByAdminId` INTEGER NOT NULL,
                        `updatedByAdminName` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_manual_return_submissions_submissionKey` ON `daily_manual_return_submissions` (`submissionKey`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_manual_return_submissions_staffId_businessDate` ON `daily_manual_return_submissions` (`staffId`, `businessDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_return_submissions_businessDate` ON `daily_manual_return_submissions` (`businessDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_manual_entry_audit_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `auditKey` TEXT NOT NULL,
                        `entryKind` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `staffId` INTEGER,
                        `staffName` TEXT NOT NULL,
                        `actorId` INTEGER NOT NULL,
                        `actorName` TEXT NOT NULL,
                        `actorRole` TEXT NOT NULL,
                        `previousValuesSummary` TEXT NOT NULL,
                        `updatedValuesSummary` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_manual_entry_audit_logs_auditKey` ON `daily_manual_entry_audit_logs` (`auditKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_entry_audit_logs_businessDate` ON `daily_manual_entry_audit_logs` (`businessDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_entry_audit_logs_staffId` ON `daily_manual_entry_audit_logs` (`staffId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_entry_audit_logs_entryKind` ON `daily_manual_entry_audit_logs` (`entryKind`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_entry_audit_logs_actionType` ON `daily_manual_entry_audit_logs` (`actionType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_manual_entry_audit_logs_timestampMs` ON `daily_manual_entry_audit_logs` (`timestampMs`)")
            }
        }

        val MIGRATION_34_35 = object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Rebuild opening_stocks cleanly to add operatingMode and update unique index
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `opening_stocks_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `scope` TEXT NOT NULL,
                        `vehicleId` INTEGER NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `openingFull` INTEGER NOT NULL,
                        `openingEmpty` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `updatedBy` TEXT NOT NULL,
                        `operatingMode` TEXT NOT NULL DEFAULT 'MANUAL'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `opening_stocks_new` (
                        `id`, `scope`, `vehicleId`, `productId`, `openingFull`, `openingEmpty`, `updatedAt`, `updatedBy`, `operatingMode`
                    )
                    SELECT `id`, `scope`, `vehicleId`, `productId`, `openingFull`, `openingEmpty`, `updatedAt`, `updatedBy`, 'MANUAL'
                    FROM `opening_stocks`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `opening_stocks`")
                db.execSQL("ALTER TABLE `opening_stocks_new` RENAME TO `opening_stocks`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_opening_stocks_scope_vehicleId_productId_operatingMode` ON `opening_stocks` (`scope`, `vehicleId`, `productId`, `operatingMode`)"
                )

                // 2. Add operatingMode to stock_transactions and classify legacy QR records vs Manual
                var hasOperatingModeCol = false
                db.query("PRAGMA table_info(`stock_transactions`)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIdx >= 0 && cursor.getString(nameIdx) == "operatingMode") {
                            hasOperatingModeCol = true
                            break
                        }
                    }
                }
                if (!hasOperatingModeCol) {
                    db.execSQL("ALTER TABLE `stock_transactions` ADD COLUMN `operatingMode` TEXT NOT NULL DEFAULT 'MANUAL'")
                }
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_operatingMode` ON `stock_transactions` (`operatingMode`)")
                db.execSQL(
                    """
                    UPDATE `stock_transactions`
                    SET `operatingMode` = 'QR'
                    WHERE (`remoteId` LIKE 'qr_%'
                        OR `remoteId` LIKE 'QR_%'
                        OR `remoteId` LIKE 'PURCHASE-QR%'
                        OR `remoteId` LIKE 'STORE-LOADING-QR%'
                        OR `remoteId` LIKE 'SLD-%'
                        OR `remoteId` LIKE 'S2V-%'
                        OR `remoteId` LIKE 'VQR_%'
                        OR `remoteId` LIKE 'SIVAN%'
                        OR `remoteId` LIKE 'ADMIN-OP-%'
                        OR `remoteId` LIKE 'VEH-RET-%'
                        OR `remoteId` LIKE 'SUP-RET-%'
                        OR `remoteId` LIKE 'EXG-%'
                        OR `notes` LIKE '%QR%')
                      AND NOT (`remoteId` LIKE 'DMS_%' OR `remoteId` LIKE 'msale_%' OR `remoteId` LIKE 'madj_%')
                    """.trimIndent()
                )

                // 3. Create Manual Operations & Safe Reset tables
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_purchases` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `purchaseRef` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `supplierId` INTEGER DEFAULT NULL,
                        `supplierName` TEXT NOT NULL,
                        `invoiceNumber` TEXT NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productName` TEXT NOT NULL,
                        `conditionStatus` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `unitCostAed` REAL NOT NULL,
                        `totalAmountAed` REAL NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `linkedTxId` INTEGER DEFAULT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `editCount` INTEGER NOT NULL,
                        `createdByAdminId` INTEGER NOT NULL,
                        `createdByAdminName` TEXT NOT NULL,
                        `updatedByAdminId` INTEGER NOT NULL,
                        `updatedByAdminName` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_purchases_idempotencyKey` ON `manual_purchases` (`idempotencyKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_purchases_businessDate` ON `manual_purchases` (`businessDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_purchases_productId` ON `manual_purchases` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_purchases_supplierName` ON `manual_purchases` (`supplierName`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_purchases_invoiceNumber` ON `manual_purchases` (`invoiceNumber`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_opening_snapshots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `staffId` INTEGER NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `vehicleId` INTEGER NOT NULL,
                        `vehicleName` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productName` TEXT NOT NULL,
                        `openingFull` INTEGER NOT NULL,
                        `openingEmpty` INTEGER NOT NULL,
                        `unresolvedPendingQty` INTEGER NOT NULL,
                        `carriedFromClosingId` INTEGER DEFAULT NULL,
                        `isAutoCarriedForward` INTEGER NOT NULL,
                        `updatedByAdminId` INTEGER NOT NULL,
                        `updatedByAdminName` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_opening_snapshots_businessDate_staffId_vehicleId_productId` ON `manual_opening_snapshots` (`businessDate`, `staffId`, `vehicleId`, `productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_opening_snapshots_staffId` ON `manual_opening_snapshots` (`staffId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_opening_snapshots_businessDate` ON `manual_opening_snapshots` (`businessDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_trips` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `tripKey` TEXT NOT NULL,
                        `tripReference` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `shiftLabel` TEXT NOT NULL,
                        `staffId` INTEGER NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `vehicleId` INTEGER NOT NULL,
                        `vehicleName` TEXT NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `totalFullLoaded` INTEGER NOT NULL,
                        `totalEmptyReturned` INTEGER NOT NULL,
                        `linkedTxIdsCsv` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `editCount` INTEGER NOT NULL,
                        `createdByAdminId` INTEGER NOT NULL,
                        `createdByAdminName` TEXT NOT NULL,
                        `updatedByAdminId` INTEGER NOT NULL,
                        `updatedByAdminName` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_trips_tripKey` ON `manual_trips` (`tripKey`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_trips_tripReference` ON `manual_trips` (`tripReference`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_trips_businessDate` ON `manual_trips` (`businessDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_trips_staffId` ON `manual_trips` (`staffId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_trips_vehicleId` ON `manual_trips` (`vehicleId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_trip_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `tripId` INTEGER NOT NULL,
                        `tripKey` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productName` TEXT NOT NULL,
                        `fullLoadedQty` INTEGER NOT NULL,
                        `emptyReturnedQty` INTEGER NOT NULL,
                        `linkedLoadTxId` INTEGER DEFAULT NULL,
                        `linkedReturnTxId` INTEGER DEFAULT NULL,
                        `isActive` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_trip_items_tripId` ON `manual_trip_items` (`tripId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_trip_items_tripKey` ON `manual_trip_items` (`tripKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_trip_items_productId` ON `manual_trip_items` (`productId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_customer_pendings` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `pendingKey` TEXT NOT NULL,
                        `tripId` INTEGER DEFAULT NULL,
                        `tripReference` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `staffId` INTEGER NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `vehicleId` INTEGER NOT NULL,
                        `vehicleName` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productName` TEXT NOT NULL,
                        `originalQty` INTEGER NOT NULL,
                        `clearedQty` INTEGER NOT NULL,
                        `remainingQty` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `isUnresolved` INTEGER NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `createdByAdminId` INTEGER NOT NULL,
                        `createdByAdminName` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_customer_pendings_pendingKey` ON `manual_customer_pendings` (`pendingKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_customer_pendings_staffId_productId_createdAtMs` ON `manual_customer_pendings` (`staffId`, `productId`, `createdAtMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_customer_pendings_status` ON `manual_customer_pendings` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_customer_pendings_businessDate` ON `manual_customer_pendings` (`businessDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_pending_clearances` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `clearanceKey` TEXT NOT NULL,
                        `pendingId` INTEGER DEFAULT NULL,
                        `pendingKey` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `staffId` INTEGER NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `vehicleId` INTEGER NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productName` TEXT NOT NULL,
                        `clearedQty` INTEGER NOT NULL,
                        `extraEmptyQty` INTEGER NOT NULL,
                        `clearanceType` TEXT NOT NULL,
                        `sourceTxRef` TEXT NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `actorAdminId` INTEGER NOT NULL,
                        `actorAdminName` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_pending_clearances_clearanceKey` ON `manual_pending_clearances` (`clearanceKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_pending_clearances_pendingId` ON `manual_pending_clearances` (`pendingId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_pending_clearances_staffId` ON `manual_pending_clearances` (`staffId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_pending_clearances_businessDate` ON `manual_pending_clearances` (`businessDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_vehicle_transfers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `transferKey` TEXT NOT NULL,
                        `transferRef` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `sourceVehicleId` INTEGER NOT NULL,
                        `sourceVehicleName` TEXT NOT NULL,
                        `destVehicleId` INTEGER NOT NULL,
                        `destVehicleName` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productName` TEXT NOT NULL,
                        `fullQty` INTEGER NOT NULL,
                        `emptyQty` INTEGER NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `linkedTxIdsCsv` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `editCount` INTEGER NOT NULL,
                        `createdByAdminId` INTEGER NOT NULL,
                        `createdByAdminName` TEXT NOT NULL,
                        `updatedByAdminId` INTEGER NOT NULL,
                        `updatedByAdminName` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_vehicle_transfers_transferKey` ON `manual_vehicle_transfers` (`transferKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_vehicle_transfers_businessDate` ON `manual_vehicle_transfers` (`businessDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_vehicle_transfers_sourceVehicleId` ON `manual_vehicle_transfers` (`sourceVehicleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_vehicle_transfers_destVehicleId` ON `manual_vehicle_transfers` (`destVehicleId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_customer_exchanges` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `exchangeKey` TEXT NOT NULL,
                        `exchangeRef` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `receivedCategoryName` TEXT NOT NULL,
                        `receivedProductId` INTEGER NOT NULL,
                        `receivedProductName` TEXT NOT NULL,
                        `receivedStatus` TEXT NOT NULL,
                        `receivedQty` INTEGER NOT NULL,
                        `deliveredCategoryName` TEXT NOT NULL,
                        `deliveredProductId` INTEGER NOT NULL,
                        `deliveredProductName` TEXT NOT NULL,
                        `deliveredStatus` TEXT NOT NULL,
                        `deliveredQty` INTEGER NOT NULL,
                        `isMismatchConfirmed` INTEGER NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `adminId` INTEGER NOT NULL,
                        `adminName` TEXT NOT NULL,
                        `linkedTxIdsCsv` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `editCount` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_customer_exchanges_exchangeKey` ON `manual_customer_exchanges` (`exchangeKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_customer_exchanges_businessDate` ON `manual_customer_exchanges` (`businessDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_customer_exchanges_customerName` ON `manual_customer_exchanges` (`customerName`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_complaint_replacements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `complaintKey` TEXT NOT NULL,
                        `complaintRef` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `returnedCategoryName` TEXT NOT NULL,
                        `returnedProductId` INTEGER NOT NULL,
                        `returnedProductName` TEXT NOT NULL,
                        `returnedQty` INTEGER NOT NULL,
                        `complaintReason` TEXT NOT NULL,
                        `quarantineBucket` TEXT NOT NULL,
                        `replacementCategoryName` TEXT NOT NULL,
                        `replacementProductId` INTEGER DEFAULT NULL,
                        `replacementProductName` TEXT NOT NULL,
                        `replacementStatus` TEXT NOT NULL,
                        `replacementQty` INTEGER NOT NULL,
                        `replacementSource` TEXT NOT NULL,
                        `replacementVehicleId` INTEGER DEFAULT NULL,
                        `fulfillmentStatus` TEXT NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `linkedTxIdsCsv` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `editCount` INTEGER NOT NULL,
                        `createdByAdminId` INTEGER NOT NULL,
                        `createdByAdminName` TEXT NOT NULL,
                        `updatedByAdminId` INTEGER NOT NULL,
                        `updatedByAdminName` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_complaint_replacements_complaintKey` ON `manual_complaint_replacements` (`complaintKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_complaint_replacements_businessDate` ON `manual_complaint_replacements` (`businessDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_complaint_replacements_customerName` ON `manual_complaint_replacements` (`customerName`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_quarantine_stock` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bucket` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productName` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_quarantine_stock_bucket_productId` ON `manual_quarantine_stock` (`bucket`, `productId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_final_closings` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `closingKey` TEXT NOT NULL,
                        `activeLockKey` TEXT NOT NULL,
                        `closingRef` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `staffId` INTEGER NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `vehicleId` INTEGER NOT NULL,
                        `vehicleName` TEXT NOT NULL,
                        `expectedFull` INTEGER NOT NULL,
                        `expectedEmpty` INTEGER NOT NULL,
                        `physicalFull` INTEGER NOT NULL,
                        `physicalEmpty` INTEGER NOT NULL,
                        `shortageFull` INTEGER NOT NULL,
                        `shortageEmpty` INTEGER NOT NULL,
                        `excessFull` INTEGER NOT NULL,
                        `excessEmpty` INTEGER NOT NULL,
                        `unresolvedPendingCarriedQty` INTEGER NOT NULL,
                        `lineBreakdownJson` TEXT NOT NULL,
                        `approvalNotes` TEXT NOT NULL,
                        `correctionReason` TEXT NOT NULL,
                        `approvedByAdminId` INTEGER NOT NULL,
                        `approvedByAdminName` TEXT NOT NULL,
                        `carriedForwardNextDate` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `editCount` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_final_closings_closingKey` ON `manual_final_closings` (`closingKey`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_final_closings_activeLockKey` ON `manual_final_closings` (`activeLockKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_final_closings_businessDate_staffId_vehicleId` ON `manual_final_closings` (`businessDate`, `staffId`, `vehicleId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reset_snapshot_backups` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `snapshotKey` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `createdByAdminId` INTEGER NOT NULL,
                        `createdByAdminName` TEXT NOT NULL,
                        `recordCountSummary` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `status` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_reset_snapshot_backups_snapshotKey` ON `reset_snapshot_backups` (`snapshotKey`)")
            }
        }

        val MIGRATION_35_36 = object : Migration(35, 36) {
            private fun hasColumn(db: SupportSQLiteDatabase, table: String, column: String): Boolean {
                db.query("PRAGMA table_info(`$table`)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIdx >= 0 && cursor.getString(nameIdx).equals(column, ignoreCase = true)) {
                            return true
                        }
                    }
                }
                return false
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "products", "enabledInManualTrips")) {
                    db.execSQL("ALTER TABLE `products` ADD COLUMN `enabledInManualTrips` INTEGER NOT NULL DEFAULT 1")
                }

                if (!hasColumn(db, "manual_trips", "tripNumber")) {
                    db.execSQL("ALTER TABLE `manual_trips` ADD COLUMN `tripNumber` INTEGER NOT NULL DEFAULT 1")
                }
                if (!hasColumn(db, "manual_trips", "saveStatus")) {
                    db.execSQL("ALTER TABLE `manual_trips` ADD COLUMN `saveStatus` TEXT NOT NULL DEFAULT 'SAVED'")
                }
                if (!hasColumn(db, "manual_trips", "createdByRole")) {
                    db.execSQL("ALTER TABLE `manual_trips` ADD COLUMN `createdByRole` TEXT NOT NULL DEFAULT 'ADMIN'")
                }

                if (!hasColumn(db, "manual_customer_exchanges", "staffId")) {
                    db.execSQL("ALTER TABLE `manual_customer_exchanges` ADD COLUMN `staffId` INTEGER NOT NULL DEFAULT 0")
                }
                if (!hasColumn(db, "manual_customer_exchanges", "staffName")) {
                    db.execSQL("ALTER TABLE `manual_customer_exchanges` ADD COLUMN `staffName` TEXT NOT NULL DEFAULT ''")
                }
                if (!hasColumn(db, "manual_customer_exchanges", "vehicleId")) {
                    db.execSQL("ALTER TABLE `manual_customer_exchanges` ADD COLUMN `vehicleId` INTEGER NOT NULL DEFAULT 0")
                }
                if (!hasColumn(db, "manual_customer_exchanges", "vehicleName")) {
                    db.execSQL("ALTER TABLE `manual_customer_exchanges` ADD COLUMN `vehicleName` TEXT NOT NULL DEFAULT ''")
                }
                if (!hasColumn(db, "manual_customer_exchanges", "exchangeScope")) {
                    db.execSQL("ALTER TABLE `manual_customer_exchanges` ADD COLUMN `exchangeScope` TEXT NOT NULL DEFAULT 'STORE'")
                }
                if (!hasColumn(db, "manual_customer_exchanges", "approvalStatus")) {
                    db.execSQL("ALTER TABLE `manual_customer_exchanges` ADD COLUMN `approvalStatus` TEXT NOT NULL DEFAULT 'APPROVED'")
                }

                if (!hasColumn(db, "manual_complaint_replacements", "staffId")) {
                    db.execSQL("ALTER TABLE `manual_complaint_replacements` ADD COLUMN `staffId` INTEGER NOT NULL DEFAULT 0")
                }
                if (!hasColumn(db, "manual_complaint_replacements", "staffName")) {
                    db.execSQL("ALTER TABLE `manual_complaint_replacements` ADD COLUMN `staffName` TEXT NOT NULL DEFAULT ''")
                }
                if (!hasColumn(db, "manual_complaint_replacements", "vehicleId")) {
                    db.execSQL("ALTER TABLE `manual_complaint_replacements` ADD COLUMN `vehicleId` INTEGER NOT NULL DEFAULT 0")
                }
                if (!hasColumn(db, "manual_complaint_replacements", "vehicleName")) {
                    db.execSQL("ALTER TABLE `manual_complaint_replacements` ADD COLUMN `vehicleName` TEXT NOT NULL DEFAULT ''")
                }
                if (!hasColumn(db, "manual_complaint_replacements", "receivedAtStore")) {
                    db.execSQL("ALTER TABLE `manual_complaint_replacements` ADD COLUMN `receivedAtStore` INTEGER NOT NULL DEFAULT 1")
                }
                if (!hasColumn(db, "manual_complaint_replacements", "approvedByAdminId")) {
                    db.execSQL("ALTER TABLE `manual_complaint_replacements` ADD COLUMN `approvedByAdminId` INTEGER NOT NULL DEFAULT 0")
                }
                if (!hasColumn(db, "manual_complaint_replacements", "approvedByAdminName")) {
                    db.execSQL("ALTER TABLE `manual_complaint_replacements` ADD COLUMN `approvedByAdminName` TEXT NOT NULL DEFAULT ''")
                }

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_vehicle_complaint_stock` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `vehicleId` INTEGER NOT NULL,
                        `vehicleName` TEXT NOT NULL,
                        `staffId` INTEGER NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productName` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_vehicle_complaint_stock_vehicleId_productId` ON `manual_vehicle_complaint_stock` (`vehicleId`, `productId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_allowed_exchange_combos` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `comboKey` TEXT NOT NULL,
                        `fullProductId` INTEGER NOT NULL,
                        `fullProductName` TEXT NOT NULL,
                        `fullCategoryName` TEXT NOT NULL,
                        `emptyProductId` INTEGER NOT NULL,
                        `emptyProductName` TEXT NOT NULL,
                        `emptyCategoryName` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `updatedByAdminName` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_allowed_exchange_combos_comboKey` ON `manual_allowed_exchange_combos` (`comboKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_old_empty_collections` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `collectionKey` TEXT NOT NULL,
                        `collectionRef` TEXT NOT NULL,
                        `businessDate` TEXT NOT NULL,
                        `staffId` INTEGER NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `vehicleId` INTEGER NOT NULL,
                        `vehicleName` TEXT NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productName` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `linkedTxId` INTEGER DEFAULT NULL,
                        `createdByRole` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_manual_old_empty_collections_collectionKey` ON `manual_old_empty_collections` (`collectionKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_old_empty_collections_businessDate` ON `manual_old_empty_collections` (`businessDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_manual_old_empty_collections_staffId_vehicleId` ON `manual_old_empty_collections` (`staffId`, `vehicleId`)")
            }
        }

        fun getInstance(context: Context): ConcordDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ConcordDatabase::class.java,
                    "concord_gas_inventory.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17,
                        MIGRATION_17_18,
                        MIGRATION_18_19,
                        MIGRATION_19_20,
                        MIGRATION_20_21,
                        MIGRATION_21_22,
                        MIGRATION_22_23,
                        MIGRATION_23_24,
                        MIGRATION_24_25,
                        MIGRATION_25_26,
                        MIGRATION_26_27,
                        MIGRATION_27_28,
                        MIGRATION_28_29,
                        MIGRATION_29_30,
                        MIGRATION_30_31,
                        MIGRATION_31_32,
                        MIGRATION_32_33,
                        MIGRATION_33_34,
                        MIGRATION_34_35,
                        MIGRATION_35_36
                    )
                    .fallbackToDestructiveMigration(false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

