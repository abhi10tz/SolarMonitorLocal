package com.solarmonitor.local.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface PowerSampleDao {

    @Insert
    suspend fun insertAll(samples: List<PowerSample>)

    @Query("SELECT * FROM power_samples WHERE serial IN (:serials) AND timeMillis >= :since ORDER BY timeMillis ASC")
    suspend fun samplesSince(serials: List<String>, since: Long): List<PowerSample>

    @Query("SELECT * FROM power_samples WHERE serial IN (:serials) AND timeMillis >= :from AND timeMillis < :to ORDER BY timeMillis ASC")
    suspend fun samplesBetween(serials: List<String>, from: Long, to: Long): List<PowerSample>

    @Query("SELECT DISTINCT serial FROM power_samples")
    suspend fun distinctSerials(): List<String>

    @Query("DELETE FROM power_samples WHERE serial NOT IN (:keep)")
    suspend fun deleteSerialsNotIn(keep: List<String>)

    /** TTL prune: drop everything older than [cutoff] (realtime-first app). */
    @Query("DELETE FROM power_samples WHERE timeMillis < :cutoff")
    suspend fun pruneOlderThan(cutoff: Long): Int
}