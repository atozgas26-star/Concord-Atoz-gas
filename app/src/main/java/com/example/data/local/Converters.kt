package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.ProductCategory
import com.example.data.model.ProductUnitType
import com.example.data.model.TransactionType
import com.example.data.model.UserRole

class Converters {
    @TypeConverter
    fun fromUserRole(role: UserRole): String = role.name

    @TypeConverter
    fun toUserRole(value: String): UserRole = UserRole.valueOf(value)

    @TypeConverter
    fun fromProductCategory(category: ProductCategory): String = category.name

    @TypeConverter
    fun toProductCategory(value: String): ProductCategory = ProductCategory.valueOf(value)

    @TypeConverter
    fun fromProductUnitType(unitType: ProductUnitType): String = unitType.name

    @TypeConverter
    fun toProductUnitType(value: String): ProductUnitType = ProductUnitType.fromRaw(value)

    @TypeConverter
    fun fromTransactionType(type: TransactionType): String = type.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromCylinderFillStatus(status: CylinderFillStatus): String = status.name

    @TypeConverter
    fun toCylinderFillStatus(value: String): CylinderFillStatus = CylinderFillStatus.fromRaw(value)

    @TypeConverter
    fun fromCylinderLocationType(location: CylinderLocationType): String = location.name

    @TypeConverter
    fun toCylinderLocationType(value: String): CylinderLocationType = CylinderLocationType.fromRaw(value)
}
