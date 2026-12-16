package main.com.xavierclavel.controllertests

import com.xavierclavel.ApplicationTest
import com.xavierclavel.TestBuilderWrapper
import com.xavierclavel.models.query.QRecipe
import com.xavierclavel.services.WrappedService
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import main.com.xavierclavel.utils.addCookbookRecipe
import main.com.xavierclavel.utils.createCookbook
import main.com.xavierclavel.utils.createIngredient
import main.com.xavierclavel.utils.createLike
import main.com.xavierclavel.utils.createRecipe
import main.com.xavierclavel.utils.hideRecipe
import main.com.xavierclavel.utils.ingredientDTO
import main.com.xavierclavel.utils.planMeal
import main.com.xavierclavel.utils.recipeDTO
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.koin.test.inject
import shared.dto.MealPlanEntryDTO
import shared.dto.RecipeDTO
import shared.dto.UserSettingsDTO
import shared.enums.DishClass
import shared.enums.Locale
import shared.enums.MealSlot
import shared.enums.WrappedPersona
import shared.infodto.WrappedInfo
import shared.utils.URL.WRAPPED_URL
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Cooknco Wrapped: the caller's own year, open in December and January, free for everyone.
 *
 * What is worth holding is the two rules every card follows: a card whose threshold is not
 * met is left out, and a card only *names* what the reader can still open while the counts
 * it contributed stand. See `WrappedService`.
 */
class WrappedControllerTest : ApplicationTest() {
    private val wrappedService: WrappedService by inject()

    /** The edition under test: this year's, so rows the API stamps "now" fall inside it. */
    private val year = LocalDate.now().year
    private val json = Json { ignoreUnknownKeys = true }

    private fun today(date: LocalDate) {
        wrappedService.clock = Clock.fixed(date.atStartOfDay(ZoneId.systemDefault()).plusHours(12).toInstant(), ZoneId.systemDefault())
    }

    private fun inDecember() = today(LocalDate.of(year, 12, 15))

    @AfterEach
    fun resetClock() {
        wrappedService.clock = Clock.systemDefaultZone()
    }

    private suspend fun HttpClient.wrapped(locale: Locale? = null): WrappedInfo {
        val response = get(WRAPPED_URL + (locale?.let { "?locale=${it.name.lowercase()}" } ?: ""))
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return json.decodeFromString(response.bodyAsText())
    }

    private fun idOf(mail: String) = userService.findByMail(mail).id

    private fun moveRecipe(id: Long, to: LocalDateTime) {
        QRecipe().id.eq(id).findOne()!!.apply { creationDate = to }.update()
    }

