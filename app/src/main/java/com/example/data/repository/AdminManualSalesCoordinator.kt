package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AdminManualSaleAuditLogEntity
import com.example.data.local.AdminManualSaleEntity
import com.example.data.local.AdminManualSaleItemEntity
import com.example.data.local.AdminManualStockAdjustmentEntity
import com.example.data.local.AppOperatingMode
import com.example.data.local.AppOperatingModeConfigEntity
import com.example.data.local.CentralSmartAuditLogEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.ManualGasCategory
import com.example.data.local.ManualPaymentMethod
import com.example.data.local.ManualSaleStatus
import com.example.data.local.SmartAnomalyAlertEntity
import com.example.data.local.SmartAnomalyType
import com.example.data.local.StockTransactionEntity
import com.example.data.model.AuthSession
import com.example.data.model.ManualSaleDraftInput
import com.example.data.model.ManualSaleLineInput
import com.example.data.model.ManualSalesActionResult
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.model.roundMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * C&A GAS – ADMIN-ONLY MANUAL SALES ENTRY & OPERATING MODE COORDINATOR (TEMPORARY MODE)
 *
 * Security & Integrity Guarantees:
 * 1. STRICT ROLE ENFORCEMENT: Only [UserRole.ADMIN] may create, correct, cancel, collect payment,
 *    perform manual stock adjustments, or change the Operating Mode. Every blocked attempt by
 *    STAFF / OWNER_VIEW / SUPERVISOR / GUEST is logged in both [admin_manual_sales_audit_logs]
 *    and [smart_anomaly_alerts].
 * 2. ATOMIC TRANSACTIONS: Every sale, correction, cancellation, and stock adjustment updates
 *    [stock_transactions] and manual sales tables inside a single `db.withTransaction` block.
 * 3. NO PERMANENT DELETION: Financial sales history is never deleted — only CANCELLED or CORRECTED
 *    with a mandatory audit reason and full stock reversal.
 * 4. STRICT SEPARATION: Keeps LPG Arab Gas, LPG Emirates Gas, Industrial Gas, and MCG clearly
 *    separated per line item and stock movement.
 * 5. NEGATIVE STOCK GUARD: Prevents negative vehicle or store balances unless Admin explicitly
 *    enables override with a mandatory written reason (min 5 characters).
 */
