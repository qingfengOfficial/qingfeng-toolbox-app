package com.toolbox.allinone.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface PreviewUsageDao {
    @Insert
    suspend fun insert(entity: PreviewUsageEntity)

    @Query("SELECT * FROM preview_usage WHERE startedAt BETWEEN :start AND :end ORDER BY startedAt ASC")
    suspend fun between(start: Long, end: Long): List<PreviewUsageEntity>
}
