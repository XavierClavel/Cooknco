package main.com.xavierclavel.servicetests

import com.xavierclavel.services.WrappedService.Companion.longestStreak
import com.xavierclavel.services.WrappedService.Companion.personaOf
import com.xavierclavel.utils.WrappedCard
import org.junit.jupiter.api.Test
import shared.enums.DishClass
import shared.enums.DishClass.DESERT
import shared.enums.DishClass.DRINK
import shared.enums.DishClass.ENTREE
import shared.enums.DishClass.MAIN_DISH
import shared.enums.DishClass.SALTY_SNACK
import shared.enums.DishClass.SUGARY_SNACK
import shared.enums.Locale
import shared.enums.MealSlot
import shared.enums.WrappedPersona
import shared.infodto.WrappedCommunity
import shared.infodto.WrappedInfo
import shared.infodto.WrappedPersonaInfo
import shared.infodto.WrappedRecipes
import java.time.LocalDate
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The pure parts of Cooknco Wrapped: who a year makes somebody, streaks, and the card's copy. */
class WrappedRulesTest {

    private fun classes(vararg pairs: Pair<DishClass, Int>) = pairs.flatMap { (c, n) -> List(n) { c } }

    @Test
    fun `a sweet tooth is a pastry chef`() {
        assertEquals(WrappedPersona.PASTRY_CHEF, personaOf(classes(DESERT to 2, SUGARY_SNACK to 2, MAIN_DISH to 6), emptyList()))
    }

    @Test
    fun `snacks and drinks are an apero host`() {
        assertEquals(WrappedPersona.APERO_HOST, personaOf(classes(SALTY_SNACK to 3, DRINK to 1, MAIN_DISH to 6), emptyList()))
    }

    @Test
    fun `breakfast planned most is an early bird, but only over enough dishes`() {
        val mains = classes(MAIN_DISH to 6)
        assertEquals(WrappedPersona.EARLY_BIRD, personaOf(mains, List(5) { MealSlot.BREAKFAST }))
        assertEquals(WrappedPersona.MAIN_COURSE_MAESTRO, personaOf(mains, List(4) { MealSlot.BREAKFAST }))
    }

    @Test
    fun `a sweet tooth outranks a breakfast habit`() {
        assertEquals(WrappedPersona.PASTRY_CHEF, personaOf(classes(DESERT to 5), List(5) { MealSlot.BREAKFAST }))
    }

    @Test
    fun `mostly main dishes is a main course maestro`() {
        assertEquals(WrappedPersona.MAIN_COURSE_MAESTRO, personaOf(classes(MAIN_DISH to 5, ENTREE to 5), emptyList()))
    }

    @Test
    fun `a bit of everything is an explorer, and the rest are all-rounders`() {
        assertEquals(
            WrappedPersona.EXPLORER,
            personaOf(classes(MAIN_DISH to 3, ENTREE to 3, DESERT to 2, SALTY_SNACK to 2), emptyList()),
        )
        assertEquals(WrappedPersona.ALL_ROUNDER, personaOf(classes(MAIN_DISH to 4, ENTREE to 6), emptyList()))
    }

    @Test
    fun `the longest streak counts consecutive days once each`() {
        val d = LocalDate.of(2026, 3, 1)
        val days = listOf(d, d, d.plusDays(1), d.plusDays(2), d.plusDays(5), d.plusDays(6))
        assertEquals(3, longestStreak(days.shuffled()))
        assertEquals(0, longestStreak(emptyList()))
        // Across a month's end
        assertEquals(2, longestStreak(listOf(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 1))))
    }

    @Test
    fun `the card escapes the username and only states what the edition has`() {
        val info = WrappedInfo(
            year = 2026, userId = 1, username = "<b>chef</b>", userImageVersion = 0, isPremium = false,
            recipes = WrappedRecipes(count = 1, byMonth = List(12) { 0 }),
            persona = WrappedPersonaInfo(WrappedPersona.EXPLORER),
            community = WrappedCommunity(likesReceived = 12, newFollowers = 0, savesByOthers = 0),
        )
        val html = WrappedCard.html(info, Locale.FR)
        assertContains(html, "&lt;b&gt;chef&lt;/b&gt;")
        assertFalse(html.contains("<b>chef</b>"))
        assertContains(html, "recette écrite")
        assertContains(html, "aime reçus")
        assertContains(html, "Explorateur·rice")
        assertFalse(html.contains("abonné"), "a zero is left out, not printed")
        assertContains(WrappedCard.html(info.copy(persona = null), Locale.EN), "recipe written")
    }
}
