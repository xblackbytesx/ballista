package com.xblackbytesx.ballista.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.MediaStore
import androidx.core.net.toUri
import com.xblackbytesx.ballista.settings.Folder
import java.util.UUID

/** A folder Ballista offers to create, filled with matching apps (decision 20). */
enum class Suggestion { COMMUNICATION, BROWSERS, ENTERTAINMENT, TOOLS }

/**
 * Fills suggested folders from what the phone itself knows: the category
 * each app declares and which apps handle which intents. No package-name
 * lists, so it works the same for F-Droid apps and anything else. The
 * owner picks which suggestions to create and edits them afterwards.
 */
class FolderSuggestions(private val context: Context) {
    private val pm = context.packageManager

    /** What the phone says about one package, gathered once per suggestion run. */
    data class Facts(
        val category: Int,
        val browser: Boolean,
        val messaging: Boolean,
        val tool: Boolean,
    )

    fun build(kind: Suggestion, name: String, catalog: AppCatalog): Folder {
        val apps = catalog.visible.filter { it.profile == ProfileKind.MAIN }
        val handlers = Handlers(
            browsers = packagesFor(Intent(Intent.ACTION_VIEW, "https://example.org".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)),
            messaging = packagesFor(Intent(Intent.ACTION_SENDTO, "smsto:".toUri())) +
                packagesFor(Intent(Intent.ACTION_SENDTO, "mailto:".toUri())) +
                packagesFor(Intent(Intent.ACTION_DIAL)),
            tools = packagesFor(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)) +
                packagesFor(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FILES)) +
                packagesFor(Intent(MediaStore.ACTION_IMAGE_CAPTURE)),
        )
        val facts = apps.associate { it.component.packageName to factsOf(it.component.packageName, handlers) }
        val members = apps.filter { matches(kind, facts[it.component.packageName]!!) }.map { it.id }.distinct()
        val defaultPkg = when (kind) {
            Suggestion.BROWSERS -> defaultHandler(Intent(Intent.ACTION_VIEW, "https://example.org".toUri()))
            Suggestion.COMMUNICATION -> defaultHandler(Intent(Intent.ACTION_SENDTO, "smsto:".toUri()))
            else -> null
        }
        val cover = defaultPkg?.let { pkg -> apps.firstOrNull { it.component.packageName == pkg }?.id }?.takeIf { it in members }
        return Folder(id = UUID.randomUUID().toString(), name = name, apps = members, cover = cover)
    }

    private data class Handlers(val browsers: Set<String>, val messaging: Set<String>, val tools: Set<String>)

    private fun factsOf(pkg: String, h: Handlers): Facts {
        val category = try {
            pm.getApplicationInfo(pkg, 0).category
        } catch (_: PackageManager.NameNotFoundException) {
            ApplicationInfo.CATEGORY_UNDEFINED
        }
        return Facts(category, pkg in h.browsers, pkg in h.messaging, pkg in h.tools)
    }

    private fun packagesFor(intent: Intent): Set<String> = try {
        pm.queryIntentActivities(intent, PackageManager.MATCH_ALL).mapNotNull { it.activityInfo?.packageName }.toSet()
    } catch (_: RuntimeException) {
        emptySet()
    }

    /** The package the system opens [intent] with, or null when it would ask. */
    private fun defaultHandler(intent: Intent): String? =
        pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName?.takeUnless { it == "android" }

    companion object {
        /** Pure, so it can be tested without a phone. */
        fun matches(kind: Suggestion, f: Facts): Boolean = when (kind) {
            Suggestion.BROWSERS -> f.browser
            Suggestion.COMMUNICATION -> f.messaging || f.category == ApplicationInfo.CATEGORY_SOCIAL
            Suggestion.ENTERTAINMENT -> !f.browser && f.category in setOf(
                ApplicationInfo.CATEGORY_GAME,
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE,
                ApplicationInfo.CATEGORY_NEWS,
            )
            Suggestion.TOOLS -> !f.browser && !f.messaging && (
                f.tool ||
                    f.category == ApplicationInfo.CATEGORY_PRODUCTIVITY ||
                    f.category == ApplicationInfo.CATEGORY_ACCESSIBILITY
                )
        }
    }
}
