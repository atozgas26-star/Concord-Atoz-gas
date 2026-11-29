package com.example.data.demo

import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CompanyStockRow
import com.example.data.model.ProductCategory
import com.example.data.model.ProductUnitType
import com.example.data.model.StoreStockRow
import com.example.data.model.VehicleOverview
import com.example.export.ReportTable

/**
 * 100% Isolated Synthetic Guest Demo Data Provider (Issue 9).
 *
 * SECURITY GUARANTEE:
 * - Zero references to ConcordDatabase, DAOs, CloudSyncRepository, Firestore, or production accounts.
 * - Contains ONLY synthetic, non-sensitive demonstration data so Guest Demo users can explore
 *   every UI layout, animation, unit type (Cylinder / PCS / Meter), Store vertical list,
 *   Reports vertical list, Quick Entries, and Exchange previews with zero exposure to real company data.
 */
object GuestDemoDataProvider {

    const val DEMO_DATE = "2026-06-15"

    data class DemoExchangeItem(
        val id: Int,
        val customerLabel: String,
        val deliveredSummary: String,
        val returnedSummary: String,
        val emptyCompany: String,
        val vehicleLabel: String,
        val timeLabel: String
    )

    val demoCategories: List<ProductCategoryEntity> = listOf(
        ProductCategoryEntity(
            id = 9001L,
            code = "DEMO_INDUSTRIAL",
            name = "INDUSTRIAL GAS – REGULAR",
            description = "Sample industrial gas cylinders",
            iconKey = "INDUSTRIAL",
            categoryType = "INDUSTRIAL",
            legacyEnum = ProductCategory.INDUSTRIAL_GAS,
            sortOrder = 1,
            isActive = true,
            isSystemDefault = true
        ),
        ProductCategoryEntity(
            id = 9002L,
            code = "DEMO_CUTTING",
            name = "CUTTING GAS",
            description = "Sample cutting gas cylinders",
            iconKey = "CUTTING",
            categoryType = "CUTTING",
            legacyEnum = ProductCategory.MCG_CUTTING_GAS,
            sortOrder = 2,
            isActive = true,
            isSystemDefault = true
        ),
        ProductCategoryEntity(
            id = 9003L,
            code = "DEMO_LPG",
            name = "LPG GAS",
            description = "Sample cooking & commercial LPG",
            iconKey = "LPG",
            categoryType = "LPG",
            legacyEnum = ProductCategory.COOKING_GAS,
            sortOrder = 3,
            isActive = true,
            isSystemDefault = true
        ),
        ProductCategoryEntity(
            id = 9004L,
            code = "DEMO_ACCESSORIES",
            name = "ACCESSORIES & PIPES (PCS / M)",
            description = "Sample piece & meter items",
            iconKey = "SMALL_48",
            categoryType = "CUSTOM",
            legacyEnum = ProductCategory.SMALL_48_CFT,
            sortOrder = 4,
            isActive = true,
            isSystemDefault = false
        )
    )

    val demoProducts: List<ProductEntity> = listOf(
        ProductEntity(
            id = 9101L,
            category = ProductCategory.INDUSTRIAL_GAS,
            categoryId = 9001L,
            name = "Oxygen 47L (Sample)",
            sortOrder = 1,
            isActive = true,
            cylinderSizeKg = "47L",
            unit = "Cylinder",
            unitType = ProductUnitType.CYLINDER
        ),
        ProductEntity(
            id = 9102L,
            category = ProductCategory.INDUSTRIAL_GAS,
            categoryId = 9001L,
            name = "Argon Industrial (Sample)",
            sortOrder = 2,
            isActive = true,
            cylinderSizeKg = "47L",
            unit = "Cylinder",
            unitType = ProductUnitType.CYLINDER
        ),
        ProductEntity(
            id = 9103L,
            category = ProductCategory.MCG_CUTTING_GAS,
            categoryId = 9002L,
            name = "MCG 22 KG (Sample)",
            sortOrder = 3,
            isActive = true,
            cylinderSizeKg = "22 KG",
            unit = "KG",
            unitType = ProductUnitType.CYLINDER
        ),
        ProductEntity(
            id = 9104L,
            category = ProductCategory.COOKING_GAS,
            categoryId = 9003L,
            name = "LPG 22 KG (Sample)",
            sortOrder = 4,
            isActive = true,
            cylinderSizeKg = "22 KG",
            unit = "KG",
            unitType = ProductUnitType.CYLINDER
        ),
        ProductEntity(
            id = 9105L,
            category = ProductCategory.COOKING_GAS,
            categoryId = 9003L,
            name = "LPG 44 KG (Sample)",
            sortOrder = 5,
            isActive = true,
            cylinderSizeKg = "44 KG",
            unit = "KG",
            unitType = ProductUnitType.CYLINDER
        ),
        ProductEntity(
            id = 9106L,
            category = ProductCategory.SMALL_48_CFT,
            categoryId = 9004L,
            name = "LPG Regulator Heavy Duty",
            sortOrder = 6,
            isActive = true,
            cylinderSizeKg = "Standard",
            unit = "PCS",
            unitType = ProductUnitType.PIECE
        ),
        ProductEntity(
            id = 9107L,
            category = ProductCategory.SMALL_48_CFT,
            categoryId = 9004L,
            name = "Brass Hose Clip & T-Joint",
            sortOrder = 7,
            isActive = true,
            cylinderSizeKg = "Standard",
            unit = "PCS",
            unitType = ProductUnitType.PIECE
        ),
        ProductEntity(
            id = 9108L,
            category = ProductCategory.SMALL_48_CFT,
            categoryId = 9004L,
            name = "High-Pressure Gas Pipe",
            sortOrder = 8,
            isActive = true,
            cylinderSizeKg = "10mm",
            unit = "M",
            unitType = ProductUnitType.METER
        )
    )

