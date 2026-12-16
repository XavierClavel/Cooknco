<template>
  <div
    class="wrapped"
    :style="{ background: current?.gradient ?? GRADIENTS.intro }"
    @touchend.passive="onTouchEnd"
    @touchstart.passive="onTouchStart"
  >
    <div v-if="loading" class="wrapped-center">
      <v-progress-circular color="white" indeterminate size="56" />
    </div>

    <div v-else-if="!wrapped || cards.length === 0" class="wrapped-center wrapped-card">
      <div class="wrapped-emoji">🍳</div>
      <div class="wrapped-title">{{ $t('wrapped_empty_title') }}</div>
      <div class="wrapped-text">{{ $t('wrapped_empty_text') }}</div>
      <v-btn class="mt-8" color="white" variant="flat" @click="toHome">{{ $t('wrapped_back_home') }}</v-btn>
    </div>

    <template v-else>
      <div class="wrapped-progress">
        <div v-for="(card, i) in cards" :key="card.type" class="wrapped-segment">
          <div class="wrapped-segment-fill" :style="{ width: i <= index ? '100%' : '0%' }" />
        </div>
      </div>
      <v-btn
        :aria-label="$t('wrapped_close')"
        class="wrapped-close"
        color="white"
        icon="mdi-close"
        variant="text"
        @click="toHome"
      />

      <!-- Halves of the screen: left goes back, right goes on. Under the card, so its buttons stay clickable. -->
      <div class="wrapped-tap wrapped-tap-left" @click="previous" />
      <div class="wrapped-tap wrapped-tap-right" @click="next" />

      <transition mode="out-in" name="wrapped-swap">
        <div :key="current.type" class="wrapped-card">

          <template v-if="current.type === 'intro'">
            <v-avatar class="wrapped-avatar mb-6" size="128">
              <v-img cover :src="getUserIconUrl(wrapped.userId, wrapped.userImageVersion)" />
            </v-avatar>
            <div class="wrapped-kicker">{{ $t('wrapped_intro_kicker', { year: wrapped.year }) }}</div>
            <div class="wrapped-title">{{ $t('wrapped_intro_title', { username: wrapped.username }) }}</div>
            <div class="wrapped-text">{{ $t('wrapped_intro_text') }}</div>
          </template>

          <template v-else-if="current.type === 'recipes'">
            <div class="wrapped-kicker">{{ $t('wrapped_recipes_kicker') }}</div>
            <div class="wrapped-big">{{ wrapped.recipes.count }}</div>
            <div class="wrapped-title">{{ $t('wrapped_recipes_title', wrapped.recipes.count) }}</div>
            <div class="wrapped-bars">
              <div v-for="(value, month) in wrapped.recipes.byMonth" :key="month" class="wrapped-bar-col">
                <div class="wrapped-bar" :style="{ height: barHeight(value) }" />
                <div class="wrapped-bar-label">{{ monthInitial(month) }}</div>
              </div>
            </div>
            <div v-if="wrapped.recipes.first" class="wrapped-text mt-4">
              {{ $t('wrapped_recipes_first') }}
              <a class="wrapped-link" @click.stop="toViewRecipe(wrapped.recipes.first.id)">{{ wrapped.recipes.first.title }}</a>
            </div>
          </template>

          <template v-else-if="current.type === 'persona'">
            <div class="wrapped-kicker">{{ $t('wrapped_persona_kicker') }}</div>
            <div class="wrapped-emoji">{{ personaEmoji(wrapped.persona.persona) }}</div>
            <div class="wrapped-title">{{ $t(`wrapped_persona_${wrapped.persona.persona}`) }}</div>
            <div class="wrapped-text">{{ $t(`wrapped_persona_${wrapped.persona.persona}_text`) }}</div>
            <div v-if="dishLabel(wrapped.persona.topDishClass)" class="wrapped-chip mt-6">
              {{ $t('wrapped_persona_top_class', { dishClass: $t(dishLabel(wrapped.persona.topDishClass)) }) }}
            </div>
          </template>

          <template v-else-if="current.type === 'ingredients'">
            <div class="wrapped-kicker">{{ $t('wrapped_ingredients_kicker') }}</div>
            <div class="wrapped-title mb-6">{{ $t('wrapped_ingredients_title') }}</div>
            <ol class="wrapped-ranking">
              <li v-for="(ingredient, i) in wrapped.topIngredients" :key="ingredient.id" :style="{ animationDelay: `${150 * i}ms` }">
                <span class="wrapped-rank">{{ i + 1 }}</span>
                <span class="wrapped-rank-name">{{ ingredient.name }}</span>
                <span class="wrapped-rank-count">×{{ ingredient.count }}</span>
              </li>
            </ol>
          </template>

          <template v-else-if="current.type === 'favourite'">
            <div class="wrapped-kicker">{{ $t('wrapped_favourite_kicker') }}</div>
            <v-img
              class="wrapped-picture my-4"
              cover
              :src="getRecipeThumbnailUrl(wrapped.crowdFavourite.recipe.id, wrapped.crowdFavourite.recipe.imageVersion)"
              @click.stop="toViewRecipe(wrapped.crowdFavourite.recipe.id)"
            />
            <div class="wrapped-title">{{ wrapped.crowdFavourite.recipe.title }}</div>
            <div class="wrapped-text">{{ $t('wrapped_favourite_likes', wrapped.crowdFavourite.likes) }}</div>
          </template>

          <template v-else-if="current.type === 'community'">
            <div class="wrapped-kicker">{{ $t('wrapped_community_kicker') }}</div>
            <div class="wrapped-stats">
              <div class="wrapped-stat">
                <div class="wrapped-stat-value">{{ wrapped.community.likesReceived }}</div>
                <div class="wrapped-stat-label">{{ $t('wrapped_community_likes', wrapped.community.likesReceived) }}</div>
              </div>
              <div class="wrapped-stat">
                <div class="wrapped-stat-value">{{ wrapped.community.newFollowers }}</div>
                <div class="wrapped-stat-label">{{ $t('wrapped_community_followers', wrapped.community.newFollowers) }}</div>
              </div>
              <div class="wrapped-stat">
                <div class="wrapped-stat-value">{{ wrapped.community.savesByOthers }}</div>
                <div class="wrapped-stat-label">{{ $t('wrapped_community_saves', wrapped.community.savesByOthers) }}</div>
              </div>
            </div>
          </template>

          <template v-else-if="current.type === 'cook'">
            <div class="wrapped-kicker">{{ $t('wrapped_cook_kicker') }}</div>
            <v-avatar class="wrapped-avatar my-6" size="140" @click.stop="toViewUser(wrapped.favouriteCook.userId)">
              <v-img cover :src="getUserIconUrl(wrapped.favouriteCook.userId, wrapped.favouriteCook.imageVersion)" />
            </v-avatar>
            <div class="wrapped-title">{{ wrapped.favouriteCook.username }}</div>
            <div class="wrapped-text">{{ $t('wrapped_cook_text', wrapped.favouriteCook.interactions) }}</div>
          </template>

          <template v-else-if="current.type === 'cooked'">
            <div class="wrapped-kicker">{{ $t('wrapped_cooked_kicker', { date: formatDate(wrapped.cooked.since) }) }}</div>
            <div class="wrapped-big">{{ wrapped.cooked.dishes }}</div>
            <div class="wrapped-title">{{ $t('wrapped_cooked_title', wrapped.cooked.dishes) }}</div>
            <div class="wrapped-stats mt-4">
              <div class="wrapped-stat">
                <div class="wrapped-stat-value">{{ wrapped.cooked.servings }}</div>
                <div class="wrapped-stat-label">{{ $t('wrapped_cooked_servings', wrapped.cooked.servings) }}</div>
              </div>
              <div class="wrapped-stat">
                <div class="wrapped-stat-value">{{ wrapped.cooked.longestStreakDays }}</div>
                <div class="wrapped-stat-label">{{ $t('wrapped_cooked_streak', wrapped.cooked.longestStreakDays) }}</div>
              </div>
              <div v-if="wrapped.cooked.mealsOut" class="wrapped-stat">
                <div class="wrapped-stat-value">{{ wrapped.cooked.mealsOut }}</div>
                <div class="wrapped-stat-label">{{ $t('wrapped_cooked_out', wrapped.cooked.mealsOut) }}</div>
              </div>
            </div>
            <div v-if="wrapped.cooked.mostCooked && !wrapped.cooked.topDishes?.length" class="wrapped-text mt-4">
              {{ $t('wrapped_cooked_most', wrapped.cooked.mostCooked.times) }}
              <a v-if="wrapped.cooked.mostCooked.recipe" class="wrapped-link" @click.stop="toViewRecipe(wrapped.cooked.mostCooked.recipe.id)">{{ wrapped.cooked.mostCooked.recipe.title }}</a>
              <strong v-else>{{ wrapped.cooked.mostCooked.title }}</strong>
            </div>
          </template>

          <template v-else-if="current.type === 'dishes'">
            <div class="wrapped-kicker">{{ $t('wrapped_dishes_kicker', { date: formatDate(wrapped.cooked.since) }) }}</div>
            <div class="wrapped-title mb-6">{{ $t('wrapped_dishes_title') }}</div>
            <ol class="wrapped-ranking">
              <li v-for="(dish, i) in wrapped.cooked.topDishes" :key="i" :style="{ animationDelay: `${150 * i}ms` }">
                <span class="wrapped-rank">{{ i + 1 }}</span>
                <a v-if="dish.recipe" class="wrapped-rank-name wrapped-link" @click.stop="toViewRecipe(dish.recipe.id)">{{ dish.title }}</a>
                <span v-else class="wrapped-rank-name">{{ dish.title }}</span>
                <span class="wrapped-rank-count">×{{ dish.times }}</span>
              </li>
            </ol>
          </template>

          <template v-else-if="current.type === 'locked'">
            <div class="wrapped-emoji">🔒</div>
            <div class="wrapped-title">{{ $t('wrapped_locked_title') }}</div>
            <div class="wrapped-text">{{ $t('wrapped_locked_text') }}</div>
          </template>

          <template v-else-if="current.type === 'stove'">
            <div class="wrapped-kicker">{{ $t('wrapped_stove_kicker') }}</div>
            <div class="wrapped-big">{{ stoveHours }}</div>
            <div class="wrapped-title">{{ $t('wrapped_stove_title', stoveHoursCount) }}</div>
            <div class="wrapped-text">{{ $t('wrapped_stove_text') }}</div>
          </template>

          <template v-else-if="current.type === 'cookbooks'">
            <div class="wrapped-kicker">{{ $t('wrapped_cookbooks_kicker') }}</div>
            <div class="wrapped-big">{{ wrapped.cookbooks.saves }}</div>
            <div class="wrapped-title">{{ $t('wrapped_cookbooks_title', wrapped.cookbooks.saves) }}</div>
            <div v-if="wrapped.cookbooks.cookbooksJoined" class="wrapped-text">
              {{ $t('wrapped_cookbooks_joined', wrapped.cookbooks.cookbooksJoined) }}
            </div>
            <div v-if="wrapped.cookbooks.topCookbook" class="wrapped-text mt-4">
              {{ $t('wrapped_cookbooks_top') }}
              <a class="wrapped-link" @click.stop="toViewCookbook(wrapped.cookbooks.topCookbook.id)">{{ wrapped.cookbooks.topCookbook.title }}</a>
            </div>
          </template>

          <template v-else-if="current.type === 'summary'">
            <div class="wrapped-kicker">{{ $t('wrapped_summary_kicker', { year: wrapped.year }) }}</div>
            <div class="wrapped-title mb-2">{{ wrapped.username }}</div>
            <div v-if="wrapped.persona" class="wrapped-chip mb-6">
              {{ personaEmoji(wrapped.persona.persona) }} {{ $t(`wrapped_persona_${wrapped.persona.persona}`) }}
            </div>
            <div class="wrapped-summary">
              <div v-for="figure in summaryFigures" :key="figure.label" class="wrapped-stat">
                <div class="wrapped-stat-value">{{ figure.value }}</div>
                <div class="wrapped-stat-label">{{ figure.label }}</div>
              </div>
            </div>
            <v-btn
              class="mt-8 wrapped-share"
              color="white"
              :loading="sharing"
              prepend-icon="mdi-share-variant"
              size="x-large"
              variant="flat"
              @click.stop="share"
            >
              {{ $t('wrapped_share') }}
            </v-btn>
            <div v-if="shareError" class="wrapped-text mt-2">{{ $t('wrapped_share_failed') }}</div>
          </template>

        </div>
      </transition>
    </template>
  </div>
