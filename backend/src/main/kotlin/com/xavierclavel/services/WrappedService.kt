package com.xavierclavel.services

import com.xavierclavel.models.MealPlanEntry
import com.xavierclavel.models.User
import com.xavierclavel.models.query.QCookbook
import com.xavierclavel.models.jointables.query.QCookbookRecipe
import com.xavierclavel.models.jointables.query.QCookbookUser
import com.xavierclavel.models.jointables.query.QFollow
import com.xavierclavel.models.query.QIngredient
import com.xavierclavel.models.jointables.query.QLike
import com.xavierclavel.models.localization.query.QLocalizedIngredientName
import com.xavierclavel.models.query.QMealPlanEntry
import com.xavierclavel.models.query.QRecipe
import com.xavierclavel.models.jointables.query.QRecipeIngredient
import com.xavierclavel.models.query.QUser
import com.xavierclavel.utils.Configuration
import com.xavierclavel.utils.countByParent
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import shared.enums.DishClass
import shared.enums.Locale
import shared.enums.MealSlot
import shared.enums.WrappedPersona
import shared.infodto.WrappedCommunity
import shared.infodto.WrappedCook
import shared.infodto.WrappedCookbook
import shared.infodto.WrappedCookbooks
import shared.infodto.WrappedCooked
import shared.infodto.WrappedDish
import shared.infodto.WrappedFavourite
import shared.infodto.WrappedInfo
import shared.infodto.WrappedIngredient
import shared.infodto.WrappedPersonaInfo
import shared.infodto.WrappedRecipe
import shared.infodto.WrappedRecipes
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.MonthDay

/**
 * Cooknco Wrapped: one account's year in the kitchen, built from what the database already
 * dates — recipes written, likes, follows, cookbook saves, and the meal plan. See
 * `docs/wrapped-plan.md`.
 *
 * Built on request rather than stored: an edition is a dozen grouped, indexed queries, and
 * nothing about it has to survive the month it is open for.
 *
 * Two rules hold every card up:
 * - **A card whose threshold is not met is left out** (its section null), never shown with a
 *   zero. The thresholds are the constants below.
 * - **Counts stand, names are the reader's.** A like on a recipe since hidden still happened,
 *   so it is counted; but a card only *names* a recipe the reader can still open, a cook
 *   whose profile they can still open, and a cookbook they still belong to.
 */
class WrappedService : KoinComponent {
    private val recipeService: RecipeService by inject()
    private val configuration: Configuration by inject()

    /** What "today" is. Swapped by the tests that pin the opening window. */
    var clock: Clock = Clock.systemDefaultZone()

    /**
     * The year whose edition is open today, or null when none is.
     *
     * An edition opens on `opensOn` of its year and closes on `closesOn` — the next year's
     * when the window crosses New Year, which is the default. An ADMIN always gets one, the
     * current year's outside the window, so the deck can be looked at before it opens.
     */
    fun editionYear(isAdmin: Boolean): Int? {
        val today = LocalDate.now(clock)
        val opens = MonthDay.parse("--${configuration.wrapped.opensOn}")
        val closes = MonthDay.parse("--${configuration.wrapped.closesOn}")
        val day = MonthDay.from(today)
        val year = when {
            // A window within one year: December 1st to December 31st, say
            !opens.isAfter(closes) -> today.year.takeIf { !day.isBefore(opens) && !day.isAfter(closes) }
            !day.isBefore(opens) -> today.year
            !day.isAfter(closes) -> today.year - 1
            else -> null
        }
        return year ?: if (isAdmin) today.year else null
    }

