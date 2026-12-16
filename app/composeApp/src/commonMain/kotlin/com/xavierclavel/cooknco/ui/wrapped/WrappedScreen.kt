package com.xavierclavel.cooknco.ui.wrapped

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xavierclavel.cooknco.data.WrappedCard
import com.xavierclavel.cooknco.network.dto.WrappedDish
import com.xavierclavel.cooknco.network.dto.WrappedInfo
import com.xavierclavel.cooknco.platform.rememberImageSharer
import com.xavierclavel.cooknco.ui.components.CookbookImage
import com.xavierclavel.cooknco.ui.components.RecipeImage
import com.xavierclavel.cooknco.ui.components.UserAvatar
import com.xavierclavel.cooknco.ui.i18n.Strings
import com.xavierclavel.cooknco.ui.i18n.strings
import com.xavierclavel.cooknco.ui.theme.CookncoBlue
import com.xavierclavel.cooknco.ui.theme.CookncoBlueDark
import com.xavierclavel.cooknco.ui.theme.CookncoGold
import com.xavierclavel.cooknco.ui.theme.CookncoGoldDark
import com.xavierclavel.cooknco.ui.theme.CookncoGreen
import com.xavierclavel.cooknco.ui.theme.CookncoGreenDark
import com.xavierclavel.cooknco.ui.theme.CookncoNavy
import com.xavierclavel.cooknco.ui.theme.CookncoOrange
import com.xavierclavel.cooknco.ui.theme.CookncoOrangeDark
import com.xavierclavel.cooknco.ui.theme.CookncoWhite
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

/**
 * Cooknco Wrapped: the year told one full-screen card at a time.
 *
 * A tap on the right two thirds moves on, on the left third goes back — the gesture every
 * story viewer has taught. No timer moves the cards on its own: a cook reading their year
 * should not be hurried through it. The summary is the one card with a button, and a button
 * consumes its own tap, so sharing never also turns the page.
 */
@Composable
fun WrappedScreen(
    viewModel: WrappedViewModel,
    onClose: () -> Unit,
    onRecipeClick: (Long) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsState()
    val s = strings()
    val sharer = rememberImageSharer()

    when (val load = state.load) {
        WrappedLoad.Loading -> FullScreenMessage(gradient(CookncoGreen, CookncoGreenDark), onClose) {
            CircularProgressIndicator(color = CookncoWhite)
        }
        WrappedLoad.Failed -> FullScreenMessage(gradient(CookncoNavy, CookncoBlueDark), onClose) {
            BigText(s.wrappedLoadFailed, size = 26)
            Spacer(Modifier.height(20.dp))
            Button(onClick = viewModel::load, colors = ButtonDefaults.buttonColors(containerColor = CookncoWhite, contentColor = CookncoNavy)) {
                Text(s.retry)
            }
        }
        WrappedLoad.Unavailable -> FullScreenMessage(gradient(CookncoBlue, CookncoBlueDark), onClose) {
            BigText(s.wrappedEmptyTitle, size = 34)
            Spacer(Modifier.height(14.dp))
            BodyText(s.wrappedEmptyMessage)
        }
        is WrappedLoad.Ready -> {
            val card = load.cards[state.page.coerceIn(0, load.cards.lastIndex)]
            val (top, bottom) = colorsOf(card)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(gradient(top, bottom))
                    .pointerInput(load.cards.size) {
                        detectTapGestures { offset ->
                            if (offset.x < size.width / 3f) viewModel.previous() else viewModel.next()
                        }
                    },
            ) {
                AnimatedContent(
                    targetState = state.page,
                    transitionSpec = {
                        (fadeIn(tween(350)) + slideInVertically(tween(450)) { it / 8 } + scaleIn(tween(450), initialScale = 0.94f))
                            .togetherWith(fadeOut(tween(200)))
                    },
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    val shown = load.cards[page.coerceIn(0, load.cards.lastIndex)]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(start = 28.dp, end = 28.dp, top = 72.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CardContent(
                            card = shown,
                            info = load.info,
                            s = s,
                            isSharing = state.isSharing,
                            shareFailed = state.shareFailed,
                            onShare = { viewModel.share { name, png -> sharer.share(name, png) } },
                            onRecipeClick = onRecipeClick,
                        )
                    }
                }
                StoryHeader(count = load.cards.size, page = state.page, onClose = onClose)
            }
        }
    }
}

