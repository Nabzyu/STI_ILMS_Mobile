package com.example.stismartlib.push

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/** The student's answer to "Phone notifications", per account; [Unset] until they choose. */
enum class PushChoice { Unset, Yes, No }

interface PushChoiceStore {
    fun get(accountId: Int): PushChoice

    fun set(accountId: Int, choice: PushChoice)
}

/**
 * The choice is not a secret, so it lives in plain preferences and not in the session store (D-14).
 * It survives sign-out on purpose: the same student signing in again keeps their answer.
 */
class PushPreferences(context: Context) : PushChoiceStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun get(accountId: Int): PushChoice = when (prefs.getString(key(accountId), null)) {
        YES -> PushChoice.Yes
        NO -> PushChoice.No
        else -> PushChoice.Unset
    }

    override fun set(accountId: Int, choice: PushChoice) {
        val edit = prefs.edit()
        when (choice) {
            PushChoice.Yes -> edit.putString(key(accountId), YES)
            PushChoice.No -> edit.putString(key(accountId), NO)
            PushChoice.Unset -> edit.remove(key(accountId))
        }
        edit.apply()
    }

    companion object {
        const val PREFS_NAME = "smartlib_push"
        private const val YES = "yes"
        private const val NO = "no"

        private fun key(accountId: Int) = "choice_$accountId"
    }
}

/** JVM and preview default; forgets everything with the process. */
class InMemoryPushChoices : PushChoiceStore {
    private val choices = ConcurrentHashMap<Int, PushChoice>()

    override fun get(accountId: Int): PushChoice = choices[accountId] ?: PushChoice.Unset

    override fun set(accountId: Int, choice: PushChoice) {
        choices[accountId] = choice
    }
}
