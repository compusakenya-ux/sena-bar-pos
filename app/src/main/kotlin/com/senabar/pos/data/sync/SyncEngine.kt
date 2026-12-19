package com.senabar.pos.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.senabar.pos.data.local.SenaBarDatabase
import com.senabar.pos.data.local.entity.SyncEntityType
import java.util.concurrent.TimeUnit

data class SyncOutcome(
  val success: Boolean,
  val pushedCount: Int,
  val pulledProductsCount: Int,
  val message: String
)

/**
 * Offline-first sync orchestrator between Room SQLite and the venue owner's Google Sheet
 * under `SENA-BAR POS Backups/<Branch>`. Zero Firebase dependencies.
 */
class SyncEngine(
  private val db: SenaBarDatabase,
  private val client: GoogleDriveSheetsClient = GoogleDriveSheetsClient()
) {

  suspend fun syncPending(accessToken: String): SyncOutcome {
    val branch = db.branchConfigDao().getBranch()
      ?: return SyncOutcome(false, 0, 0, "Branch not set up yet.")

    if (branch.googleSpreadsheetId.isBlank()) {
      return SyncOutcome(false, 0, 0, "No Google Sheet linked. Create or link a branch sheet first.")
    }

    val sheetId = branch.googleSpreadsheetId
    val pending = db.syncQueueDao().getPendingItems()
    var pushed = 0

    for (item in pending) {
      try {
        val row = resolveRowForSync(item.entityType, item.entityId)
        if (row != null) {
          if (item.operation == "APPEND") {
            client.appendRow(accessToken, sheetId, item.entityType, row)
          } else {
            client.upsertRowById(accessToken, sheetId, item.entityType, item.entityId, row)
          }
          pushed++
        }
        db.syncQueueDao().markSynced(item.queueId)
      } catch (e: Exception) {
        val err = e.localizedMessage ?: "Sync error"
        db.syncQueueDao().markFailed(item.queueId, err)
        db.branchConfigDao().upsert(branch.copy(lastSyncMessage = "Sync paused: $err"))
        return SyncOutcome(false, pushed, 0, "Sync paused after $pushed records: $err")
      }
    }

    // Pull newer menu / stock / 86-availability updates if multiple POS tablets share this Branch Sheet
    var pulledProducts = 0
    runCatching {
      val remoteProductRows = client.readTabRows(accessToken, sheetId, SyncEntityType.PRODUCT)
      for (row in remoteProductRows) {
        val remote = SheetsRowMapper.productFromRow(row) ?: continue
        val local = db.productDao().getById(remote.id)
        if (local == null || remote.updatedAt > local.updatedAt) {
          db.productDao().upsert(remote)
          pulledProducts++
        }
      }
    }

    val now = System.currentTimeMillis()
    val msg = "Synced $pushed records (${if (pulledProducts > 0) "pulled $pulledProducts menu items, " else ""}up to date)"
    db.branchConfigDao().upsert(branch.copy(lastSyncedAt = now, lastSyncMessage = msg))
    return SyncOutcome(true, pushed, pulledProducts, msg)
  }

  private suspend fun resolveRowForSync(entityType: String, entityId: String): List<String>? {
    return when (entityType) {
      SyncEntityType.BRANCH_SUMMARY -> db.branchConfigDao().getBranch()?.let { SheetsRowMapper.toRow(it) }
      SyncEntityType.USER -> db.userDao().getById(entityId)?.let { SheetsRowMapper.toRow(it) }
      SyncEntityType.PRODUCT -> db.productDao().getById(entityId)?.let { SheetsRowMapper.toRow(it) }
      SyncEntityType.SALE -> db.saleDao().getSaleById(entityId)?.let { SheetsRowMapper.toRow(it) }
      SyncEntityType.SALE_ITEM -> db.saleDao().getSaleItemById(entityId)?.let { SheetsRowMapper.toRow(it) }
      SyncEntityType.STOCK_MOVEMENT -> db.stockMovementDao().getById(entityId)?.let { SheetsRowMapper.toRow(it) }
      SyncEntityType.PRICE_HISTORY -> db.priceHistoryDao().getById(entityId)?.let { SheetsRowMapper.toRow(it) }
      SyncEntityType.EXPENSE -> db.expenseDao().getById(entityId)?.let { SheetsRowMapper.toRow(it) }
      SyncEntityType.AUDIT_LOG -> db.auditTrailDao().getById(entityId)?.let { SheetsRowMapper.toRow(it) }
      else -> null
    }
  }
}

class SyncWorker(
  appContext: Context,
  workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val db = SenaBarDatabase.getInstance(applicationContext)
    val branch = db.branchConfigDao().getBranch() ?: return Result.success()
    if (branch.googleSpreadsheetId.isBlank()) return Result.success()

    val authManager = GoogleAuthManager(applicationContext)
    return when (val auth = authManager.requestAuthorization()) {
      is GoogleAuthResult.Authorized -> {
        val outcome = SyncEngine(db).syncPending(auth.accessToken)
        if (outcome.success) Result.success() else Result.retry()
      }
      is GoogleAuthResult.NeedsConsent -> Result.success() // Wait for Manager to tap Sync Now
      is GoogleAuthResult.Error -> Result.retry()
    }
  }

  companion object {
    private const val PERIODIC_WORK_NAME = "sena_bar_periodic_sheets_sync"
    private const val IMMEDIATE_WORK_NAME = "sena_bar_immediate_sheets_sync"

    fun schedulePeriodic(context: Context) {
      runCatching {
        val constraints = Constraints.Builder()
          .setRequiredNetworkType(NetworkType.CONNECTED)
          .build()
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
          .setConstraints(constraints)
          .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
          PERIODIC_WORK_NAME,
          ExistingPeriodicWorkPolicy.KEEP,
          request
        )
      }
    }

    fun triggerImmediate(context: Context) {
      runCatching {
        val constraints = Constraints.Builder()
          .setRequiredNetworkType(NetworkType.CONNECTED)
          .build()
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
          .setConstraints(constraints)
          .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
          IMMEDIATE_WORK_NAME,
          ExistingWorkPolicy.REPLACE,
          request
        )
      }
    }
  }
}