@Composable
private fun StoryHeader(count: Int, page: Int, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(count) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (index <= page) CookncoWhite else CookncoWhite.copy(alpha = 0.3f)),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Cooknco Wrapped", color = CookncoWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = strings().close, tint = CookncoWhite)
            }
        }
    }
}

@Composable
private fun ColumnScope.CardContent(
    card: WrappedCard,
    info: WrappedInfo,
    s: Strings,
    isSharing: Boolean,
    shareFailed: Boolean,
    onShare: () -> Unit,
    onRecipeClick: (Long) -> Unit,
) {
    when (card) {
        WrappedCard.INTRO -> {
            UserAvatar(info.userId, info.userImageVersion, null, Modifier.size(96.dp).clip(CircleShape).border(3.dp, CookncoWhite, CircleShape))
            Spacer(Modifier.height(28.dp))
            BigText(s.wrappedIntroTitle(info.year), size = 46)
            Spacer(Modifier.height(16.dp))
            BodyText(s.wrappedIntroSubtitle(info.username))
            Spacer(Modifier.height(48.dp))
            Label(s.wrappedTapHint)
        }
        WrappedCard.RECIPES -> {
            val recipes = info.recipes ?: return
            Label(s.wrappedRecipesLabel)
            Figure(recipes.count.toString())
            BigText(s.wrappedRecipesCount(recipes.count), size = 30)
            Spacer(Modifier.height(28.dp))
            MonthBars(recipes.byMonth, s)
            recipes.first?.let { first ->
                Spacer(Modifier.height(28.dp))
                RecipeRow(first.id, first.imageVersion, s.wrappedFirstRecipe(first.title))
            }
        }
        WrappedCard.PERSONA -> {
            val persona = info.persona ?: return
            Label(s.wrappedPersonaLabel)
            Spacer(Modifier.height(12.dp))
            BigText(s.wrappedPersonaName(persona.persona), size = 44)
            Spacer(Modifier.height(16.dp))
            BodyText(s.wrappedPersonaDescription(persona.persona))
        }
        WrappedCard.INGREDIENTS -> {
            Label(s.wrappedIngredientsLabel)
            Spacer(Modifier.height(20.dp))
            info.topIngredients.forEachIndexed { index, ingredient ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    Text("${index + 1}", color = CookncoWhite.copy(alpha = 0.6f), fontSize = 34.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(48.dp))
                    Column(Modifier.weight(1f)) {
                        Text(ingredient.name, color = CookncoWhite, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.wrappedTimesUsed(ingredient.count), color = CookncoWhite.copy(alpha = 0.8f), fontSize = 14.sp)
                    }
                }
            }
        }
        WrappedCard.CROWD_FAVOURITE -> {
            val favourite = info.crowdFavourite ?: return
            Label(s.wrappedFavouriteLabel)
            Spacer(Modifier.height(20.dp))
            RecipeImage(
                favourite.recipe.id, favourite.recipe.imageVersion, favourite.recipe.title,
                Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(24.dp)).border(3.dp, CookncoWhite, RoundedCornerShape(24.dp)),
                thumbnail = false,
            )
            Spacer(Modifier.height(20.dp))
            BigText(favourite.recipe.title, size = 32)
            Spacer(Modifier.height(8.dp))
            BodyText("♥ " + s.wrappedLikesThisYear(favourite.likes))
        }
        WrappedCard.COMMUNITY -> {
            val community = info.community ?: return
            Label(s.wrappedCommunityLabel)
            Spacer(Modifier.height(16.dp))
            Stat(community.likesReceived, s.wrappedLikesReceived)
            Stat(community.newFollowers, s.wrappedNewFollowers)
            Stat(community.savesByOthers, s.wrappedSavesByOthers)
        }
        WrappedCard.FAVOURITE_COOK -> {
            val cook = info.favouriteCook ?: return
            Label(s.wrappedFavouriteCookLabel)
            Spacer(Modifier.height(24.dp))
            UserAvatar(cook.userId, cook.imageVersion, cook.username, Modifier.size(140.dp).clip(CircleShape).border(4.dp, CookncoWhite, CircleShape))
            Spacer(Modifier.height(24.dp))
            BigText(cook.username, size = 38)
            Spacer(Modifier.height(8.dp))
            BodyText(s.wrappedInteractions(cook.interactions))
        }
        WrappedCard.COOKED -> {
            val cooked = info.cooked ?: return
            Label(s.wrappedCookedLabel)
            runCatching { LocalDate.parse(cooked.since) }.getOrNull()?.let { BodyText(s.wrappedSince(it)) }
            Spacer(Modifier.height(12.dp))
            Stat(cooked.dishes, s.wrappedDishesCooked)
            Stat(cooked.servings, s.wrappedServingsFed)
            if (cooked.mealsOut > 0) Stat(cooked.mealsOut, s.wrappedMealsOut)
            Spacer(Modifier.height(12.dp))
            BodyText(s.wrappedStreak(cooked.longestStreakDays))
            // Said here only when the ranking has no card of its own to say it on
            cooked.mostCooked?.takeIf { cooked.topDishes.isEmpty() }?.let { dish ->
                Spacer(Modifier.height(16.dp))
                val recipe = dish.recipe
                if (recipe != null) RecipeRow(recipe.id, recipe.imageVersion, s.wrappedMostCooked(recipe.title, dish.times))
                else BodyText(s.wrappedMostCooked(dish.title, dish.times))
            }
        }
        WrappedCard.TOP_DISHES -> {
            val cooked = info.cooked ?: return
            Label(s.wrappedTopDishesLabel)
            runCatching { LocalDate.parse(cooked.since) }.getOrNull()?.let { BodyText(s.wrappedSince(it)) }
            Spacer(Modifier.height(20.dp))
            cooked.topDishes.forEachIndexed { index, dish -> RankedDish(index + 1, dish, s) }
        }
        WrappedCard.COOKED_LOCKED -> {
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(CookncoWhite.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Lock, contentDescription = null, tint = CookncoWhite, modifier = Modifier.size(36.dp)) }
            Spacer(Modifier.height(24.dp))
            BigText(s.wrappedCookedLockedTitle, size = 36)
            Spacer(Modifier.height(14.dp))
            BodyText(s.wrappedCookedLockedMessage)
            Spacer(Modifier.height(14.dp))
            Label(s.mealPlanPremiumBadge)
        }
        WrappedCard.STOVE -> {
            val minutes = info.stoveMinutes ?: return
            Label(s.wrappedStoveLabel)
            Figure(s.wrappedStoveTime(minutes))
            BodyText(s.wrappedStoveCaption)
        }
        WrappedCard.COOKBOOKS -> {
            val books = info.cookbooks ?: return
            Label(s.wrappedCookbooksLabel)
            Spacer(Modifier.height(12.dp))
            Stat(books.saves, s.wrappedRecipesSaved)
            if (books.cookbooksJoined > 0) Stat(books.cookbooksJoined, s.wrappedCookbooksJoined)
            books.topCookbook?.let { top ->
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CookbookImage(top.id, top.imageVersion, top.title, Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)))
                    Spacer(Modifier.width(14.dp))
                    BodyText(s.wrappedTopCookbook(top.title, top.saves))
                }
            }
        }
        WrappedCard.SUMMARY -> Summary(info, s, isSharing, shareFailed, onShare)
    }
}

