package com.mediaflow.downloader.data.database;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "downloads")
public class DownloadRecord {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public String originalUrl;
    public String title;
    public String thumbnailUrl;
    public String platform;
    public String fileName;
    public String fileType;
    public String quality;
    public String localUri;
    public String status;
    public long totalBytes;
    public long downloadedBytes;
    public String errorMessage;
    public long timestamp;

    public DownloadRecord() {
        this.timestamp = System.currentTimeMillis();
        this.status = "QUEUED";
    }

    @androidx.room.Ignore
    public DownloadRecord(String originalUrl, String title, String thumbnailUrl,
                          String platform, String fileName, String fileType,
                          String quality, String localUri, String status,
                          long totalBytes, long downloadedBytes, String errorMessage) {
        this.originalUrl = originalUrl;
        this.title = title;
        this.thumbnailUrl = thumbnailUrl;
        this.platform = platform;
        this.fileName = fileName;
        this.fileType = fileType;
        this.quality = quality;
        this.localUri = localUri;
        this.status = status;
        this.totalBytes = totalBytes;
        this.downloadedBytes = downloadedBytes;
        this.errorMessage = errorMessage;
        this.timestamp = System.currentTimeMillis();
    }
}