    val demoStoreRows: List<StoreStockRow> = listOf(
        StoreStockRow(
            product = demoProducts[0],
            openingFull = 120, fullPurchases = 30, fullReturns = 5, fullDispatch = 25, storeFullBalance = 130,
            openingEmpty = 48, emptyPurchases = 0, emptyReturnsToStore = 22, emptyDispatch = 15, storeEmptyBalance = 55,
            damagedBalance = 1
        ),
        StoreStockRow(
            product = demoProducts[1],
            openingFull = 65, fullPurchases = 15, fullReturns = 2, fullDispatch = 12, storeFullBalance = 70,
            openingEmpty = 24, emptyPurchases = 0, emptyReturnsToStore = 10, emptyDispatch = 8, storeEmptyBalance = 26,
            damagedBalance = 0
        ),
        StoreStockRow(
            product = demoProducts[2],
            openingFull = 54, fullPurchases = 20, fullReturns = 0, fullDispatch = 14, storeFullBalance = 60,
            openingEmpty = 18, emptyPurchases = 0, emptyReturnsToStore = 12, emptyDispatch = 10, storeEmptyBalance = 20,
            damagedBalance = 0
        ),
        StoreStockRow(
            product = demoProducts[3],
            openingFull = 180, fullPurchases = 60, fullReturns = 8, fullDispatch = 48, storeFullBalance = 200,
            openingEmpty = 90, emptyPurchases = 0, emptyReturnsToStore = 45, emptyDispatch = 35, storeEmptyBalance = 100,
            damagedBalance = 2
        ),
        StoreStockRow(
            product = demoProducts[4],
            openingFull = 95, fullPurchases = 25, fullReturns = 4, fullDispatch = 24, storeFullBalance = 100,
            openingEmpty = 40, emptyPurchases = 0, emptyReturnsToStore = 20, emptyDispatch = 15, storeEmptyBalance = 45,
            damagedBalance = 0
        ),
        // Piece (PCS) accessory product — no empty tracking
        StoreStockRow(
            product = demoProducts[5],
            openingFull = 85, fullPurchases = 25, fullReturns = 0, fullDispatch = 18, storeFullBalance = 92,
            openingEmpty = 0, emptyPurchases = 0, emptyReturnsToStore = 0, emptyDispatch = 0, storeEmptyBalance = 0,
            damagedBalance = 1
        ),
        // Piece (PCS) accessory product — no empty tracking
        StoreStockRow(
            product = demoProducts[6],
            openingFull = 140, fullPurchases = 40, fullReturns = 0, fullDispatch = 30, storeFullBalance = 150,
            openingEmpty = 0, emptyPurchases = 0, emptyReturnsToStore = 0, emptyDispatch = 0, storeEmptyBalance = 0,
            damagedBalance = 0
        ),
        // Meter (M) pipe product — no empty tracking
        StoreStockRow(
            product = demoProducts[7],
            openingFull = 320, fullPurchases = 100, fullReturns = 0, fullDispatch = 75, storeFullBalance = 345,
            openingEmpty = 0, emptyPurchases = 0, emptyReturnsToStore = 0, emptyDispatch = 0, storeEmptyBalance = 0,
            damagedBalance = 5
        )
    )

    val demoVehicles: List<VehicleEntity> = listOf(
        VehicleEntity(id = 9201L, name = "Demo Truck 01 (North Route)", staffUserId = -901L, isActive = true),
        VehicleEntity(id = 9202L, name = "Demo Truck 02 (Industrial Zone)", staffUserId = -902L, isActive = true),
        VehicleEntity(id = 9203L, name = "Demo Van 03 (LPG Express)", staffUserId = -903L, isActive = true)
    )