</template>

<script lang="ts" setup>
  import { useI18n } from 'vue-i18n'
  import {
    getRecipeThumbnailUrl,
    getUserIconUrl,
    toHome,
    toViewCookbook,
    toViewRecipe,
    toViewUser,
  } from '@/scripts/common'
  import { getWrapped, getWrappedCard, isWrappedEmpty, type WrappedInfo } from '@/scripts/wrapped'
  import { dishOptions } from '@/scripts/values'
  import { getLocale } from '@/scripts/localization'

  const { t, locale } = useI18n()

  const GRADIENTS = {
    intro: 'linear-gradient(160deg, #4f4193 0%, #a23b72 100%)',
    recipes: 'linear-gradient(160deg, #f18f01 0%, #c73e1d 100%)',
    persona: 'linear-gradient(160deg, #0476a3 0%, #4f4193 100%)',
    ingredients: 'linear-gradient(160deg, #3b8b5a 0%, #0b5d3b 100%)',
    favourite: 'linear-gradient(160deg, #e2446b 0%, #7a1f5c 100%)',
    community: 'linear-gradient(160deg, #ffb703 0%, #fb8500 100%)',
    cook: 'linear-gradient(160deg, #8338ec 0%, #3a0ca3 100%)',
    cooked: 'linear-gradient(160deg, #c73e1d 0%, #6a040f 100%)',
    dishes: 'linear-gradient(160deg, #0b7a75 0%, #19535f 100%)',
    locked: 'linear-gradient(160deg, #2b2d42 0%, #0d1821 100%)',
    stove: 'linear-gradient(160deg, #ff5400 0%, #9e0059 100%)',
    cookbooks: 'linear-gradient(160deg, #06a77d 0%, #005f73 100%)',
    summary: 'linear-gradient(160deg, #0d1821 0%, #4f4193 60%, #e2446b 100%)',
  }

  const PERSONA_EMOJI = {
    PASTRY_CHEF: '🧁',
    APERO_HOST: '🥂',
    EARLY_BIRD: '🥐',
    MAIN_COURSE_MAESTRO: '🍲',
    EXPLORER: '🧭',
    ALL_ROUNDER: '🍽️',
  }

  const wrapped = ref<WrappedInfo | null>(null)
  const loading = ref(true)
  const index = ref(0)
  const sharing = ref(false)
  const shareError = ref(false)

  type CardType = keyof typeof GRADIENTS

  /** The deck: every section the backend filled in, in a fixed order. A missing one is skipped. */
  const cards = computed<{ type: CardType, gradient: string }[]>(() => {
    const w = wrapped.value
    if (!w || isWrappedEmpty(w)) return []
    const types: CardType[] = ['intro']
    if (w.recipes) types.push('recipes')
    if (w.persona) types.push('persona')
    if (w.topIngredients?.length) types.push('ingredients')
    if (w.crowdFavourite) types.push('favourite')
    if (w.community) types.push('community')
    if (w.favouriteCook) types.push('cook')
    if (w.cooked) {
      types.push('cooked')
      if (w.cooked.topDishes?.length) types.push('dishes')
    } else if (!w.isPremium) types.push('locked')
    if (w.stoveMinutes) types.push('stove')
    if (w.cookbooks) types.push('cookbooks')
    types.push('summary')
    return types.map(type => ({ type, gradient: GRADIENTS[type] }))
  })

  const current = computed(() => cards.value[index.value])

  const stoveHoursCount = computed(() => Math.max(1, Math.round((wrapped.value?.stoveMinutes ?? 0) / 60)))
  const stoveHours = computed(() => stoveHoursCount.value.toLocaleString(locale.value))

  const summaryFigures = computed(() => {
    const w = wrapped.value
    if (!w) return []
    const figures: { value: number | string, label: string }[] = []
    if (w.recipes) figures.push({ value: w.recipes.count, label: t('wrapped_summary_recipes', w.recipes.count) })
    if (w.community) figures.push({ value: w.community.likesReceived, label: t('wrapped_summary_likes', w.community.likesReceived) })
    if (w.cooked) figures.push({ value: w.cooked.dishes, label: t('wrapped_summary_cooked', w.cooked.dishes) })
    if (w.stoveMinutes) figures.push({ value: stoveHours.value, label: t('wrapped_summary_hours', stoveHoursCount.value) })
    if (w.cookbooks) figures.push({ value: w.cookbooks.saves, label: t('wrapped_summary_saves', w.cookbooks.saves) })
    if (w.topIngredients?.length) figures.push({ value: w.topIngredients[0].name, label: t('wrapped_summary_ingredient') })
    return figures.slice(0, 5)
  })

  const maxMonth = computed(() => Math.max(1, ...(wrapped.value?.recipes?.byMonth ?? [0])))

  function barHeight (value: number) {
    return `${Math.max(4, Math.round(100 * value / maxMonth.value))}%`
  }

  function monthInitial (month: number) {
    return new Date(2000, month, 1).toLocaleDateString(locale.value, { month: 'narrow' })
  }

  function formatDate (date: string) {
    const [year, month, day] = date.split('-').map(Number)
    return new Date(year, month - 1, day).toLocaleDateString(locale.value, { day: 'numeric', month: 'long' })
  }

  function personaEmoji (persona: string) {
    return PERSONA_EMOJI[persona] ?? '🍽️'
  }

  function dishLabel (dishClass?: string | null) {
    return dishOptions.find(it => it.value === dishClass)?.label
  }

  function next () {
    if (index.value < cards.value.length - 1) index.value++
  }

  function previous () {
    if (index.value > 0) index.value--
  }

  function onKey (event: KeyboardEvent) {
    if (event.key === 'ArrowRight' || event.key === ' ') next()
    else if (event.key === 'ArrowLeft') previous()
    else if (event.key === 'Escape') toHome()
  }

  let touchX: number | null = null

  function onTouchStart (event: TouchEvent) {
    touchX = event.changedTouches[0]?.clientX ?? null
  }

  function onTouchEnd (event: TouchEvent) {
    if (touchX === null) return
    const dx = (event.changedTouches[0]?.clientX ?? touchX) - touchX
    touchX = null
    if (dx < -50) next()
    else if (dx > 50) previous()
  }

  /**
   * Shares the summary card the backend printed: through the platform's share sheet when the
   * browser can share a file, as a download otherwise.
   */
  async function share () {
    if (!wrapped.value) return
    sharing.value = true
    shareError.value = false
    try {
      const blob = await getWrappedCard(getLocale())
      const name = `cooknco-wrapped-${wrapped.value.year}.png`
      const file = new File([blob], name, { type: 'image/png' })
      if (navigator.canShare?.({ files: [file] })) {
        try {
          await navigator.share({ files: [file], title: t('wrapped_share_title', { year: wrapped.value.year }) })
        } catch (error) {
          // Dismissing the sheet is not a failure
          if (error?.name !== 'AbortError') throw error
        }
      } else {
        const url = URL.createObjectURL(blob)
        const link = document.createElement('a')
        link.href = url
        link.download = name
        document.body.appendChild(link)
        link.click()
        link.remove()
        setTimeout(() => URL.revokeObjectURL(url), 0)
      }
    } catch (error) {
      console.error(error)
      shareError.value = true
    } finally {
      sharing.value = false
    }
  }

  onMounted(async () => {
    window.addEventListener('keydown', onKey)
    try {
      wrapped.value = await getWrapped()
    } catch (error) {
      console.error(error)
      wrapped.value = null
    } finally {
      loading.value = false
    }
  })

  onBeforeUnmount(() => window.removeEventListener('keydown', onKey))
