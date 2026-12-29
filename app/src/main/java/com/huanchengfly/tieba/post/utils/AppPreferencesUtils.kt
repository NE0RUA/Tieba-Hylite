package com.huanchengfly.tieba.post.utils

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.utils.ThemeUtil.TRANSLUCENT_THEME_LIGHT
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty


open class AppPreferencesUtils private constructor(ctx: Context) {
    companion object {
        @Volatile
        private var instance: AppPreferencesUtils? = null

        fun getInstance(context: Context): AppPreferencesUtils {
            return instance ?: synchronized(this) {
                instance ?: AppPreferencesUtils(context).also {
                    instance = it
                }
            }
        }
    }

    private val appContext: Context = ctx.applicationContext ?: ctx

    private val preferencesDataStore: DataStore<Preferences>
        get() = appContext.dataStore

    private val coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Volatile
    private var cachedPrefs: Preferences? = null

    init {
        coroutineScope.launch {
            preferencesDataStore.data.collect { prefs ->
                cachedPrefs = prefs
            }
        }
    }

    private fun currentPrefs(): Preferences {
        cachedPrefs?.let { return it }
        return synchronized(this) {
            cachedPrefs ?: runBlocking { preferencesDataStore.data.first() }.also {
                cachedPrefs = it
            }
        }
    }

    private fun updateCache(transform: (MutablePreferences) -> Unit) {
        synchronized(this) {
            val base = cachedPrefs ?: return
            val copy = base.toMutablePreferences()
            transform(copy)
            cachedPrefs = copy
        }
    }

    var userLikeLastRequestUnix by DataStoreDelegates.long(defaultValue = 0L)

    var ignoreBatteryOptimizationsDialog by DataStoreDelegates.boolean(defaultValue = false)

    var autoSign by DataStoreDelegates.boolean(defaultValue = false, key = "auto_sign")

    var autoSignTime by DataStoreDelegates.string(
        defaultValue = "09:00",
        key = "auto_sign_time"
    )

    var blockVideo by DataStoreDelegates.boolean(defaultValue = false)

    var showFollowedOnly by DataStoreDelegates.boolean(defaultValue = false)

    var checkCIUpdate by DataStoreDelegates.boolean(
        defaultValue = false
    )

    var collectThreadSeeLz by DataStoreDelegates.boolean(
        defaultValue = true,
        key = "collect_thread_see_lz"
    )

    var collectThreadDescSort by DataStoreDelegates.boolean(
        defaultValue = false,
        key = "collect_thread_desc_sort"
    )

    var customPrimaryColor by DataStoreDelegates.string(key = "custom_primary_color")

    var customStatusBarFontDark by DataStoreDelegates.boolean(
        defaultValue = false,
        key = "custom_status_bar_font_dark"
    )

    var toolbarPrimaryColor by DataStoreDelegates.boolean(
        defaultValue = false,
        key = "custom_toolbar_primary_color"
    )

    var defaultSortType by DataStoreDelegates.string(
        key = "default_sort_type",
        defaultValue = "0"
    )

    var darkTheme by DataStoreDelegates.string(key = "dark_theme", defaultValue = "grey_dark")

    var doNotUsePhotoPicker by DataStoreDelegates.boolean(defaultValue = false)

    var useDynamicColorTheme by DataStoreDelegates.boolean(defaultValue = false)

    var followSystemNight by DataStoreDelegates.boolean(
        defaultValue = true,
        key = "follow_system_night"
    )

    var fontScale by DataStoreDelegates.float(defaultValue = 1.0f)

    var forumFabFunction by DataStoreDelegates.string(defaultValue = "post")

    var hideBlockedContent by DataStoreDelegates.boolean(defaultValue = false)

    var hideExplore by DataStoreDelegates.boolean(defaultValue = false)

    var defaultStart by DataStoreDelegates.int(defaultValue = 0)

    var hideForumIntroAndStat by DataStoreDelegates.boolean(defaultValue = false)

    var incognitoMode by DataStoreDelegates.boolean(defaultValue = false)

    var hideMedia by DataStoreDelegates.boolean(defaultValue = false)

    var hideReply by DataStoreDelegates.boolean(defaultValue = false)

    var subPostsRedditStyle by DataStoreDelegates.boolean(defaultValue = true)

