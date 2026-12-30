package com.example.actions

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import com.example.data.model.ActionType
import com.example.data.model.PhoneAction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "PhoneActionManager"

sealed interface ActionResult {
    data class Success(val message: String) : ActionResult
    data class Error(val message: String) : ActionResult
}

data class ParsedAiOutput(
    val cleanText: String,
    val actions: List<PhoneAction>
)

class PhoneActionManager(private val context: Context) {

    private val appPackageMap = mapOf(
        "youtube" to "com.google.android.youtube",
        "whatsapp" to "com.whatsapp",
        "instagram" to "com.instagram.android",
        "facebook" to "com.facebook.katana",
        "telegram" to "org.telegram.messenger",
        "chrome" to "com.android.chrome",
        "spotify" to "com.spotify.music",
        "gmail" to "com.google.android.gm",
        "maps" to "com.google.android.apps.maps",
        "calendar" to "com.google.android.calendar",
        "clock" to "com.google.android.deskclock",
        "calculator" to "com.google.android.calculator",
        "photos" to "com.google.android.apps.photos",
        "files" to "com.google.android.apps.nbu.files",
        "play store" to "com.android.vending",
        "snapchat" to "com.snapchat.android",
        "twitter" to "com.twitter.android",
        "x" to "com.twitter.android"
    )

    private val actionTagRegex = Regex("""\[\[ACTION:([^\]]+)]]""")

    /**
     * Reads live device context (battery %, charging state, local time/date) for the 2050 AI brain.
     */
    fun getDeviceContextSummary(): String {
        val timeStr = SimpleDateFormat("hh:mm a, EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
        val battery = getBatteryStatus()
        return "Current local time: $timeStr. Device battery: $battery."
    }

    fun getBatteryStatus(): String {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            if (level >= 0 && scale > 0) {
                val pct = (level * 100) / scale
                if (isCharging) "$pct% (charging)" else "$pct%"
            } else {
                "unknown"
            }
        } catch (_: Exception) {
            "unknown"
        }
    }

    /**
     * Extracts structured [[ACTION:...]] commands emitted autonomously by Gemini and returns
     * both the clean human-readable message and the list of actions to execute.
     */
    fun extractAiActions(rawText: String): ParsedAiOutput {
        val actions = mutableListOf<PhoneAction>()
        actionTagRegex.findAll(rawText).forEach { match ->
            val payload = match.groupValues[1].trim()
            parseTagPayload(payload)?.let { actions.add(it) }
        }
        val cleanText = rawText.replace(actionTagRegex, "").replace(Regex("""\s{2,}"""), " ").trim()
        return ParsedAiOutput(cleanText = cleanText, actions = actions)
    }

