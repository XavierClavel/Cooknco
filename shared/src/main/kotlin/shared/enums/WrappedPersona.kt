package shared.enums

/**
 * What kind of cook a year made somebody, for the persona card of Cooknco Wrapped.
 *
 * Decided by the backend (`WrappedService.personaOf`), so the site and the app name the same
 * cook; what each is called is the clients' copy.
 */
enum class WrappedPersona {
    /** Desserts and sweet snacks are at least 40 % of the year's dishes. */
    PASTRY_CHEF,

    /** Salty snacks and drinks are at least 40 %. */
    APERO_HOST,

    /** Breakfast is the meal planned most. */
    EARLY_BIRD,

    /** Main dishes are at least half. */
    MAIN_COURSE_MAESTRO,

    /** No class above 30 %: a bit of everything, on purpose. */
    EXPLORER,

    /** Everything else. */
    ALL_ROUNDER,
}
