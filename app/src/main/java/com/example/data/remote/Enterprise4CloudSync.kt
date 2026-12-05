package com.example.data.remote

import com.example.data.local.AccountingJournalEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerOrderEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.EnterpriseAuditLogEntity
import com.example.data.local.EnterpriseExpenseEntity
import com.example.data.local.EnterpriseInvoiceEntity
import com.example.data.local.EnterprisePaymentEntity
import com.example.data.local.SupervisorPermissionConfigEntity
import com.example.data.local.VatConfigEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Cloud synchronization bridge for C&A GAS Enterprise Upgrade 4.0.
 * Uses the existing named Firestore database instance (`R.string.firestore_database_id`)
 * and existing company workspace path (`/workspaces/{workspaceId}/...`).
 */
class Enterprise4CloudSync(
    private val db: FirebaseFirestore,
    private val localDb: ConcordDatabase,
    private val cloudSyncRepository: CloudSyncRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun currentWorkspaceId(): String? {
        val state = cloudSyncRepository.connectionState.value
        return (state as? WorkspaceConnectionState.Connected)?.workspaceId?.takeIf { it.isNotBlank() }
    }

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "doc_${System.currentTimeMillis()}" }

    suspend fun pushCustomer(customer: CustomerProfileEntity): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(customer.customerCode)
        val path = "workspaces/$workspaceId/enterprise_customers/$docId"
        return try {
            val payload = mapOf(
                "customerCode" to docId,
                "ownerUid" to uid,
                "name" to customer.name.take(120),
                "mobileNumber" to customer.mobileNumber.take(32),
                "category" to customer.category,
                "status" to customer.status,
                "deliveryArea" to customer.deliveryArea.take(100),
                "creditLimitAed" to customer.creditLimitAed,
                "outstandingBalanceAed" to customer.outstandingBalanceAed,
                "referralCode" to customer.referralCode.take(32),
                "cashbackBalanceAed" to customer.cashbackBalanceAed,
                "loyaltyPoints" to customer.loyaltyPoints,
                "updatedAtMs" to customer.updatedAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushOrder(order: CustomerOrderEntity): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(order.orderNumber)
        val path = "workspaces/$workspaceId/enterprise_orders/$docId"
        return try {
            val payload = mapOf(
                "orderNumber" to docId,
                "ownerUid" to uid,
                "businessDate" to order.businessDate,
                "customerName" to order.customerName.take(120),
                "status" to order.status,
                "isUrgent" to order.isUrgent,
                "itemsSummary" to order.itemsSummary.take(240),
                "totalCylinders" to order.totalCylinders,
                "subtotalAed" to order.subtotalAed,
                "vatAmountAed" to order.vatAmountAed,
                "grandTotalAed" to order.grandTotalAed,
                "assignedStaffName" to order.assignedStaffName.take(100),
                "updatedAtMs" to order.updatedAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushInvoice(invoice: EnterpriseInvoiceEntity): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(invoice.invoiceNumber)
        val path = "workspaces/$workspaceId/enterprise_invoices/$docId"
        return try {
            val payload = mapOf(
                "invoiceNumber" to docId,
                "ownerUid" to uid,
                "invoiceDate" to invoice.invoiceDate,
                "customerName" to invoice.customerName.take(120),
                "invoiceType" to invoice.invoiceType,
                "taxMode" to invoice.taxMode,
                "taxableAmountAed" to invoice.taxableAmountAed,
                "vatRatePercent" to invoice.vatRatePercent,
                "vatAmountAed" to invoice.vatAmountAed,
                "grandTotalAed" to invoice.grandTotalAed,
                "paidAmountAed" to invoice.paidAmountAed,
                "balanceDueAed" to invoice.balanceDueAed,
                "paymentStatus" to invoice.paymentStatus,
                "updatedAtMs" to invoice.updatedAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushPayment(payment: EnterprisePaymentEntity): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(payment.paymentRef)
        val path = "workspaces/$workspaceId/enterprise_payments/$docId"
        return try {
            val payload = mapOf(
                "paymentRef" to docId,
                "ownerUid" to uid,
                "businessDate" to payment.businessDate,
                "invoiceNumber" to payment.invoiceNumber.take(64),
                "customerName" to payment.customerName.take(120),
                "amountAed" to payment.amountAed,
                "method" to payment.method,
                "isRefund" to payment.isRefund,
                "recordedBy" to payment.recordedBy.take(100),
                "recordedAtMs" to payment.recordedAtMs,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushExpense(expense: EnterpriseExpenseEntity): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(expense.expenseKey)
        val path = "workspaces/$workspaceId/enterprise_expenses/$docId"
        return try {
            val payload = mapOf(
                "expenseKey" to docId,
                "ownerUid" to uid,
                "businessDate" to expense.businessDate,
                "category" to expense.category,
                "description" to expense.description.take(240),
                "netAmountAed" to expense.netAmountAed,
                "vatAmountAed" to expense.vatAmountAed,
                "totalAmountAed" to expense.totalAmountAed,
                "paymentMethod" to expense.paymentMethod,
                "approvalStatus" to expense.approvalStatus,
                "enteredBy" to expense.enteredBy.take(100),
                "recordedAtMs" to expense.recordedAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushJournal(journal: AccountingJournalEntity): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(journal.journalNumber)
        val path = "workspaces/$workspaceId/accounting_journals/$docId"
        return try {
            val payload = mapOf(
                "journalNumber" to docId,
                "ownerUid" to uid,
                "businessDate" to journal.businessDate,
                "description" to journal.description.take(240),
                "sourceType" to journal.sourceType,
                "sourceRef" to journal.sourceRef.take(64),
                "totalDebitAed" to journal.totalDebitAed,
                "totalCreditAed" to journal.totalCreditAed,
                "createdBy" to journal.createdBy.take(100),
                "createdAtMs" to journal.createdAtMs,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushVatConfig(config: VatConfigEntity): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val path = "workspaces/$workspaceId/enterprise_vat_config/default_vat"
        return try {
            val payload = mapOf(
                "configId" to "default_vat",
                "companyName" to config.companyName.take(120),
                "companyTrn" to config.companyTrn.take(40),
                "defaultVatRatePercent" to config.defaultVatRatePercent,
                "deliveryChargeTaxable" to config.deliveryChargeTaxable,
                "defaultTaxMode" to config.defaultTaxMode,
                "invoicePrefix" to config.invoicePrefix.take(20),
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushAuditLog(entry: EnterpriseAuditLogEntity): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(entry.auditKey)
        val path = "workspaces/$workspaceId/enterprise_audit_logs/$docId"
        return try {
            val payload = mapOf(
                "auditKey" to docId,
                "actorUid" to uid,
                "actorName" to entry.actorName.take(100),
                "actorRole" to entry.actorRole,
                "actionType" to entry.actionType.take(64),
                "recordType" to entry.recordType.take(64),
                "recordId" to entry.recordId.take(64),
                "previousValue" to entry.previousValue.take(400),
                "newValue" to entry.newValue.take(400),
                "reason" to entry.reason.take(240),
                "timestampMs" to entry.timestampMs,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushSupervisorPermissions(config: SupervisorPermissionConfigEntity): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = "sup_${config.supervisorUserId}"
        val path = "workspaces/$workspaceId/supervisor_permissions/$docId"
        return try {
            val payload = mapOf(
                "supervisorUserId" to config.supervisorUserId,
                "supervisorName" to config.supervisorDisplayName.ifBlank { config.supervisorUsername.ifBlank { "Supervisor ${config.supervisorUserId}" } }.take(100),
                "permissionsCsv" to config.grantedPermissionsCsv.take(1000),
                "updatedBy" to config.updatedByAdminName.ifBlank { "Admin" }.take(100),
                "updatedByUid" to uid,
                "updatedAtMs" to config.updatedAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