</script>

<style scoped>
.wrapped {
  position: fixed;
  inset: 0;
  z-index: 2000;
  color: white;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  user-select: none;
  transition: background 600ms ease;
  font-family: inherit;
}

.wrapped-center {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.wrapped-card {
  position: relative;
  z-index: 2;
  pointer-events: none;
  width: min(480px, calc(100% - 32px));
  max-height: calc(100% - 96px);
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.wrapped-card a,
.wrapped-card button,
.wrapped-card .v-avatar,
.wrapped-card .v-img,
.wrapped-card .v-btn {
  pointer-events: auto;
}

.wrapped-center.wrapped-card {
  pointer-events: auto;
}

.wrapped-progress {
  position: absolute;
  top: 12px;
  left: 16px;
  right: 64px;
  display: flex;
  gap: 4px;
  z-index: 3;
}

.wrapped-segment {
  flex: 1;
  height: 4px;
  border-radius: 2px;
  background: rgba(255, 255, 255, 0.3);
  overflow: hidden;
}

.wrapped-segment-fill {
  height: 100%;
  background: white;
  transition: width 300ms ease;
}

.wrapped-close {
  position: absolute !important;
  top: 0;
  right: 8px;
  z-index: 3;
}

.wrapped-tap {
  position: absolute;
  top: 0;
  bottom: 0;
  z-index: 1;
  cursor: pointer;
}

.wrapped-tap-left {
  left: 0;
  width: 35%;
}

.wrapped-tap-right {
  right: 0;
  width: 65%;
}

.wrapped-kicker {
  font-size: 1rem;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  opacity: 0.85;
  margin-bottom: 12px;
}

.wrapped-title {
  font-size: clamp(1.8rem, 6vw, 2.6rem);
  font-weight: 800;
  line-height: 1.1;
  margin-bottom: 12px;
}

.wrapped-text {
  font-size: 1.15rem;
  opacity: 0.92;
  line-height: 1.4;
}

.wrapped-big {
  font-size: clamp(5rem, 22vw, 9rem);
  font-weight: 900;
  line-height: 1;
  animation: wrapped-pop 700ms cubic-bezier(0.2, 1.4, 0.4, 1) both;
}

.wrapped-emoji {
  font-size: 6rem;
  line-height: 1.2;
  animation: wrapped-pop 700ms cubic-bezier(0.2, 1.4, 0.4, 1) both;
}

.wrapped-avatar {
  border: 4px solid white;
  animation: wrapped-pop 700ms cubic-bezier(0.2, 1.4, 0.4, 1) both;
}

.wrapped-picture {
  width: min(320px, 80vw);
  aspect-ratio: 1;
  flex: none;
  border-radius: 24px;
  border: 4px solid white;
  cursor: pointer;
  animation: wrapped-pop 700ms cubic-bezier(0.2, 1.4, 0.4, 1) both;
}

.wrapped-link {
  color: white;
  font-weight: 800;
  text-decoration: underline;
  cursor: pointer;
}

.wrapped-chip {
  display: inline-block;
  padding: 8px 18px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.2);
  font-weight: 700;
}

.wrapped-bars {
  display: flex;
  align-items: flex-end;
  gap: 6px;
  height: 120px;
  width: 100%;
  margin-top: 16px;
}

.wrapped-bar-col {
  flex: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  align-items: center;
}

.wrapped-bar {
  width: 100%;
  border-radius: 4px 4px 0 0;
  background: white;
  transform-origin: bottom;
  animation: wrapped-grow 800ms ease-out both;
}

.wrapped-bar-label {
  font-size: 0.75rem;
  margin-top: 4px;
  opacity: 0.8;
}

.wrapped-ranking {
  list-style: none;
  padding: 0;
  width: 100%;
}

.wrapped-ranking li {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 1.4rem;
  font-weight: 700;
  padding: 10px 0;
  border-bottom: 1px solid rgba(255, 255, 255, 0.2);
  animation: wrapped-slide 500ms ease-out both;
}

.wrapped-rank {
  font-size: 2rem;
  font-weight: 900;
  width: 2rem;
  opacity: 0.7;
}

.wrapped-rank-name {
  flex: 1;
  text-align: left;
}

.wrapped-rank-count {
  opacity: 0.8;
}

.wrapped-stats,
.wrapped-summary {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 24px;
  width: 100%;
}

.wrapped-stat {
  min-width: 120px;
  animation: wrapped-slide 500ms ease-out both;
}

.wrapped-stat-value {
  font-size: 2.6rem;
  font-weight: 900;
  line-height: 1.1;
}

.wrapped-stat-label {
  font-size: 0.95rem;
  opacity: 0.85;
}

.wrapped-share {
  color: #0d1821 !important;
  font-weight: 800;
}

.wrapped-swap-enter-active,
.wrapped-swap-leave-active {
  transition: opacity 250ms ease, transform 250ms ease;
}

.wrapped-swap-enter-from {
  opacity: 0;
  transform: translateY(24px) scale(0.98);
}

.wrapped-swap-leave-to {
  opacity: 0;
  transform: translateY(-24px) scale(0.98);
}

@keyframes wrapped-pop {
  from { opacity: 0; transform: scale(0.6); }
  to { opacity: 1; transform: scale(1); }
}

@keyframes wrapped-grow {
  from { transform: scaleY(0); }
  to { transform: scaleY(1); }
}

@keyframes wrapped-slide {
  from { opacity: 0; transform: translateX(-24px); }
  to { opacity: 1; transform: translateX(0); }
}

@media (prefers-reduced-motion: reduce) {
  .wrapped *,
  .wrapped-swap-enter-active,
  .wrapped-swap-leave-active {
    animation: none !important;
    transition: none !important;
  }
}
</style>
