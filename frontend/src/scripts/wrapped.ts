import apiClient from '@/plugins/axios.js'

export {
  getWrapped,
  getWrappedCard,
  isWrappedEmpty,
}

/**
 * Cooknco Wrapped: the caller's year in the kitchen. Mirrors `shared.infodto.WrappedInfo`.
 *
 * Every section is null (or the list empty) when its card's threshold was not met — the card
 * is then left out, never shown with a zero.
 */
interface WrappedRecipe { id: number, title: string, imageVersion: number }
interface WrappedDish { title: string, recipe?: WrappedRecipe | null, times: number }

export interface WrappedInfo {
  year: number,
  userId: number,
  username: string,
  userImageVersion: number,
  isPremium: boolean,
  recipes?: { count: number, first?: WrappedRecipe | null, byMonth: number[] } | null,
  persona?: { persona: string, topDishClass?: string | null } | null,
  topIngredients?: { id: number, name: string, count: number }[],
  crowdFavourite?: { recipe: WrappedRecipe, likes: number } | null,
  community?: { likesReceived: number, newFollowers: number, savesByOthers: number } | null,
  favouriteCook?: { userId: number, username: string, imageVersion: number, interactions: number } | null,
  cooked?: {
    dishes: number,
    servings: number,
    mealsOut: number,
    longestStreakDays: number,
    since: string,
    mostCooked?: WrappedDish | null,
    topDishes?: WrappedDish[],
  } | null,
  stoveMinutes?: number | null,
  cookbooks?: {
    saves: number,
    cookbooksJoined: number,
    topCookbook?: { id: number, title: string, imageVersion: number, saves: number } | null,
  } | null,
}

/** The open edition, or null when none is open (the backend answers 404 outside the window). */
async function getWrapped (): Promise<WrappedInfo | null> {
  try {
    const response = await apiClient.get('/wrapped')
    return response.data
  } catch (error) {
    if (error?.response?.status === 404) return null
    throw error
  }
}

/** `isEmpty` is computed by the backend but not serialized, so it is restated here. */
function isWrappedEmpty (wrapped: WrappedInfo): boolean {
  return !wrapped.recipes && !wrapped.persona && !(wrapped.topIngredients?.length) &&
    !wrapped.crowdFavourite && !wrapped.community && !wrapped.favouriteCook && !wrapped.cooked &&
    !wrapped.stoveMinutes && !wrapped.cookbooks
}

/** The summary card, as the PNG the backend prints, in [locale]. */
async function getWrappedCard (locale: string): Promise<Blob> {
  const response = await apiClient.get(`/wrapped/card.png?locale=${encodeURIComponent(locale.toLowerCase())}`, {
    responseType: 'blob',
    headers: { Accept: 'image/png' },
  })
  return new Blob([response.data], { type: 'image/png' })
}