    val demoVehicleOverviews: List<VehicleOverview> = listOf(
        VehicleOverview(
            vehicle = demoVehicles[0],
            totalOldFull = 42, totalFullReceived = 28, totalFull = 70, totalCustomerSales = 34, totalFullBalance = 36,
            totalOldEmpty = 12, totalCustomerEmptyReceived = 32, totalEmptyReturnedToStore = 24, totalEmptyBalance = 20
        ),
        VehicleOverview(
            vehicle = demoVehicles[1],
            totalOldFull = 35, totalFullReceived = 24, totalFull = 59, totalCustomerSales = 27, totalFullBalance = 32,
            totalOldEmpty = 10, totalCustomerEmptyReceived = 25, totalEmptyReturnedToStore = 18, totalEmptyBalance = 17
        ),
        VehicleOverview(
            vehicle = demoVehicles[2],
            totalOldFull = 58, totalFullReceived = 40, totalFull = 98, totalCustomerSales = 52, totalFullBalance = 46,
            totalOldEmpty = 16, totalCustomerEmptyReceived = 50, totalEmptyReturnedToStore = 40, totalEmptyBalance = 26
        )
    )

    val demoCompanyStockRows: List<CompanyStockRow> = demoStoreRows.mapIndexed { idx, row ->
        val vehFull = if (row.product.isCylinderType) 22 + (idx * 5) else 10
        val vehEmpty = if (row.product.isCylinderType) 12 + (idx * 3) else 0
        CompanyStockRow(
            product = row.product,
            storeFull = row.storeFullBalance,
            vehiclesFull = vehFull,
            totalFull = row.storeFullBalance + vehFull,
            storeEmpty = row.storeEmptyBalance,
            vehiclesEmpty = vehEmpty,
            totalEmpty = row.storeEmptyBalance + vehEmpty
        )
    }

    val demoExchanges: List<DemoExchangeItem> = listOf(
        DemoExchangeItem(
            id = 1,
            customerLabel = "Sample Hospitality Kitchen",
            deliveredSummary = "6 x LPG 22 KG (Sample)",
            returnedSummary = "6 x Empty Returned",
            emptyCompany = "Arab Gas",
            vehicleLabel = "Demo Van 03 (LPG Express)",
            timeLabel = "10:15 AM"
        ),
        DemoExchangeItem(
            id = 2,
            customerLabel = "Sample Steel Fabrication Workshop",
            deliveredSummary = "4 x Oxygen 47L + 2 x MCG 22 KG",
            returnedSummary = "6 x Empty Cylinders",
            emptyCompany = "Emirates Gas",
            vehicleLabel = "Demo Truck 02 (Industrial Zone)",
            timeLabel = "11:40 AM"
        ),
        DemoExchangeItem(
            id = 3,
            customerLabel = "Sample Catering Hub",
            deliveredSummary = "3 x LPG 44 KG + 2 PCS Regulator + 15 M Pipe",
            returnedSummary = "3 x Empty Returned",
            emptyCompany = "Arab Gas",
            vehicleLabel = "Demo Truck 01 (North Route)",
            timeLabel = "02:05 PM"
        )
    )

    fun buildDemoReportTable(reportTitle: String): ReportTable = ReportTable(
        reportTitle = "$reportTitle (Sample Demo)",
        subtitle = "Demo Date: $DEMO_DATE • Synthetic Sample Data Only",
        generatedBy = "Guest Demo",
        headers = listOf("Product", "Unit", "Opening", "In / Pur", "Out / Sales", "Closing", "Empty Bal", "Damaged"),
        rows = demoStoreRows.map { r ->
            val p = r.product
            listOf(
                p.name,
                p.effectiveUnitLabel,
                p.formatQuantityWithUnit(r.openingFull),
                p.formatQuantityWithUnit(r.fullPurchases),
                p.formatQuantityWithUnit(r.fullDispatch),
                p.formatQuantityWithUnit(r.storeFullBalance),
                if (p.isCylinderType) r.storeEmptyBalance.toString() else "—",
                p.formatQuantityWithUnit(r.damagedBalance)
            )
        },
        footerTotals = listOf(
            "DEMO TOTAL",
            "${demoStoreRows.size} Items",
            demoStoreRows.sumOf { it.openingFull }.toString(),
            demoStoreRows.sumOf { it.fullPurchases }.toString(),
            demoStoreRows.sumOf { it.fullDispatch }.toString(),
            demoStoreRows.sumOf { it.storeFullBalance }.toString(),
            demoStoreRows.filter { it.product.isCylinderType }.sumOf { it.storeEmptyBalance }.toString(),
            demoStoreRows.sumOf { it.damagedBalance }.toString()
        )
    )
}
