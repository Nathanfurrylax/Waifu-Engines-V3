package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONObject

enum class OperationType(val wireName: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String,
  auth: FirebaseAuth = FirebaseAuth.getInstance(),
) {
  val user = auth.currentUser
  val payload =
    JSONObject().apply {
      put("error", exception.message ?: exception::class.java.simpleName)
      put("operationType", operationType.wireName)
      put("path", path)
      put(
        "authInfo",
        JSONObject().apply {
          put("userId", user?.uid ?: JSONObject.NULL)
          put("email", user?.email ?: JSONObject.NULL)
          put("emailVerified", user?.isEmailVerified ?: false)
          put("isAnonymous", user?.isAnonymous ?: false)
          put("tenantId", user?.tenantId ?: JSONObject.NULL)
          val providerIds =
            user?.providerData?.mapNotNull { it.providerId }?.joinToString(",") ?: ""
          put("providerIds", providerIds)
        },
      )
    }
  Log.e("FirestoreError", payload.toString(), exception)
}
