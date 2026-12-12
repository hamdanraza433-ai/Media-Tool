package com.mediaflow.downloader

import android.app.Application
import com.mediaflow.downloader.data.database.AppDatabase
import com.mediaflow.downloader.data.repository.DownloadRepository
import com.mediaflow.downloader.downloader.DownloadManager
import com.mediaflow.downloader.downloader.RealMediaDownloader
import com.mediaflow.downloader.domain.detector.DefaultPlatformDetector
import com.mediaflow.downloader.domain.detector.PlatformDetector
import com.mediaflow.downloader.domain.extractor.ExtractorRegistry
import com.mediaflow.downloader.platform.facebook.FacebookExtractor
import com.mediaflow.downloader.platform.generic.GenericExtractor
import com.mediaflow.downloader.platform.instagram.InstagramExtractor
import com.mediaflow.downloader.platform.pinterest.PinterestExtractor
import com.mediaflow.downloader.platform.reddit.RedditExtractor
import com.mediaflow.downloader.platform.tiktok.TikTokExtractor
import com.mediaflow.downloader.platform.twitter.TwitterExtractor
import com.mediaflow.downloader.platform.youtube.YouTubeExtractor
import com.mediaflow.downloader.util.ClipboardHelper

class MediaFlowApplication : Application() {

    lateinit var platformDetector: PlatformDetector
        private set

    lateinit var extractorRegistry: ExtractorRegistry
        private set

    lateinit var database: AppDatabase
        private set

    lateinit var downloadRepository: DownloadRepository
        private set

    lateinit var downloadManager: DownloadManager
        private set

    lateinit var clipboardHelper: ClipboardHelper
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        platformDetector = DefaultPlatformDetector()

        extractorRegistry = ExtractorRegistry(
            listOf(
                YouTubeExtractor(),
                TwitterExtractor(),
                TikTokExtractor(),
                InstagramExtractor(),
                RedditExtractor(),
                PinterestExtractor(),
                FacebookExtractor(),
                GenericExtractor()
            )
        )

        database = AppDatabase.getInstance(this)
        downloadRepository = DownloadRepository(this, database.downloadDao())
        val realDownloader = RealMediaDownloader(this)
        downloadManager = DownloadManager(this, downloadRepository, realDownloader)
        clipboardHelper = ClipboardHelper(this, platformDetector)
    }

    companion object {
        lateinit var instance: MediaFlowApplication
            private set
    }
}
