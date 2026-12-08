package com.example.ota

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import com.example.util.Constants
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long
)

sealed interface OtaUpdateState {
    data object Idle : OtaUpdateState
    data object Checking : OtaUpdateState
    data class UpToDate(val currentVersion: String, val latestTag: String?) : OtaUpdateState
    data class UpdateAvailable(val release: ReleaseInfo) : OtaUpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float, val downloadedBytes: Long, val totalBytes: Long) : OtaUpdateState
    data class ReadyToInstall(val release: ReleaseInfo, val apkFile: File) : OtaUpdateState
    data class Error(val message: String) : OtaUpdateState
}

sealed interface DownloadEvent {
    data class Progress(val progress: Float, val downloadedBytes: Long, val totalBytes: Long) : DownloadEvent
    data class Completed(val file: File) : DownloadEvent
    data class Failed(val reason: String) : DownloadEvent
}

class ApkUpdaterManager(private val context: Context) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val apiService: GitHubApiService = Retrofit.Builder()
        .baseUrl(Constants.GITHUB_API_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GitHubApiService::class.java)

    private val downloadManager: DownloadManager? =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager

    fun getDeterministicUpdateFile(): File? {
        val destDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        return File(destDir, Constants.UPDATE_APK_FILE_NAME)
    }

    /**
     * Checks whether the deterministic update APK (`AudioMate-update.apk`) already exists,
     * is non-empty, matches our package name, and represents a valid newer version (matching [targetTag] if provided).
     */
    fun findReadyCachedApk(targetTag: String? = null, expectedSizeBytes: Long = 0L): File? {
        val candidate = getDeterministicUpdateFile() ?: return null
        if (!candidate.exists() || !candidate.isFile || candidate.length() <= 0L) {
            return null
        }
        if (expectedSizeBytes > 0L && candidate.length() != expectedSizeBytes) {
            return null
        }

        val pm = context.packageManager
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(candidate.absolutePath, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(candidate.absolutePath, 0)
            }
        }.getOrNull() ?: return null

        if (pkgInfo.packageName != context.packageName) {
            return null
        }

        val archiveVersionName = pkgInfo.versionName.orEmpty()
        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(pkgInfo)
        val isNewerThanInstalled = (archiveVersionName.isNotBlank() &&
            VersionComparator.isNewerVersion(archiveVersionName, BuildConfig.VERSION_NAME)) ||
            archiveVersionCode > BuildConfig.VERSION_CODE

        if (!isNewerThanInstalled) {
            return null
        }

        if (!targetTag.isNullOrBlank()) {
            if (archiveVersionName.isBlank() || !VersionComparator.isSameVersion(archiveVersionName, targetTag)) {
                return null
            }
        }

        return candidate
    }

    suspend fun checkLatestRelease(owner: String, repo: String): OtaUpdateState = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        if (cleanOwner.isBlank() || cleanRepo.isBlank()) {
            return@withContext OtaUpdateState.Error("Configure a valid GitHub owner and repository.")
        }

        runCatching {
            val response = apiService.getLatestRelease(cleanOwner, cleanRepo)
            if (!response.isSuccessful) {
                return@withContext when (response.code()) {
                    404 -> OtaUpdateState.Error("No published releases found for $cleanOwner/$cleanRepo.")
                    403 -> OtaUpdateState.Error("GitHub API rate limit reached. Try again later.")
                    else -> OtaUpdateState.Error("GitHub API error (${response.code()}).")
                }
            }
            val dto = response.body()
                ?: return@withContext OtaUpdateState.Error("Empty response from GitHub Releases.")

            val apkAsset = dto.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            val releaseInfo = ReleaseInfo(
                tagName = dto.tagName,
                title = dto.name?.takeIf { it.isNotBlank() } ?: dto.tagName,
                releaseNotes = dto.body?.takeIf { it.isNotBlank() } ?: "No release notes provided.",
                htmlUrl = dto.htmlUrl ?: "https://github.com/$cleanOwner/$cleanRepo/releases",
                apkName = apkAsset?.name,
                apkDownloadUrl = apkAsset?.browserDownloadUrl,
                apkSizeBytes = apkAsset?.size ?: 0L
            )

            if (VersionComparator.isNewerVersion(dto.tagName, BuildConfig.VERSION_NAME)) {
                val cachedApk = findReadyCachedApk(
                    targetTag = releaseInfo.tagName,
                    expectedSizeBytes = releaseInfo.apkSizeBytes
                )
                if (cachedApk != null) {
                    OtaUpdateState.ReadyToInstall(releaseInfo, cachedApk)
                } else {
                    OtaUpdateState.UpdateAvailable(releaseInfo)
                }
            } else {
                OtaUpdateState.UpToDate(
                    currentVersion = BuildConfig.VERSION_NAME,
                    latestTag = dto.tagName
                )
            }
        }.getOrElse { error ->
            OtaUpdateState.Error(error.localizedMessage ?: "Network check failed.")
        }
    }

    fun downloadApk(release: ReleaseInfo): Flow<DownloadEvent> = flow {
        val cachedApk = findReadyCachedApk(
            targetTag = release.tagName,
            expectedSizeBytes = release.apkSizeBytes
        )
        if (cachedApk != null) {
            emit(DownloadEvent.Progress(1f, cachedApk.length(), cachedApk.length()))
            emit(DownloadEvent.Completed(cachedApk))
            return@flow
        }

        val url = release.apkDownloadUrl
        val dm = downloadManager
        if (url.isNullOrBlank() || dm == null) {
            emit(DownloadEvent.Failed("Release contains no downloadable APK asset."))
            return@flow
        }

        val targetFile = getDeterministicUpdateFile()
        if (targetFile == null) {
            emit(DownloadEvent.Failed("External app downloads directory unavailable."))
            return@flow
        }
        if (targetFile.exists()) {
            targetFile.delete()
        }

        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("AudioMate ${release.tagName}")
            .setDescription("Downloading OTA update package")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setMimeType("application/vnd.android.package-archive")
            .setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                Constants.UPDATE_APK_FILE_NAME
            )

        val downloadId = dm.enqueue(request)

        var active = true
        while (active) {
            val query = DownloadManager.Query().setFilterById(downloadId)
            val cursor: Cursor? = dm.query(query)
            if (cursor != null && cursor.moveToFirst()) {
                val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val downloadedIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)

                val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else DownloadManager.STATUS_FAILED
                val downloaded = if (downloadedIdx >= 0) cursor.getLong(downloadedIdx) else 0L
                val total = if (totalIdx >= 0) cursor.getLong(totalIdx) else release.apkSizeBytes

                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        cursor.close()
                        emit(DownloadEvent.Progress(1f, total.coerceAtLeast(downloaded), total.coerceAtLeast(downloaded)))
                        emit(DownloadEvent.Completed(targetFile))
                        active = false
                    }
                    DownloadManager.STATUS_FAILED -> {
                        val reasonIdx = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                        val reason = if (reasonIdx >= 0) cursor.getInt(reasonIdx) else -1
                        cursor.close()
                        emit(DownloadEvent.Failed("Download failed (code $reason)."))
                        active = false
                    }
                    else -> {
                        cursor.close()
                        val fraction = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                        emit(DownloadEvent.Progress(fraction, downloaded, total))
                        delay(250)
                    }
                }
            } else {
                cursor?.close()
                emit(DownloadEvent.Failed("Download cancelled or removed."))
                active = false
            }
        }
    }.flowOn(Dispatchers.IO)

    fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesPermissionIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createInstallApkIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