class AdminManualSalesCoordinator(
    private val db: ConcordDatabase
) {
    private val manualDao = db.adminManualSalesDao()
    private val userDao = db.userDao()
    private val vehicleDao = db.vehicleDao()
    private val productDao = db.productDao()
    private val openingDao = db.openingStockDao()
    private val txDao = db.transactionDao()
    private val enterpriseDao = db.enterprise4Dao()
    private val biDao = db.biSecurityDao()

    fun observeAllSales() = manualDao.observeAllSales()
    fun observeAllSaleItems() = manualDao.observeAllSaleItems()
    fun observeAllStockAdjustments() = manualDao.observeAllStockAdjustments()
    fun observeAuditLogs() = manualDao.observeAuditLogs()
    fun observeOperatingMode() = manualDao.observeOperatingMode()
    fun observeProducts() = productDao.observeActiveProducts()
    fun observeVehicles() = vehicleDao.observeActiveVehicles()
    fun observeOpenings() = openingDao.observeAllOpenings()
    fun observeTransactions() = txDao.observeAllTransactions()

    companion object {
        private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        const val MIN_REASON_LENGTH = 5

        fun isAdminAuthorized(actor: AuthSession?): Boolean =
            actor != null && actor.role == UserRole.ADMIN

        /**
         * View access: ADMIN, OWNER_VIEW, and SUPERVISOR ONLY.
         * STAFF and GUEST are strictly blocked from viewing or accessing Manual Sales Entry.
         */
        fun canViewManualSales(role: UserRole?): Boolean =
            role == UserRole.ADMIN || role == UserRole.OWNER_VIEW || role == UserRole.SUPERVISOR

        /**
         * Write access: ADMIN ONLY.
         * STAFF, OWNER_VIEW, SUPERVISOR, and GUEST are strictly denied.
         */
        fun canWriteManualSales(role: UserRole?): Boolean =
            role == UserRole.ADMIN

        fun todayIsoDate(nowMs: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
    }

    suspend fun createManualSaleAtomic(
        actor: AuthSession?,
        input: ManualSaleDraftInput
    ): ManualSalesActionResult {
        if (!isAdminAuthorized(actor)) {
            recordUnauthorizedAttempt(
                actor = actor,
                actionAttempted = "CREATE_MANUAL_SALE",
                businessDate = input.businessDate.ifBlank { todayIsoDate() },
                details = "Blocked non-Admin attempt to create manual sale for ${input.customerName}."
            )
            return ManualSalesActionResult.PermissionDenied(
                "Access Denied: Only Admin can record manual sales entries."
            )
        }
        val admin = actor!!

        val cleanSaleKey = input.saleKey.trim()
        if (cleanSaleKey.length < 6) {
            return ManualSalesActionResult.ValidationError("Invalid unique submission key.")
        }
        val cleanDate = input.businessDate.trim()
        if (!ISO_DATE_REGEX.matches(cleanDate)) {
            return ManualSalesActionResult.ValidationError("Date must be in YYYY-MM-DD format.")
        }
        val cleanCustomerName = input.customerName.trim()
        if (cleanCustomerName.isBlank()) {
            return ManualSalesActionResult.ValidationError("Customer name is required.")
        }
        if (input.lines.isEmpty()) {
            return ManualSalesActionResult.ValidationError("Add at least one gas product line.")
        }
        if (input.amountReceivedAed < 0.0 || input.amountReceivedAed.isNaN()) {
            return ManualSalesActionResult.ValidationError("Amount received cannot be negative.")
        }
        val cleanOverrideReason = input.overrideReason.trim()
        if (input.allowNegativeStockOverride && cleanOverrideReason.length < MIN_REASON_LENGTH) {
            return ManualSalesActionResult.ValidationError(
                "Admin negative-stock override requires a reason (minimum $MIN_REASON_LENGTH characters)."
            )
        }

        return db.withTransaction {
            val existing = manualDao.getSaleByKey(cleanSaleKey)
            if (existing != null) {
                return@withTransaction ManualSalesActionResult.DuplicateBlocked(
                    message = "Duplicate manual sale submission prevented (${existing.saleReference}).",
                    existingRecordId = existing.id
                )
            }

            val staff = userDao.getUserById(input.staffId)
                ?: return@withTransaction ManualSalesActionResult.ValidationError("Selected staff account not found.")
            if (!staff.isActive) {
                return@withTransaction ManualSalesActionResult.ValidationError("Selected staff account is inactive.")
            }

            val vehicle = vehicleDao.getVehicleById(input.vehicleId)
                ?: return@withTransaction ManualSalesActionResult.ValidationError("Selected vehicle not found.")
            if (!vehicle.isActive) {
                return@withTransaction ManualSalesActionResult.ValidationError("Selected vehicle is inactive.")
            }

            val validatedLines = validateAndResolveLines(input.lines)
                ?: return@withTransaction ManualSalesActionResult.ValidationError(
                    "One or more product lines are invalid or do not match the selected gas category."
                )

            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val allTransactions = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)

            // Group total requested Full delivery per productId on this vehicle
            val stockCheckError = checkVehicleFullStock(
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                lines = validatedLines,
                openings = openings,
                transactions = allTransactions,
                allowOverride = input.allowNegativeStockOverride,
                overrideReason = cleanOverrideReason
            )
            if (stockCheckError != null) {
                return@withTransaction stockCheckError
            }

            val nowMs = System.currentTimeMillis()
            val saleRef = buildReference("MSALE", cleanDate)
            val totalAmount = roundMoney(validatedLines.sumOf { it.line.lineTotalAed })
            val received = roundMoney(input.amountReceivedAed.coerceAtMost(totalAmount + 0.0001))
            val outstanding = roundMoney((totalAmount - received).coerceAtLeast(0.0))
            val totalFull = validatedLines.sumOf { it.line.fullDeliveredQty }
            val totalEmpty = validatedLines.sumOf { it.line.emptyCollectedQty }
            val itemsSummary = validatedLines.joinToString("; ") {
                "${it.line.gasCategory.displayName} ${it.product.name} (F:${it.line.fullDeliveredQty}/E:${it.line.emptyCollectedQty})"
            }

            val linkedCustomer = input.customerId?.let { enterpriseDao.getCustomerById(it) }
            val customerCode = linkedCustomer?.customerCode.orEmpty()
            val customerPhone = input.customerPhone.trim().ifBlank { linkedCustomer?.mobileNumber.orEmpty() }

            val prevStockSnapshot = buildVehicleStockSummaryJson(
                vehicleId = vehicle.id,
                lines = validatedLines,
                openings = openings,
                transactions = allTransactions
            )

            val saleEntity = AdminManualSaleEntity(
                saleKey = cleanSaleKey,
                saleReference = saleRef,
                businessDate = cleanDate,
                saleTimestampMs = input.saleTimestampMs.takeIf { it > 0L } ?: nowMs,
                staffId = staff.id,
                staffName = staff.displayName,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                customerId = linkedCustomer?.id ?: input.customerId,
                customerCode = customerCode,
                customerName = cleanCustomerName,
                customerPhone = customerPhone,
                totalFullDelivered = totalFull,
                totalEmptyCollected = totalEmpty,
                totalAmountAed = totalAmount,
                amountReceivedAed = received,
                outstandingBalanceAed = outstanding,
                paymentMethod = input.paymentMethod.name,
                notes = input.notes.trim(),
                status = ManualSaleStatus.ACTIVE.name,
                adminOverrideUsed = input.allowNegativeStockOverride,
                adminOverrideReason = if (input.allowNegativeStockOverride) cleanOverrideReason else "",
                itemCount = validatedLines.size,
                itemsSummary = itemsSummary,
                createdByAdminId = admin.userId,
                createdByAdminName = admin.name,
                createdAtMs = nowMs,
                updatedByAdminId = admin.userId,
                updatedByAdminName = admin.name,
                updatedAtMs = nowMs
            )

            val saleId = manualDao.insertSale(saleEntity)
            val persistedSale = saleEntity.copy(id = saleId)

            val itemEntities = mutableListOf<AdminManualSaleItemEntity>()
            validatedLines.forEachIndexed { idx, resolved ->
                val line = resolved.line
                val product = resolved.product
                val lineNotes = buildString {
                    append("[MANUAL SALE $saleRef | ${line.gasCategory.displayName}]")
                    if (input.allowNegativeStockOverride) {
                        append(" [ADMIN OVERRIDE: $cleanOverrideReason]")
                    }
                    if (input.notes.isNotBlank()) {
                        append(" ").append(input.notes.trim())
                    }
                }

                var fullTxId: Long? = null
                if (line.fullDeliveredQty > 0) {
                    fullTxId = txDao.insert(
                        StockTransactionEntity(
                            businessDate = cleanDate,
                            timestamp = persistedSale.saleTimestampMs,
                            type = TransactionType.VEHICLE_CUSTOMER_SALE,
                            productId = product.id,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            quantity = line.fullDeliveredQty,
                            purchaseCompanyName = line.gasCategory.brandName,
                            customerName = cleanCustomerName,
                            notes = lineNotes,
                            remoteId = "msale_full_${cleanSaleKey}_$idx",
                            customerId = persistedSale.customerId,
                            customerCode = customerCode
                        )
                    )
                }

                var emptyTxId: Long? = null
                if (line.emptyCollectedQty > 0) {
                    emptyTxId = txDao.insert(
                        StockTransactionEntity(
                            businessDate = cleanDate,
                            timestamp = persistedSale.saleTimestampMs,
                            type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                            productId = product.id,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            quantity = line.emptyCollectedQty,
                            purchaseCompanyName = line.gasCategory.brandName,
                            customerName = cleanCustomerName,
                            notes = lineNotes,
                            remoteId = "msale_empty_${cleanSaleKey}_$idx",
                            customerId = persistedSale.customerId,
                            customerCode = customerCode
                        )
                    )
                }

                itemEntities.add(
                    AdminManualSaleItemEntity(
                        saleId = saleId,
                        saleKey = cleanSaleKey,
                        businessDate = cleanDate,
                        gasCategory = line.gasCategory.name,
                        brandName = line.gasCategory.brandName,
                        productId = product.id,
                        productName = product.name,
                        fullDeliveredQty = line.fullDeliveredQty,
                        emptyCollectedQty = line.emptyCollectedQty,
                        unitSellingPriceAed = roundMoney(line.unitSellingPriceAed),
                        lineTotalAed = line.lineTotalAed,
                        linkedFullTxId = fullTxId,
                        linkedEmptyTxId = emptyTxId,
                        isActive = true
                    )
                )
            }
            manualDao.insertSaleItems(itemEntities)

            if (linkedCustomer != null) {
                enterpriseDao.updateCustomer(
                    linkedCustomer.copy(
                        lastDeliveryAtMs = maxOf(linkedCustomer.lastDeliveryAtMs, persistedSale.saleTimestampMs),
                        updatedAtMs = nowMs
                    )
                )
            }

            val updatedTransactions = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val updatedStockSnapshot = buildVehicleStockSummaryJson(
                vehicleId = vehicle.id,
                lines = validatedLines,
                openings = openings,
                transactions = updatedTransactions
            )

            val auditLog = AdminManualSaleAuditLogEntity(
                auditKey = "msale_audit_create_${cleanSaleKey}_${UUID.randomUUID().toString().take(8)}",
                saleId = saleId,
                saleReference = saleRef,
                actionType = "SALE_CREATED",
                adminId = admin.userId,
                adminName = admin.name,
                actorRole = admin.role.name,
                businessDate = cleanDate,
                timestampMs = nowMs,
                previousValuesJson = """{"vehicleStockBefore":$prevStockSnapshot}""",
                updatedValuesJson = """{"saleRef":"$saleRef","staff":"${esc(staff.displayName)}","vehicle":"${esc(vehicle.name)}","customer":"${esc(cleanCustomerName)}","totalAed":$totalAmount,"receivedAed":$received,"outstandingAed":$outstanding,"fullDelivered":$totalFull,"emptyCollected":$totalEmpty,"vehicleStockAfter":$updatedStockSnapshot}""",
                reason = if (input.allowNegativeStockOverride) "Override: $cleanOverrideReason" else "Admin manual daily sale recorded",
                overrideUsed = input.allowNegativeStockOverride
            )
            manualDao.insertAuditLogIgnore(auditLog)
            biDao.appendCentralAuditLog(
                CentralSmartAuditLogEntity(
                    auditKey = "central_${auditLog.auditKey}",
                    userId = admin.userId,
                    userName = admin.name,
                    userRole = admin.role.name,
                    actionPerformed = "ADMIN_MANUAL_SALE_CREATED",
                    productName = itemsSummary.take(120),
                    gasCategory = validatedLines.first().line.gasCategory.displayName,
                    vehicleName = vehicle.name,
                    customerName = cleanCustomerName,
                    businessDate = cleanDate,
                    timestampMs = nowMs,
                    previousValue = prevStockSnapshot,
                    newValue = "AED $totalAmount | F:$totalFull E:$totalEmpty | Rec:$received | Bal:$outstanding",
                    transactionRef = saleRef,
                    verificationStatus = if (input.allowNegativeStockOverride) "ADMIN_OVERRIDE" else "RECORDED"
                )
            )

            ManualSalesActionResult.Success(
                message = "Manual sale $saleRef saved (AED ${formatMoney(totalAmount)}). Vehicle stock updated.",
                recordId = saleId,
                reference = saleRef,
                sale = persistedSale,
                items = itemEntities,
                auditLog = auditLog
            )
        }
    }

    suspend fun cancelManualSaleAtomic(
        actor: AuthSession?,
        saleId: Long,
        cancellationReason: String
    ): ManualSalesActionResult {
        if (!isAdminAuthorized(actor)) {
            recordUnauthorizedAttempt(
                actor = actor,
                actionAttempted = "CANCEL_MANUAL_SALE",
                businessDate = todayIsoDate(),
                details = "Blocked non-Admin attempt to cancel manual sale #$saleId."
            )
            return ManualSalesActionResult.PermissionDenied(
                "Access Denied: Only Admin can cancel manual sales entries."
            )
        }
        val admin = actor!!
        val cleanReason = cancellationReason.trim()
        if (cleanReason.length < MIN_REASON_LENGTH) {
            return ManualSalesActionResult.ValidationError(
                "Cancellation reason is mandatory (minimum $MIN_REASON_LENGTH characters)."
            )
        }

        return db.withTransaction {
            val sale = manualDao.getSaleById(saleId)
                ?: return@withTransaction ManualSalesActionResult.ValidationError("Manual sale record not found.")
            if (sale.parsedStatus != ManualSaleStatus.ACTIVE) {
                return@withTransaction ManualSalesActionResult.ValidationError(
                    "Only active manual sales can be cancelled (current status: ${sale.parsedStatus.label})."
                )
            }
            val items = manualDao.getItemsForSaleOnce(saleId)
            val nowMs = System.currentTimeMillis()

            reverseSaleStockTransactions(
                sale = sale,
                items = items,
                admin = admin,
                reversalTag = "CANCEL",
                reason = cleanReason,
                nowMs = nowMs
            )

            val updatedSale = sale.copy(
                status = ManualSaleStatus.CANCELLED.name,
                cancellationOrCorrectionReason = cleanReason,
                updatedByAdminId = admin.userId,
                updatedByAdminName = admin.name,
                updatedAtMs = nowMs
            )
            manualDao.updateSale(updatedSale)
            manualDao.deactivateItemsForSale(saleId)

            val auditLog = AdminManualSaleAuditLogEntity(
                auditKey = "msale_audit_cancel_${sale.saleKey}_${UUID.randomUUID().toString().take(8)}",
                saleId = sale.id,
                saleReference = sale.saleReference,
                actionType = "SALE_CANCELLED",
                adminId = admin.userId,
                adminName = admin.name,
                actorRole = admin.role.name,
                businessDate = sale.businessDate,
                timestampMs = nowMs,
                previousValuesJson = """{"status":"${sale.status}","totalAed":${sale.totalAmountAed},"receivedAed":${sale.amountReceivedAed},"fullDelivered":${sale.totalFullDelivered},"emptyCollected":${sale.totalEmptyCollected}}""",
                updatedValuesJson = """{"status":"CANCELLED","stockReversed":true,"reason":"${esc(cleanReason)}"}""",
                reason = cleanReason,
                overrideUsed = false
            )
            manualDao.insertAuditLogIgnore(auditLog)
            biDao.appendCentralAuditLog(
                CentralSmartAuditLogEntity(
                    auditKey = "central_${auditLog.auditKey}",
                    userId = admin.userId,
                    userName = admin.name,
                    userRole = admin.role.name,
                    actionPerformed = "ADMIN_MANUAL_SALE_CANCELLED",
                    productName = sale.itemsSummary.take(120),
                    vehicleName = sale.vehicleName,
                    customerName = sale.customerName,
                    businessDate = sale.businessDate,
                    timestampMs = nowMs,
                    previousValue = "ACTIVE (AED ${sale.totalAmountAed})",
                    newValue = "CANCELLED (Stock Reversed) - $cleanReason",
                    transactionRef = sale.saleReference,
                    verificationStatus = "RECORDED"
                )
            )

            ManualSalesActionResult.Success(
                message = "Manual sale ${sale.saleReference} cancelled & vehicle stock restored. History preserved.",
                recordId = sale.id,
                reference = sale.saleReference,
                sale = updatedSale,
                auditLog = auditLog
            )
        }
    }

    suspend fun correctManualSaleAtomic(
        actor: AuthSession?,
        originalSaleId: Long,
        updatedInput: ManualSaleDraftInput,
        correctionReason: String
    ): ManualSalesActionResult {
        if (!isAdminAuthorized(actor)) {
            recordUnauthorizedAttempt(
                actor = actor,
                actionAttempted = "CORRECT_MANUAL_SALE",
                businessDate = updatedInput.businessDate.ifBlank { todayIsoDate() },
                details = "Blocked non-Admin attempt to correct manual sale #$originalSaleId."
            )
            return ManualSalesActionResult.PermissionDenied(
                "Access Denied: Only Admin can correct manual sales entries."
            )
        }
        val admin = actor!!
        val cleanReason = correctionReason.trim()
        if (cleanReason.length < MIN_REASON_LENGTH) {
            return ManualSalesActionResult.ValidationError(
                "Correction reason is mandatory (minimum $MIN_REASON_LENGTH characters)."
            )
        }
        val cleanSaleKey = updatedInput.saleKey.trim()
        if (cleanSaleKey.length < 6) {
            return ManualSalesActionResult.ValidationError("Invalid unique correction submission key.")
        }
        val cleanDate = updatedInput.businessDate.trim()
        if (!ISO_DATE_REGEX.matches(cleanDate)) {
            return ManualSalesActionResult.ValidationError("Date must be in YYYY-MM-DD format.")
        }
        val cleanCustomerName = updatedInput.customerName.trim()
        if (cleanCustomerName.isBlank() || updatedInput.lines.isEmpty()) {
            return ManualSalesActionResult.ValidationError("Customer name and at least one product line are required.")
        }
        val cleanOverrideReason = updatedInput.overrideReason.trim()
        if (updatedInput.allowNegativeStockOverride && cleanOverrideReason.length < MIN_REASON_LENGTH) {
            return ManualSalesActionResult.ValidationError(
                "Admin negative-stock override requires a reason (minimum $MIN_REASON_LENGTH characters)."
            )
        }

        return db.withTransaction {
            val original = manualDao.getSaleById(originalSaleId)
                ?: return@withTransaction ManualSalesActionResult.ValidationError("Original manual sale not found.")
            if (original.parsedStatus != ManualSaleStatus.ACTIVE) {
                return@withTransaction ManualSalesActionResult.ValidationError(
                    "Only active sales can be corrected (current status: ${original.parsedStatus.label})."
                )
            }
            if (manualDao.getSaleByKey(cleanSaleKey) != null) {
                return@withTransaction ManualSalesActionResult.DuplicateBlocked(
                    message = "Duplicate correction submission prevented."
                )
            }

            val staff = userDao.getUserById(updatedInput.staffId)
                ?: return@withTransaction ManualSalesActionResult.ValidationError("Selected staff account not found.")
            val vehicle = vehicleDao.getVehicleById(updatedInput.vehicleId)
                ?: return@withTransaction ManualSalesActionResult.ValidationError("Selected vehicle not found.")
            val validatedLines = validateAndResolveLines(updatedInput.lines)
                ?: return@withTransaction ManualSalesActionResult.ValidationError(
                    "Invalid product lines or category mismatch."
                )

            val originalItems = manualDao.getItemsForSaleOnce(originalSaleId)
            val nowMs = System.currentTimeMillis()

            // Step 1: Reverse original stock inside this atomic transaction
            reverseSaleStockTransactions(
                sale = original,
                items = originalItems,
                admin = admin,
                reversalTag = "CORRECT",
                reason = cleanReason,
                nowMs = nowMs
            )

            // Step 2: Check vehicle stock AFTER reversal
            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val txAfterReversal = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val stockCheckError = checkVehicleFullStock(
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                lines = validatedLines,
                openings = openings,
                transactions = txAfterReversal,
                allowOverride = updatedInput.allowNegativeStockOverride,
                overrideReason = cleanOverrideReason
            )
            if (stockCheckError != null) {
                throw AtomicRollbackSignal(stockCheckError)
            }

            // Step 3: Create linked corrected sale + new stock transactions
            val newRef = buildReference("MSALE", cleanDate)
            val totalAmount = roundMoney(validatedLines.sumOf { it.line.lineTotalAed })
            val received = roundMoney(updatedInput.amountReceivedAed.coerceIn(0.0, totalAmount + 0.0001))
            val outstanding = roundMoney((totalAmount - received).coerceAtLeast(0.0))
            val totalFull = validatedLines.sumOf { it.line.fullDeliveredQty }
            val totalEmpty = validatedLines.sumOf { it.line.emptyCollectedQty }
            val itemsSummary = validatedLines.joinToString("; ") {
                "${it.line.gasCategory.displayName} ${it.product.name} (F:${it.line.fullDeliveredQty}/E:${it.line.emptyCollectedQty})"
            }
            val linkedCustomer = updatedInput.customerId?.let { enterpriseDao.getCustomerById(it) }
            val customerCode = linkedCustomer?.customerCode.orEmpty()

            val newSale = AdminManualSaleEntity(
                saleKey = cleanSaleKey,
                saleReference = newRef,
                businessDate = cleanDate,
                saleTimestampMs = updatedInput.saleTimestampMs.takeIf { it > 0L } ?: nowMs,
                staffId = staff.id,
                staffName = staff.displayName,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                customerId = linkedCustomer?.id ?: updatedInput.customerId,
                customerCode = customerCode,
                customerName = cleanCustomerName,
                customerPhone = updatedInput.customerPhone.trim(),
                totalFullDelivered = totalFull,
                totalEmptyCollected = totalEmpty,
                totalAmountAed = totalAmount,
                amountReceivedAed = received,
                outstandingBalanceAed = outstanding,
                paymentMethod = updatedInput.paymentMethod.name,
                notes = updatedInput.notes.trim(),
                status = ManualSaleStatus.ACTIVE.name,
                adminOverrideUsed = updatedInput.allowNegativeStockOverride,
                adminOverrideReason = if (updatedInput.allowNegativeStockOverride) cleanOverrideReason else "",
                cancellationOrCorrectionReason = "Corrected from ${original.saleReference}: $cleanReason",
                correctedFromSaleId = original.id,
                itemCount = validatedLines.size,
                itemsSummary = itemsSummary,
                createdByAdminId = admin.userId,
                createdByAdminName = admin.name,
                createdAtMs = nowMs,
                updatedByAdminId = admin.userId,
                updatedByAdminName = admin.name,
                updatedAtMs = nowMs
            )

            val newSaleId = manualDao.insertSale(newSale)
            val persistedNewSale = newSale.copy(id = newSaleId)

            val newItemEntities = mutableListOf<AdminManualSaleItemEntity>()
            validatedLines.forEachIndexed { idx, resolved ->
                val line = resolved.line
                val product = resolved.product
                val lineNotes = "[MANUAL SALE CORRECTED $newRef from ${original.saleReference} | ${line.gasCategory.displayName}] $cleanReason"
                var fullTxId: Long? = null
                if (line.fullDeliveredQty > 0) {
                    fullTxId = txDao.insert(
                        StockTransactionEntity(
                            businessDate = cleanDate,
                            timestamp = persistedNewSale.saleTimestampMs,
                            type = TransactionType.VEHICLE_CUSTOMER_SALE,
                            productId = product.id,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            quantity = line.fullDeliveredQty,
                            purchaseCompanyName = line.gasCategory.brandName,
                            customerName = cleanCustomerName,
                            notes = lineNotes,
                            remoteId = "msale_corr_full_${cleanSaleKey}_$idx",
                            customerId = persistedNewSale.customerId,
                            customerCode = customerCode
                        )
                    )
                }
                var emptyTxId: Long? = null
                if (line.emptyCollectedQty > 0) {
                    emptyTxId = txDao.insert(
                        StockTransactionEntity(
                            businessDate = cleanDate,
                            timestamp = persistedNewSale.saleTimestampMs,
                            type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                            productId = product.id,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            quantity = line.emptyCollectedQty,
                            purchaseCompanyName = line.gasCategory.brandName,
                            customerName = cleanCustomerName,
                            notes = lineNotes,
                            remoteId = "msale_corr_empty_${cleanSaleKey}_$idx",
                            customerId = persistedNewSale.customerId,
                            customerCode = customerCode
                        )
                    )
                }
                newItemEntities.add(
                    AdminManualSaleItemEntity(
                        saleId = newSaleId,
                        saleKey = cleanSaleKey,
                        businessDate = cleanDate,
                        gasCategory = line.gasCategory.name,
                        brandName = line.gasCategory.brandName,
                        productId = product.id,
                        productName = product.name,
                        fullDeliveredQty = line.fullDeliveredQty,
                        emptyCollectedQty = line.emptyCollectedQty,
                        unitSellingPriceAed = roundMoney(line.unitSellingPriceAed),
                        lineTotalAed = line.lineTotalAed,
                        linkedFullTxId = fullTxId,
                        linkedEmptyTxId = emptyTxId,
                        isActive = true
                    )
                )
            }
            manualDao.insertSaleItems(newItemEntities)

            // Mark original sale CORRECTED (never deleted!)
            manualDao.updateSale(
                original.copy(
                    status = ManualSaleStatus.CORRECTED.name,
                    replacedBySaleId = newSaleId,
                    cancellationOrCorrectionReason = cleanReason,
                    updatedByAdminId = admin.userId,
                    updatedByAdminName = admin.name,
                    updatedAtMs = nowMs
                )
            )
            manualDao.deactivateItemsForSale(original.id)

            val auditLog = AdminManualSaleAuditLogEntity(
                auditKey = "msale_audit_corr_${cleanSaleKey}_${UUID.randomUUID().toString().take(8)}",
                saleId = newSaleId,
                saleReference = newRef,
                actionType = "SALE_CORRECTED",
                adminId = admin.userId,
                adminName = admin.name,
                actorRole = admin.role.name,
                businessDate = cleanDate,
                timestampMs = nowMs,
                previousValuesJson = """{"originalSaleId":${original.id},"originalRef":"${original.saleReference}","totalAed":${original.totalAmountAed},"receivedAed":${original.amountReceivedAed},"fullDelivered":${original.totalFullDelivered},"emptyCollected":${original.totalEmptyCollected}}""",
                updatedValuesJson = """{"newSaleId":$newSaleId,"newRef":"$newRef","totalAed":$totalAmount,"receivedAed":$received,"outstandingAed":$outstanding,"fullDelivered":$totalFull,"emptyCollected":$totalEmpty}""",
                reason = cleanReason,
                overrideUsed = updatedInput.allowNegativeStockOverride
            )
            manualDao.insertAuditLogIgnore(auditLog)
            biDao.appendCentralAuditLog(
                CentralSmartAuditLogEntity(
                    auditKey = "central_${auditLog.auditKey}",
                    userId = admin.userId,
                    userName = admin.name,
                    userRole = admin.role.name,
                    actionPerformed = "ADMIN_MANUAL_SALE_CORRECTED",
                    productName = itemsSummary.take(120),
                    vehicleName = vehicle.name,
                    customerName = cleanCustomerName,
                    businessDate = cleanDate,
                    timestampMs = nowMs,
                    previousValue = "${original.saleReference}: AED ${original.totalAmountAed}",
                    newValue = "$newRef: AED $totalAmount ($cleanReason)",
                    transactionRef = newRef,
                    verificationStatus = "RECORDED"
                )
            )

            ManualSalesActionResult.Success(
                message = "Sale ${original.saleReference} corrected into $newRef. Original preserved in history.",
                recordId = newSaleId,
                reference = newRef,
                sale = persistedNewSale,
                items = newItemEntities,
                auditLog = auditLog
            )
        }
    }

    suspend fun recordPendingPaymentAtomic(
        actor: AuthSession?,
        saleId: Long,
        additionalAmountAed: Double,
        paymentMethod: ManualPaymentMethod,
        notes: String
    ): ManualSalesActionResult {
        if (!isAdminAuthorized(actor)) {
            recordUnauthorizedAttempt(
                actor = actor,
                actionAttempted = "RECORD_PENDING_PAYMENT",
                businessDate = todayIsoDate(),
                details = "Blocked non-Admin attempt to record payment on sale #$saleId."
            )
            return ManualSalesActionResult.PermissionDenied(
                "Access Denied: Only Admin can record pending payment collections."
            )
        }
        val admin = actor!!
        if (additionalAmountAed <= 0.0 || additionalAmountAed.isNaN()) {
            return ManualSalesActionResult.ValidationError("Payment amount must be greater than 0.")
        }

        return db.withTransaction {
            val sale = manualDao.getSaleById(saleId)
                ?: return@withTransaction ManualSalesActionResult.ValidationError("Manual sale record not found.")
            if (sale.parsedStatus != ManualSaleStatus.ACTIVE) {
                return@withTransaction ManualSalesActionResult.ValidationError("Cannot record payment on ${sale.parsedStatus.label} sale.")
            }
            if (sale.outstandingBalanceAed <= 0.009) {
                return@withTransaction ManualSalesActionResult.ValidationError("This sale is already fully paid.")
            }
            if (additionalAmountAed > sale.outstandingBalanceAed + 0.01) {
                return@withTransaction ManualSalesActionResult.ValidationError(
                    "Payment AED ${formatMoney(additionalAmountAed)} exceeds outstanding balance AED ${formatMoney(sale.outstandingBalanceAed)}."
                )
            }

            val nowMs = System.currentTimeMillis()
            val newReceived = roundMoney((sale.amountReceivedAed + additionalAmountAed).coerceAtMost(sale.totalAmountAed))
            val newOutstanding = roundMoney((sale.totalAmountAed - newReceived).coerceAtLeast(0.0))
            val cleanNote = notes.trim()
            val mergedNotes = buildString {
                if (sale.notes.isNotBlank()) append(sale.notes).append(" | ")
                append("Payment +AED ${formatMoney(additionalAmountAed)} (${paymentMethod.label})")
                if (cleanNote.isNotBlank()) append(": ").append(cleanNote)
            }

            val updatedSale = sale.copy(
                amountReceivedAed = newReceived,
                outstandingBalanceAed = newOutstanding,
                paymentMethod = paymentMethod.name,
                notes = mergedNotes,
                updatedByAdminId = admin.userId,
                updatedByAdminName = admin.name,
                updatedAtMs = nowMs
            )
            manualDao.updateSale(updatedSale)

            val auditLog = AdminManualSaleAuditLogEntity(
                auditKey = "msale_audit_pay_${sale.saleKey}_${UUID.randomUUID().toString().take(8)}",
                saleId = sale.id,
                saleReference = sale.saleReference,
                actionType = "PAYMENT_RECORDED",
                adminId = admin.userId,
                adminName = admin.name,
                actorRole = admin.role.name,
                businessDate = todayIsoDate(nowMs),
                timestampMs = nowMs,
                previousValuesJson = """{"receivedAed":${sale.amountReceivedAed},"outstandingAed":${sale.outstandingBalanceAed},"paymentMethod":"${sale.paymentMethod}"}""",
                updatedValuesJson = """{"addedAed":${roundMoney(additionalAmountAed)},"receivedAed":$newReceived,"outstandingAed":$newOutstanding,"paymentMethod":"${paymentMethod.name}"}""",
                reason = cleanNote.ifBlank { "Pending customer balance collected" },
                overrideUsed = false
            )
            manualDao.insertAuditLogIgnore(auditLog)

            ManualSalesActionResult.Success(
                message = "Recorded AED ${formatMoney(additionalAmountAed)}. Remaining balance: AED ${formatMoney(newOutstanding)}.",
                recordId = sale.id,
                reference = sale.saleReference,
                sale = updatedSale,
                auditLog = auditLog
            )
        }
    }

    suspend fun performManualStockAdjustmentAtomic(
        actor: AuthSession?,
        adjustmentKey: String,
        businessDate: String,
        scope: String, // "VEHICLE" or "STORE"
        vehicleId: Long?,
        gasCategory: ManualGasCategory,
        productId: Long,
        fullDelta: Int,
        emptyDelta: Int,
        reason: String,
        allowNegativeStockOverride: Boolean = false
    ): ManualSalesActionResult {
        if (!isAdminAuthorized(actor)) {
            recordUnauthorizedAttempt(
                actor = actor,
                actionAttempted = "MANUAL_STOCK_ADJUSTMENT",
                businessDate = businessDate.ifBlank { todayIsoDate() },
                details = "Blocked non-Admin attempt to adjust $scope stock (product #$productId, F:$fullDelta, E:$emptyDelta)."
            )
            return ManualSalesActionResult.PermissionDenied(
                "Access Denied: Only Admin can perform manual stock adjustments."
            )
        }
        val admin = actor!!
        val cleanKey = adjustmentKey.trim()
        if (cleanKey.length < 6) {
            return ManualSalesActionResult.ValidationError("Invalid unique adjustment key.")
        }
        val cleanDate = businessDate.trim()
        if (!ISO_DATE_REGEX.matches(cleanDate)) {
            return ManualSalesActionResult.ValidationError("Date must be in YYYY-MM-DD format.")
        }
        val normalizedScope = scope.trim().uppercase(Locale.ROOT)
        if (normalizedScope != StockCalculator.SCOPE_STORE && normalizedScope != StockCalculator.SCOPE_VEHICLE) {
            return ManualSalesActionResult.ValidationError("Scope must be STORE or VEHICLE.")
        }
        if (fullDelta == 0 && emptyDelta == 0) {
            return ManualSalesActionResult.ValidationError("Enter a non-zero Full or Empty adjustment quantity.")
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < MIN_REASON_LENGTH) {
            return ManualSalesActionResult.ValidationError(
                "Mandatory audit reason required (minimum $MIN_REASON_LENGTH characters)."
            )
        }

        return db.withTransaction {
            val existing = manualDao.getStockAdjustmentByKey(cleanKey)
            if (existing != null) {
                return@withTransaction ManualSalesActionResult.DuplicateBlocked(
                    message = "Duplicate manual stock adjustment prevented (${existing.referenceNumber}).",
                    existingRecordId = existing.id
                )
            }

            val product = productDao.getProductById(productId)
                ?: return@withTransaction ManualSalesActionResult.ValidationError("Selected product not found.")
            if (!gasCategory.matchesProduct(product)) {
                return@withTransaction ManualSalesActionResult.ValidationError(
                    "Product ${product.name} does not belong to ${gasCategory.displayName}."
                )
            }

            val vehicle = if (normalizedScope == StockCalculator.SCOPE_VEHICLE) {
                val vid = vehicleId
                    ?: return@withTransaction ManualSalesActionResult.ValidationError("Select a vehicle for vehicle stock adjustment.")
                vehicleDao.getVehicleById(vid)
                    ?: return@withTransaction ManualSalesActionResult.ValidationError("Selected vehicle not found.")
            } else null

            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val transactions = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)

            val (prevFull, prevEmpty) = if (normalizedScope == StockCalculator.SCOPE_VEHICLE) {
                StockCalculator.currentVehicleBalance(vehicle!!.id, product.id, openings, transactions)
            } else {
                StockCalculator.currentStoreBalance(product.id, openings, transactions)
            }

            val newFull = prevFull + fullDelta
            val newEmpty = prevEmpty + emptyDelta
            if ((newFull < 0 || newEmpty < 0) && !allowNegativeStockOverride) {
                val targetName = vehicle?.name ?: "Main Store"
                return@withTransaction ManualSalesActionResult.InsufficientStock(
                    title = "Negative Stock Blocked",
                    message = "$targetName ${gasCategory.displayName} ${product.name} would drop below 0 (Full: $prevFull -> $newFull, Empty: $prevEmpty -> $newEmpty). Enable Admin Override with reason to proceed.",
                    productName = product.name,
                    availableQty = if (newFull < 0) prevFull else prevEmpty,
                    requestedQty = if (newFull < 0) -fullDelta else -emptyDelta
                )
            }

            val nowMs = System.currentTimeMillis()
            val refNum = buildReference("MADJ", cleanDate)
            val notePrefix = "[ADMIN MANUAL ADJUST $refNum | ${gasCategory.displayName}] $cleanReason"

            var fullTxId: Long? = null
            if (fullDelta != 0) {
                val txType = when {
                    normalizedScope == StockCalculator.SCOPE_VEHICLE && fullDelta > 0 -> TransactionType.VEHICLE_ADJUST_FULL_IN
                    normalizedScope == StockCalculator.SCOPE_VEHICLE && fullDelta < 0 -> TransactionType.VEHICLE_ADJUST_FULL_OUT
                    fullDelta > 0 -> TransactionType.STORE_ADJUST_FULL_IN
                    else -> TransactionType.STORE_ADJUST_FULL_OUT
                }
                fullTxId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = nowMs,
                        type = txType,
                        productId = product.id,
                        vehicleId = vehicle?.id,
                        vehicleName = vehicle?.name,
                        staffId = admin.userId,
                        staffName = admin.name,
                        quantity = kotlin.math.abs(fullDelta),
                        purchaseCompanyName = gasCategory.brandName,
                        notes = notePrefix,
                        remoteId = "madj_full_$cleanKey"
                    )
                )
            }

            var emptyTxId: Long? = null
            if (emptyDelta != 0) {
                val txType = when {
                    normalizedScope == StockCalculator.SCOPE_VEHICLE && emptyDelta > 0 -> TransactionType.VEHICLE_ADJUST_EMPTY_IN
                    normalizedScope == StockCalculator.SCOPE_VEHICLE && emptyDelta < 0 -> TransactionType.VEHICLE_ADJUST_EMPTY_OUT
                    emptyDelta > 0 -> TransactionType.STORE_ADJUST_EMPTY_IN
                    else -> TransactionType.STORE_ADJUST_EMPTY_OUT
                }
                emptyTxId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = nowMs,
                        type = txType,
                        productId = product.id,
                        vehicleId = vehicle?.id,
                        vehicleName = vehicle?.name,
                        staffId = admin.userId,
                        staffName = admin.name,
                        quantity = kotlin.math.abs(emptyDelta),
                        purchaseCompanyName = gasCategory.brandName,
                        notes = notePrefix,
                        remoteId = "madj_empty_$cleanKey"
                    )
                )
            }

            val entity = AdminManualStockAdjustmentEntity(
                adjustmentKey = cleanKey,
                referenceNumber = refNum,
                businessDate = cleanDate,
                timestampMs = nowMs,
                scope = normalizedScope,
                vehicleId = vehicle?.id,
                vehicleName = vehicle?.name ?: "Main Store",
                gasCategory = gasCategory.name,
                brandName = gasCategory.brandName,
                productId = product.id,
                productName = product.name,
                fullDelta = fullDelta,
                emptyDelta = emptyDelta,
                previousFull = prevFull,
                newFull = newFull,
                previousEmpty = prevEmpty,
                newEmpty = newEmpty,
                reason = cleanReason,
                adminOverrideUsed = allowNegativeStockOverride && (newFull < 0 || newEmpty < 0),
                adminId = admin.userId,
                adminName = admin.name,
                linkedFullTxId = fullTxId,
                linkedEmptyTxId = emptyTxId
            )
            val adjId = manualDao.insertStockAdjustment(entity)
            val persisted = entity.copy(id = adjId)

            val auditLog = AdminManualSaleAuditLogEntity(
                auditKey = "madj_audit_${cleanKey}_${UUID.randomUUID().toString().take(8)}",
                saleId = null,
                saleReference = refNum,
                actionType = "MANUAL_STOCK_ADJUSTMENT",
                adminId = admin.userId,
                adminName = admin.name,
                actorRole = admin.role.name,
                businessDate = cleanDate,
                timestampMs = nowMs,
                previousValuesJson = """{"scope":"$normalizedScope","location":"${esc(persisted.vehicleName)}","category":"${gasCategory.name}","product":"${esc(product.name)}","full":$prevFull,"empty":$prevEmpty}""",
                updatedValuesJson = """{"fullDelta":$fullDelta,"emptyDelta":$emptyDelta,"full":$newFull,"empty":$newEmpty}""",
                reason = cleanReason,
                overrideUsed = persisted.adminOverrideUsed
            )
            manualDao.insertAuditLogIgnore(auditLog)
            biDao.appendCentralAuditLog(
                CentralSmartAuditLogEntity(
                    auditKey = "central_${auditLog.auditKey}",
                    userId = admin.userId,
                    userName = admin.name,
                    userRole = admin.role.name,
                    actionPerformed = "ADMIN_MANUAL_STOCK_ADJUSTMENT",
                    productName = product.name,
                    gasCategory = gasCategory.displayName,
                    vehicleName = persisted.vehicleName,
                    businessDate = cleanDate,
                    timestampMs = nowMs,
                    previousValue = "Full:$prevFull, Empty:$prevEmpty",
                    newValue = "Full:$newFull, Empty:$newEmpty ($cleanReason)",
                    transactionRef = refNum,
                    verificationStatus = if (persisted.adminOverrideUsed) "ADMIN_OVERRIDE" else "RECORDED"
                )
            )

            ManualSalesActionResult.Success(
                message = "Stock adjusted ($refNum): ${persisted.vehicleName} ${product.name} Full $prevFull→$newFull, Empty $prevEmpty→$newEmpty.",
                recordId = adjId,
                reference = refNum,
                adjustment = persisted,
                auditLog = auditLog
            )
        }
    }

    suspend fun setOperatingModeAtomic(
        actor: AuthSession?,
        newMode: AppOperatingMode,
        reason: String = ""
    ): ManualSalesActionResult {
        if (!isAdminAuthorized(actor)) {
            recordUnauthorizedAttempt(
                actor = actor,
                actionAttempted = "CHANGE_OPERATING_MODE",
                businessDate = todayIsoDate(),
                details = "Blocked non-Admin attempt to change Operating Mode to ${newMode.name}."
            )
            return ManualSalesActionResult.PermissionDenied(
                "Access Denied: Only Admin can switch the Operating Mode."
            )
        }
        val admin = actor!!
        val nowMs = System.currentTimeMillis()
        val today = todayIsoDate(nowMs)
        val cleanReason = reason.trim().ifBlank { "Admin switched Operating Mode to ${newMode.title}" }

        return db.withTransaction {
            val previous = manualDao.getOperatingModeOnce()?.parsedMode
                ?: AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS
            manualDao.upsertOperatingMode(
                AppOperatingModeConfigEntity(
                    id = 1,
                    operatingMode = newMode.name,
                    updatedByAdminId = admin.userId,
                    updatedByAdminName = admin.name,
                    updatedAtMs = nowMs,
                    reason = cleanReason
                )
            )

            val auditLog = AdminManualSaleAuditLogEntity(
                auditKey = "opmode_${newMode.name}_${UUID.randomUUID().toString().take(10)}",
                saleId = null,
                saleReference = newMode.name,
                actionType = "OPERATING_MODE_CHANGED",
                adminId = admin.userId,
                adminName = admin.name,
                actorRole = admin.role.name,
                businessDate = today,
                timestampMs = nowMs,
                previousValuesJson = """{"operatingMode":"${previous.name}"}""",
                updatedValuesJson = """{"operatingMode":"${newMode.name}"}""",
                reason = cleanReason,
                overrideUsed = false
            )
            manualDao.insertAuditLogIgnore(auditLog)
            biDao.appendCentralAuditLog(
                CentralSmartAuditLogEntity(
                    auditKey = "central_${auditLog.auditKey}",
                    userId = admin.userId,
                    userName = admin.name,
                    userRole = admin.role.name,
                    actionPerformed = "OPERATING_MODE_CHANGED",
                    businessDate = today,
                    timestampMs = nowMs,
                    previousValue = previous.title,
                    newValue = newMode.title,
                    transactionRef = newMode.name,
                    verificationStatus = "RECORDED"
                )
            )

            ManualSalesActionResult.Success(
                message = "Operating Mode set to ${newMode.title}. All manual sales & QR records preserved.",
                reference = newMode.name,
                auditLog = auditLog
            )
        }
    }

    private suspend fun reverseSaleStockTransactions(
        sale: AdminManualSaleEntity,
        items: List<AdminManualSaleItemEntity>,
        admin: AuthSession,
        reversalTag: String,
        reason: String,
        nowMs: Long
    ) {
        val revToken = UUID.randomUUID().toString().take(8)
        items.forEachIndexed { idx, item ->
            val note = "[MANUAL SALE $reversalTag REVERSAL ${sale.saleReference} | ${item.parsedGasCategory.displayName}] $reason"
            if (item.fullDeliveredQty > 0) {
                txDao.insert(
                    StockTransactionEntity(
                        businessDate = sale.businessDate,
                        timestamp = nowMs,
                        type = TransactionType.VEHICLE_ADJUST_FULL_IN,
                        productId = item.productId,
                        vehicleId = sale.vehicleId,
                        vehicleName = sale.vehicleName,
                        staffId = admin.userId,
                        staffName = admin.name,
                        quantity = item.fullDeliveredQty,
                        purchaseCompanyName = item.brandName,
                        customerName = sale.customerName,
                        notes = note,
                        remoteId = "msale_rev_${reversalTag.lowercase(Locale.ROOT)}_full_${sale.saleKey}_${revToken}_$idx",
                        customerId = sale.customerId,
                        customerCode = sale.customerCode
                    )
                )
            }
            if (item.emptyCollectedQty > 0) {
                txDao.insert(
                    StockTransactionEntity(
                        businessDate = sale.businessDate,
                        timestamp = nowMs,
                        type = TransactionType.VEHICLE_ADJUST_EMPTY_OUT,
                        productId = item.productId,
                        vehicleId = sale.vehicleId,
                        vehicleName = sale.vehicleName,
                        staffId = admin.userId,
                        staffName = admin.name,
                        quantity = item.emptyCollectedQty,
                        purchaseCompanyName = item.brandName,
                        customerName = sale.customerName,
                        notes = note,
                        remoteId = "msale_rev_${reversalTag.lowercase(Locale.ROOT)}_empty_${sale.saleKey}_${revToken}_$idx",
                        customerId = sale.customerId,
                        customerCode = sale.customerCode
                    )
                )
            }
        }
    }

    private suspend fun recordUnauthorizedAttempt(
        actor: AuthSession?,
        actionAttempted: String,
        businessDate: String,
        details: String
    ) {
        val nowMs = System.currentTimeMillis()
        val token = UUID.randomUUID().toString().take(10)
        val actorId = actor?.userId ?: 0L
        val actorName = actor?.name ?: "Unknown"
        val actorRole = actor?.role?.name ?: "UNAUTHENTICATED"

        manualDao.insertAuditLogIgnore(
            AdminManualSaleAuditLogEntity(
                auditKey = "msale_blocked_${actionAttempted}_$token",
                saleId = null,
                saleReference = actionAttempted,
                actionType = "UNAUTHORIZED_ACCESS_BLOCKED",
                adminId = actorId,
                adminName = actorName,
                actorRole = actorRole,
                businessDate = businessDate,
                timestampMs = nowMs,
                previousValuesJson = """{"attemptedAction":"$actionAttempted","role":"$actorRole"}""",
                updatedValuesJson = """{"outcome":"BLOCKED"}""",
                reason = details,
                overrideUsed = false
            )
        )
        biDao.insertAnomalyAlertIgnore(
            SmartAnomalyAlertEntity(
                alertKey = "anomaly_manual_blocked_${actionAttempted}_$token",
                alertType = SmartAnomalyType.UNAUTHORIZED_MANUAL_ADJUSTMENT,
                severity = "HIGH",
                businessDate = businessDate,
                timestampMs = nowMs,
                staffId = actorId,
                staffName = actorName,
                vehicleId = actor?.assignedVehicleId,
                vehicleName = actor?.assignedVehicleName.orEmpty(),
                details = "[$actorRole] $details"
            )
        )
    }

    private data class ResolvedLine(
        val line: ManualSaleLineInput,
        val product: com.example.data.local.ProductEntity
    )

    private suspend fun validateAndResolveLines(lines: List<ManualSaleLineInput>): List<ResolvedLine>? {
        val resolved = mutableListOf<ResolvedLine>()
        for (line in lines) {
            if (line.fullDeliveredQty < 0 || line.emptyCollectedQty < 0) return null
            if (line.fullDeliveredQty == 0 && line.emptyCollectedQty == 0) return null
            if (line.unitSellingPriceAed < 0.0 || line.unitSellingPriceAed.isNaN()) return null
            val product = productDao.getProductById(line.productId) ?: return null
            if (!line.gasCategory.matchesProduct(product)) return null
            resolved.add(ResolvedLine(line = line, product = product))
        }
        return resolved
    }

    private fun checkVehicleFullStock(
        vehicleId: Long,
        vehicleName: String,
        lines: List<ResolvedLine>,
        openings: List<com.example.data.local.OpeningStockEntity>,
        transactions: List<StockTransactionEntity>,
        allowOverride: Boolean,
        overrideReason: String
    ): ManualSalesActionResult? {
        val fullRequestedByProduct = lines.groupBy { it.product.id }
            .mapValues { (_, items) ->
                items.first().product to items.sumOf { it.line.fullDeliveredQty }
            }

        for ((productId, pair) in fullRequestedByProduct) {
            val (product, requestedFull) = pair
            if (requestedFull <= 0) continue
            val (availableFull, _) = StockCalculator.currentVehicleBalance(
                vehicleId = vehicleId,
                productId = productId,
                openings = openings,
                transactions = transactions
            )
            if (availableFull < requestedFull) {
                if (!allowOverride) {
                    return ManualSalesActionResult.InsufficientStock(
                        title = "Insufficient Vehicle Stock",
                        message = "$vehicleName has only $availableFull full ${product.name} cylinders, but $requestedFull requested. Enable Admin Override with reason to allow negative stock.",
                        productName = product.name,
                        availableQty = availableFull,
                        requestedQty = requestedFull
                    )
                } else if (overrideReason.length < MIN_REASON_LENGTH) {
                    return ManualSalesActionResult.ValidationError(
                        "Admin negative-stock override requires a written reason (min $MIN_REASON_LENGTH chars)."
                    )
                }
            }
        }
        return null
    }

    private fun buildVehicleStockSummaryJson(
        vehicleId: Long,
        lines: List<ResolvedLine>,
        openings: List<com.example.data.local.OpeningStockEntity>,
        transactions: List<StockTransactionEntity>
    ): String {
        val distinctProducts = lines.map { it.product }.distinctBy { it.id }
        val entries = distinctProducts.joinToString(",") { product ->
            val (f, e) = StockCalculator.currentVehicleBalance(vehicleId, product.id, openings, transactions)
            """{"product":"${esc(product.name)}","full":$f,"empty":$e}"""
        }
        return "[$entries]"
    }

    private fun buildReference(prefix: String, businessDate: String): String {
        val compactDate = businessDate.replace("-", "")
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        return "$prefix-$compactDate-$suffix"
    }

    private fun esc(raw: String): String =
        raw.replace("\\", "\\\\").replace("\"", "'").replace("\n", " ")

    private fun formatMoney(amount: Double): String =
        String.format(Locale.US, "%.2f", amount)

    private class AtomicRollbackSignal(val result: ManualSalesActionResult) : RuntimeException()

    suspend fun correctManualSaleSafe(
        actor: AuthSession?,
        originalSaleId: Long,
        updatedInput: ManualSaleDraftInput,
        correctionReason: String
    ): ManualSalesActionResult = try {
        correctManualSaleAtomic(actor, originalSaleId, updatedInput, correctionReason)
    } catch (signal: AtomicRollbackSignal) {
        signal.result
    }
}
