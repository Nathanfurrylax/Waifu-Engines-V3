package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

suspend fun attemptAutoSignIn(context: Context): Result<Unit> {
  val activity = context.findActivity() ?: return Result.failure(IllegalStateException("Activité indisponible."))
  return try {
    val webClientId = context.getString(R.string.default_web_client_id)
    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setServerClientId(webClientId)
        .setFilterByAuthorizedAccounts(true)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
    val credentialManager = CredentialManager.create(context)
    val response = credentialManager.getCredential(request = request, context = activity)
    val credential = response.credential
    if (credential is CustomCredential &&
      credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
      val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
      FirebaseAuth.getInstance()
        .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
        .await()
      Result.success(Unit)
    } else {
      Result.failure(IllegalStateException("Type d'identifiant Google inattendu."))
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: NoCredentialException) {
    Result.failure(e)
  } catch (e: GetCredentialCancellationException) {
    Log.w("Auth", "Connexion automatique annulée.", e)
    Result.failure(e)
  } catch (e: GetCredentialException) {
    Log.w("Auth", "Connexion automatique indisponible : ${e.message}", e)
    Result.failure(e)
  } catch (e: Exception) {
    Log.w("Auth", "Échec silencieux auto sign-in : ${e.message}", e)
    Result.failure(e)
  }
}

suspend fun onGoogleSignInClicked(context: Context): Result<Unit> {
  val activity =
    context.findActivity()
      ?: return Result.failure(IllegalStateException("Contexte d'activité introuvable."))
  return try {
    val webClientId = context.getString(R.string.default_web_client_id)
    val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
    val credentialManager = CredentialManager.create(context)
    val response = credentialManager.getCredential(request = request, context = activity)
    val credential = response.credential
    if (credential is CustomCredential &&
      credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
      val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
      FirebaseAuth.getInstance()
        .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
        .await()
      Result.success(Unit)
    } else {
      Result.failure(IllegalStateException("Identifiant Google invalide."))
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: GetCredentialCancellationException) {
    Log.w("Auth", "Connexion Google annulée par l'utilisateur.", e)
    Result.failure(IllegalStateException("Connexion annulée."))
  } catch (e: GetCredentialException) {
    Log.e("Auth", "Erreur Credential Manager : ${e.message}", e)
    Result.failure(e)
  } catch (e: Exception) {
    Log.e("Auth", "Erreur de connexion Google : ${e.message}", e)
    val msg = e.message.orEmpty()
    if (msg.contains("App Check", ignoreCase = true)) {
      Result.failure(
        IllegalStateException(
          "Jeton Firebase App Check refusé. Ajoutez le jeton de débogage dans la console Firebase (App Check → Authentication) ou relancez l'application avec le jeton configuré.",
          e,
        ),
      )
    } else {
      Result.failure(e)
    }
  }
}

suspend fun signOutUser(context: Context) {
  withContext(NonCancellable) {
    FirebaseAuth.getInstance().signOut()
    runCatching {
      CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    }.onFailure { err ->
      Log.w("Auth", "Impossible de vider le cache Credential Manager : ${err.message}")
    }
  }
}

@Composable
fun AuthScreen(
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isSigningIn by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(context)
  }

  Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Box(
            modifier =
              Modifier.size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = "Waifu Engine",
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(32.dp),
            )
          }

          Text(
            text = "Waifu Engine",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
          )

          Text(
            text =
              "Connectez-vous avec Google pour synchroniser vos favoris, notes, avis, pondérations et thèmes dans votre espace privé Firestore.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )

          if (errorMessage != null) {
            Text(
              text = errorMessage.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("auth_error_text"),
            )
          }

          Spacer(Modifier.height(4.dp))

          Button(
            onClick = {
              if (!isSigningIn) {
                isSigningIn = true
                errorMessage = null
                scope.launch {
                  val res = onGoogleSignInClicked(context)
                  isSigningIn = false
                  res.onFailure { err ->
                    errorMessage =
                      err.localizedMessage ?: "Connexion Google impossible. Réessayez."
                  }
                }
              }
            },
            enabled = !isSigningIn,
            modifier =
              Modifier.fillMaxWidth()
                .height(52.dp)
                .testTag("google_sign_in_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            if (isSigningIn) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Login,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.size(8.dp))
              Text("Continuer avec Google", fontWeight = FontWeight.SemiBold)
            }
          }

          Text(
            text =
              "Les données du moteur FastAPI (/api/v1/) et vos jetons JWT Supabase restent séparés et ne sont jamais stockés dans Firestore.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}
