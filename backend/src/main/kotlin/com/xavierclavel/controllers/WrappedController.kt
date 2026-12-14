package com.xavierclavel.controllers

import com.xavierclavel.controllers.AuthController.getSessionUserId
import com.xavierclavel.exceptions.NotFoundCause
import com.xavierclavel.exceptions.NotFoundException
import com.xavierclavel.models.User
import com.xavierclavel.services.PdfRenderer
import com.xavierclavel.services.UserService
import com.xavierclavel.services.WrappedService
import com.xavierclavel.utils.Controller
import com.xavierclavel.utils.WrappedCard
import com.xavierclavel.utils.getEnumQueryParam
import io.ktor.http.ContentType
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.get
import org.koin.java.KoinJavaComponent.inject
import shared.enums.Locale
import shared.enums.UserRole
import shared.infodto.WrappedInfo
import shared.utils.URL.WRAPPED_URL

/**
 * Cooknco Wrapped, the caller's year in the kitchen. See [WrappedService].
 *
 * Free for every account, and only ever the caller's own: no route takes a user id, so there
 * is no reading somebody else's year. What leaves the product is the card the user chose to
 * share. Reads only, so nothing here logs an edit.
 */
object WrappedController : Controller(WRAPPED_URL) {
    private val wrappedService: WrappedService by inject(WrappedService::class.java)
    private val userService: UserService by inject(UserService::class.java)
    private val renderer: PdfRenderer by inject(PdfRenderer::class.java)

    override fun Route.routes() {
        getEdition()
        getCard()
    }

    /** `?locale=fr|en` names the ingredients; the account's language otherwise. */
    private fun Route.getEdition() = get {
        call.respond(edition().second)
    }

    /** The summary card as a 1080×1920 PNG, written in `?locale=` or the account's language. */
    private fun Route.getCard() = get("/card.png") {
        val (locale, info) = edition()
        val png = renderer.screenshot(
            html = WrappedCard.html(info, locale),
            assets = WrappedCard.assets,
            width = WrappedCard.WIDTH,
            height = WrappedCard.HEIGHT,
        )
        call.respondBytes(png, ContentType.Image.PNG)
    }

    private suspend fun RoutingContext.edition(): Pair<Locale, WrappedInfo> {
        val user: User = userService.getEntityById(getSessionUserId())
        val year = wrappedService.editionYear(isAdmin = user.role == UserRole.ADMIN)
            ?: throw NotFoundException(NotFoundCause.WRAPPED_NOT_OPEN)
        val locale = getEnumQueryParam<Locale>("locale") ?: userService.readingLocaleOf(user)
        return locale to wrappedService.build(user, year, locale)
    }
}
