package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VatConfigEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.AuthSession
import com.example.data.model.OperationResult
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.Enterprise4Coordinator
import com.example.data.repository.EnterpriseReportPreset
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OrderItemDraft
import com.example.data.repository.UaeVatCalculator
import com.example.data.repository.UaeVatLineInput
import com.example.data.repository.UaeVatMode
import com.example.export.EnterpriseInvoicePdfExporter
import com.example.export.ReportExporter
import com.example.ui.screens.EnterpriseCommandHubScreen
import com.example.ui.theme.ConcordGasTheme
import com.example.ui.viewmodel.Enterprise4Controller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Enterprise4MasterQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var coordinator: Enterprise4Coordinator

    private lateinit var adminSession: AuthSession
    private lateinit var ownerSession: AuthSession
    private lateinit var staffSession: AuthSession
    private lateinit var otherStaffSession: AuthSession
    private lateinit var sampleVehicle: VehicleEntity

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
        coordinator = repository.enterprise4Coordinator
        coordinator.ensureDefaultsSeeded()

        val users = db.userDao().observeAllUsers().first()
        val adminUser = users.first { it.role == UserRole.ADMIN }
        val ownerUser = users.firstOrNull { it.role == UserRole.OWNER_VIEW } ?: UserAccountEntity(
            id = 999L,
            username = "owner_view",
            displayName = "Concord Owner",
            role = UserRole.OWNER_VIEW,
            pin = "0000"
        )
        val staffList = users.filter { it.role == UserRole.STAFF }
        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        sampleVehicle = vehicles.first()

        adminSession = AuthSession(adminUser, null)
        ownerSession = AuthSession(ownerUser, null)
        staffSession = AuthSession(staffList[0], vehicles.firstOrNull { it.staffUserId == staffList[0].id } ?: sampleVehicle)
        otherStaffSession = AuthSession(staffList[1], vehicles.firstOrNull { it.staffUserId == staffList[1].id } ?: sampleVehicle)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun test01_existingUsersPinsAndDefaultsPreserved() = runTest {
        // Verify existing PBKDF2 PIN logins still work after v19 migration
        val adminLogin = repository.authenticate(adminSession.userId, "1725", UserRole.ADMIN)
        assertNotNull("Existing Admin PIN 1725 must remain valid", adminLogin)
        assertEquals(UserRole.ADMIN, adminLogin!!.user.role)

        val staffLogin = repository.authenticate(staffSession.userId, "1001", UserRole.STAFF)
        assertNotNull("Existing Staff PIN 1001 must remain valid", staffLogin)
        assertEquals(UserRole.STAFF, staffLogin!!.user.role)

        // Verify Enterprise 4.0 seeded defaults (UAE VAT 5%, 11 CoA accounts, 6-language templates)
        val vat = db.enterprise4Dao().getVatConfigOnce()
        assertNotNull(vat)
        assertEquals(5.0, vat!!.defaultVatRatePercent, 0.001)
        assertTrue(vat.companyAddress.contains("Umm Al Quwain"))
        assertEquals("CA-INV", vat.invoicePrefix)

        val accounts = db.enterprise4Dao().getAccountingAccountsOnce()
        assertTrue("Expected at least 11 seeded Chart of Accounts rows", accounts.size >= 11)

        val templates = db.enterprise4Dao().observeNotificationTemplates().first()
        assertTrue("Expected seeded notification templates", templates.size >= 4)
        assertTrue(templates.all { it.templateAr.isNotBlank() && it.templateMl.isNotBlank() && it.templateTa.isNotBlank() && it.templatePs.isNotBlank() && it.templateHi.isNotBlank() })
    }

    @Test
    fun test02_customer360DuplicateGuardSeparateBrandBalancesAndRbac() = runTest {
        // Staff cannot set credit limit > 0
        val staffCreditAttempt = coordinator.createCustomer(
            session = staffSession,
            name = "Al Noor Restaurant",
            mobileNumber = "+971501234567",
            creditLimitAed = 1500.0
        )
        assertTrue(staffCreditAttempt is OperationResult.ValidationError)

        // Owner View is strictly read-only
        val ownerAttempt = coordinator.createCustomer(
            session = ownerSession,
            name = "Al Noor Restaurant",
            mobileNumber = "+971501234567"
        )
        assertTrue(ownerAttempt is OperationResult.ValidationError)

        // Admin creates customer with credit limit
        val created = coordinator.createCustomer(
            session = adminSession,
            name = "Al Noor Restaurant",
            mobileNumber = "+971 50 123 4567",
            whatsappNumber = "+971501234567",
            address = "King Faisal St, Umm Al Quwain",
            latitude = 25.5647,
            longitude = 55.5552,
            category = "COMMERCIAL",
            deliveryArea = "UAQ Old Town",
            customerTrn = "100234567800003",
            creditLimitAed = 2000.0
        )
        assertTrue("Expected customer creation success: $created", created is OperationResult.Success)
        val customerId = (created as OperationResult.Success).createdId!!

        // Duplicate mobile blocked regardless of formatting
        val dupMobile = coordinator.createCustomer(
            session = adminSession,
            name = "Another Name",
            mobileNumber = "971-50-123-4567"
        )
        assertTrue(dupMobile is OperationResult.ValidationError)

        // Duplicate name blocked
        val dupName = coordinator.createCustomer(
            session = adminSession,
            name = "al noor restaurant",
            mobileNumber = "+971559999999"
        )
        assertTrue(dupName is OperationResult.ValidationError)

        // Seed separate Arab Gas and Emirates Gas empty balances — MUST NEVER MERGE
        val sampleProd = db.productDao().getAllProductsOnce().first()
        db.qrSmartDao().insertCustomerEmptyPending(
            CustomerEmptyPendingRecordEntity(
                recordKey = "TEST_ARAB_1",
                exchangeBatchCode = "EX_ARAB_1",
                customerName = "Al Noor Restaurant",
                customerPhone = "+971501234567",
                productId = sampleProd.id,
                productName = "Arab Gas 22KG",
                categoryName = "ARAB GAS",
                brandCompany = "Arab Gas",
                cylinderSize = "22KG",
                fullDeliveredQty = 5,
                emptyReceivedQty = 1,
                emptyPendingQty = 4,
                vehicleId = sampleVehicle.id,
                vehicleName = sampleVehicle.name,
                staffId = staffSession.userId,
                staffName = staffSession.name,
                businessDate = "2026-12-04",
                status = "OPEN"
            )
        )
        db.qrSmartDao().insertCustomerEmptyPending(
            CustomerEmptyPendingRecordEntity(
                recordKey = "TEST_EMIRATES_1",
                exchangeBatchCode = "EX_EMIRATES_1",
                customerName = "Al Noor Restaurant",
                customerPhone = "+971501234567",
                productId = sampleProd.id,
                productName = "Emirates Gas 22KG",
                categoryName = "EMIRATES GAS",
                brandCompany = "Emirates Gas",
                cylinderSize = "22KG",
                fullDeliveredQty = 3,
                emptyReceivedQty = 1,
                emptyPendingQty = 2,
                vehicleId = sampleVehicle.id,
                vehicleName = sampleVehicle.name,
                staffId = staffSession.userId,
                staffName = staffSession.name,
                businessDate = "2026-12-04",
                status = "PARTIAL"
            )
        )

        // Record complaint
        val fbRes = coordinator.recordCustomerFeedback(
            session = staffSession,
            customerId = customerId,
            entryType = "COMPLAINT",
            rating = 2,
            message = "Valve cap loose on delivery"
        )
        assertTrue(fbRes is OperationResult.Success)

        val profile = coordinator.getCustomer360Profile(customerId)
        assertNotNull(profile)
        assertEquals("Arab Gas balance must stay strictly separate (4)", 4, profile!!.arabGasPendingEmpty)
        assertEquals("Emirates Gas balance must stay strictly separate (2)", 2, profile.emiratesGasPendingEmpty)
        assertEquals(1, profile.feedbackList.size)
        assertEquals(1, profile.complaintsCount)
    }

    @Test
    fun test03_uaeVat5CalculatorExactBigDecimalMath() {
        // 1. Standard 5% Exclusive + discount before VAT + taxable delivery
        val excl = UaeVatCalculator.calculate(
            subtotalAed = 200.0,
            discountAed = 20.0,
            deliveryChargeAed = 10.0,
            vatRatePercent = 5.0,
            mode = UaeVatMode.EXCLUSIVE,
            deliveryChargeTaxable = true
        )
        assertEquals(BigDecimal("190.00"), excl.taxableAmountAed)
        assertEquals(BigDecimal("9.50"), excl.vatAmountAed)
        assertEquals(BigDecimal("199.50"), excl.grandTotalAed)

        // 2. Inclusive 5% reverse extraction: Gross AED 105.00 -> Net 100.00, VAT 5.00
        val incl = UaeVatCalculator.calculate(
            subtotalAed = 105.0,
            discountAed = 0.0,
            deliveryChargeAed = 0.0,
            vatRatePercent = 5.0,
            mode = UaeVatMode.INCLUSIVE,
            deliveryChargeTaxable = true
        )
        assertEquals(BigDecimal("100.00"), incl.taxableAmountAed)
        assertEquals(BigDecimal("5.00"), incl.vatAmountAed)
        assertEquals(BigDecimal("105.00"), incl.grandTotalAed)

        // 3. Zero-rated & Exempt
        val zero = UaeVatCalculator.calculateFromLines(
            lines = listOf(UaeVatLineInput("Export LPG 44KG", 2, 150.0)),
            mode = UaeVatMode.ZERO_RATED
        )
        assertEquals(BigDecimal("0.00"), zero.vatAmountAed)
        assertEquals(BigDecimal("300.00"), zero.grandTotalAed)

        val exempt = UaeVatCalculator.calculateFromLines(
            lines = listOf(UaeVatLineInput("Exempt Service", 1, 100.0)),
            mode = UaeVatMode.EXEMPT
        )
        assertEquals(BigDecimal("0.00"), exempt.vatAmountAed)
        assertEquals(BigDecimal("100.00"), exempt.grandTotalAed)

        // 4. Non-taxable delivery charge
        val nonTaxDel = UaeVatCalculator.calculate(
            subtotalAed = 100.0,
            discountAed = 0.0,
            deliveryChargeAed = 25.0,
            vatRatePercent = 5.0,
            mode = UaeVatMode.EXCLUSIVE,
            deliveryChargeTaxable = false
        )
        assertEquals(BigDecimal("100.00"), nonTaxDel.taxableAmountAed)
        assertEquals(BigDecimal("5.00"), nonTaxDel.vatAmountAed)
        assertEquals(BigDecimal("130.00"), nonTaxDel.grandTotalAed)
    }

    @Test
    fun test04_ordersZeroStockDeductionOversellGuardDispatchAndLoyaltyAntiAbuse() = runTest {
        val product = db.productDao().getAllProductsOnce().first()
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = StockCalculator.SCOPE_STORE,
                vehicleId = 0L,
                productId = product.id,
                openingFull = 10,
                openingEmpty = 2
            )
        )
        val txsBefore = db.transactionDao().getAllTransactionsOnce().size

        // Referrer + Referred customer
        val refCustRes = coordinator.createCustomer(adminSession, "Referrer Khalid", "+971501112223") as OperationResult.Success
        val referrer = db.enterprise4Dao().getCustomerById(refCustRes.createdId!!)!!
        val buyerRes = coordinator.createCustomer(
            session = adminSession,
            name = "Buyer Rashid",
            mobileNumber = "+971504445556",
            referralCodeUsed = referrer.referralCode
        ) as OperationResult.Success
        val buyerId = buyerRes.createdId!!

        // Oversell guard blocks ordering 15 when only 10 exist
        val oversell = coordinator.createOrder(
            session = adminSession,
            customerId = buyerId,
            items = listOf(OrderItemDraft(product.id, product.name, "LPG", 15, 95.0))
        )
        assertTrue("Oversell above available stock must be rejected", oversell is OperationResult.ValidationError)

        // Staff cannot apply unauthorized discount
        val staffDiscount = coordinator.createOrder(
            session = staffSession,
            customerId = buyerId,
            items = listOf(OrderItemDraft(product.id, product.name, "LPG", 2, 95.0)),
            discountAed = 15.0
        )
        assertTrue(staffDiscount is OperationResult.ValidationError)

        // Valid order creation — MUST NOT deduct stock!
        val orderRes = coordinator.createOrder(
            session = adminSession,
            customerId = buyerId,
            items = listOf(OrderItemDraft(product.id, product.name, "LPG", 3, 100.0)),
            deliveryChargeAed = 10.0,
            isUrgent = true
        )
        assertTrue(orderRes is OperationResult.Success)
        val orderId = (orderRes as OperationResult.Success).createdId!!

        val txsAfterOrder = db.transactionDao().getAllTransactionsOnce().size
        assertEquals("Order creation MUST NEVER deduct inventory stock", txsBefore, txsAfterOrder)

        // Confirm order + duplicate confirmation guard
        val confirm1 = coordinator.updateOrderStatusAndDispatch(adminSession, orderId, "CONFIRMED")
        assertTrue(confirm1 is OperationResult.Success)
        val confirm2 = coordinator.updateOrderStatusAndDispatch(adminSession, orderId, "CONFIRMED")
        assertTrue("Duplicate confirmation must be blocked", confirm2 is OperationResult.ValidationError)

        // Assign order -> automatically creates Smart Fleet 3.0 dispatch
        val assignRes = coordinator.updateOrderStatusAndDispatch(
            session = adminSession,
            orderId = orderId,
            newStatus = "ASSIGNED",
            assignedStaffId = staffSession.userId,
            assignedStaffName = staffSession.name,
            vehicleId = sampleVehicle.id,
            vehicleName = sampleVehicle.name,
            notifyLanguageCode = "ar"
        )
        assertTrue(assignRes is OperationResult.Success)
        val assignedOrder = db.enterprise4Dao().getOrderById(orderId)!!
        assertTrue("Smart Fleet dispatch key must be linked", assignedOrder.linkedDispatchKey.isNotBlank())

        // Other staff cannot modify an order assigned to staffSession
        val otherStaffAttempt = coordinator.updateOrderStatusAndDispatch(otherStaffSession, orderId, "DELIVERED")
        assertTrue(otherStaffAttempt is OperationResult.ValidationError)

        // Assigned staff delivers -> loyalty + referral rewards credited ONCE
        val deliverRes = coordinator.updateOrderStatusAndDispatch(staffSession, orderId, "DELIVERED")
        assertTrue(deliverRes is OperationResult.Success)
        val ledgerAfterDeliver = db.enterprise4Dao().observeLoyaltyLedger().first()
        assertTrue("Buyer loyalty points must be credited", ledgerAfterDeliver.any { it.customerId == buyerId && it.rewardType == "ORDER_POINTS" })
        assertTrue("Buyer welcome cashback must be credited", ledgerAfterDeliver.any { it.customerId == buyerId && it.rewardType == "WELCOME_BONUS" })
        assertTrue("Referrer bonus must be credited", ledgerAfterDeliver.any { it.customerId == referrer.id && it.rewardType == "REFERRAL_BONUS" })
        val countBeforeRepeatDeliver = ledgerAfterDeliver.size

        // Anti-abuse: re-marking DELIVERED cannot duplicate loyalty or referral rewards
        coordinator.updateOrderStatusAndDispatch(adminSession, orderId, "DELIVERED")
        assertEquals(countBeforeRepeatDeliver, db.enterprise4Dao().observeLoyaltyLedger().first().size)

        // Repeat order & Cancel with mandatory reason
        val repeatRes = coordinator.repeatOrder(adminSession, orderId) as OperationResult.Success
        val repeatId = repeatRes.createdId!!
        val cancelNoReason = coordinator.updateOrderStatusAndDispatch(adminSession, repeatId, "CANCELLED", reason = "")
        assertTrue(cancelNoReason is OperationResult.ValidationError)
        val cancelOk = coordinator.updateOrderStatusAndDispatch(adminSession, repeatId, "CANCELLED", reason = "Customer rescheduled")
        assertTrue(cancelOk is OperationResult.Success)
        assertEquals("CANCELLED", db.enterprise4Dao().getOrderById(repeatId)!!.status)
    }

    @Test
    fun test05_billingPaymentsCardBlockedAccountingDoubleEntryAndStatements() = runTest {
        val custRes = coordinator.createCustomer(
            session = adminSession,
            name = "UAQ Marine Services",
            mobileNumber = "+971507778889",
            category = "INDUSTRIAL",
            creditLimitAed = 5000.0
        ) as OperationResult.Success
        val customerId = custRes.createdId!!

        // 1. Create Credit Tax Invoice: 2 × AED 200 = 400 + 5% VAT (20) = AED 420.00
        val invRes = coordinator.createInvoice(
            session = adminSession,
            customerId = customerId,
            items = listOf(OrderItemDraft(1L, "Industrial Gas 44KG", "INDUSTRIAL", 2, 200.0)),
            invoiceType = "CREDIT",
            dedupeKeyOverride = "INV_DEDUPE_TEST_1"
        )
        assertTrue(invRes is OperationResult.Success)
        val invoiceId = (invRes as OperationResult.Success).createdId!!

        // Duplicate invoice dedupe guard
        val dupInv = coordinator.createInvoice(
            session = adminSession,
            customerId = customerId,
            items = listOf(OrderItemDraft(1L, "Industrial Gas 44KG", "INDUSTRIAL", 2, 200.0)),
            invoiceType = "CREDIT",
            dedupeKeyOverride = "INV_DEDUPE_TEST_1"
        )
        assertTrue(dupInv is OperationResult.ValidationError)

        // 2. CARD PAYMENT MUST BE STRICTLY BLOCKED ("Coming Soon")
        val cardAttempt = coordinator.recordPayment(adminSession, invoiceId, 100.0, "CARD")
        assertTrue("Simulated card payments must be blocked", cardAttempt is OperationResult.ValidationError)
        assertTrue((cardAttempt as OperationResult.ValidationError).message.contains("Coming Soon", ignoreCase = true))

        // 3. Partial Cash Payment (AED 220.00) + Idempotent Duplicate Reference Block
        val pay1 = coordinator.recordPayment(adminSession, invoiceId, 220.0, "CASH", paymentRefOverride = "PAY_REF_1")
        assertTrue(pay1 is OperationResult.Success)
        val dupPay = coordinator.recordPayment(adminSession, invoiceId, 50.0, "CASH", paymentRefOverride = "PAY_REF_1")
        assertTrue(dupPay is OperationResult.ValidationError)

        val partialInv = db.enterprise4Dao().getInvoiceById(invoiceId)!!
        assertEquals("PARTIAL", partialInv.paymentStatus)
        assertEquals(200.0, partialInv.balanceDueAed, 0.01)

        // 4. Operating Expense (Admin approved immediately -> Input VAT AED 5.00)
        val expRes = coordinator.recordOperatingExpense(
            session = adminSession,
            category = "FUEL",
            description = "Diesel Tanker Refill",
            netAmountAed = 100.0,
            includeVat5Percent = true,
            paymentMethod = "CASH"
        )
        assertTrue(expRes is OperationResult.Success)

        // 5. Supplier Payable (AED 500 + 5% VAT AED 25 = AED 525) & Partial Bank Payment
        val supRes = coordinator.recordSupplierPurchasePayable(
            session = adminSession,
            supplierName = "Arab Gas Terminal",
            purchaseInvoiceNo = "SUP-9001",
            itemsSummary = "LPG Bulk Refill",
            netAmountAed = 500.0,
            includeVat5Percent = true
        ) as OperationResult.Success
        val paySupRes = coordinator.paySupplierPayable(adminSession, supRes.createdId!!, 250.0, "BANK_TRANSFER")
        assertTrue(paySupRes is OperationResult.Success)

        // 6. Verify Double-Entry Trial Balance & Balance Sheet MUST BE BALANCED!
        val accounts = db.enterprise4Dao().getAccountingAccountsOnce()
        val entries = db.enterprise4Dao().getAccountingEntriesOnce()
        val journals = db.enterprise4Dao().getAccountingJournalsOnce()
        val (startDate, endDate) = Enterprise4Coordinator.resolveDateRange(EnterpriseReportPreset.THIS_MONTH, "", "")
        val vatCfg = db.enterprise4Dao().getVatConfigOnce() ?: VatConfigEntity()

        val tb = coordinator.buildTrialBalance(accounts, entries, startDate, endDate)
        assertTrue("Trial Balance must balance (Debits == Credits)", tb.isBalanced)
        assertEquals(tb.grandTotalDebitAed, tb.grandTotalCreditAed, 0.001)

        val pnl = coordinator.buildProfitAndLoss(accounts, entries, startDate, endDate)
        assertEquals(400.0, pnl.salesRevenueAed, 0.01)

        val bs = coordinator.buildBalanceSheet(accounts, entries, endDate)
        assertTrue("Balance Sheet (Assets == Liabilities + Equity + Net Profit) must balance", bs.isBalanced)

        // 7. UAE VAT Return: Output VAT = 20.00, Input VAT = 5.00 (expense) + 25.00 (supplier) = 30.00 -> Net = -10.00
        val vatRet = coordinator.buildVatReturn(
            vatConfig = vatCfg,
            invoices = db.enterprise4Dao().getAllInvoicesOnce(),
            expenses = db.enterprise4Dao().getAllExpensesOnce(),
            payables = db.enterprise4Dao().getSupplierPayablesOnce(),
            startDate = startDate,
            endDate = endDate
        )
        assertEquals(20.0, vatRet.outputVatAed, 0.01)
        assertEquals(30.0, vatRet.totalInputVatAed, 0.01)
        assertEquals(-10.0, vatRet.netVatPayableAed, 0.01)

        // 8. Audit-Safe Reversal Journal (Owner & Staff blocked; Admin allowed once)
        val firstJournalId = journals.first().id
        assertTrue(coordinator.reverseJournalEntry(staffSession, firstJournalId, "Mistake") is OperationResult.ValidationError)
        assertTrue(coordinator.reverseJournalEntry(ownerSession, firstJournalId, "Mistake") is OperationResult.ValidationError)
        assertTrue(coordinator.reverseJournalEntry(adminSession, firstJournalId, "Correction audit test") is OperationResult.Success)
        assertTrue(coordinator.reverseJournalEntry(adminSession, firstJournalId, "Second reverse") is OperationResult.ValidationError)

        val tbAfterRev = coordinator.buildTrialBalance(accounts, db.enterprise4Dao().getAccountingEntriesOnce(), startDate, endDate)
        assertTrue(tbAfterRev.isBalanced)

        // 9. Branded UAE VAT Invoice Text Receipt & Pure-JVM Excel Export
        val invItems = db.enterprise4Dao().getInvoiceItemsOnce(invoiceId)
        val receipt = EnterpriseInvoicePdfExporter.buildPlainTextReceipt(partialInv, invItems, vatCfg)
        assertTrue(receipt.contains("TAX INVOICE"))
        assertTrue(receipt.contains("AED"))

        val reportTable = coordinator.buildExportableReportTable(
            reportKey = "VAT_SUMMARY",
            generatedBy = adminSession.name,
            startDate = startDate,
            endDate = endDate,
            invoices = db.enterprise4Dao().getAllInvoicesOnce(),
            expenses = db.enterprise4Dao().getAllExpensesOnce(),
            orders = db.enterprise4Dao().getAllOrdersOnce(),
            accounts = accounts,
            entries = db.enterprise4Dao().getAccountingEntriesOnce(),
            vatConfig = vatCfg,
            payables = db.enterprise4Dao().getSupplierPayablesOnce(),
            auditLogs = db.enterprise4Dao().getAllAuditLogsOnce()
        )
        val xlsxBytes = ByteArrayOutputStream().also { ReportExporter.writeXlsx(reportTable, it) }.toByteArray()
        assertTrue("Excel XLSX output must be valid ZIP/OOXML bytes", xlsxBytes.size > 200 && xlsxBytes[0] == 'P'.code.toByte())

        // 10. Tamper-resistant audit logs captured all sensitive mutations
        val auditLogs = db.enterprise4Dao().getAllAuditLogsOnce()
        assertTrue("Audit trail must record customer, invoice, payment, expense, and reversal", auditLogs.size >= 5)
    }

    @Test
    fun test06_composeUiRendersOwnerReadOnlyAndBillingCardComingSoon() {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sessionFlow = MutableStateFlow<AuthSession?>(ownerSession)
        val controller = Enterprise4Controller(
            scope = testScope,
            coordinator = coordinator,
            cloudSyncProvider = { null },
            sessionFlow = sessionFlow,
            onFeedback = { _, _, _ -> }
        )

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                EnterpriseCommandHubScreen(
                    session = ownerSession,
                    controller = controller,
                    products = emptyList(),
                    staffUsers = emptyList(),
                    vehicles = listOf(sampleVehicle),
                    onBack = {}
                )
            }
        }

        // Verify Enterprise 4.0 Hub BI hero & Owner Read-Only banner appear
        composeRule.onNodeWithTag("enterprise_owner_readonly_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("enterprise_bi_hero").assertIsDisplayed()

        // Navigate to Billing & VAT tab and confirm Card Payment Coming Soon & Interactive VAT Calculator
        composeRule.onNodeWithTag("enterprise_tab_BILLING_VAT").performScrollTo().performClick()
        composeRule.onNodeWithTag("enterprise_uae_vat_calculator_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Card / Online Gateway Payment — Coming Soon", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }
}