    fun build(user: User, year: Int, locale: Locale): WrappedInfo {
        val start = LocalDate.of(year, 1, 1).atStartOfDay()
        val end = start.plusYears(1)

        val written = recipesWritten(user.id, start, end)
        val plan = QMealPlanEntry()
            .owner.id.eq(user.id)
            .date.between(start.toLocalDate(), end.toLocalDate().minusDays(1))
            .findList()
        val cookedDishes = plan.filter { it.hasCooked }
        val plannedRecipes = plannedRecipes(cookedDishes)

        val likesReceived = likesReceivedByRecipe(user.id, start, end)
        val readable = recipeService.findReadable(
            user.id,
            plan.mapNotNull { it.recipe?.id }.toSet(),
        )

        return WrappedInfo(
            year = year,
            userId = user.id,
            username = user.username,
            userImageVersion = user.imageVersion,
            isPremium = user.hasPremiumAccess(),
            recipes = recipesCard(written),
            persona = personaCard(written, cookedDishes, plannedRecipes),
            topIngredients = topIngredients(written, cookedDishes, locale),
            crowdFavourite = crowdFavourite(likesReceived),
            community = community(user.id, start, end, likesReceived.values.sum()),
            favouriteCook = favouriteCook(user.id, start, end),
            cooked = cookedCard(plan, readable),
            stoveMinutes = stoveMinutes(cookedDishes, plannedRecipes),
            cookbooks = cookbooksCard(user.id, start, end),
        )
    }

    // ------------------------------------------------------------------ the cards

    /** What a card needs of a recipe this account wrote. */
    private class Written(
        val id: Long,
        val title: String,
        val imageVersion: Long,
        val dishClass: DishClass,
        val creationDate: LocalDateTime,
        /** Hidden by a moderator: counted, never named. */
        val isHidden: Boolean,
    )

    private fun recipesWritten(userId: Long, start: LocalDateTime, end: LocalDateTime): List<Written> =
        QRecipe()
            .select(
                QRecipe.Alias.id, QRecipe.Alias.title, QRecipe.Alias.imageVersion,
                QRecipe.Alias.dishClass, QRecipe.Alias.creationDate, QRecipe.Alias.isHidden,
            )
            .owner.id.eq(userId)
            // A recipe its author asked to delete is not one they want celebrated
            .taggedForDeletion.isFalse
            .creationDate.ge(start)
            .creationDate.lt(end)
            .orderBy().creationDate.asc().id.asc()
            .findList()
            .map { Written(it.id, it.title, it.imageVersion, it.dishClass, it.creationDate, it.isHidden) }

    private fun recipesCard(written: List<Written>): WrappedRecipes? {
        if (written.size < MIN_RECIPES) return null
        val byMonth = IntArray(12)
        written.forEach { byMonth[it.creationDate.monthValue - 1]++ }
        return WrappedRecipes(
            count = written.size,
            first = written.firstOrNull { !it.isHidden }?.let { WrappedRecipe(it.id, it.title, it.imageVersion) },
            byMonth = byMonth.toList(),
        )
    }

    /** What a card needs of a recipe that was cooked through the meal plan. */
    private class Planned(val dishClass: DishClass, val minutes: Int)

    /**
     * The recipes behind the year's cooked dishes, readable or not: the cooking happened
     * either way. A recipe since deleted for real is gone, and so is what it would have added.
     */
    private fun plannedRecipes(cooked: List<MealPlanEntry>): Map<Long, Planned> {
        val ids = cooked.mapNotNull { it.recipe?.id }.toSet()
        if (ids.isEmpty()) return emptyMap()
        return QRecipe()
            .select(QRecipe.Alias.id, QRecipe.Alias.dishClass, QRecipe.Alias.preparationTime, QRecipe.Alias.cookingTime)
            .id.`in`(ids)
            .findList()
            .associate { it.id to Planned(it.dishClass, (it.preparationTime ?: 0) + (it.cookingTime ?: 0)) }
    }

    private fun personaCard(
        written: List<Written>,
        cooked: List<MealPlanEntry>,
        planned: Map<Long, Planned>,
    ): WrappedPersonaInfo? {
        if (written.size < MIN_RECIPES_FOR_PERSONA && cooked.size < MIN_DISHES) return null
        val classes = written.map { it.dishClass } + cooked.mapNotNull { dish -> dish.recipe?.id?.let { planned[it]?.dishClass } }
        val persona = personaOf(classes, cooked.map { it.slot })
        return WrappedPersonaInfo(
            persona = persona,
            topDishClass = classes.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key,
        )
    }

