package com.xavierclavel.cooknco.network.dto

import kotlinx.serialization.Serializable

/**
 * `GET /wrapped` — `shared.infodto.WrappedInfo`, the account's year in the kitchen.
 *
 * One nullable section per card: a section the backend left out is a card whose threshold was
 * not met, and the card is skipped rather than shown with a zero. A section added to the
 * backend later is a field this copy does not know, which [com.xavierclavel.cooknco.network.ApiClient.json]
 * ignores — so a newer backend never breaks an older build.
 *
 * The persona arrives as a string rather than an enum for the same reason: a persona this
 * build predates is shown as the generic one instead of failing the whole response.
 */
@Serializable
data class WrappedInfo(
    val year: Int,
    val userId: Long,
    val username: String,
    val userImageVersion: Long = 0,
    val isPremium: Boolean = false,
    val recipes: WrappedRecipes? = null,
    val persona: WrappedPersonaInfo? = null,
    val topIngredients: List<WrappedIngredient> = emptyList(),
    val crowdFavourite: WrappedFavourite? = null,
    val community: WrappedCommunity? = null,
    val favouriteCook: WrappedCook? = null,
    val cooked: WrappedCooked? = null,
    val stoveMinutes: Int? = null,
    val cookbooks: WrappedCookbooks? = null,
) {
    /**
     * Nothing to celebrate. Computed here because the backend's is a getter it does not
     * serialize, and the rule is the same one: no section at all.
     */
    val isEmpty: Boolean
        get() = recipes == null && persona == null && topIngredients.isEmpty() && crowdFavourite == null &&
            community == null && favouriteCook == null && cooked == null && stoveMinutes == null &&
            cookbooks == null
}

@Serializable
data class WrappedRecipe(val id: Long, val title: String, val imageVersion: Long = 0)

@Serializable
data class WrappedRecipes(
    val count: Int,
    val first: WrappedRecipe? = null,
    /** Twelve entries, January first. */
    val byMonth: List<Int> = emptyList(),
)

@Serializable
data class WrappedPersonaInfo(
    /** `shared.enums.WrappedPersona`, by name. */
    val persona: String,
    /** `shared.enums.DishClass`, by name. */
    val topDishClass: String? = null,
)

@Serializable
data class WrappedIngredient(val id: Long, val name: String, val count: Int)

@Serializable
data class WrappedFavourite(val recipe: WrappedRecipe, val likes: Int)

@Serializable
data class WrappedCommunity(val likesReceived: Int, val newFollowers: Int, val savesByOthers: Int)

@Serializable
data class WrappedCook(val userId: Long, val username: String, val imageVersion: Long = 0, val interactions: Int)

@Serializable
data class WrappedCooked(
    val dishes: Int,
    val servings: Int,
    val mealsOut: Int,
    val longestStreakDays: Int,
    /** `yyyy-MM-dd`: the first dish planned this year. */
    val since: String,
    val mostCooked: WrappedDish? = null,
    /** Most cooked first, five at most; empty when there are too few to rank. */
    val topDishes: List<WrappedDish> = emptyList(),
)

@Serializable
data class WrappedDish(val title: String, val recipe: WrappedRecipe? = null, val times: Int)

@Serializable
data class WrappedCookbooks(val saves: Int, val cookbooksJoined: Int, val topCookbook: WrappedCookbook? = null)

@Serializable
data class WrappedCookbook(val id: Long, val title: String, val imageVersion: Long = 0, val saves: Int)