    var homePageScroll by DataStoreDelegates.boolean(defaultValue = false)

    var homePageShowHistoryForum by DataStoreDelegates.boolean(defaultValue = true)

    var imageDarkenWhenNightMode by DataStoreDelegates.boolean(defaultValue = true)

    var imageLoadType by DataStoreDelegates.string(
        key = "image_load_type",
        defaultValue = "0"
    )

    var imeHeight by DataStoreDelegates.int(defaultValue = 800)

    var liftUpBottomBar by DataStoreDelegates.boolean(defaultValue = true)

    var listItemsBackgroundIntermixed by DataStoreDelegates.boolean(defaultValue = true)

    var listSingle by DataStoreDelegates.boolean(defaultValue = false)

    var littleTail by DataStoreDelegates.string(key = "little_tail")

    var loadPictureWhenScroll by DataStoreDelegates.boolean(defaultValue = true)

    var oldTheme by DataStoreDelegates.string(key = "old_theme")

    var oksignSlowMode by DataStoreDelegates.boolean(
        defaultValue = true,
        key = "oksign_slow_mode"
    )

    var oksignUseOfficialOksign by DataStoreDelegates.boolean(
        defaultValue = true,
        key = "oksign_use_official_oksign"
    )

    var oksignFailAutoStop by DataStoreDelegates.boolean(
        defaultValue = true,
        key = "oksign_fail_auto_stop"
    )

    var picWatermarkType by DataStoreDelegates.string(
        defaultValue = "2",
        key = "pic_watermark_type",
    )

    var postOrReplyWarning by DataStoreDelegates.boolean(defaultValue = true)

    var radius by DataStoreDelegates.int(defaultValue = 8)

    var signDay by DataStoreDelegates.int(defaultValue = -1, key = "sign_day")

    var showBlockTip by DataStoreDelegates.boolean(defaultValue = true)

    var showBothUsernameAndNickname by DataStoreDelegates.boolean(
        defaultValue = false,
        key = "show_both_username_and_nickname"
    )

    var showExperimentalFeatures by DataStoreDelegates.boolean(defaultValue = false)

    var showShortcutInThread by DataStoreDelegates.boolean(defaultValue = true)

    var showTopForumInNormalList by DataStoreDelegates.boolean(
        defaultValue = true,
        key = "show_top_forum_in_normal_list"
    )

    var statusBarDarker by DataStoreDelegates.boolean(
        defaultValue = true,
        key = "status_bar_darker"
    )

    var theme by DataStoreDelegates.string(defaultValue = ThemeUtil.THEME_DEFAULT)

    var translucentBackgroundAlpha by DataStoreDelegates.int(
        defaultValue = 255,
        key = "translucent_background_alpha"
    )

    var translucentBackgroundBlur by DataStoreDelegates.int(key = "translucent_background_blur")

    var translucentBackgroundTheme by DataStoreDelegates.int(
        defaultValue = TRANSLUCENT_THEME_LIGHT,
        key = "translucent_background_theme"
    )

    var translucentThemeBackgroundPath by DataStoreDelegates.string(key = "translucent_theme_background_path")

    var translucentPrimaryColor by DataStoreDelegates.string(key = "translucent_primary_color")

    var useCustomTabs by DataStoreDelegates.boolean(
        defaultValue = true,
        key = "use_custom_tabs"
    )

    var useWebView by DataStoreDelegates.boolean(defaultValue = true, key = "use_webview")

    private object DataStoreDelegates {
        fun int(
            defaultValue: Int = 0,
            key: String? = null
        ) = object : ReadWriteProperty<AppPreferencesUtils, Int> {
            private var cachedKey: Preferences.Key<Int>? = key?.let(::intPreferencesKey)

            private fun prefKey(property: KProperty<*>): Preferences.Key<Int> =
                cachedKey ?: intPreferencesKey(property.name).also { cachedKey = it }

            override fun getValue(thisRef: AppPreferencesUtils, property: KProperty<*>): Int {
                return thisRef.currentPrefs()[prefKey(property)] ?: defaultValue
            }

            override fun setValue(
                thisRef: AppPreferencesUtils,
                property: KProperty<*>,
                value: Int
            ) {
                val targetKey = prefKey(property)
                thisRef.updateCache { it[targetKey] = value }
                thisRef.coroutineScope.launch {
                    thisRef.preferencesDataStore.edit {
                        it[targetKey] = value
                    }
                }
            }
        }