    /**
     * The catalogue ingredients the year was cooked with: every recipe written counts once,
     * and every cooked dish counts once more. Free-text rows are left out — "sel fin" and
     * "Sel" are one ingredient to a cook and two to a count.
     */
    private fun topIngredients(written: List<Written>, cooked: List<MealPlanEntry>, locale: Locale): List<WrappedIngredient> {
        val weight = HashMap<Long, Int>()
        written.forEach { weight.merge(it.id, 1, Int::plus) }
        cooked.forEach { dish -> dish.recipe?.id?.let { weight.merge(it, 1, Int::plus) } }
        if (weight.isEmpty()) return emptyList()

        val uses = QRecipeIngredient()
            .select(QRecipeIngredient.Alias.id)
            .recipe.fetch(QRecipe.Alias.id)
            .ingredient.fetch(QIngredient.Alias.id)
            .recipe.id.`in`(weight.keys)
            .ingredient.id.isNotNull()
            .findList()
            .mapNotNull { row -> row.ingredient?.id?.let { ingredient -> row.recipe?.id?.let { it to ingredient } } }
            .distinct()

        val counts = HashMap<Long, Int>()
        uses.forEach { (recipe, ingredient) -> counts.merge(ingredient, weight[recipe] ?: 0, Int::plus) }
        if (counts.size < MIN_INGREDIENTS) return emptyList()

        val top = counts.entries
            .sortedWith(compareByDescending<Map.Entry<Long, Int>> { it.value }.thenBy { it.key })
            .take(TOP_INGREDIENTS)
        val names = QLocalizedIngredientName()
            .ingredient.id.`in`(top.map { it.key })
            .findList()
            .groupBy { it.ingredient?.id }
        return top.mapNotNull { (id, count) ->
            val translations = names[id].orEmpty()
            val name = (translations.firstOrNull { it.locale == locale } ?: translations.firstOrNull())?.name
                ?: return@mapNotNull null
            WrappedIngredient(id = id, name = name, count = count)
        }
    }

    /** Likes this account's recipes received this year from other accounts, by recipe. */
    private fun likesReceivedByRecipe(userId: Long, start: LocalDateTime, end: LocalDateTime): Map<Long, Int> =
        QLike()
            .select("${QLike.Alias.recipe.id}, count(*)")
            .recipe.owner.id.eq(userId)
            .user.id.ne(userId)
            .user.isBanned.isFalse
            .creationDate.ge(start)
            .creationDate.lt(end)
            .query()
            .countByParent()

    private fun crowdFavourite(likes: Map<Long, Int>): WrappedFavourite? {
        if (likes.isEmpty()) return null
        // The author always reads their own recipes, so only what a moderator or the author
        // themselves took away keeps one from being named
        val nameable = QRecipe()
            .select(QRecipe.Alias.id, QRecipe.Alias.title, QRecipe.Alias.imageVersion)
            .id.`in`(likes.keys)
            .isHidden.isFalse
            .taggedForDeletion.isFalse
            .findList()
        val best = nameable.maxWithOrNull(compareBy({ likes[it.id] ?: 0 }, { -it.id })) ?: return null
        return WrappedFavourite(WrappedRecipe(best.id, best.title, best.imageVersion), likes[best.id] ?: 0)
    }

    private fun community(userId: Long, start: LocalDateTime, end: LocalDateTime, likesReceived: Int): WrappedCommunity? {
        val newFollowers = QFollow()
            .user.id.eq(userId)
            .pending.isFalse
            .followedSince.ge(start)
            .followedSince.lt(end)
            .findCount()
        val savesByOthers = QCookbookRecipe()
            .recipe.owner.id.eq(userId)
            .addedBy.id.ne(userId)
            .additionDate.ge(start)
            .additionDate.lt(end)
            .findCount()
        if (likesReceived == 0 && newFollowers == 0 && savesByOthers == 0) return null
        return WrappedCommunity(likesReceived = likesReceived, newFollowers = newFollowers, savesByOthers = savesByOthers)
    }