    private suspend fun <T> TestBuilderWrapper.asUser2(block: suspend TestBuilderWrapper.() -> T): T {
        var result: T? = null
        runAsUser2 { result = block() }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    // ------------------------------------------------------------- the window

    @Test
    fun `there is no wrapped outside december and january`() = runTest {
        today(LocalDate.of(year, 6, 15))
        runAsUser1 {
            client.get(WRAPPED_URL).apply {
                assertEquals(HttpStatusCode.NotFound, status)
                assertContains(bodyAsText(), "wrapped_not_open")
            }
        }
    }

    @Test
    fun `january still serves the year that just ended`() = runTest {
        today(LocalDate.of(year + 1, 1, 20))
        runAsUser1 { assertEquals(year, client.wrapped().year) }
        today(LocalDate.of(year + 1, 2, 1))
        runAsUser1 { assertEquals(HttpStatusCode.NotFound, client.get(WRAPPED_URL).status) }
    }

    @Test
    fun `an admin can look at this year's before it opens`() = runTest {
        today(LocalDate.of(year, 6, 15))
        runAsAdmin { assertEquals(year, client.wrapped().year) }
    }

    @Test
    fun `wrapped needs a session`() = runTest {
        inDecember()
        assertEquals(HttpStatusCode.Unauthorized, client.get(WRAPPED_URL).status)
    }

    // ------------------------------------------------------------- the cards

    @Test
    fun `a silent account gets an empty edition, and no lock card claim`() = runTest {
        inDecember()
        runAsUser1 {
            val wrapped = client.wrapped()
            assertTrue(wrapped.isEmpty)
            assertEquals(false, wrapped.isPremium)
            assertNull(wrapped.cooked)
        }
    }

    @Test
    fun `recipes written count the year and nothing either side of it`() = runTest {
        inDecember()
        runAsUser1 {
            val before = client.createRecipe(recipeDTO.copy(title = "Last year")).id
            val first = client.createRecipe(recipeDTO.copy(title = "New year")).id
            client.createRecipe(recipeDTO.copy(title = "Today"))
            moveRecipe(before, LocalDateTime.of(year - 1, 12, 31, 23, 59, 59))
            moveRecipe(first, LocalDateTime.of(year, 1, 1, 0, 0))

            val recipes = assertNotNull(client.wrapped().recipes)
            assertEquals(2, recipes.count)
            assertEquals(first, recipes.first?.id)
            assertEquals(12, recipes.byMonth.size)
            assertEquals(2, recipes.byMonth.sum())
            assertTrue(recipes.byMonth[0] >= 1)
        }
    }

    @Test
    fun `the crowd favourite moves when it is hidden, and its likes still count`() = runTest {
        inDecember()
        val user3 = "user3"
        setupTestUser(user3)
        var popular = 0L
        var other = 0L
        runAsUser1 {
            popular = client.createRecipe(recipeDTO.copy(title = "Popular")).id
            other = client.createRecipe(recipeDTO.copy(title = "Other")).id
            // Liking your own recipe is not receiving a like
            client.createLike(other)
        }
        runAsUser2 { client.createLike(popular); client.createLike(other) }
        runAs(user3) { client.createLike(popular) }

        runAsUser1 {
            val wrapped = client.wrapped()
            assertEquals(popular, wrapped.crowdFavourite?.recipe?.id)
            assertEquals(2, wrapped.crowdFavourite?.likes)
            assertEquals(3, wrapped.community?.likesReceived)
        }
        runAsAdmin { client.hideRecipe(popular, "test") }
        runAsUser1 {
            val wrapped = client.wrapped()
            assertEquals(other, wrapped.crowdFavourite?.recipe?.id)
            assertEquals(3, wrapped.community?.likesReceived)
        }
    }

    @Test
    fun `the favourite cook is somebody else whose profile the reader can open`() = runTest {
        inDecember()
        val recipes = asUser2 { List(3) { client.createRecipe(recipeDTO.copy(title = "Hers $it")).id } }
        runAsUser1 {
            val mine = client.createRecipe(recipeDTO.copy(title = "Mine")).id
            recipes.forEach { client.createLike(it) }
            client.createLike(mine)
            val cook = assertNotNull(client.wrapped().favouriteCook)
            assertEquals(idOf(USER2), cook.userId)
            assertEquals(3, cook.interactions)
        }
        // Gone private, and never followed: no longer theirs to name
        userService.updateSettings(idOf(USER2), UserSettingsDTO(isAccountPublic = false))
        runAsUser1 { assertNull(client.wrapped().favouriteCook) }
    }

    @Test
    fun `top ingredients are named in the reader's language`() = runTest {
        inDecember()
        var ids = listOf<Long>()
        runAsAdmin {
            ids = List(5) { i ->
                client.createIngredient(ingredientDTO.copy(name = mapOf(Locale.FR to "Ingrédient $i", Locale.EN to "Ingredient $i"))).id
            }
        }
        runAsUser1 {
            client.createRecipe(recipeDTO.copy(ingredients = ids.map { RecipeDTO.RecipeIngredientDTO(id = it) }.toMutableList()))
            client.createRecipe(recipeDTO.copy(title = "Again", ingredients = mutableListOf(RecipeDTO.RecipeIngredientDTO(id = ids[3]))))
            val top = client.wrapped(Locale.EN).topIngredients
            assertEquals(5, top.size)
            assertEquals("Ingredient 3", top.first().name)
            assertEquals(2, top.first().count)
            assertEquals("Ingrédient 3", client.wrapped(Locale.FR).topIngredients.first().name)
        }
    }

    @Test
    fun `fewer than five ingredients is no ingredient card`() = runTest {
        inDecember()
        var id = 0L
        runAsAdmin { id = client.createIngredient(ingredientDTO.copy(name = mapOf(Locale.EN to "Salt"))).id }
        runAsUser1 {
            client.createRecipe(recipeDTO.copy(ingredients = mutableListOf(RecipeDTO.RecipeIngredientDTO(id = id))))
            assertTrue(client.wrapped().topIngredients.isEmpty())
        }
    }

    @Test
    fun `what was cooked comes from the meal plan, for a planner`() = runTest {
        inDecember()
        userService.getEntityById(idOf(USER1)).grantPremiumForever().update()
        runAsUser1 {
            val stew = client.createRecipe(
                recipeDTO.copy(title = "Stew", dishClass = DishClass.MAIN_DISH, preparationTime = 30, cookingTime = 60),
            ).id
            val day = { d: Int -> LocalDate.of(year, 3, d).toString() }
            client.planMeal(MealPlanEntryDTO(date = day(2), slot = MealSlot.DINNER, recipeId = stew, servings = 4))
            client.planMeal(MealPlanEntryDTO(date = day(3), slot = MealSlot.DINNER, recipeId = stew, servings = 2))
            client.planMeal(MealPlanEntryDTO(date = day(4), slot = MealSlot.LUNCH, title = "Leftovers"))
            client.planMeal(MealPlanEntryDTO(date = day(9), slot = MealSlot.LUNCH, title = "Pasta"))
            client.planMeal(MealPlanEntryDTO(date = day(10), slot = MealSlot.LUNCH, title = "Salad"))
            client.planMeal(MealPlanEntryDTO(date = day(1), slot = MealSlot.DINNER, hasCooked = false))
            // Another year's plan is not this one's
            client.planMeal(MealPlanEntryDTO(date = LocalDate.of(year - 1, 12, 31).toString(), slot = MealSlot.DINNER, title = "Old"))

            val wrapped = client.wrapped()
            assertTrue(wrapped.isPremium)
            val cooked = assertNotNull(wrapped.cooked)
            assertEquals(5, cooked.dishes)
            assertEquals(4 + 2 + 3, cooked.servings)
            assertEquals(1, cooked.mealsOut)
            assertEquals(3, cooked.longestStreakDays)
            assertEquals(day(1), cooked.since)
            assertEquals(stew, cooked.mostCooked?.recipe?.id)
            assertEquals(2, cooked.mostCooked?.times)
            // One repeated dish is a favourite, not a ranking
            assertTrue(cooked.topDishes.isEmpty())
            assertEquals(180, wrapped.stoveMinutes)
            assertNotNull(wrapped.persona)
        }
    }

    @Test
    fun `the five dishes cooked most are ranked, recipes and words alike`() = runTest {
        inDecember()
        userService.getEntityById(idOf(USER1)).grantPremiumForever().update()
        runAsUser1 {
            val stew = client.createRecipe(recipeDTO.copy(title = "Stew")).id
            var day = LocalDate.of(year, 3, 1)
            suspend fun cook(times: Int, recipeId: Long? = null, title: String? = null) = repeat(times) {
                client.planMeal(MealPlanEntryDTO(date = day.toString(), slot = MealSlot.DINNER, recipeId = recipeId, title = title))
                day = day.plusDays(1)
            }
            cook(3, title = "Pasta")
            cook(5, recipeId = stew)
            cook(2, title = "Soup")
            cook(2, title = "Curry")
            cook(4, title = "Salad")
            cook(2, title = "Pizza")
            cook(1, title = "Once")

            val cooked = assertNotNull(client.wrapped().cooked)
            // Equal counts go to the one cooked last, so it is the oldest of the three that drops out
            assertEquals(
                listOf("Stew" to 5, "Salad" to 4, "Pasta" to 3, "Pizza" to 2, "Curry" to 2),
                cooked.topDishes.map { it.title to it.times },
            )
            assertEquals(stew, cooked.topDishes.first().recipe?.id)
            assertNull(cooked.topDishes[1].recipe)
            assertEquals(cooked.topDishes.first(), cooked.mostCooked)
        }
    }

    @Test
    fun `a dish whose recipe went out of reach is named by its title`() = runTest {
        inDecember()
        userService.getEntityById(idOf(USER1)).grantPremiumForever().update()
        val theirs = asUser2 { client.createRecipe(recipeDTO.copy(title = "Their stew")).id }
        runAsUser1 {
            repeat(5) { d ->
                client.planMeal(MealPlanEntryDTO(date = LocalDate.of(year, 4, d + 1).toString(), slot = MealSlot.DINNER, recipeId = theirs))
            }
        }
        runAsAdmin { client.hideRecipe(theirs, "test") }
        runAsUser1 {
            val dish = assertNotNull(client.wrapped().cooked?.mostCooked)
            assertNull(dish.recipe)
            assertEquals("Their stew", dish.title)
            assertEquals(5, dish.times)
        }
    }

    @Test
    fun `cookbooks count the recipes saved and name one still belonged to`() = runTest {
        inDecember()
        val recipes = asUser2 { List(3) { client.createRecipe(recipeDTO.copy(title = "R$it")).id } }
        runAsUser1 {
            val book = client.createCookbook().id
            recipes.forEach { assertEquals(HttpStatusCode.OK, client.addCookbookRecipe(book, it).status) }
            val cookbooks = assertNotNull(client.wrapped().cookbooks)
            assertEquals(3, cookbooks.saves)
            assertEquals(1, cookbooks.cookbooksJoined)
            assertEquals(book, cookbooks.topCookbook?.id)
        }
        runAsUser2 {
            val community = client.wrapped().community
            assertEquals(3, community?.savesByOthers)
        }
    }

    @Test
    fun `the persona comes from the dishes of the year`() = runTest {
        inDecember()
        runAsUser1 {
            repeat(3) { client.createRecipe(recipeDTO.copy(title = "Cake $it", dishClass = DishClass.DESERT)) }
            assertEquals(WrappedPersona.PASTRY_CHEF, client.wrapped().persona?.persona)
        }
    }

    // ------------------------------------------------------------- the share card

    @Test
    fun `the share card is a png Chromium printed`() = runTest {
        inDecember()
        runAsUser1 {
            client.createRecipe(recipeDTO)
            val response = client.get("$WRAPPED_URL/card.png?locale=en")
            assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
            assertEquals(ContentType.Image.PNG, response.contentType()?.withoutParameters())
            val bytes = response.bodyAsBytes()
            // The PNG signature, then the IHDR chunk's width and height
            assertEquals(listOf(0x89, 0x50, 0x4E, 0x47), bytes.take(4).map { it.toInt() and 0xFF })
            fun int(at: Int) = (0..3).fold(0) { acc, i -> (acc shl 8) or (bytes[at + i].toInt() and 0xFF) }
            assertEquals(1080, int(16))
            assertEquals(1920, int(20))
        }
    }

    @Test
    fun `the share card follows the window too`() = runTest {
        today(LocalDate.of(year, 6, 15))
        runAsUser1 { assertEquals(HttpStatusCode.NotFound, client.get("$WRAPPED_URL/card.png").status) }
    }
}
