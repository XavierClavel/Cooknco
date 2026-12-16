package shared.infodto

import kotlinx.serialization.Serializable
import shared.enums.DishClass
import shared.enums.WrappedPersona

/**
 * One account's year in the kitchen — Cooknco Wrapped. See `WrappedService`.
 *
 * Facts only, never sentences: every client writes its own copy around these numbers, in its
 * own languages, the way it phrases an error from a cause.
 *
 * One nullable section per card rather than a list of typed cards: the app keeps its own copy
 * of this class (it is a separate Gradle build), and the web reads it as plain JSON, so a flat
 * object is the shape all three can agree on. A section is null — or a list empty — when its
 * card's threshold was not met, and the card is then left out rather than shown with a zero.
 * A card added later is a new nullable field, which an older client ignores.
 */
@Serializable
data class WrappedInfo(
    val year: Int,
    val userId: Long,
    val username: String,
    val userImageVersion: Long,
    /** Whether the meal plan is open to this account, which decides between [cooked] and the lock card. */
    val isPremium: Boolean,

    val recipes: WrappedRecipes? = null,
    val persona: WrappedPersonaInfo? = null,
    val topIngredients: List<WrappedIngredient> = emptyList(),
    val crowdFavourite: WrappedFavourite? = null,
    val community: WrappedCommunity? = null,
    val favouriteCook: WrappedCook? = null,
    val cooked: WrappedCooked? = null,
    /** Σ preparation + cooking time of the recipes cooked through the meal plan, in minutes. */
    val stoveMinutes: Int? = null,
    val cookbooks: WrappedCookbooks? = null,
) {
    /** Nothing to celebrate: the clients show "come back next year" instead of a deck. */
    val isEmpty: Boolean
        get() = recipes == null && persona == null && topIngredients.isEmpty() && crowdFavourite == null &&
            community == null && favouriteCook == null && cooked == null && stoveMinutes == null &&
            cookbooks == null
}

/** A recipe a card names — only ever one the reader can still open. */
@Serializable
data class WrappedRecipe(
    val id: Long,
    val title: String,
    val imageVersion: Long,
)

@Serializable
data class WrappedRecipes(
    val count: Int,
    /** The first recipe of the year the reader can still open, if any is. */
    val first: WrappedRecipe? = null,
    /** Recipes written in each month, January first: always twelve entries. */
    val byMonth: List<Int>,
)

@Serializable
data class WrappedPersonaInfo(
    val persona: WrappedPersona,
    /** The class most of the year's dishes were, for the clients that want to say so. */
    val topDishClass: DishClass? = null,
)

@Serializable
data class WrappedIngredient(
    val id: Long,
    /** In the reader's language, falling back to whichever the catalogue has. */
    val name: String,
    /** How many of the year's recipes and cooked dishes used it. */
    val count: Int,
)

@Serializable
data class WrappedFavourite(
    val recipe: WrappedRecipe,
    /** Likes it received this year, from other accounts. */
    val likes: Int,
)

@Serializable
data class WrappedCommunity(
    val likesReceived: Int,
    val newFollowers: Int,
    /** Times another account saved one of this account's recipes into a cookbook. */
    val savesByOthers: Int,
)

@Serializable
data class WrappedCook(
    val userId: Long,
    val username: String,
    val imageVersion: Long,
    /** Likes given to, and saves made of, their recipes this year. */
    val interactions: Int,
)

@Serializable
data class WrappedCooked(
    val dishes: Int,
    val servings: Int,
    /** Meals planned as not cooked — eaten out, ordered in. */
    val mealsOut: Int,
    val longestStreakDays: Int,
    /**
     * `yyyy-MM-dd` of the first dish planned this year. The meal plan is younger than the
     * year, so the clients say "since …" rather than "this year".
     */
    val since: String,
    /** The first of [topDishes], on its own: what app builds older than that list read. */
    val mostCooked: WrappedDish? = null,
    /** The dishes cooked most, most first: at most five, and empty when too few were cooked twice to rank. */
    val topDishes: List<WrappedDish> = emptyList(),
)

/** A planned dish: its recipe while the reader can still open it, else the title it was planned under. */
@Serializable
data class WrappedDish(
    val title: String,
    val recipe: WrappedRecipe? = null,
    val times: Int,
)

@Serializable
data class WrappedCookbooks(
    /** Recipes this account saved into a cookbook this year. */
    val saves: Int,
    val cookbooksJoined: Int,
    val topCookbook: WrappedCookbook? = null,
)

@Serializable
data class WrappedCookbook(
    val id: Long,
    val title: String,
    val imageVersion: Long,
    /** Recipes this account saved into it this year. */
    val saves: Int,
)
