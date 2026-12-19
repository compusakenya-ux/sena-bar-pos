package com.senabar.pos.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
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
import com.senabar.pos.data.local.entity.SyncStatus
import com.senabar.pos.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BranchConfigDao {
  @Query("SELECT * FROM branch_config LIMIT 1")
  fun observeBranch(): Flow<BranchConfigEntity?>

  @Query("SELECT * FROM branch_config LIMIT 1")
  suspend fun getBranch(): BranchConfigEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(branch: BranchConfigEntity)
}

@Dao
interface UserDao {
  @Query("SELECT * FROM users ORDER BY role ASC, fullName ASC")
  fun observeAllUsers(): Flow<List<UserEntity>>

  @Query("SELECT * FROM users WHERE isActive = 1 ORDER BY role ASC, fullName ASC")
  fun observeActiveUsers(): Flow<List<UserEntity>>

  @Query("SELECT * FROM users")
  suspend fun getAllUsers(): List<UserEntity>

  @Query("SELECT * FROM users WHERE isActive = 1 AND role IN ('MANAGER', 'SUPERVISOR')")
  suspend fun getActiveOverrideApprovers(): List<UserEntity>

  @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): UserEntity?

  @Query("SELECT COUNT(*) FROM users WHERE role = 'MANAGER' AND isActive = 1")
  suspend fun countActiveManagers(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(user: UserEntity)
}

@Dao
interface ProductDao {
  @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY category ASC, name ASC")
  fun observeActiveProducts(): Flow<List<ProductEntity>>

  @Query("SELECT * FROM products WHERE isActive = 1 AND station = :station ORDER BY category ASC, name ASC")
  fun observeActiveProductsByStation(station: String): Flow<List<ProductEntity>>

  @Query("SELECT * FROM products ORDER BY category ASC, name ASC")
  fun observeAllProducts(): Flow<List<ProductEntity>>

  @Query("SELECT * FROM products")
  suspend fun getAllProducts(): List<ProductEntity>

  @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): ProductEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(product: ProductEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(products: List<ProductEntity>)

  @Update
  suspend fun update(product: ProductEntity)

  @Query("UPDATE products SET isAvailable = :isAvailable, updatedAt = :updatedAt WHERE id = :productId")
  suspend fun setAvailability(productId: String, isAvailable: Boolean, updatedAt: Long): Int
}

/**
 * Immutable Sales DAO — intentionally has NO @Delete methods.
 */