        fun string(
            defaultValue: String? = null,
            key: String? = null
        ) = object : ReadWriteProperty<AppPreferencesUtils, String?> {
            private var cachedKey: Preferences.Key<String>? = key?.let(::stringPreferencesKey)

            private fun prefKey(property: KProperty<*>): Preferences.Key<String> =
                cachedKey ?: stringPreferencesKey(property.name).also { cachedKey = it }

            override fun getValue(thisRef: AppPreferencesUtils, property: KProperty<*>): String? {
                return thisRef.currentPrefs()[prefKey(property)] ?: defaultValue
            }

            override fun setValue(
                thisRef: AppPreferencesUtils,
                property: KProperty<*>,
                value: String?
            ) {
                val targetKey = prefKey(property)
                thisRef.updateCache {
                    if (value == null) {
                        it.remove(targetKey)
                    } else {
                        it[targetKey] = value
                    }
                }
                thisRef.coroutineScope.launch {
                    thisRef.preferencesDataStore.edit {
                        if (value == null) {
                            it.remove(targetKey)
                        } else {
                            it[targetKey] = value
                        }
                    }
                }
            }
        }

        fun float(
            defaultValue: Float = 0F,
            key: String? = null
        ) = object : ReadWriteProperty<AppPreferencesUtils, Float> {
            private var cachedKey: Preferences.Key<Float>? = key?.let(::floatPreferencesKey)

            private fun prefKey(property: KProperty<*>): Preferences.Key<Float> =
                cachedKey ?: floatPreferencesKey(property.name).also { cachedKey = it }

            override fun getValue(thisRef: AppPreferencesUtils, property: KProperty<*>): Float {
                return thisRef.currentPrefs()[prefKey(property)] ?: defaultValue
            }

            override fun setValue(
                thisRef: AppPreferencesUtils,
                property: KProperty<*>,
                value: Float
            ) {
                val targetKey = prefKey(property)
                thisRef.updateCache { it[targetKey] = value }
                thisRef.coroutineScope.launch {
                    thisRef.preferencesDataStore.edit {
                        it[targetKey] = value
                    }
                }
            }
        }

        fun long(
            defaultValue: Long = 0L,
            key: String? = null
        ) = object : ReadWriteProperty<AppPreferencesUtils, Long> {
            private var cachedKey: Preferences.Key<Long>? = key?.let(::longPreferencesKey)

            private fun prefKey(property: KProperty<*>): Preferences.Key<Long> =
                cachedKey ?: longPreferencesKey(property.name).also { cachedKey = it }

            override fun getValue(thisRef: AppPreferencesUtils, property: KProperty<*>): Long {
                return thisRef.currentPrefs()[prefKey(property)] ?: defaultValue
            }

            override fun setValue(
                thisRef: AppPreferencesUtils,
                property: KProperty<*>,
                value: Long
            ) {
                val targetKey = prefKey(property)
                thisRef.updateCache { it[targetKey] = value }
                thisRef.coroutineScope.launch {
                    thisRef.preferencesDataStore.edit {
                        it[targetKey] = value
                    }
                }
            }
        }

        fun boolean(
            defaultValue: Boolean = false,
            key: String? = null
        ) = object : ReadWriteProperty<AppPreferencesUtils, Boolean> {
            private var cachedKey: Preferences.Key<Boolean>? = key?.let(::booleanPreferencesKey)

            private fun prefKey(property: KProperty<*>): Preferences.Key<Boolean> =
                cachedKey ?: booleanPreferencesKey(property.name).also { cachedKey = it }

            override fun getValue(thisRef: AppPreferencesUtils, property: KProperty<*>): Boolean {
                return thisRef.currentPrefs()[prefKey(property)] ?: defaultValue
            }

            override fun setValue(
                thisRef: AppPreferencesUtils,
                property: KProperty<*>,
                value: Boolean
            ) {
                val targetKey = prefKey(property)
                thisRef.updateCache { it[targetKey] = value }
                thisRef.coroutineScope.launch {
                    thisRef.preferencesDataStore.edit {
                        it[targetKey] = value
                    }
                }
            }
        }
    }
}

val Context.appPreferences: AppPreferencesUtils
    get() = AppPreferencesUtils.getInstance(this)