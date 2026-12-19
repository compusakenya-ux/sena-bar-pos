package com.senabar.pos

import android.app.Application
import android.os.Build
import com.senabar.pos.core.security.SessionManager
import com.senabar.pos.data.local.SenaBarDatabase
import com.senabar.pos.data.sync.CsvBackupExporter
import com.senabar.pos.data.sync.GoogleAuthManager
import com.senabar.pos.data.sync.GoogleDriveSheetsClient
import com.senabar.pos.data.sync.SyncEngine
import com.senabar.pos.data.sync.SyncWorker
import com.senabar.pos.domain.repository.PosRepository
import com.senabar.pos.domain.usecase.ReportsEngine

class SenaBarPosApp : Application() {
  lateinit var database: SenaBarDatabase
    private set
  lateinit var repository: PosRepository
    private set
  lateinit var reportsEngine: ReportsEngine
    private set
  lateinit var sessionManager: SessionManager
    private set
  lateinit var googleAuthManager: GoogleAuthManager
    private set
  lateinit var driveSheetsClient: GoogleDriveSheetsClient
    private set
  lateinit var syncEngine: SyncEngine
    private set
  lateinit var csvBackupExporter: CsvBackupExporter
    private set

  override fun onCreate() {
    super.onCreate()
    database = SenaBarDatabase.getInstance(this)
    val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "SENA-BAR POS" }
    repository = PosRepository(database, deviceId = deviceLabel)
    reportsEngine = ReportsEngine(database)
    sessionManager = SessionManager()
    googleAuthManager = GoogleAuthManager(this)
    driveSheetsClient = GoogleDriveSheetsClient()
    syncEngine = SyncEngine(database, driveSheetsClient)
    csvBackupExporter = CsvBackupExporter(this, database)

    SyncWorker.schedulePeriodic(this)
  }
}
