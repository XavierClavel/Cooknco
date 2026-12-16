package com.xavierclavel.cooknco.ui.wrapped

import com.xavierclavel.cooknco.data.WrappedCard
import com.xavierclavel.cooknco.data.wrappedCards
import com.xavierclavel.cooknco.navigation.WebRoutes
import com.xavierclavel.cooknco.network.ApiClient
import com.xavierclavel.cooknco.network.dto.WrappedCommunity
import com.xavierclavel.cooknco.network.dto.WrappedCooked
import com.xavierclavel.cooknco.network.dto.WrappedDish
import com.xavierclavel.cooknco.network.dto.WrappedInfo
import com.xavierclavel.cooknco.network.dto.WrappedRecipes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Which pages a year is told in. The rule is the backend's — a section left out is a card
 * skipped, never a zero — and the one card shown with nothing behind it is the meal plan's
 * lock, to an account the plan is not open to.
 */
class WrappedViewModelTest {

    private fun year(isPremium: Boolean = false) = WrappedInfo(year = 2026, userId = 1, username = "alice", isPremium = isPremium)

    @Test
    fun `an empty year has no deck and reads as unavailable`() {
        assertTrue(year().isEmpty)
        assertEquals(emptyList(), wrappedCards(year()))
        assertIs<WrappedLoad.Unavailable>(WrappedViewModel.loadOf(year()))
    }

    @Test
    fun `no edition open reads as unavailable`() {
        assertIs<WrappedLoad.Unavailable>(WrappedViewModel.loadOf(null))
    }

    @Test
    fun `only the sections sent become cards, between the intro and the summary`() {
        val info = year(isPremium = true).copy(
            recipes = WrappedRecipes(count = 3, byMonth = List(12) { 0 }),
            community = WrappedCommunity(likesReceived = 4, newFollowers = 0, savesByOthers = 1),
        )
        assertEquals(
            listOf(WrappedCard.INTRO, WrappedCard.RECIPES, WrappedCard.COMMUNITY, WrappedCard.SUMMARY),
            wrappedCards(info),
        )
    }

    @Test
    fun `an account without the meal plan is shown its card locked`() {
        val info = year(isPremium = false).copy(recipes = WrappedRecipes(count = 1, byMonth = List(12) { 0 }))
        assertEquals(
            listOf(WrappedCard.INTRO, WrappedCard.RECIPES, WrappedCard.COOKED_LOCKED, WrappedCard.SUMMARY),
            wrappedCards(info),
        )
    }

    @Test
    fun `a planner sees what they cooked, and a premium account with no plan sees nothing there`() {
        val cooked = WrappedCooked(dishes = 9, servings = 20, mealsOut = 1, longestStreakDays = 3, since = "2026-10-12")
        assertTrue(WrappedCard.COOKED in wrappedCards(year(isPremium = true).copy(cooked = cooked)))
        val premiumNoPlan = wrappedCards(year(isPremium = true).copy(recipes = WrappedRecipes(1, byMonth = List(12) { 0 })))
        assertTrue(WrappedCard.COOKED !in premiumNoPlan && WrappedCard.COOKED_LOCKED !in premiumNoPlan)
    }

    @Test
    fun `the top dishes follow what was cooked, only when there is a ranking`() {
        val cooked = WrappedCooked(dishes = 9, servings = 20, mealsOut = 1, longestStreakDays = 3, since = "2026-10-12")
        val ranked = cooked.copy(topDishes = listOf(WrappedDish("Stew", times = 4), WrappedDish("Pasta", times = 3), WrappedDish("Soup", times = 2)))
        assertTrue(WrappedCard.TOP_DISHES !in wrappedCards(year(isPremium = true).copy(cooked = cooked)))
        assertEquals(
            listOf(WrappedCard.INTRO, WrappedCard.COOKED, WrappedCard.TOP_DISHES, WrappedCard.SUMMARY),
            wrappedCards(year(isPremium = true).copy(cooked = ranked)),
        )
    }

    @Test
    fun `a field this build does not know is ignored`() {
        val json = """{"year":2026,"userId":1,"username":"a","isPremium":true,"stoveMinutes":90,"percentile":{"top":5}}"""
        val info = ApiClient.json.decodeFromString<WrappedInfo>(json)
        assertEquals(90, info.stoveMinutes)
    }

    @Test
    fun `the announcement's path opens the story`() {
        assertEquals("wrapped", WebRoutes.routeForPath("/wrapped"))
    }
}