@Composable
private fun ColumnScope.Summary(info: WrappedInfo, s: Strings, isSharing: Boolean, shareFailed: Boolean, onShare: () -> Unit) {
    BigText(s.wrappedSummaryTitle(info.year), size = 34)
    Spacer(Modifier.height(20.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CookncoWhite.copy(alpha = 0.14f))
            .border(2.dp, CookncoWhite.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        info.persona?.let { SummaryLine(s.wrappedPersonaLabel, s.wrappedPersonaName(it.persona)) }
        info.recipes?.let { SummaryLine(s.wrappedRecipesLabel, "${it.count} ${s.wrappedRecipesCount(it.count)}") }
        info.community?.let { SummaryLine(s.wrappedLikesReceived.replaceFirstChar { c -> c.uppercase() }, it.likesReceived.toString()) }
        info.topIngredients.firstOrNull()?.let { SummaryLine(s.wrappedIngredientsLabel, it.name) }
        info.cooked?.let { SummaryLine(s.wrappedDishesCooked.replaceFirstChar { c -> c.uppercase() }, it.dishes.toString()) }
        info.stoveMinutes?.let { SummaryLine(s.wrappedStoveLabel, s.wrappedStoveTime(it)) }
    }
    Spacer(Modifier.height(28.dp))
    Button(
        onClick = onShare,
        enabled = !isSharing,
        colors = ButtonDefaults.buttonColors(containerColor = CookncoWhite, contentColor = CookncoNavy),
        modifier = Modifier.fillMaxWidth().height(54.dp),
    ) {
        if (isSharing) {
            CircularProgressIndicator(color = CookncoNavy, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Icon(Icons.Outlined.Share, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text(s.wrappedShare, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
    if (shareFailed) {
        Spacer(Modifier.height(10.dp))
        BodyText(s.wrappedShareFailed)
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = CookncoWhite.copy(alpha = 0.8f), fontSize = 14.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(value, color = CookncoWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MonthBars(byMonth: List<Int>, s: Strings) {
    if (byMonth.size != 12) return
    val max = byMonth.max().coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        byMonth.forEachIndexed { index, count ->
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight((count.toFloat() / max).coerceAtLeast(0.04f))
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (count > 0) CookncoWhite else CookncoWhite.copy(alpha = 0.25f)),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(s.monthInitial(Month.entries[index]), color = CookncoWhite.copy(alpha = 0.8f), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun RankedDish(rank: Int, dish: WrappedDish, s: Strings) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
        Text("$rank", color = CookncoWhite.copy(alpha = 0.6f), fontSize = 34.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(40.dp))
        Column(Modifier.weight(1f)) {
            Text(dish.title, color = CookncoWhite, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(s.wrappedTimesUsed(dish.times), color = CookncoWhite.copy(alpha = 0.8f), fontSize = 14.sp)
        }
        // Words, or a recipe gone out of reach, have no picture to show
        dish.recipe?.let { recipe ->
            Spacer(Modifier.width(12.dp))
            RecipeImage(recipe.id, recipe.imageVersion, null, Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).border(2.dp, CookncoWhite, RoundedCornerShape(14.dp)))
        }
    }
}

@Composable
private fun RecipeRow(recipeId: Long, version: Long, caption: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RecipeImage(recipeId, version, null, Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).border(2.dp, CookncoWhite, RoundedCornerShape(14.dp)))
        Spacer(Modifier.width(14.dp))
        Text(caption, color = CookncoWhite, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Stat(value: Int, label: String) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(vertical = 4.dp)) {
        Text(value.toString(), color = CookncoWhite, fontSize = 52.sp, fontWeight = FontWeight.Black, lineHeight = 54.sp)
        Spacer(Modifier.width(12.dp))
        Text(label, color = CookncoWhite.copy(alpha = 0.9f), fontSize = 17.sp, modifier = Modifier.padding(bottom = 10.dp))
    }
}

@Composable
private fun Figure(value: String) =
    Text(value, color = CookncoWhite, fontSize = 110.sp, fontWeight = FontWeight.Black, lineHeight = 112.sp)

@Composable
private fun Label(text: String) =
    Text(text.uppercase(), color = CookncoWhite.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)

@Composable
private fun BigText(text: String, size: Int) =
    Text(text, color = CookncoWhite, fontSize = size.sp, fontWeight = FontWeight.Black, lineHeight = (size * 1.1f).sp)

@Composable
private fun BodyText(text: String) =
    Text(text, color = CookncoWhite.copy(alpha = 0.92f), fontSize = 18.sp, lineHeight = 24.sp)

@Composable
private fun FullScreenMessage(background: Brush, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(background)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            content = content,
        )
        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
            Icon(Icons.Filled.Close, contentDescription = strings().close, tint = CookncoWhite)
        }
    }
}

private fun gradient(top: Color, bottom: Color) = Brush.verticalGradient(listOf(top, bottom))

/** Each card its own colours, from the app's palette, so moving on visibly moves on. */
private fun colorsOf(card: WrappedCard): Pair<Color, Color> = when (card) {
    WrappedCard.INTRO -> CookncoGreen to CookncoNavy
    WrappedCard.RECIPES -> CookncoOrange to CookncoOrangeDark
    WrappedCard.PERSONA -> CookncoBlue to CookncoNavy
    WrappedCard.INGREDIENTS -> CookncoGreen to CookncoGreenDark
    WrappedCard.CROWD_FAVOURITE -> CookncoOrange to CookncoNavy
    WrappedCard.COMMUNITY -> CookncoBlue to CookncoBlueDark
    WrappedCard.FAVOURITE_COOK -> CookncoGoldDark to CookncoNavy
    WrappedCard.COOKED -> CookncoGreenDark to CookncoNavy
    WrappedCard.TOP_DISHES -> CookncoBlueDark to CookncoNavy
    WrappedCard.COOKED_LOCKED -> CookncoNavy to CookncoBlueDark
    WrappedCard.STOVE -> CookncoOrangeDark to CookncoNavy
    WrappedCard.COOKBOOKS -> CookncoGold to CookncoGoldDark
    WrappedCard.SUMMARY -> CookncoOrange to CookncoBlueDark
}