@Dao
interface SaleDao {
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertSale(sale: SaleEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSaleFromSync(sale: SaleEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertSaleItems(items: List<SaleItemEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSaleItemFromSync(item: SaleItemEntity)

  @Query("SELECT * FROM sales ORDER BY createdAt DESC")
  fun observeAllSales(): Flow<List<SaleEntity>>

  @Query("SELECT * FROM sales WHERE dateKey = :dateKey ORDER BY createdAt DESC")
  fun observeSalesForDate(dateKey: String): Flow<List<SaleEntity>>

  @Query("SELECT * FROM sales WHERE dateKey = :dateKey AND waiterId = :waiterId ORDER BY createdAt DESC")
  fun observeSalesForDateAndWaiter(dateKey: String, waiterId: String): Flow<List<SaleEntity>>

  @Query(
    """
    SELECT * FROM sales
    WHERE status = 'COMPLETED' AND kitchenStatus != 'NONE'
    ORDER BY
      CASE kitchenStatus
        WHEN 'PENDING' THEN 0
        WHEN 'PREPARING' THEN 1
        WHEN 'READY' THEN 2
        WHEN 'SERVED' THEN 3
        ELSE 4
      END ASC,
      createdAt ASC
    """
  )
  fun observeKitchenOrders(): Flow<List<SaleEntity>>

  @Query("SELECT * FROM sales WHERE id = :saleId LIMIT 1")
  suspend fun getSaleById(saleId: String): SaleEntity?

  @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
  suspend fun getItemsForSale(saleId: String): List<SaleItemEntity>

  @Query("SELECT * FROM sale_items WHERE saleId IN (:saleIds)")
  suspend fun getItemsForSales(saleIds: List<String>): List<SaleItemEntity>

  @Query("SELECT * FROM sale_items WHERE id = :itemId LIMIT 1")
  suspend fun getSaleItemById(itemId: String): SaleItemEntity?

  @Query("SELECT * FROM sales ORDER BY createdAt DESC")
  suspend fun getAllSales(): List<SaleEntity>

  @Query("SELECT * FROM sale_items")
  suspend fun getAllSaleItems(): List<SaleItemEntity>

  @Query("SELECT * FROM sales WHERE dateKey = :dateKey ORDER BY createdAt DESC")
  suspend fun getSalesForDate(dateKey: String): List<SaleEntity>

  @Query("SELECT * FROM sales WHERE dateKey = :dateKey AND waiterId = :waiterId ORDER BY createdAt DESC")
  suspend fun getSalesForDateAndWaiter(dateKey: String, waiterId: String): List<SaleEntity>

  @Query("SELECT * FROM sales WHERE createdAt BETWEEN :startMillis AND :endMillis ORDER BY createdAt DESC")
  suspend fun getSalesInRange(startMillis: Long, endMillis: Long): List<SaleEntity>

  @Query("SELECT * FROM sales WHERE balanceDueKes > 0 AND status = 'COMPLETED' ORDER BY createdAt DESC")
  fun observeOpenTabsWithBalance(): Flow<List<SaleEntity>>

  @Query("SELECT COUNT(*) FROM sales WHERE dateKey = :dateKey")
  suspend fun countSalesForDate(dateKey: String): Int

  @Query(
    """
    UPDATE sales
    SET kitchenStatus = :kitchenStatus,
        kitchenUpdatedAt = :updatedAt,
        kitchenUpdatedByName = :updatedByName
    WHERE id = :saleId AND status = 'COMPLETED' AND kitchenStatus != 'NONE'
    """
  )
  suspend fun updateKitchenStatus(
    saleId: String,
    kitchenStatus: String,
    updatedAt: Long,
    updatedByName: String
  ): Int

  @Query(
    """
    UPDATE sales
    SET status = 'VOIDED',
        voidedAt = :voidedAt,
        voidedById = :voidedById,
        voidedByName = :voidedByName,
        voidReason = :reason,
        overrideApprovedBy = COALESCE(:overrideApprovedBy, overrideApprovedBy),
        balanceDueKes = 0.0
    WHERE id = :saleId AND status = 'COMPLETED'
    """
  )
  suspend fun markSaleVoided(
    saleId: String,
    voidedAt: Long,
    voidedById: String,
    voidedByName: String,
    reason: String,
    overrideApprovedBy: String?
  ): Int

  @Query(
    """
    UPDATE sales
    SET amountPaidKes = amountPaidKes + :paymentKes,
        balanceDueKes = MAX(0.0, balanceDueKes - :paymentKes)
    WHERE id = :saleId AND status = 'COMPLETED'
    """
  )
  suspend fun applyTabPayment(saleId: String, paymentKes: Double): Int
}

/**
 * Immutable Stock Movements DAO — append-only, NO @Delete.
 */
@Dao
interface StockMovementDao {
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(movement: StockMovementEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFromSync(movement: StockMovementEntity)

  @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY createdAt DESC")
  fun observeForProduct(productId: String): Flow<List<StockMovementEntity>>

  @Query("SELECT * FROM stock_movements ORDER BY createdAt DESC LIMIT 200")
  fun observeRecent(): Flow<List<StockMovementEntity>>

  @Query("SELECT * FROM stock_movements WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): StockMovementEntity?

  @Query("SELECT * FROM stock_movements ORDER BY createdAt DESC")
  suspend fun getAll(): List<StockMovementEntity>
}

/**
 * Immutable Price History DAO — append-only, NO @Delete.
 */
@Dao
interface PriceHistoryDao {
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(entry: PriceHistoryEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFromSync(entry: PriceHistoryEntity)

  @Query("SELECT * FROM price_history WHERE productId = :productId ORDER BY createdAt DESC")
  fun observeForProduct(productId: String): Flow<List<PriceHistoryEntity>>

  @Query("SELECT * FROM price_history WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): PriceHistoryEntity?

  @Query("SELECT * FROM price_history ORDER BY createdAt DESC")
  suspend fun getAll(): List<PriceHistoryEntity>
}

/**
 * Immutable Tab / Credit Payments DAO — append-only, NO @Delete.
 */
@Dao
interface CreditPaymentDao {
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(payment: CreditPaymentEntity)

  @Query("SELECT * FROM credit_payments WHERE saleId = :saleId ORDER BY createdAt DESC")
  fun observeForSale(saleId: String): Flow<List<CreditPaymentEntity>>

  @Query("SELECT * FROM credit_payments ORDER BY createdAt DESC")
  suspend fun getAll(): List<CreditPaymentEntity>
}

/**
 * Immutable Expenses DAO — NO @Delete; voiding marks status = VOIDED with reason.
 */
@Dao
interface ExpenseDao {
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(expense: ExpenseEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFromSync(expense: ExpenseEntity)

  @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<ExpenseEntity>>

  @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): ExpenseEntity?

  @Query("SELECT * FROM expenses WHERE createdAt BETWEEN :startMillis AND :endMillis ORDER BY createdAt DESC")
  suspend fun getInRange(startMillis: Long, endMillis: Long): List<ExpenseEntity>

  @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
  suspend fun getAll(): List<ExpenseEntity>

  @Query(
    """
    UPDATE expenses
    SET status = 'VOIDED', voidedAt = :voidedAt, voidedByName = :actorName, voidReason = :reason
    WHERE id = :expenseId AND status = 'RECORDED'
    """
  )
  suspend fun markVoided(expenseId: String, voidedAt: Long, actorName: String, reason: String): Int
}

/**
 * Strictly Append-Only Audit Trail DAO — NO @Update and NO @Delete ever.
 */
@Dao
interface AuditTrailDao {
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(entry: AuditTrailEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertFromSync(entry: AuditTrailEntity)

  @Query("SELECT * FROM audit_trail ORDER BY seqNo DESC")
  fun observeAll(): Flow<List<AuditTrailEntity>>

  @Query("SELECT * FROM audit_trail ORDER BY seqNo ASC")
  suspend fun getAllAscending(): List<AuditTrailEntity>

  @Query("SELECT * FROM audit_trail ORDER BY seqNo DESC LIMIT 1")
  suspend fun getLatest(): AuditTrailEntity?

  @Query("SELECT * FROM audit_trail WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): AuditTrailEntity?
}

@Dao
interface SyncQueueDao {
  @Insert
  suspend fun enqueue(item: SyncQueueEntity)

  @Query("SELECT * FROM sync_queue WHERE status != 'SYNCED' ORDER BY queueId ASC")
  suspend fun getPendingItems(): List<SyncQueueEntity>

  @Query("SELECT COUNT(*) FROM sync_queue WHERE status != 'SYNCED'")
  fun observePendingCount(): Flow<Int>

  @Query("UPDATE sync_queue SET status = :status, syncedAt = :syncedAt, lastError = '' WHERE queueId = :queueId")
  suspend fun markSynced(queueId: Long, status: String = SyncStatus.SYNCED, syncedAt: Long = System.currentTimeMillis())

  @Query("UPDATE sync_queue SET status = 'FAILED', retryCount = retryCount + 1, lastError = :error WHERE queueId = :queueId")
  suspend fun markFailed(queueId: Long, error: String)
}
