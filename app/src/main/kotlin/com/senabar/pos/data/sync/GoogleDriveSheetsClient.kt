package com.senabar.pos.data.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class CreatedBranchSheet(
  val folderId: String,
  val spreadsheetId: String,
  val spreadsheetTitle: String,
  val folderPath: String = ""
)

/**
 * Lightweight, zero-bloat Google Drive v3 + Google Sheets v4 REST API client using OkHttp.
 * Organizes branch workbooks under Drive folder: `SENA-BAR POS Backups/<Branch>`.
 * Strictly ZERO Firebase dependencies.
 */
class GoogleDriveSheetsClient(
  private val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .build()
) {
  companion object {
    const val ROOT_BACKUP_FOLDER = "SENA-BAR POS Backups"
  }

  private val json = Json { ignoreUnknownKeys = true }
  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  suspend fun fetchUserEmail(accessToken: String): String = withContext(Dispatchers.IO) {
    val req = Request.Builder()
      .url("https://www.googleapis.com/oauth2/v2/userinfo")
      .header("Authorization", "Bearer $accessToken")
      .get()
      .build()
    httpClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return@withContext "Connected Google Account"
      val body = resp.body?.string().orEmpty()
      runCatching {
        json.parseToJsonElement(body).jsonObject["email"]?.jsonPrimitive?.content
      }.getOrNull() ?: "Connected Google Account"
    }
  }

  suspend fun createBranchDatabaseSheet(
    accessToken: String,
    businessName: String,
    branchName: String
  ): CreatedBranchSheet = withContext(Dispatchers.IO) {
    val cleanBranch = branchName.trim().ifBlank { "Main Branch" }
    val rootFolderId = findOrCreateDriveFolder(accessToken, ROOT_BACKUP_FOLDER, parentId = null)
    val branchFolderId = findOrCreateDriveFolder(
      accessToken = accessToken,
      folderName = cleanBranch,
      parentId = rootFolderId.takeIf { it.isNotBlank() }
    )
    val folderPath = "$ROOT_BACKUP_FOLDER/$cleanBranch"
    val sheetTitle = "${businessName.trim()} - $cleanBranch (SENA-BAR v1.2)"

    val createPayload = buildJsonObject {
      put("properties", buildJsonObject {
        put("title", sheetTitle)
        put("locale", "en_GB")
        put("timeZone", "Africa/Nairobi")
      })
      put("sheets", buildJsonArray {
        SheetsRowMapper.ALL_TABS.forEachIndexed { idx, tab ->
          add(buildJsonObject {
            put("properties", buildJsonObject {
              put("sheetId", idx + 1)
              put("title", tab.tabName)
              put("gridProperties", buildJsonObject {
                put("frozenRowCount", 1)
              })
            })
          })
        }
      })
    }.toString()

    val createReq = Request.Builder()
      .url("https://sheets.googleapis.com/v4/spreadsheets")
      .header("Authorization", "Bearer $accessToken")
      .post(createPayload.toRequestBody(jsonMediaType))
      .build()

    val spreadsheetId = httpClient.newCall(createReq).execute().use { resp ->
      val body = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) throw IOException("Failed to create Google Sheet (${resp.code}): $body")
      json.parseToJsonElement(body).jsonObject["spreadsheetId"]?.jsonPrimitive?.content
        ?: throw IOException("Google Sheets did not return a spreadsheetId.")
    }

    // Move spreadsheet into SENA-BAR POS Backups/<Branch>
    val targetFolderId = branchFolderId.ifBlank { rootFolderId }
    if (targetFolderId.isNotBlank()) {
      runCatching {
        val moveReq = Request.Builder()
          .url("https://www.googleapis.com/drive/v3/files/$spreadsheetId?addParents=$targetFolderId&fields=id,parents")
          .header("Authorization", "Bearer $accessToken")
          .patch("{}".toRequestBody(jsonMediaType))
          .build()
        httpClient.newCall(moveReq).execute().close()
      }
    }

    // Populate headers across all tabs in a single batchUpdate
    val headerData = buildJsonObject {
      put("valueInputOption", "RAW")
      put("data", buildJsonArray {
        SheetsRowMapper.ALL_TABS.forEach { tab ->
          add(buildJsonObject {
            put("range", "'${tab.tabName}'!A1")
            put("values", buildJsonArray {
              add(buildJsonArray { tab.headers.forEach { add(JsonPrimitive(it)) } })
            })
          })
        }
      })
    }.toString()

    val headerReq = Request.Builder()
      .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values:batchUpdate")
      .header("Authorization", "Bearer $accessToken")
      .post(headerData.toRequestBody(jsonMediaType))
      .build()

    httpClient.newCall(headerReq).execute().use { resp ->
      if (!resp.isSuccessful) {
        throw IOException("Failed to initialize sheet headers (${resp.code}): ${resp.body?.string()}")
      }
    }

    CreatedBranchSheet(
      folderId = targetFolderId,
      spreadsheetId = spreadsheetId,
      spreadsheetTitle = sheetTitle,
      folderPath = folderPath
    )
  }

  private fun findOrCreateDriveFolder(
    accessToken: String,
    folderName: String,
    parentId: String?
  ): String {
    val escapedName = folderName.replace("'", "\\'")
    val query = buildString {
      append("mimeType='application/vnd.google-apps.folder' and trashed=false and name='$escapedName'")
      if (!parentId.isNullOrBlank()) {
        append(" and '$parentId' in parents")
      }
    }
    val encodedQuery = URLEncoder.encode(query, "UTF-8")
    val searchReq = Request.Builder()
      .url("https://www.googleapis.com/drive/v3/files?q=$encodedQuery&fields=files(id,name)&pageSize=1")
      .header("Authorization", "Bearer $accessToken")
      .get()
      .build()

    val existingId = runCatching {
      httpClient.newCall(searchReq).execute().use { resp ->
        if (!resp.isSuccessful) return@use ""
        val body = resp.body?.string().orEmpty()
        val files = json.parseToJsonElement(body).jsonObject["files"]?.jsonArray ?: return@use ""
        files.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.content.orEmpty()
      }
    }.getOrDefault("")

    if (existingId.isNotBlank()) return existingId

    val payload = buildJsonObject {
      put("name", folderName)
      put("mimeType", "application/vnd.google-apps.folder")
      if (!parentId.isNullOrBlank()) {
        put("parents", buildJsonArray { add(JsonPrimitive(parentId)) })
      }
    }.toString()

    val createReq = Request.Builder()
      .url("https://www.googleapis.com/drive/v3/files?fields=id")
      .header("Authorization", "Bearer $accessToken")
      .post(payload.toRequestBody(jsonMediaType))
      .build()

    return httpClient.newCall(createReq).execute().use { resp ->
      if (!resp.isSuccessful) return ""
      val body = resp.body?.string().orEmpty()
      runCatching { json.parseToJsonElement(body).jsonObject["id"]?.jsonPrimitive?.content }.getOrNull().orEmpty()
    }
  }

  suspend fun appendRow(
    accessToken: String,
    spreadsheetId: String,
    tabName: String,
    row: List<String>
  ) = withContext(Dispatchers.IO) {
    val encodedRange = URLEncoder.encode("'$tabName'!A1", "UTF-8")
    val payload = buildJsonObject {
      put("values", buildJsonArray {
        add(buildJsonArray { row.forEach { add(JsonPrimitive(it)) } })
      })
    }.toString()

    val req = Request.Builder()
      .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values/$encodedRange:append?valueInputOption=USER_ENTERED&insertDataOption=INSERT_ROWS")
      .header("Authorization", "Bearer $accessToken")
      .post(payload.toRequestBody(jsonMediaType))
      .build()

    httpClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) {
        throw IOException("Sheets append failed on $tabName (${resp.code}): ${resp.body?.string()}")
      }
    }
  }

  /**
   * Upserts a row by matching primary ID in Column A, or appends if not yet present.
   * Used for Products, Users, BranchSummary, and Sales/Expenses status transitions (never deletes).
   */
  suspend fun upsertRowById(
    accessToken: String,
    spreadsheetId: String,
    tabName: String,
    primaryId: String,
    row: List<String>
  ) = withContext(Dispatchers.IO) {
    val existingIds = readColumnA(accessToken, spreadsheetId, tabName)
    val matchRowIndex = existingIds.indexOfFirst { it == primaryId } // 0-based; row 0 is header
    if (matchRowIndex <= 0) {
      appendRow(accessToken, spreadsheetId, tabName, row)
      return@withContext
    }

    val sheetRowNumber = matchRowIndex + 1 // 1-based Sheets row
    val encodedRange = URLEncoder.encode("'$tabName'!A$sheetRowNumber", "UTF-8")
    val payload = buildJsonObject {
      put("values", buildJsonArray {
        add(buildJsonArray { row.forEach { add(JsonPrimitive(it)) } })
      })
    }.toString()

    val req = Request.Builder()
      .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values/$encodedRange?valueInputOption=USER_ENTERED")
      .header("Authorization", "Bearer $accessToken")
      .put(payload.toRequestBody(jsonMediaType))
      .build()

    httpClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) {
        throw IOException("Sheets update failed on $tabName row $sheetRowNumber (${resp.code}): ${resp.body?.string()}")
      }
    }
  }

  suspend fun readTabRows(
    accessToken: String,
    spreadsheetId: String,
    tabName: String
  ): List<List<String>> = withContext(Dispatchers.IO) {
    val encodedRange = URLEncoder.encode("'$tabName'!A2:Z", "UTF-8")
    val req = Request.Builder()
      .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values/$encodedRange")
      .header("Authorization", "Bearer $accessToken")
      .get()
      .build()

    httpClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) {
        throw IOException("Sheets read failed on $tabName (${resp.code}): ${resp.body?.string()}")
      }
      val body = resp.body?.string().orEmpty()
      val root: JsonObject = json.parseToJsonElement(body).jsonObject
      val values: JsonArray = root["values"]?.jsonArray ?: return@withContext emptyList()
      values.map { rowElem ->
        rowElem.jsonArray.map { cell -> cell.jsonPrimitive.content }
      }
    }
  }

  private fun readColumnA(
    accessToken: String,
    spreadsheetId: String,
    tabName: String
  ): List<String> {
    val encodedRange = URLEncoder.encode("'$tabName'!A:A", "UTF-8")
    val req = Request.Builder()
      .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values/$encodedRange")
      .header("Authorization", "Bearer $accessToken")
      .get()
      .build()

    return httpClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return emptyList()
      val body = resp.body?.string().orEmpty()
      val root = json.parseToJsonElement(body).jsonObject
      val values = root["values"]?.jsonArray ?: return emptyList()
      values.map { rowElem ->
        val arr = rowElem.jsonArray
        if (arr.isNotEmpty()) arr[0].jsonPrimitive.content else ""
      }
    }
  }
}
