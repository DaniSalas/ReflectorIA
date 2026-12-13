package com.danielsalas.reflectorai.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Telephony
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.danielsalas.reflectorai.data.local.AppDatabase
import com.danielsalas.reflectorai.data.local.IndexedItem
import com.danielsalas.reflectorai.util.PermissionsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DataIndexingWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    private val indexedItemDao = AppDatabase.getInstance(context).indexedItemDao()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val packageManager = applicationContext.packageManager

            if (PermissionsManager.canReadMedia(applicationContext)) {
                indexMedia(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "photo")
                indexMedia(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "video")
            }

            if (PermissionsManager.canReadContacts(applicationContext)) indexContacts()
            if (PermissionsManager.canReadSms(applicationContext)) indexSms()

            val appsPermission = ContextCompat.checkSelfPermission(
                applicationContext,
                "android.permission.QUERY_ALL_PACKAGES"
            ) == PackageManager.PERMISSION_GRANTED
            if (appsPermission) {
                indexedItemDao.deleteBySourceType("app")
                val apps = packageManager.getInstalledApplications(0).map { app ->
                    val packageName = app.packageName
                    IndexedItem(
                        sourceKey = packageName,
                        sourceType = "app",
                        title = app.loadLabel(packageManager).toString(),
                        content = packageName
                    )
                }
                apps.chunked(BATCH_SIZE).forEach { indexedItemDao.insertAll(it) }
            }

            Result.success()
        } catch (exception: Exception) {
            Result.failure(
                workDataOf("error" to (exception.message ?: "Error al leer datos del dispositivo."))
            )
        }
    }

    private suspend fun indexMedia(uri: android.net.Uri, type: String) {
        val permission = if (type == "photo") {
            "android.permission.READ_MEDIA_IMAGES"
        } else {
            "android.permission.READ_MEDIA_VIDEO"
        }
        val canRead = if (android.os.Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(applicationContext, permission) ==
                PackageManager.PERMISSION_GRANTED ||
                (android.os.Build.VERSION.SDK_INT >= 34 &&
                    ContextCompat.checkSelfPermission(
                        applicationContext,
                        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
                    ) == PackageManager.PERMISSION_GRANTED)
        } else {
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
        if (!canRead) return

        indexedItemDao.deleteBySourceType(type)
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_ADDED
        )
        val pending = ArrayList<IndexedItem>(BATCH_SIZE)
        val cursor = applicationContext.contentResolver.query(uri, projection, null, null, null)
            ?: throw IllegalStateException("El proveedor de archivos no devolvio resultados.")
        cursor.use {
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            while (cursor.moveToNext()) {
                val itemId = cursor.getLong(idColumn)
                pending.add(
                    IndexedItem(
                        sourceKey = "$type:$itemId",
                        sourceType = type,
                        title = cursor.getString(nameColumn).orEmpty(),
                        content = cursor.getString(mimeColumn).orEmpty(),
                        capturedAt = cursor.getLong(dateColumn) * 1000
                    )
                )
                if (pending.size == BATCH_SIZE) {
                    indexedItemDao.insertAll(pending.toList())
                    pending.clear()
                }
            }
        }
        if (pending.isNotEmpty()) indexedItemDao.insertAll(pending)
    }

    private suspend fun indexContacts() {
        indexedItemDao.deleteBySourceType("contact")
        val pending = ArrayList<IndexedItem>(BATCH_SIZE)
        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME
        )
        val cursor = applicationContext.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            projection,
            null,
            null,
            null
        ) ?: throw IllegalStateException("El proveedor de contactos no devolvio resultados.")
        cursor.use {
            val idColumn = cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameColumn).orEmpty()
                pending.add(
                    IndexedItem(
                        sourceKey = "contact:${cursor.getString(idColumn)}",
                        sourceType = "contact",
                        title = name,
                        content = name
                    )
                )
                if (pending.size == BATCH_SIZE) {
                    indexedItemDao.insertAll(pending.toList())
                    pending.clear()
                }
            }
        }
        if (pending.isNotEmpty()) indexedItemDao.insertAll(pending)
    }

    private suspend fun indexSms() {
        indexedItemDao.deleteBySourceType("sms")
        val pending = ArrayList<IndexedItem>(BATCH_SIZE)
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val cursor = applicationContext.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            projection,
            null,
            null,
            "${Telephony.Sms.DATE} DESC"
        ) ?: throw IllegalStateException("El proveedor de SMS no devolvio resultados.")
        cursor.use {
            val idColumn = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
            val addressColumn = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyColumn = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateColumn = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (cursor.moveToNext()) {
                val address = cursor.getString(addressColumn).orEmpty()
                val body = cursor.getString(bodyColumn).orEmpty()
                pending.add(
                    IndexedItem(
                        sourceKey = "sms:${cursor.getString(idColumn)}",
                        sourceType = "sms",
                        title = address,
                        content = body,
                        capturedAt = cursor.getLong(dateColumn)
                    )
                )
                if (pending.size == BATCH_SIZE) {
                    indexedItemDao.insertAll(pending.toList())
                    pending.clear()
                }
            }
        }
        if (pending.isNotEmpty()) indexedItemDao.insertAll(pending)
    }

    companion object {
        const val UNIQUE_WORK_NAME = "personal_data_indexing"
        private const val BATCH_SIZE = 200
    }
}