    /**
     * The author whose recipes this account liked and saved most this year — never itself,
     * and only somebody whose profile it can still open: not banned, and public or followed.
     */
    private fun favouriteCook(userId: Long, start: LocalDateTime, end: LocalDateTime): WrappedCook? {
        val liked = QLike()
            .select("${QLike.Alias.recipe.id}, count(*)")
            .user.id.eq(userId)
            .creationDate.ge(start)
            .creationDate.lt(end)
            .query()
            .countByParent()
        val saved = QCookbookRecipe()
            .select("${QCookbookRecipe.Alias.recipe.id}, count(*)")
            .addedBy.id.eq(userId)
            .additionDate.ge(start)
            .additionDate.lt(end)
            .query()
            .countByParent()
        val perRecipe = HashMap(liked).apply { saved.forEach { (id, n) -> merge(id, n, Int::plus) } }
        if (perRecipe.isEmpty()) return null

        val ownerOf = QRecipe()
            .select(QRecipe.Alias.id)
            .owner.fetch(QUser.Alias.id)
            .id.`in`(perRecipe.keys)
            .findList()
            .mapNotNull { recipe -> recipe.owner?.id?.let { recipe.id to it } }
            .toMap()
        val perCook = HashMap<Long, Int>()
        perRecipe.forEach { (recipe, n) -> ownerOf[recipe]?.takeIf { it != userId }?.let { perCook.merge(it, n, Int::plus) } }
        val candidates = perCook.filterValues { it >= MIN_COOK_INTERACTIONS }
        if (candidates.isEmpty()) return null

        val followed = QFollow()
            .select(QFollow.Alias.id)
            .user.fetch(QUser.Alias.id)
            .follower.id.eq(userId)
            .pending.isFalse
            .user.id.`in`(candidates.keys)
            .findList()
            .mapNotNull { it.user?.id }
            .toSet()
        val cook = QUser()
            .id.`in`(candidates.keys)
            .isBanned.isFalse
            .findList()
            .filter { it.isAccountPublic || it.id in followed }
            .maxWithOrNull(compareBy({ candidates[it.id] ?: 0 }, { -it.id }))
            ?: return null
        return WrappedCook(cook.id, cook.username, cook.imageVersion, candidates[cook.id] ?: 0)
    }

    private fun cookedCard(plan: List<MealPlanEntry>, readable: Map<Long, com.xavierclavel.models.Recipe>): WrappedCooked? {
        val cooked = plan.filter { it.hasCooked }
        if (cooked.size < MIN_DISHES) return null

        // The same recipe twice is one dish cooked twice; words are matched as a cook types them
        val ranked = cooked
            .groupBy { it.recipe?.id?.let { id -> "recipe:$id" } ?: "words:${it.title.trim().lowercase()}" }
            .values
            .filter { it.size >= MIN_TIMES_COOKED }
            .sortedWith(compareByDescending<List<MealPlanEntry>> { it.size }.thenByDescending { group -> group.maxOf { it.date } })
            .take(TOP_DISHES)
            .map { group ->
                val newest = group.maxBy { it.date }
                val recipe = newest.recipe?.id?.let { readable[it] }
                WrappedDish(
                    title = recipe?.title ?: newest.title,
                    recipe = recipe?.let { WrappedRecipe(it.id, it.title, it.imageVersion) },
                    times = group.size,
                )
            }

        return WrappedCooked(
            dishes = cooked.size,
            // A dish nobody said the size of fed somebody
            servings = cooked.sumOf { it.servings ?: 1 },
            mealsOut = plan.count { !it.hasCooked },
            longestStreakDays = longestStreak(cooked.map { it.date }),
            since = plan.minOf { it.date }.toString(),
            mostCooked = ranked.firstOrNull(),
            topDishes = if (ranked.size < MIN_TOP_DISHES) emptyList() else ranked,
        )
    }

    private fun stoveMinutes(cooked: List<MealPlanEntry>, planned: Map<Long, Planned>): Int? =
        cooked.sumOf { dish -> dish.recipe?.id?.let { planned[it]?.minutes } ?: 0 }
            .takeIf { it >= MIN_STOVE_MINUTES }

