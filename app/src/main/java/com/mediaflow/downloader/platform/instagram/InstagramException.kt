package com.mediaflow.downloader.platform.instagram

sealed class InstagramException(message: String, cause: Throwable? = null) : Exception(message, cause) {

    class InvalidUrl(url: String) : InstagramException(
        "Invalid Instagram URL: The link format is not recognized. Please provide a direct post, reel, photo, or story link."
    )

    class PrivateContent(username: String? = null) : InstagramException(
        if (username != null) {
            "Content is private: @$username's account is private. Only public Instagram content can be downloaded."
        } else {
            "Content is private: This Instagram account is private. Only public Instagram content can be downloaded."
        }
    )

    class LoginRequired : InstagramException(
        "Authentication required: Instagram requires an active login to view this content, or the content has been age-restricted."
    )

    class ContentUnavailable : InstagramException(
        "Content unavailable: This Instagram post or reel could not be found. It may have been deleted or removed by the author."
    )

    class StoryExpired(username: String? = null) : InstagramException(
        if (username != null) {
            "Story expired: The story from @$username is no longer available (Instagram stories expire after 24 hours)."
        } else {
            "Story expired: This Instagram story has expired or is no longer accessible."
        }
    )

    class RateLimited : InstagramException(
        "Instagram rate limit reached: Instagram is temporarily throttling requests from this network. Please wait a few moments and try again."
    )

    class MediaStreamNotFound : InstagramException(
        "Media stream not found: Could not find any downloadable video or image stream for this Instagram post."
    )

    class NetworkError(detail: String, cause: Throwable? = null) : InstagramException(
        "Network connection error: $detail. Please check your internet connection and try again.",
        cause
    )

    class ExtractionFailed(detail: String, cause: Throwable? = null) : InstagramException(
        "Instagram extraction failed: $detail",
        cause
    )
}
