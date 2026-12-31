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

    @Query("SELECT * FROM preview_usage WHERE usageType = 'media' AND startedAt BETWEEN :start AND :end ORDER BY startedAt ASC")
    suspend fun mediaSessionsBetween(start: Long, end: Long): List<PreviewUsageEntity>

    /** R106：清除本机音乐播放会话（听歌画像/报告数据源），不影响阅读记录。 */
    @Query("DELETE FROM preview_usage WHERE usageType = 'media'")
    suspend fun deleteMediaSessions(): Int
}