    private fun cookbooksCard(userId: Long, start: LocalDateTime, end: LocalDateTime): WrappedCookbooks? {
        val savesByCookbook = QCookbookRecipe()
            .select("${QCookbookRecipe.Alias.cookbook.id}, count(*)")
            .addedBy.id.eq(userId)
            .additionDate.ge(start)
            .additionDate.lt(end)
            .query()
            .countByParent()
        val saves = savesByCookbook.values.sum()
        if (saves < MIN_SAVES) return null

        val joined = QCookbookUser()
            .user.id.eq(userId)
            .joinDate.ge(start)
            .joinDate.lt(end)
            .findCount()
        // Only a cookbook it still belongs to: one it was removed from is no longer its to name
        val stillMember = QCookbookUser()
            .select(QCookbookUser.Alias.id)
            .cookbook.fetch(QCookbook.Alias.id)
            .user.id.eq(userId)
            .cookbook.id.`in`(savesByCookbook.keys)
            .findList()
            .mapNotNull { it.cookbook?.id }
            .toSet()
        val top = savesByCookbook
            .filterKeys { it in stillMember }
            .maxWithOrNull(compareBy({ it.value }, { -it.key }))
            ?.let { (id, n) ->
                QCookbook()
                    .select(QCookbook.Alias.id, QCookbook.Alias.title, QCookbook.Alias.imageVersion)
                    .id.eq(id)
                    .findOne()
                    ?.let { WrappedCookbook(it.id, it.title, it.imageVersion, n) }
            }
        return WrappedCookbooks(saves = saves, cookbooksJoined = joined, topCookbook = top)
    }

    companion object {
        const val MIN_RECIPES = 1
        const val MIN_RECIPES_FOR_PERSONA = 3
        const val MIN_DISHES = 5
        const val MIN_INGREDIENTS = 5
        const val TOP_INGREDIENTS = 5
        const val MIN_COOK_INTERACTIONS = 3
        const val MIN_TIMES_COOKED = 2
        /** Fewer repeated dishes than this is a favourite, not a ranking. */
        const val MIN_TOP_DISHES = 3
        const val TOP_DISHES = 5
        const val MIN_STOVE_MINUTES = 60
        const val MIN_SAVES = 3

        /**
         * What kind of cook a year of dishes makes somebody. The first rule that holds wins,
         * so the order is the priority: a sweet tooth is more telling than a habit of
         * planning breakfast, and a habit is more telling than eating mostly main dishes.
         *
         * @param classes the class of every recipe written and every recipe cooked
         * @param slots the meal of every dish cooked through the plan
         */
        fun personaOf(classes: List<DishClass>, slots: List<MealSlot>): WrappedPersona {
            fun share(vararg of: DishClass): Double =
                if (classes.isEmpty()) 0.0 else classes.count { it in of }.toDouble() / classes.size
            val topSlot = slots.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            val largestShare = classes.groupingBy { it }.eachCount().values.maxOrNull()
                ?.let { it.toDouble() / classes.size } ?: 0.0
            return when {
                share(DishClass.DESERT, DishClass.SUGARY_SNACK) >= 0.4 -> WrappedPersona.PASTRY_CHEF
                share(DishClass.SALTY_SNACK, DishClass.DRINK) >= 0.4 -> WrappedPersona.APERO_HOST
                slots.size >= MIN_DISHES && topSlot == MealSlot.BREAKFAST -> WrappedPersona.EARLY_BIRD
                share(DishClass.MAIN_DISH) >= 0.5 -> WrappedPersona.MAIN_COURSE_MAESTRO
                classes.toSet().size >= 3 && largestShare <= 0.3 -> WrappedPersona.EXPLORER
                else -> WrappedPersona.ALL_ROUNDER
            }
        }

        /** The most consecutive days with at least one dish on each. */
        fun longestStreak(dates: List<LocalDate>): Int {
            val days = dates.toSortedSet()
            var best = 0
            var run = 0
            var previous: LocalDate? = null
            for (day in days) {
                run = if (previous != null && previous.plusDays(1) == day) run + 1 else 1
                best = maxOf(best, run)
                previous = day
            }
            return best
        }
    }
}
