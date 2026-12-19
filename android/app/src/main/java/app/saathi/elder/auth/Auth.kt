package app.saathi.elder.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/**
 * Google sign-in through Firebase. The Firebase user id of the signed-in Google account is the key of all her data
 * on the server. Needs android/app/google-services.json; without it the app still runs, with login unavailable.
 */
object Auth {
    /** True when this build has the Firebase setup (google-services.json was present at build time). */
    fun available(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    fun signedIn(context: Context): Boolean = available(context) && FirebaseAuth.getInstance().currentUser != null

    fun email(context: Context): String? =
        if (available(context)) FirebaseAuth.getInstance().currentUser?.email else null

    fun name(context: Context): String? =
        if (available(context)) FirebaseAuth.getInstance().currentUser?.displayName else null

    /** The login token to send to the server (Firebase refreshes it when it is about to expire), or null when signed out. */
    suspend fun idToken(context: Context): String? {
        if (!available(context)) return null
        val user = FirebaseAuth.getInstance().currentUser ?: return null
        return runCatching { user.getIdToken(false).await().token }.getOrNull()
    }

    suspend fun signInWithGoogle(activity: Activity): Result<Unit> = runCatching {
        check(available(activity)) { "This app build has no Firebase setup (google-services.json was missing when it was built)." }
        val resId = activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName)
        check(resId != 0) { "Google sign-in is not switched on in Firebase (no web client id in google-services.json)." }
        val option = GetSignInWithGoogleOption.Builder(activity.getString(resId)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Unexpected sign-in result."
        }
        val google = GoogleIdTokenCredential.createFrom(credential.data)
        FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null)).await()
        Unit
    }

    fun signOut(context: Context) {
        if (available(context)) FirebaseAuth.getInstance().signOut()
    }
}
