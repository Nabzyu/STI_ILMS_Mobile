package com.example.stismartlib.navigation

import com.example.stismartlib.data.models.UserType
import java.net.URLEncoder

sealed class Screen(val route: String) {

    object Login : Screen("login")

    /** Student account activation (the website's roster sign-up). */
    object ActivateAccount : Screen("activate_account")

    object ForgotPassword : Screen("forgot_password")

    /** Change password: from Profile, or forced after a temporary password (12-03). */
    object ChangePassword : Screen("change_password")

    object Dashboard : Screen("dashboard/{userType}") {
        fun create(userType: UserType): String = "dashboard/${userType.name}"
    }
}
