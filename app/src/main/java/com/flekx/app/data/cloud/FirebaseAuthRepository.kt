package com.flekx.app.data.cloud

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.flekx.app.di.FirebaseServices
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class CloudUser(
    val uid: String,
    val email: String,
    val displayName: String,
)

@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val firebase: FirebaseServices,
) {
    private val auth: FirebaseAuth?
        get() = firebase.auth

    val currentUser: Flow<CloudUser?> = callbackFlow {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            trySend(null)
            awaitClose {}
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { fa ->
            trySend(fa.currentUser?.toCloudUser())
        }
        firebaseAuth.addAuthStateListener(listener)
        trySend(firebaseAuth.currentUser?.toCloudUser())
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    fun currentUserOrNull(): CloudUser? = auth?.currentUser?.toCloudUser()

    suspend fun signInWithGoogle(activityContext: Context): Result<CloudUser> = runCatching {
        val firebaseAuth = auth
            ?: error("Firebase is not configured in this build. Add your app/google-services.json to enable Cloud Sync.")
        val credentialManager = CredentialManager.create(activityContext)
        val resId = activityContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            activityContext.packageName,
        )
        require(resId != 0) { "Missing default_web_client_id. Add app/google-services.json and rebuild." }
        val serverClientId = activityContext.getString(resId)

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(serverClientId)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val result = credentialManager.getCredential(
            request = request,
            context = activityContext,
        )

        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken.idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCred).await()
            val user = authResult.user ?: error("Firebase sign-in succeeded without a user.")
            user.toCloudUser()
        } else {
            error("Unsupported credential type returned by Google Sign-In.")
        }
    }

    fun signOut() {
        auth?.signOut()
    }

    private fun FirebaseUser.toCloudUser(): CloudUser = CloudUser(
        uid = uid,
        email = email.orEmpty(),
        displayName = displayName.orEmpty(),
    )
}
