package com.openpal.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class InstalledApp(val pkg: String, val label: String)

/** Launchable apps on the device, with lazily loaded & cached icons. */
object AppCatalog {
    private val _apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val apps: StateFlow<List<InstalledApp>> = _apps
    private val labels = ConcurrentHashMap<String, String>()
    private val icons = ConcurrentHashMap<String, ImageBitmap>()
    private lateinit var pm: PackageManager
    private var ownPkg = ""

    suspend fun load(context: Context) = withContext(Dispatchers.IO) {
        pm = context.packageManager
        ownPkg = context.packageName
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != ownPkg }
            .distinctBy { it.first }
            .map { InstalledApp(it.first, it.second) }
            .sortedBy { it.label.lowercase() }
        list.forEach { labels[it.pkg] = it.label }
        _apps.value = list
    }

    fun init(context: Context) { if (!::pm.isInitialized) { pm = context.packageManager; ownPkg = context.packageName } }

    fun isInstalled(pkg: String) = labels.containsKey(pkg)

    fun label(pkg: String): String = labels[pkg] ?: runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().also { labels[pkg] = it }
    }.getOrElse { prettyFallback(pkg) }

    fun icon(pkg: String): ImageBitmap? = icons[pkg] ?: runCatching {
        pm.getApplicationIcon(pkg).toBitmap(144).asImageBitmap().also { icons[pkg] = it }
    }.getOrNull()

    private fun prettyFallback(pkg: String): String =
        pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }

    private fun Drawable.toBitmap(size: Int): Bitmap {
        if (this is BitmapDrawable && bitmap != null) return Bitmap.createScaledBitmap(bitmap, size, size, true)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        setBounds(0, 0, size, size)
        draw(c)
        return bmp
    }
}
