package com.example.stismartlib.network.dto

/** The phone's push id (a Firebase installation id) for `PUT /notifications/push/phone`. */
data class PushPhoneRegisterRequest(val id: String)

data class PushPhoneRegisterDto(val registered: Boolean? = null)

/** `GET /notifications/push/phone`: 200 means the server can push to phones. */
data class PushPhoneStatusDto(val available: Boolean? = null)
