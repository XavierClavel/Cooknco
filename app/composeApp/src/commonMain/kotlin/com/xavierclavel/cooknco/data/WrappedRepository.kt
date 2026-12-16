package com.xavierclavel.cooknco.data

import com.xavierclavel.cooknco.network.ApiClient
import com.xavierclavel.cooknco.network.WrappedApi
import com.xavierclavel.cooknco.network.dto.WrappedInfo
import kotlinx.coroutines.flow.first

/**
 * Cooknco Wrapped: the account's year in the kitchen, and the card it shares.
 *
 * Online only, like the meal plan: an edition is built on the server from the whole year, and
 * the window it is open in is the server's to decide.
 */
class WrappedRepository(
    private val api: WrappedApi,
    private val tokenDataStore: TokenDataStore,
) {
    private suspend fun token(): String = tokenDataStore.tokenFlow.first() ?: error("Not authenticated")

    /** Success(null) when no edition is open — outside December and January. */
    suspend fun current(): Result<WrappedInfo?> = runCatching { api.current(token()) }

    /** The summary card as a PNG, in the language the app is written in. */
    suspend fun card(): Result<ByteArray> = runCatching { api.card(token(), ApiClient.locale.lowercase()) }
}

/** One page of the story. Which ones a year has is [wrappedCards]' to decide. */
enum class WrappedCard {
    INTRO,
    RECIPES,
    PERSONA,
    INGREDIENTS,
    CROWD_FAVOURITE,
    COMMUNITY,
    FAVOURITE_COOK,
    COOKED,
    TOP_DISHES,
    /** In place of [COOKED] for an account the meal plan is not open to. */
    COOKED_LOCKED,
    STOVE,
    COOKBOOKS,
    SUMMARY,
}

/**
 * The pages a year is told in, in order: one per section the backend sent, between the intro
 * and the summary. A section left out is a card skipped, never a card with a zero on it.
 *
 * The lock card is the one card shown with nothing behind it, and only to an account without
 * the meal plan: the same rule the plan tab follows — shown locked rather than hidden — at
 * the one moment in the year when saying what it would add is most natural. An empty year has
 * no deck at all.
 */
fun wrappedCards(info: WrappedInfo): List<WrappedCard> {
    if (info.isEmpty) return emptyList()
    return buildList {
        add(WrappedCard.INTRO)
        if (info.recipes != null) add(WrappedCard.RECIPES)
        if (info.persona != null) add(WrappedCard.PERSONA)
        if (info.topIngredients.isNotEmpty()) add(WrappedCard.INGREDIENTS)
        if (info.crowdFavourite != null) add(WrappedCard.CROWD_FAVOURITE)
        if (info.community != null) add(WrappedCard.COMMUNITY)
        if (info.favouriteCook != null) add(WrappedCard.FAVOURITE_COOK)
        when {
            info.cooked != null -> {
                add(WrappedCard.COOKED)
                if (info.cooked.topDishes.isNotEmpty()) add(WrappedCard.TOP_DISHES)
            }
            !info.isPremium -> add(WrappedCard.COOKED_LOCKED)
        }
        if (info.stoveMinutes != null) add(WrappedCard.STOVE)
        if (info.cookbooks != null) add(WrappedCard.COOKBOOKS)
        add(WrappedCard.SUMMARY)
    }
}
