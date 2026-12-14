package main.com.xavierclavel.other

import com.xavierclavel.services.WrappedService
import main.com.xavierclavel.utils.FetchPlanTest
import main.com.xavierclavel.utils.createLike
import main.com.xavierclavel.utils.createRecipe
import main.com.xavierclavel.utils.planMeal
import main.com.xavierclavel.utils.recipeDTO
import org.junit.jupiter.api.Test
import org.koin.test.inject
import shared.dto.MealPlanEntryDTO
import shared.enums.Locale
import shared.enums.MealSlot
import java.time.LocalDate

/**
 * Guards Cooknco Wrapped against N+1: an edition reads a year of recipes, likes and dishes,
 * and every card is grouped counts plus one visibility check for everything it names — never
 * a query per recipe, per like or per dish.
 */
class WrappedFetchPlanTest : FetchPlanTest() {
    private val wrappedService: WrappedService by inject()

    @Test
    fun `an edition costs the same however busy the year was`() = runTest {
        val me = userService.findByMail(USER1).id
        userService.getEntityById(me).grantPremiumForever().update()
        val year = LocalDate.now().year
        // Every card the growth touches is already past its threshold, so what grows is rows,
        // not the number of cards whose queries a threshold had skipped
        val mine = mutableListOf<Long>()
        suspend fun cookMore(n: Int, month: Int) = runAsUser1 {
            repeat(n) { i ->
                val id = client.createRecipe(recipeDTO.copy(title = "Mine $month-$i")).id
                mine += id
                client.planMeal(MealPlanEntryDTO(date = LocalDate.of(year, month, i + 1).toString(), slot = MealSlot.LUNCH, recipeId = id))
            }
        }
        cookMore(5, 1)
        runAsUser2 { client.createLike(mine.first()) }
        assertQueryCountDoesNotGrow(
            what = "WrappedService.build",
            // One element per recipe the edition counted, so the comparison sees the year grow
            read = { List(wrappedService.build(userService.getEntityById(me), year, Locale.EN).recipes?.count ?: 0) { it } },
            grow = {
                cookMore(6, 2)
                runAsUser2 { mine.drop(1).forEach { client.createLike(it) } }
            },
        )
    }
}
