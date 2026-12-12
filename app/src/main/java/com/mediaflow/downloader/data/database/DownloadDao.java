package com.mediaflow.downloader.data.database;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

@Dao
public interface DownloadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(DownloadRecord record);

    @Update
    void update(DownloadRecord record);

    @Delete
    void delete(DownloadRecord record);

    @Query("DELETE FROM downloads WHERE id = :id")
    void deleteById(long id);

    @Query("SELECT * FROM downloads ORDER BY timestamp DESC")
    List<DownloadRecord> getAll();

    @Query("SELECT * FROM downloads ORDER BY timestamp DESC LIMIT :limit")
    List<DownloadRecord> getRecent(int limit);

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    DownloadRecord getById(long id);

    @Query("SELECT * FROM downloads WHERE originalUrl = :url LIMIT 1")
    DownloadRecord getByUrl(String url);

    @Query("SELECT * FROM downloads WHERE status = :status")
    List<DownloadRecord> getByStatus(String status);

    @Query("DELETE FROM downloads WHERE status = :status")
    void deleteByStatus(String status);

    @Query("DELETE FROM downloads")
    void deleteAll();
}
