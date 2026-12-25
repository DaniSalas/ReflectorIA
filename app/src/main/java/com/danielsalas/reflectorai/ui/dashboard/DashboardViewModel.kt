package com.danielsalas.reflectorai.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.danielsalas.reflectorai.data.local.CreatureDao
import com.danielsalas.reflectorai.data.local.CreatureDNA
import com.danielsalas.reflectorai.data.local.IndexedItemDao
import com.danielsalas.reflectorai.service.DataIndexingWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    creatureDao: CreatureDao,
    indexedItemDao: IndexedItemDao,
    @ApplicationContext context: Context
) : ViewModel() {
    private val appContext = context

    val creatureDna: Flow<CreatureDNA?> = creatureDao.getDna()
    val indexedItemCount: Flow<Int> = indexedItemDao.observeCount()

    fun triggerIndexing() {
        val request = OneTimeWorkRequestBuilder<DataIndexingWorker>().build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            DataIndexingWorker.UNIQUE_WORK_NAME,
            androidx.work.ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
