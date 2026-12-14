package com.xavierclavel.utils

import com.samskivert.mustache.Mustache
import shared.enums.Locale
import shared.enums.WrappedPersona
import shared.infodto.WrappedInfo

/**
 * The Cooknco Wrapped share card: the summary of an edition laid out as a page, for
 * `PdfRenderer.screenshot` to turn into the PNG people post.
 *
 * The one place Wrapped puts words in the backend. Everything else is facts the clients
 * phrase, but a picture leaves the product finished, so its copy has to be in it — in the
 * language the client asked for, which is the one its user reads the deck in.
 *
 * Not operator-editable, unlike the PDF layouts: one layout for one month a year.
 */
object WrappedCard {
    const val WIDTH = 1080
    const val HEIGHT = 1920

    /** At most this many figures: four fill the card's two-by-two grid. */
    private const val MAX_STATS = 4

    private const val FONT = "Roboto-Regular.ttf"
    private val template = Mustache.compiler().compile(
        WrappedCard::class.java.getResource("/wrapped/card.html")!!.readText()
    )
    val assets: Map<String, ByteArray> by lazy {
        mapOf(FONT to WrappedCard::class.java.getResource("/fonts/$FONT")!!.readBytes())
    }

    fun html(info: WrappedInfo, locale: Locale): String {
        val words = wordings.getValue(locale)
        val stats = buildList {
            info.recipes?.let { add(stat(it.count.toString(), words.recipes(it.count))) }
            info.cooked?.let { add(stat(it.dishes.toString(), words.dishes(it.dishes))) }
            info.community?.takeIf { it.likesReceived > 0 }?.let { add(stat(it.likesReceived.toString(), words.likes(it.likesReceived))) }
            info.stoveMinutes?.let { add(stat("${it / 60} h", words.stove)) }
            info.community?.takeIf { it.newFollowers > 0 }?.let { add(stat(it.newFollowers.toString(), words.followers(it.newFollowers))) }
            info.topIngredients.firstOrNull()?.let { add(stat(it.name, words.topIngredient, text = true)) }
            info.cookbooks?.let { add(stat(it.saves.toString(), words.saves(it.saves))) }
        }.take(MAX_STATS)

        return template.execute(
            buildMap {
                put("lang", locale.name.lowercase())
                put("year", info.year)
                put("username", info.username)
                // False rather than null: a false section renders nothing, a null throws
                put("persona", info.persona?.let { words.personas.getValue(it.persona) } ?: false)
                put("personaLabel", words.personaLabel)
                put("stats", stats)
            }
        )
    }

    private fun stat(value: String, label: String, text: Boolean = false) =
        mapOf("value" to value, "label" to label, "text" to text)

    private class Wordings(
        val recipes: (Int) -> String,
        val dishes: (Int) -> String,
        val likes: (Int) -> String,
        val followers: (Int) -> String,
        val saves: (Int) -> String,
        val stove: String,
        val topIngredient: String,
        val personaLabel: String,
        val personas: Map<WrappedPersona, String>,
    )

    private val wordings = mapOf(
        Locale.FR to Wordings(
            recipes = { if (it > 1) "recettes écrites" else "recette écrite" },
            dishes = { if (it > 1) "plats cuisinés" else "plat cuisiné" },
            likes = { if (it > 1) "j'aime reçus" else "j'aime reçu" },
            followers = { if (it > 1) "nouveaux abonnés" else "nouvel abonné" },
            saves = { if (it > 1) "recettes enregistrées" else "recette enregistrée" },
            stove = "aux fourneaux",
            topIngredient = "ingrédient fétiche",
            personaLabel = "Mon profil de cuisine",
            personas = mapOf(
                WrappedPersona.PASTRY_CHEF to "Pâtissier·ère de cœur",
                WrappedPersona.APERO_HOST to "Roi·Reine de l'apéro",
                WrappedPersona.EARLY_BIRD to "Lève-tôt gourmand",
                WrappedPersona.MAIN_COURSE_MAESTRO to "Maestro du plat principal",
                WrappedPersona.EXPLORER to "Explorateur·rice",
                WrappedPersona.ALL_ROUNDER to "Touche-à-tout",
            ),
        ),
        Locale.EN to Wordings(
            recipes = { if (it > 1) "recipes written" else "recipe written" },
            dishes = { if (it > 1) "dishes cooked" else "dish cooked" },
            likes = { if (it > 1) "likes received" else "like received" },
            followers = { if (it > 1) "new followers" else "new follower" },
            saves = { if (it > 1) "recipes saved" else "recipe saved" },
            stove = "at the stove",
            topIngredient = "signature ingredient",
            personaLabel = "My kitchen persona",
            personas = mapOf(
                WrappedPersona.PASTRY_CHEF to "Pastry heart",
                WrappedPersona.APERO_HOST to "Apéro host",
                WrappedPersona.EARLY_BIRD to "Early bird",
                WrappedPersona.MAIN_COURSE_MAESTRO to "Main-course maestro",
                WrappedPersona.EXPLORER to "Explorer",
                WrappedPersona.ALL_ROUNDER to "All-rounder",
            ),
        ),
    )
}
