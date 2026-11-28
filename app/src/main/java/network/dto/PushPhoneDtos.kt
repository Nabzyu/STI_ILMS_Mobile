package com.example.stismartlib.network.dto

/** The phone's push id (a Firebase installation id) for `PUT /notifications/push/phone`. */
data class PushPhoneRegisterRequest(val id: String)

data class PushPhoneRegisterDto(val registered: Boolean? = null)
