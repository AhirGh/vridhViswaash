package app.saathi.elder.access

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Lets Saathi pull down the notification bar and quick settings when she asks ("open the notification bar").
 * The family switches it on once in Settings > Accessibility. It is deliberately empty: it listens to no events,
 * reads no screen content and taps nothing. The one thing it can do is [AccessibilityService.performGlobalAction],
 * called from device/DeviceControl.kt.
 */
class PhoneAccessService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        /** Not null only while the family has switched the service on. */
        @Volatile
        var instance: PhoneAccessService? = null
    }
}
