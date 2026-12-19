package com.senabar.pos.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.senabar.pos.data.local.dao.AuditTrailDao
import com.senabar.pos.data.local.dao.BranchConfigDao
import com.senabar.pos.data.local.dao.CreditPaymentDao
import com.senabar.pos.data.local.dao.ExpenseDao
import com.senabar.pos.data.local.dao.PriceHistoryDao
import com.senabar.pos.data.local.dao.ProductDao
import com.senabar.pos.data.local.dao.SaleDao
import com.senabar.pos.data.local.dao.StockMovementDao
import com.senabar.pos.data.local.dao.SyncQueueDao
import com.senabar.pos.data.local.dao.UserDao
import com.senabar.pos.data.local.entity.AuditTrailEntity
import com.senabar.pos.data.local.entity.BranchConfigEntity
import com.senabar.pos.data.local.entity.CreditPaymentEntity
import com.senabar.pos.data.local.entity.ExpenseEntity
import com.senabar.pos.data.local.entity.PriceHistoryEntity
import com.senabar.pos.data.local.entity.ProductEntity
import com.senabar.pos.data.local.entity.SaleEntity
import com.senabar.pos.data.local.entity.SaleItemEntity
import com.senabar.pos.data.local.entity.StockMovementEntity
import com.senabar.pos.data.local.entity.SyncQueueEntity
import com.senabar.pos.data.local.entity.UserEntity

@Database(
  entities = [
    BranchConfigEntity::class,
    UserEntity::class,
    ProductEntity::class,
    SaleEntity::class,
    SaleItemEntity::class,
    StockMovementEntity::class,
    PriceHistoryEntity::class,
    CreditPaymentEntity::class,
    ExpenseEntity::class,
    AuditTrailEntity::class,
    SyncQueueEntity::class
  ],
  version = 1,
  exportSchema = true
)
abstract class SenaBarDatabase : RoomDatabase() {
  abstract fun branchConfigDao(): BranchConfigDao
  abstract fun userDao(): UserDao
  abstract fun productDao(): ProductDao
  abstract fun saleDao(): SaleDao
  abstract fun stockMovementDao(): StockMovementDao
  abstract fun priceHistoryDao(): PriceHistoryDao
  abstract fun creditPaymentDao(): CreditPaymentDao
  abstract fun expenseDao(): ExpenseDao
  abstract fun auditTrailDao(): AuditTrailDao
  abstract fun syncQueueDao(): SyncQueueDao

  companion object {
    @Volatile
    private var INSTANCE: SenaBarDatabase? = null

    fun getInstance(context: Context): SenaBarDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          SenaBarDatabase::class.java,
          "sena_bar_pos.db"
        ).build().also { INSTANCE = it }
      }
    }
  }
}
