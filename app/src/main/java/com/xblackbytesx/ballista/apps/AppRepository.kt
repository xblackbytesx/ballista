package com.xblackbytesx.ballista.apps

import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.ensureActive
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.LauncherUserInfo
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import com.xblackbytesx.ballista.settings.Settings
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Every launchable app in every profile, kept current through
 * [LauncherApps.Callback] and the profile broadcasts, never by polling
 * (decision 5). The raw list is reloaded only when packages or profiles
 * change; renames and hiding are applied on top without touching the
 * package manager.
 */
class AppRepository(
    private val context: Context,
    private val scope: CoroutineScope,
    settings: StateFlow<Settings>,
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    private data class Raw(
        val apps: List<RawApp>,
        val profiles: List<Profile>,
        val loaded: Boolean,
    )

    private data class RawApp(
        val key: AppKey,
        val label: String,
        val info: LauncherActivityInfo,
        val profile: ProfileKind,
        val version: Long,
    )

    private val raw = MutableStateFlow(Raw(emptyList(), emptyList(), loaded = false))
    private val infos = ConcurrentHashMap<String, LauncherActivityInfo>()

    /** Bumped per package on every change, so icon caches know to redraw. */
    private val generations = MutableStateFlow<Map<String, Long>>(emptyMap())

    private fun touched(pkg: String?) {
        if (pkg != null) generations.update { it + (pkg to (it[pkg] ?: 0L) + 1L) }
        reload(150)
    }

    /** Goes up whenever [pkg] changes; for an icon pack, which is not an app in the catalog. */
    fun generation(pkg: String): Flow<Long> = generations.map { it[pkg] ?: 0L }.distinctUntilChanged()

    /** The catalog the UI shows. */
    val catalog: StateFlow<AppCatalog> = combine(
        raw,
        settings.map { it.hidden to it.renamed }.distinctUntilChanged(),
    ) { r, (hidden, renamed) -> build(r, hidden, renamed) }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, AppCatalog.EMPTY)

    fun info(id: String): LauncherActivityInfo? = infos[id]

    private var reloadJob: Job? = null

    /** Coalesces bursts (an update fires removed + added + changed). */
    fun reload(debounceMs: Long = 0) {
        reloadJob?.cancel()
        reloadJob = scope.launch(Dispatchers.IO) {
            if (debounceMs > 0) delay(debounceMs)
            try {
                val (loaded, fresh) = load()
                // A newer reload has taken over; its answer must not be overwritten by this one.
                ensureActive()
                infos.keys.retainAll(fresh.keys)
                infos.putAll(fresh)
                raw.value = loaded
            } catch (e: RuntimeException) {
                // A profile vanishing mid-query must never take Home down.
                Log.w(TAG, "reload failed", e)
            }
        }
    }

    private fun load(): Pair<Raw, Map<String, LauncherActivityInfo>> {
        val versions = generations.value
        val profiles = launcherApps.profiles.mapNotNull { profileOf(it) }
        val apps = ArrayList<RawApp>(256)
        val fresh = HashMap<String, LauncherActivityInfo>(256)
        for (p in profiles) {
            if (p.locked && p.kind == ProfileKind.PRIVATE) continue
            for (info in launcherApps.getActivityList(null, p.user)) {
                val key = AppKey(info.componentName.packageName, info.componentName.className, p.serial)
                val version = versions[key.pkg] ?: 0L
                apps += RawApp(key, info.label?.toString().orEmpty().ifBlank { key.pkg }, info, p.kind, version)
                fresh[key.id] = info
            }
        }
        return Raw(apps, profiles, loaded = true) to fresh
    }

    private fun profileOf(user: UserHandle): Profile? {
        val info: LauncherUserInfo? = try {
            launcherApps.getLauncherUserInfo(user)
        } catch (_: SecurityException) {
            null
        }
        val kind = when (info?.userType) {
            UserManager.USER_TYPE_PROFILE_PRIVATE -> ProfileKind.PRIVATE
            UserManager.USER_TYPE_PROFILE_MANAGED -> ProfileKind.WORK
            else -> if (user == android.os.Process.myUserHandle()) ProfileKind.MAIN else ProfileKind.OTHER
        }
        val hiddenWhenLocked = info?.userConfig?.getBoolean(LauncherUserInfo.PRIVATE_SPACE_ENTRYPOINT_HIDDEN, false) ?: false
        return Profile(
            user = user,
            serial = userManager.getSerialNumberForUser(user),
            kind = kind,
            locked = userManager.isQuietModeEnabled(user),
            hiddenWhenLocked = hiddenWhenLocked,
        )
    }

    private fun build(r: Raw, hidden: Set<String>, renamed: Map<String, String>): AppCatalog {
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        fun entry(a: RawApp) = AppEntry(
            key = a.key,
            label = renamed[a.key.id] ?: a.label,
            originalLabel = a.label,
            component = a.info.componentName,
            user = a.info.user,
            profile = a.profile,
            version = a.version,
            hidden = a.key.id in hidden,
        )
        val (priv, rest) = r.apps.partition { it.profile == ProfileKind.PRIVATE }
        val cmp = Comparator<AppEntry> { x, y -> collator.compare(x.label, y.label) }
        return AppCatalog(
            apps = rest.map(::entry).sortedWith(cmp.thenBy { it.profile.ordinal }),
            privateApps = priv.map(::entry).sortedWith(cmp),
            privateSpace = r.profiles.firstOrNull { it.kind == ProfileKind.PRIVATE },
            loaded = r.loaded,
        )
    }

    /**
     * Lock or unlock Private Space. False only when Ballista may not. The
     * system's own answer is no failure: it is false when it first asks for
     * the PIN, which is how unlocking normally goes.
     */
    fun setLocked(profile: Profile, locked: Boolean): Boolean = try {
        userManager.requestQuietModeEnabled(locked, profile.user)
        true
    } catch (e: SecurityException) {
        // Only the default launcher may do this; settings point the way.
        Log.w(TAG, "quiet mode refused", e)
        false
    }

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) = touched(packageName)
        override fun onPackageAdded(packageName: String?, user: UserHandle?) = touched(packageName)
        override fun onPackageChanged(packageName: String?, user: UserHandle?) = touched(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) =
            packageNames.orEmpty().forEach(::touched)
        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = reload(150)
        override fun onPackagesSuspended(packageNames: Array<out String>?, user: UserHandle?) = reload(150)
        override fun onPackagesUnsuspended(packageNames: Array<out String>?, user: UserHandle?) = reload(150)
    }

    private val profileReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) = reload(100)
    }

    fun start() {
        launcherApps.registerCallback(callback, android.os.Handler(android.os.Looper.getMainLooper()))
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_PROFILE_ACCESSIBLE)
            addAction(Intent.ACTION_PROFILE_ADDED)
            addAction(Intent.ACTION_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        context.registerReceiver(profileReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        reload()
    }

    private companion object {
        const val TAG = "Ballista.Apps"
    }
}
