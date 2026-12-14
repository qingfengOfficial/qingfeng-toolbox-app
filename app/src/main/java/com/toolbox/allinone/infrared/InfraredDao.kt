package com.toolbox.allinone.infrared

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface RemoteControllerDao {
    @Query("SELECT * FROM remote_controllers ORDER BY favorite DESC, updatedAt DESC, name ASC")
    suspend fun getAll(): List<RemoteControllerEntity>
    @Query("SELECT * FROM remote_controllers WHERE id = :id LIMIT 1")
    suspend fun find(id: Long): RemoteControllerEntity?
    @Query("SELECT * FROM remote_controllers WHERE name LIKE '%' || :query || '%' OR brand LIKE '%' || :query || '%' OR deviceType LIKE '%' || :query || '%' ORDER BY favorite DESC, name ASC")
    suspend fun search(query: String): List<RemoteControllerEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RemoteControllerEntity): Long
    @Query("UPDATE remote_controllers SET favorite = :favorite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean, updatedAt: Long = System.currentTimeMillis())
    @Query("UPDATE remote_controllers SET name = :name, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: Long, name: String, updatedAt: Long = System.currentTimeMillis())
    @Query("DELETE FROM remote_controllers WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface RemoteKeyDao {
    @Query("SELECT * FROM remote_keys WHERE controllerId = :controllerId ORDER BY sortOrder ASC, id ASC")
    suspend fun getForController(controllerId: Long): List<RemoteKeyEntity>
    @Query("SELECT * FROM remote_keys WHERE id = :id LIMIT 1")
    suspend fun find(id: Long): RemoteKeyEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RemoteKeyEntity): Long
    @Query("DELETE FROM remote_keys WHERE controllerId = :controllerId")
    suspend fun deleteForController(controllerId: Long)
    @Query("DELETE FROM remote_keys WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface IrMacroDao {
    @Query("SELECT * FROM ir_macros ORDER BY updatedAt DESC")
    suspend fun getAll(): List<IrMacroEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: IrMacroEntity): Long
    @Query("DELETE FROM ir_macros WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface IrHistoryDao {
    @Insert
    suspend fun add(item: IrHistoryEntity)
    @Query("SELECT * FROM ir_history ORDER BY sentAt DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<IrHistoryEntity>
    @Query("DELETE FROM ir_history")
    suspend fun clear()
}
