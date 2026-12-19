package com.senabar.pos.data.local

import com.senabar.pos.data.local.entity.AuditTrailEntity
import java.security.MessageDigest

/**
 * Computes and verifies a tamper-evident SHA-256 hash chain over append-only
 * SENA-BAR v1.2 audit records covering logins, failed logins, sales, voids/overrides,
 * kitchen status/86 changes, stock/price edits, user role changes, and sync events.
 */
object AuditHashChain {
  const val GENESIS_HASH = "GENESIS_SENA_BAR_POS_V1_2_KE"

  /**
   * Canonical audit event categories tracked in the hash chain.
   */
  object EventCategory {
    const val USER_LOGIN = "USER_LOGIN"
    const val LOGIN_FAILED = "LOGIN_FAILED"
    const val LOGIN_LOCKED_OUT = "LOGIN_LOCKED_OUT"
    const val SALE_COMPLETED = "SALE_COMPLETED"
    const val SALE_VOIDED = "SALE_VOIDED"
    const val OVERRIDE_APPROVED = "OVERRIDE_APPROVED"
    const val OVERRIDE_DENIED = "OVERRIDE_DENIED"
    const val KITCHEN_STATUS_CHANGED = "KITCHEN_STATUS_CHANGED"
    const val ITEM_AVAILABILITY_CHANGED = "ITEM_AVAILABILITY_CHANGED"
    const val STOCK_ADDED = "STOCK_ADDED"
    const val STOCK_ADJUSTED = "STOCK_ADJUSTED"
    const val PRICE_ADJUSTED = "PRICE_ADJUSTED"
    const val USER_CREATED = "USER_CREATED"
    const val USER_UPDATED = "USER_UPDATED"
    const val USER_ROLE_CHANGED = "USER_ROLE_CHANGED"
    const val SECURITY_DENIED = "SECURITY_DENIED"
    const val SYNC_COMPLETED = "SYNC_COMPLETED"
    const val CSV_EXPORTED = "CSV_EXPORTED"
  }

  /**
   * Pure data projection for verifying chains without requiring Room instantiation.
   */
  data class ChainRecord(
    val seqNo: Long,
    val createdAt: Long,
    val actionType: String,
    val entityType: String,
    val entityId: String,
    val actorId: String,
    val actorName: String,
    val actorRole: String,
    val summary: String,
    val details: String,
    val reason: String,
    val prevHash: String,
    val entryHash: String
  )

  data class VerificationResult(
    val isValid: Boolean,
    val totalChecked: Int,
    val brokenAtSeqNo: Long? = null,
    val failureReason: String? = null
  )

  fun computeHash(
    seqNo: Long,
    createdAt: Long,
    actionType: String,
    entityType: String,
    entityId: String,
    actorId: String,
    actorName: String,
    actorRole: String,
    summary: String,
    details: String,
    reason: String,
    prevHash: String
  ): String {
    val payload = listOf(
      seqNo.toString(),
      createdAt.toString(),
      actionType,
      entityType,
      entityId,
      actorId,
      actorName,
      actorRole,
      summary,
      details,
      reason,
      prevHash
    ).joinToString("|")

    val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun verifyRecords(recordsAscending: List<ChainRecord>): VerificationResult {
    var expectedPrev = GENESIS_HASH
    var lastSeqNo = 0L

    for (entry in recordsAscending) {
      if (entry.seqNo <= lastSeqNo) {
        return VerificationResult(
          isValid = false,
          totalChecked = recordsAscending.size,
          brokenAtSeqNo = entry.seqNo,
          failureReason = "Non-monotonic audit sequence number at seqNo=${entry.seqNo}"
        )
      }
      if (entry.prevHash != expectedPrev) {
        return VerificationResult(
          isValid = false,
          totalChecked = recordsAscending.size,
          brokenAtSeqNo = entry.seqNo,
          failureReason = "Broken hash link (prevHash mismatch) at seqNo=${entry.seqNo}"
        )
      }
      val recomputed = computeHash(
        seqNo = entry.seqNo,
        createdAt = entry.createdAt,
        actionType = entry.actionType,
        entityType = entry.entityType,
        entityId = entry.entityId,
        actorId = entry.actorId,
        actorName = entry.actorName,
        actorRole = entry.actorRole,
        summary = entry.summary,
        details = entry.details,
        reason = entry.reason,
        prevHash = entry.prevHash
      )
      if (entry.entryHash != recomputed) {
        return VerificationResult(
          isValid = false,
          totalChecked = recordsAscending.size,
          brokenAtSeqNo = entry.seqNo,
          failureReason = "Tampered audit payload (entryHash mismatch) at seqNo=${entry.seqNo}"
        )
      }
      expectedPrev = entry.entryHash
      lastSeqNo = entry.seqNo
    }

    return VerificationResult(isValid = true, totalChecked = recordsAscending.size)
  }

  fun verifyChain(entriesAscending: List<AuditTrailEntity>): VerificationResult =
    verifyRecords(
      entriesAscending.map { e ->
        ChainRecord(
          seqNo = e.seqNo,
          createdAt = e.createdAt,
          actionType = e.actionType,
          entityType = e.entityType,
          entityId = e.entityId,
          actorId = e.actorId,
          actorName = e.actorName,
          actorRole = e.actorRole,
          summary = e.summary,
          details = e.details,
          reason = e.reason,
          prevHash = e.prevHash,
          entryHash = e.entryHash
        )
      }
    )
}