    private fun parseTagPayload(payload: String): PhoneAction? {
        val parts = payload.split(":", limit = 3).map { it.trim() }
        val command = parts.getOrNull(0)?.uppercase(Locale.US) ?: return null
        val arg1 = parts.getOrNull(1).orEmpty()
        val arg2 = parts.getOrNull(2).orEmpty()

        return when (command) {
            "OPEN_YOUTUBE" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.OPEN_YOUTUBE,
                title = if (arg1.isNotBlank()) "YouTube: $arg1" else "Open YouTube",
                description = "Launch YouTube",
                intentUri = if (arg1.isNotBlank()) {
                    "https://www.youtube.com/results?search_query=${Uri.encode(arg1)}"
                } else {
                    "https://www.youtube.com"
                },
                packageName = "com.google.android.youtube"
            )
            "PLAY_MUSIC" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.PLAY_MUSIC,
                title = if (arg1.isNotBlank()) "Play: $arg1" else "Play Music",
                description = "Open music/YouTube playback",
                extraText = arg1.ifBlank { "relaxing music" }
            )
            "OPEN_CAMERA" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.OPEN_CAMERA,
                title = "Open Camera",
                description = "Launch device camera"
            )
            "OPEN_MAPS" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.OPEN_MAPS,
                title = if (arg1.isNotBlank()) "Maps: $arg1" else "Open Maps",
                description = "Navigate with Google Maps",
                intentUri = "geo:0,0?q=${Uri.encode(arg1.ifBlank { "nearby" })}"
            )
            "FLASHLIGHT_ON" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.FLASHLIGHT_ON,
                title = "Flashlight ON",
                description = "Turn on device torch"
            )
            "FLASHLIGHT_OFF" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.FLASHLIGHT_OFF,
                title = "Flashlight OFF",
                description = "Turn off device torch"
            )
            "VOLUME_UP" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.VOLUME_UP,
                title = "Volume Up",
                description = "Increase media volume"
            )
            "VOLUME_DOWN" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.VOLUME_DOWN,
                title = "Volume Down",
                description = "Decrease media volume"
            )
            "MUTE_AUDIO" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.MUTE_AUDIO,
                title = "Mute Media",
                description = "Silence media audio"
            )
            "SET_TIMER" -> {
                val secs = arg1.toIntOrNull()?.coerceIn(5, 86400) ?: 300
                PhoneAction(
                    id = UUID.randomUUID().toString(),
                    type = ActionType.SET_TIMER,
                    title = "Timer (${if (secs >= 60) "${secs / 60} min" else "$secs sec"})",
                    description = "Start Android timer",
                    timerSeconds = secs
                )
            }
            "SET_ALARM" -> {
                val timeParts = arg1.split(":", ".")
                val hour = timeParts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
                val min = timeParts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                PhoneAction(
                    id = UUID.randomUUID().toString(),
                    type = ActionType.SET_ALARM,
                    title = "Alarm %02d:%02d".format(hour, min),
                    description = arg2.ifBlank { "RAHUL AI Alarm" },
                    alarmHour = hour,
                    alarmMinute = min,
                    extraText = arg2.ifBlank { "RAHUL AI Alarm" }
                )
            }
            "CALL", "OPEN_DIALER" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.OPEN_DIALER,
                title = if (arg1.isNotBlank()) "Call $arg1" else "Open Dialer",
                description = "Open phone dialer",
                phoneNumber = arg1.replace(Regex("""[^\d+]"""), "")
            )
            "SMS", "SEND_SMS" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.SEND_SMS,
                title = "Send SMS",
                description = "Open messaging app",
                phoneNumber = arg1.replace(Regex("""[^\d+]"""), ""),
                extraText = arg2
            )
            "WHATSAPP", "OPEN_WHATSAPP" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.OPEN_WHATSAPP,
                title = "Open WhatsApp",
                description = "Launch WhatsApp chat",
                phoneNumber = arg1.replace(Regex("""[^\d]"""), ""),
                extraText = arg2
            )
            "OPEN_WIFI" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.OPEN_WIFI,
                title = "Wi-Fi Panel",
                description = "Toggle Wi-Fi settings"
            )
            "OPEN_BLUETOOTH" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.OPEN_BLUETOOTH,
                title = "Bluetooth Settings",
                description = "Open Bluetooth controls"
            )
            "OPEN_SETTINGS" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.OPEN_SETTINGS,
                title = "Device Settings",
                description = "Open Android Settings"
            )
            "OPEN_APP" -> {
                if (arg1.isBlank()) null else {
                    val pkg = appPackageMap[arg1.lowercase(Locale.US)]
                    PhoneAction(
                        id = UUID.randomUUID().toString(),
                        type = ActionType.OPEN_APP,
                        title = "Open $arg1",
                        description = "Launch $arg1 app",
                        packageName = pkg,
                        extraText = arg1
                    )
                }
            }
            "OPEN_URL" -> {
                val url = if (arg1.startsWith("http", ignoreCase = true)) {
                    if (arg2.isNotBlank()) "$arg1:$arg2" else arg1
                } else {
                    "https://www.google.com/search?q=${Uri.encode(payload.removePrefix("OPEN_URL:").trim())}"
                }
                PhoneAction(
                    id = UUID.randomUUID().toString(),
                    type = ActionType.OPEN_URL,
                    title = "Open Link",
                    description = url,
                    intentUri = url
                )
            }
            "BATTERY_STATUS" -> PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.BATTERY_STATUS,
                title = "Battery Status",
                description = "Current level: ${getBatteryStatus()}"
            )
            "SAVE_MEMORY" -> {
                val split = payload.removePrefix("SAVE_MEMORY:").split("|", limit = 2)
                val title = split.getOrNull(0)?.trim().orEmpty().ifBlank { "Memory" }
                val body = split.getOrNull(1)?.trim().orEmpty().ifBlank { title }
                PhoneAction(
                    id = UUID.randomUUID().toString(),
                    type = ActionType.SAVE_MEMORY,
                    title = "Saved Memory: $title",
                    description = body,
                    extraText = title,
                    secondaryText = body
                )
            }
            "ADD_REMINDER" -> {
                val split = payload.removePrefix("ADD_REMINDER:").split("|", limit = 2)
                val title = split.getOrNull(0)?.trim().orEmpty().ifBlank { "Reminder" }
                val timeLabel = split.getOrNull(1)?.trim().orEmpty().ifBlank { "Today" }
                PhoneAction(
                    id = UUID.randomUUID().toString(),
                    type = ActionType.ADD_REMINDER,
                    title = "Reminder: $title",
                    description = timeLabel,
                    extraText = title,
                    secondaryText = timeLabel
                )
            }
            else -> null
        }
    }

    /**
     * Direct natural-language fallback parser for instant phone actions even before/alongside AI.
     */
    fun detectPhoneAction(text: String): PhoneAction? {
        val lower = text.lowercase(Locale.US).trim()

        if ((lower.contains("flashlight") || lower.contains("torch") || lower.contains("light")) &&
            (lower.contains("on") || lower.contains("chalu") || lower.contains("jalo") || lower.contains("jalao"))
        ) {
            return parseTagPayload("FLASHLIGHT_ON")
        }
        if ((lower.contains("flashlight") || lower.contains("torch") || lower.contains("light")) &&
            (lower.contains("off") || lower.contains("bondho") || lower.contains("band"))
        ) {
            return parseTagPayload("FLASHLIGHT_OFF")
        }
        if (lower.contains("volume") || lower.contains("sound") || lower.contains("awaz")) {
            if (lower.contains("up") || lower.contains("barao") || lower.contains("badhao") || lower.contains("beshi")) {
                return parseTagPayload("VOLUME_UP")
            }
            if (lower.contains("down") || lower.contains("komao") || lower.contains("kam")) {
                return parseTagPayload("VOLUME_DOWN")
            }
            if (lower.contains("mute") || lower.contains("chup") || lower.contains("silent")) {
                return parseTagPayload("MUTE_AUDIO")
            }
        }
        if (lower.contains("wifi") || lower.contains("wi-fi")) {
            return parseTagPayload("OPEN_WIFI")
        }
        if (lower.contains("bluetooth")) {
            return parseTagPayload("OPEN_BLUETOOTH")
        }
        if (lower.contains("battery") || lower.contains("charge")) {
            return parseTagPayload("BATTERY_STATUS")
        }
        if (lower.contains("youtube") && (lower.contains("kholo") || lower.contains("open") || lower.contains("chalao") || lower.contains("dekho"))) {
            return parseTagPayload("OPEN_YOUTUBE")
        }
        if ((lower.contains("camera") || lower.contains("photo") || lower.contains("selfie")) &&
            (lower.contains("kholo") || lower.contains("open") || lower.contains("khula") || lower.contains("start"))
        ) {
            return parseTagPayload("OPEN_CAMERA")
        }
        if ((lower.contains("maps") || lower.contains("map") || lower.contains("navigation") || lower.contains("rasta")) &&
            (lower.contains("kholo") || lower.contains("open") || lower.contains("start"))
        ) {
            return parseTagPayload("OPEN_MAPS")
        }
        if (lower.contains("whatsapp") && (lower.contains("kholo") || lower.contains("open") || lower.contains("message"))) {
            return parseTagPayload("OPEN_WHATSAPP")
        }
        val timerMatch = Regex("""(\d+)\s*(minute|min|second|sec|ghanta|hour)""").find(lower)
        if (lower.contains("timer") && timerMatch != null) {
            val amount = timerMatch.groupValues[1].toIntOrNull() ?: 5
            val unit = timerMatch.groupValues[2]
            val totalSeconds = when {
                unit.startsWith("hour") || unit.startsWith("ghanta") -> amount * 3600
                unit.startsWith("sec") -> amount
                else -> amount * 60
            }
            return parseTagPayload("SET_TIMER:$totalSeconds")
        }
        val phoneMatch = Regex("""(\+?\d[\d\s-]{7,15}\d)""").find(lower)
        if (lower.contains("dial") || lower.contains("call") || lower.contains("phone")) {
            val number = phoneMatch?.groupValues?.get(1)?.replace(Regex("""[\s-]"""), "").orEmpty()
            return parseTagPayload("CALL:$number")
        }
        if (lower.contains("sms") || (lower.contains("message") && lower.contains("likhe"))) {
            return parseTagPayload("SEND_SMS")
        }
        if (lower.contains("settings") && (lower.contains("kholo") || lower.contains("open"))) {
            return parseTagPayload("OPEN_SETTINGS")
        }

        // Generic "open <app>" detection
        val openMatch = Regex("""(?:open|kholo|chalao)\s+([a-z]+)""").find(lower)
        val candidateApp = openMatch?.groupValues?.get(1)
        if (candidateApp != null && appPackageMap.containsKey(candidateApp)) {
            return parseTagPayload("OPEN_APP:$candidateApp")
        }

        return null
    }

    /**
     * Executes any supported Android phone action safely.
     */
    fun executeAction(action: PhoneAction): ActionResult {
        return try {
            when (action.type) {
                ActionType.OPEN_YOUTUBE -> {
                    val uriStr = action.intentUri ?: "https://www.youtube.com"
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        action.packageName?.let { setPackage(it) }
                    }
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    }
                    ActionResult.Success("Opened YouTube.")
                }

                ActionType.PLAY_MUSIC -> {
                    val q = action.extraText ?: "music"
                    val uri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(q)}")
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                    ActionResult.Success("Playing $q.")
                }

                ActionType.OPEN_CAMERA -> {
                    context.startActivity(
                        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    ActionResult.Success("Camera opened.")
                }

                ActionType.OPEN_MAPS -> {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(action.intentUri ?: "geo:0,0?q=maps")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    ActionResult.Success("Google Maps opened.")
                }

                ActionType.FLASHLIGHT_ON -> setTorch(true)
                ActionType.FLASHLIGHT_OFF -> setTorch(false)

                ActionType.VOLUME_UP -> {
                    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    ActionResult.Success("Volume increased.")
                }

                ActionType.VOLUME_DOWN -> {
                    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    ActionResult.Success("Volume decreased.")
                }

                ActionType.MUTE_AUDIO -> {
                    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                    ActionResult.Success("Media muted.")
                }

                ActionType.SET_TIMER -> {
                    val seconds = action.timerSeconds ?: 300
                    context.startActivity(
                        Intent(AlarmClock.ACTION_SET_TIMER).apply {
                            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                            putExtra(AlarmClock.EXTRA_MESSAGE, "RAHUL AI Timer")
                            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    ActionResult.Success("Timer set for ${if (seconds >= 60) "${seconds / 60} min" else "$seconds sec"}.")
                }

                ActionType.SET_ALARM -> {
                    context.startActivity(
                        Intent(AlarmClock.ACTION_SET_ALARM).apply {
                            putExtra(AlarmClock.EXTRA_HOUR, action.alarmHour ?: 7)
                            putExtra(AlarmClock.EXTRA_MINUTES, action.alarmMinute ?: 0)
                            putExtra(AlarmClock.EXTRA_MESSAGE, action.extraText ?: "RAHUL AI Alarm")
                            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    ActionResult.Success("Alarm set for %02d:%02d.".format(action.alarmHour ?: 7, action.alarmMinute ?: 0))
                }

                ActionType.OPEN_DIALER -> {
                    val uri = if (!action.phoneNumber.isNullOrBlank()) Uri.parse("tel:${action.phoneNumber}") else Uri.parse("tel:")
                    context.startActivity(
                        Intent(Intent.ACTION_DIAL, uri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    ActionResult.Success("Dialer opened.")
                }

                ActionType.SEND_SMS -> {
                    val uri = if (!action.phoneNumber.isNullOrBlank()) Uri.parse("smsto:${action.phoneNumber}") else Uri.parse("smsto:")
                    context.startActivity(
                        Intent(Intent.ACTION_SENDTO, uri).apply {
                            action.extraText?.let { putExtra("sms_body", it) }
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    ActionResult.Success("Messaging app opened.")
                }

                ActionType.OPEN_WHATSAPP -> {
                    val num = action.phoneNumber.orEmpty()
                    val msg = action.extraText.orEmpty()
                    val intent = if (num.isNotBlank()) {
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$num?text=${Uri.encode(msg)}"))
                    } else {
                        context.packageManager.getLaunchIntentForPackage("com.whatsapp")
                            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://web.whatsapp.com"))
                    }
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    ActionResult.Success("WhatsApp opened.")
                }

                ActionType.OPEN_WIFI -> {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_WIFI)
                    } else {
                        Intent(Settings.ACTION_WIFI_SETTINGS)
                    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(intent)
                    ActionResult.Success("Opened Wi-Fi controls.")
                }

                ActionType.OPEN_BLUETOOTH -> {
                    context.startActivity(
                        Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    ActionResult.Success("Opened Bluetooth settings.")
                }

                ActionType.OPEN_SETTINGS -> {
                    context.startActivity(
                        Intent(Settings.ACTION_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    ActionResult.Success("Settings opened.")
                }

                ActionType.OPEN_APP -> {
                    val targetPkg = action.packageName
                        ?: appPackageMap[action.extraText?.lowercase(Locale.US).orEmpty()]
                    val launchIntent = targetPkg?.let { context.packageManager.getLaunchIntentForPackage(it) }
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launchIntent)
                        ActionResult.Success("Opened ${action.extraText ?: "app"}.")
                    } else {
                        ActionResult.Error("App '${action.extraText ?: ""}' is not installed.")
                    }
                }

                ActionType.OPEN_URL -> {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(action.intentUri ?: "https://google.com")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    ActionResult.Success("Opened link.")
                }

                ActionType.BATTERY_STATUS -> {
                    ActionResult.Success("Battery: ${getBatteryStatus()}")
                }

                ActionType.SAVE_MEMORY, ActionType.ADD_REMINDER -> {
                    // Handled at ViewModel layer via Room DB
                    ActionResult.Success(action.title)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to execute phone action: ${action.title}", e)
            ActionResult.Error("Could not run ${action.title}: ${e.localizedMessage ?: "Unavailable"}")
        }
    }

    private fun setTorch(enabled: Boolean): ActionResult {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                cameraManager.setTorchMode(cameraId, enabled)
                ActionResult.Success(if (enabled) "Flashlight turned ON." else "Flashlight turned OFF.")
            } else {
                ActionResult.Error("No flashlight hardware found.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Torch error", e)
            ActionResult.Error("Could not toggle flashlight: ${e.localizedMessage ?: "Unavailable"}")
        }
    }
}
