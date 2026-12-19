package com.phat.mapsaudiofocus

import android.media.AudioAttributes
import android.media.AudioManager
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MapsAudioHook : IXposedHookLoadPackage {

    private val prefs: XSharedPreferences by lazy {
        XSharedPreferences(Prefs.MODULE_PKG, Prefs.PREFS_NAME)
    }

    private fun readPrefs(): XSharedPreferences {
        try {
            prefs.reload()
        } catch (_: Throwable) {
        }
        return prefs
    }

    private fun getTargetPackages(p: XSharedPreferences): Set<String> {
        val raw = p.getString(Prefs.KEY_TARGET_PACKAGES, Prefs.DEFAULT_TARGETS) ?: Prefs.DEFAULT_TARGETS
        return raw.split('\n', ',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName == "android" && lpparam.processName == "android") {
            hookSystemAudioService(lpparam)
        } else {
            hookAppAudioManager(lpparam)
        }
    }

    // TẦNG 1: Hook thẳng vào tiến trình Google Maps / app được chọn trong Scope
    private fun hookAppAudioManager(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            XposedBridge.hookAllMethods(
                AudioManager::class.java,
                "requestAudioFocus",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val p = readPrefs()
                        if (!p.getBoolean(Prefs.KEY_ENABLED, true)) return

                        if (p.getBoolean(Prefs.KEY_DEBUG_LOG, false)) {
                            XposedBridge.log("MapsAudioFocus [T1-Chặn]: ${lpparam.packageName}")
                        }
                        param.result = AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                    }
                }
            )
            XposedBridge.log("MapsAudioFocus: Đã hook Tầng 1 (App) cho ${lpparam.packageName}")
        } catch (t: Throwable) {
            XposedBridge.log("MapsAudioFocus [Lỗi App]: ${t.message}")
        }
    }

    // TẦNG 2: Hook MediaFocusControl trong System Framework
    private fun hookSystemAudioService(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            val focusControlClass = XposedHelpers.findClass(
                "com.android.server.audio.MediaFocusControl",
                lpparam.classLoader
            )

            XposedBridge.hookAllMethods(
                focusControlClass,
                "requestAudioFocus",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        try {
                            val p = readPrefs()
                            if (!p.getBoolean(Prefs.KEY_ENABLED, true)) return

                            val args = param.args ?: return
                            val debug = p.getBoolean(Prefs.KEY_DEBUG_LOG, false)
                            val onlyTarget = p.getBoolean(Prefs.KEY_ONLY_TARGET_IN_SYSTEM, true)

                            val stringArgs = args.filterIsInstance<String>()
                            val attrs = args.firstOrNull { it is AudioAttributes } as? AudioAttributes
                            val usage = attrs?.usage ?: AudioAttributes.USAGE_UNKNOWN

                            if (onlyTarget) {
                                val targets = getTargetPackages(p)
                                val matchedPkg = stringArgs.firstOrNull { targets.contains(it) }
                                if (matchedPkg != null) {
                                    if (debug) {
                                        XposedBridge.log("MapsAudioFocus [T2-ChặnMụcTiêu]: pkg=$matchedPkg usage=$usage")
                                    }
                                    param.result = AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                                } else if (debug) {
                                    XposedBridge.log("MapsAudioFocus [T2-BỏQua]: args=$stringArgs usage=$usage")
                                }
                            } else {
                                val isCritical =
                                    usage == AudioAttributes.USAGE_VOICE_COMMUNICATION ||
                                    usage == AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING ||
                                    usage == AudioAttributes.USAGE_NOTIFICATION_RINGTONE ||
                                    usage == AudioAttributes.USAGE_ALARM

                                if (!isCritical) {
                                    if (debug) {
                                        XposedBridge.log("MapsAudioFocus [T2-ChặnRộng]: args=$stringArgs usage=$usage")
                                    }
                                    param.result = AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                                }
                            }
                        } catch (inner: Throwable) {
                            XposedBridge.log("MapsAudioFocus [Lỗi System Inner]: ${inner.message}")
                        }
                    }
                }
            )
            XposedBridge.log("MapsAudioFocus: Đã hook Tầng 2 (System Framework)")
        } catch (t: Throwable) {
            XposedBridge.log("MapsAudioFocus [Lỗi System Init]: ${t.message}")
        }
    }
}
