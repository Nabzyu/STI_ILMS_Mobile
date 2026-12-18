package com.example.stismartlib.data

import com.example.stismartlib.data.models.AddToCartResult
import java.util.Locale

/** The web's cart words (apps/web/src/features/catalog/book-cart.ts, TitleAlreadyActiveDialog.tsx, BookCart.tsx). */
const val CART_UNAVAILABLE_MESSAGE =
    "One or more books in your cart no longer have an available copy. " +
        "Uncheck or remove unavailable books before checking out."

/** The message for a cart add; null when the add worked. [limit] is the role's cart limit. */
fun cartAddMessage(result: AddToCartResult, limit: Int?): String? = when (result) {
    AddToCartResult.AlreadyInCart -> "This book is already in your borrow cart."
    AddToCartResult.LimitReached -> "Your cart can hold $limit books. Remove one before adding another."
    AddToCartResult.Success -> null
}

fun titleAlreadyActiveMessage(title: String): String =
    "You already have $title. Another copy of the same book cannot be borrowed while it is on an active loan or request."

/** The "You already have this book" dialog text; null when no title was dropped. */
fun titlesAlreadyActiveMessage(titles: List<String>): String? = when {
    titles.isEmpty() -> null
    titles.size == 1 -> titleAlreadyActiveMessage(titles.first())
    else -> "You already have these books: ${titles.joinToString(", ")}. " +
        "Another copy of the same book cannot be borrowed while it is on an active loan or request."
}

/** The web's cart banner uses `toFixed(2)`, so no thousands separator (unlike the fines screen's peso format). */
fun cartOutstandingBalanceMessage(amount: Double): String =
    "Settle the outstanding library balance of ₱${"%.2f".format(Locale.US, amount)} before borrowing."
