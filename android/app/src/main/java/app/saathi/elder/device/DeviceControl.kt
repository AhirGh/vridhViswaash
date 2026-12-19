package app.saathi.elder.device

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import app.saathi.elder.access.PhoneAccessService
import app.saathi.elder.sos.Sos

/**
 * Device control, part 2: the phone does what the live call asked (the server sends one "device" action).
 * Works while the live screen is open: Android only lets a visible app start other apps.
 * Every command returns a result; a failure is told back to Saathi so she can say so to the elder.
 */
object DeviceControl {
    sealed interface Result {
        data object Ok : Result
        /** [why] is a sentence for Saathi (not for the elder), e.g. "There is no app called X on this phone." */
        data class Failed(val why: String) : Result
    }

    /** [arg] is the main argument; [phone] and [text] are the extras the server sends (see ClientAction.Device). */
    fun run(context: Context, command: String?, arg: String?, phone: String? = null, text: String? = null): Result = try {
        when (command) {
            "open_app" -> openApp(context, arg.orEmpty())
            "torch" -> torch(context, arg == "on")
            "camera" -> camera(context)
            "call_contact" -> callContact(context, arg.orEmpty())
            "call_number" -> callNumber(context, arg.orEmpty())
            "volume" -> volume(context, arg.orEmpty())
            "alarm" -> alarm(context, arg.orEmpty(), text.orEmpty())
            "timer" -> timer(context, arg.orEmpty())
            "whatsapp" -> whatsapp(context, arg.orEmpty(), phone.orEmpty(), text.orEmpty())
            "notifications" -> notificationBar(context, arg.orEmpty())
            else -> Result.Failed("The phone does not know how to do \"$command\" yet.")
        }
    } catch (e: SecurityException) {
        Result.Failed("The phone did not allow that (${e.message ?: "permission missing"}).")
    } catch (e: ActivityNotFoundException) {
        Result.Failed("This phone has no app that can do that.")
    } catch (e: Exception) {
        Result.Failed("That did not work on this phone (${e.message ?: e.javaClass.simpleName}).")
    }

    private fun launchableApps(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(main, 0).map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
    }

    private fun openApp(context: Context, name: String): Result {
        val app = matchApp(name, launchableApps(context))
            ?: return Result.Failed("There is no app called \"$name\" on this phone. Tell her kindly.")
        val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
            ?: return Result.Failed("${app.label} cannot be opened.")
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return Result.Ok
    }

    private fun torch(context: Context, on: Boolean): Result {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            ?: return Result.Failed("This phone has no torch.")
        cm.setTorchMode(id, on)
        return Result.Ok
    }

    private fun camera(context: Context): Result {
        val still = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(still)
        } catch (e: ActivityNotFoundException) {
            context.startActivity(Intent(MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        return Result.Ok
    }

    private fun callNumber(context: Context, number: String): Result {
        // The server already cleaned it; check again, because this is the last step before a real call.
        if (!Regex("^\\+?\\d{3,15}$").matches(number)) return Result.Failed("That number is not valid.")
        Sos.dial(context, number)
        return Result.Ok
    }

    /** Her phone book, or null when she has not allowed Saathi to read contacts. */
    private fun phoneBook(context: Context): List<PhoneEntry>? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        val entries = mutableListOf<PhoneEntry>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) entries += PhoneEntry(c.getString(0).orEmpty(), c.getString(1).orEmpty())
        }
        return entries
    }

    private const val NO_CONTACTS_PERMISSION =
        "Saathi is not allowed to read her contacts yet. Tell her the family can allow it in the app's settings, or ask her to say the number."

    private fun callContact(context: Context, name: String): Result {
        val book = phoneBook(context) ?: return Result.Failed(NO_CONTACTS_PERMISSION)
        return when (val pick = pickContact(name, book)) {
            ContactPick.None -> Result.Failed("No one called \"$name\" is saved in her phone. Ask her to say the name again or the number.")
            is ContactPick.Many -> Result.Failed("Several people fit: ${pick.names.joinToString(", ")}. Ask her which one.")
            is ContactPick.One -> {
                Sos.dial(context, pick.number.filter { it.isDigit() || it == '+' })
                Result.Ok
            }
        }
    }

    // ---- batch 2 ----

    /** During live talk the phone is in call mode, so what she hears is the call stream; other apps use the music stream. */
    private fun volume(context: Context, direction: String): Result {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (direction !in listOf("up", "down", "max")) return Result.Failed("Volume must be up, down or max.")
        for (stream in listOf(AudioManager.STREAM_VOICE_CALL, AudioManager.STREAM_MUSIC)) {
            when (direction) {
                "max" -> am.setStreamVolume(stream, am.getStreamMaxVolume(stream), 0)
                "up" -> repeat(2) { am.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, 0) }
                "down" -> repeat(2) { am.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, 0) }
            }
        }
        // Show the system volume bar once, so she can see it changed.
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
        return Result.Ok
    }

    private fun alarm(context: Context, hhmm: String, label: String): Result {
        val m = Regex("^(\\d{2}):(\\d{2})$").matchEntire(hhmm) ?: return Result.Failed("The alarm time was not understood.")
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        if (h > 23 || min > 59) return Result.Failed("The alarm time was not understood.")
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, h)
            .putExtra(AlarmClock.EXTRA_MINUTES, min)
            .putExtra(AlarmClock.EXTRA_MESSAGE, label)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return Result.Ok
    }

    private fun timer(context: Context, minutes: String): Result {
        val mins = minutes.toIntOrNull()?.takeIf { it in 1..720 } ?: return Result.Failed("The timer length was not understood.")
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, mins * 60)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return Result.Ok
    }

    /** Opens the chat with her words typed in. Sending is always her own tap on WhatsApp's green button. */
    private fun whatsapp(context: Context, name: String, knownPhone: String, message: String): Result {
        val pm = context.packageManager
        val pkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pm.getLaunchIntentForPackage(it) != null }
            ?: return Result.Failed("WhatsApp is not installed on this phone. Tell her kindly.")
        var number = knownPhone
        if (number.isBlank()) {
            val book = phoneBook(context) ?: return Result.Failed(NO_CONTACTS_PERMISSION)
            when (val pick = pickContact(name, book)) {
                ContactPick.None -> return Result.Failed("No one called \"$name\" is saved in her phone. Ask her to say the name again.")
                is ContactPick.Many -> return Result.Failed("Several people fit: ${pick.names.joinToString(", ")}. Ask her which one.")
                is ContactPick.One -> number = pick.number
            }
        }
        val wa = whatsappNumber(number) ?: return Result.Failed("The number saved for $name does not look right.")
        val uri = Uri.parse("https://wa.me/$wa?text=" + Uri.encode(message))
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return Result.Ok
    }

    /** Needs the family to switch on "Saathi phone control" once; if it is off, the Accessibility page is opened for them. */
    private fun notificationBar(context: Context, panel: String): Result {
        val service = PhoneAccessService.instance
        if (service == null) {
            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            return Result.Failed(
                "The notification bar needs a one-time set-up that is not done yet: \"Saathi phone control\" is off in Accessibility settings. " +
                    "That settings page is open now for the family to switch it on. Tell her.",
            )
        }
        val action = if (panel == "quick_settings") AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS else AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
        return if (service.performGlobalAction(action)) Result.Ok else Result.Failed("The phone did not open the notification bar.")
    }
}
