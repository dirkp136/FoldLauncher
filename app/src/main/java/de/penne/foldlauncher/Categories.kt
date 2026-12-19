package de.penne.foldlauncher

import android.content.pm.ApplicationInfo

/** Categories of the category page, in display order. */
enum class Category(val title: String) {
    COMMUNICATION("Kommunikation"),
    SOCIAL("Social"),
    PRODUCTIVITY("Organisation"),
    FINANCE("Finanzen"),
    NEWS("Nachrichten"),
    SPORT("Sport"),
    MEDIA("Musik & Video"),
    PHOTO("Fotos & Kamera"),
    TRAVEL("Unterwegs"),
    SHOPPING("Shopping"),
    GAMES("Spiele"),
    TOOLS("Werkzeuge & System"),
    OTHER("Sonstiges"),
}

/**
 * Automatic category: the user's choice first, then the known-package table, then the category the
 * developer set in the manifest (android:appCategory), then simple name rules, else OTHER.
 */
object Categorizer {
    fun of(packageName: String, systemCategory: Int, isSystem: Boolean, override: Category? = null): Category =
        override
            ?: known(packageName)
            ?: fromSystem(systemCategory)
            ?: byName(packageName)
            ?: if (isSystem) Category.TOOLS else Category.OTHER

    fun fromSystem(c: Int): Category? = when (c) {
        ApplicationInfo.CATEGORY_GAME -> Category.GAMES
        ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> Category.MEDIA
        ApplicationInfo.CATEGORY_IMAGE -> Category.PHOTO
        ApplicationInfo.CATEGORY_SOCIAL -> Category.SOCIAL
        ApplicationInfo.CATEGORY_NEWS -> Category.NEWS
        ApplicationInfo.CATEGORY_MAPS -> Category.TRAVEL
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> Category.PRODUCTIVITY
        ApplicationInfo.CATEGORY_ACCESSIBILITY -> Category.TOOLS
        else -> null
    }

    fun known(pkg: String): Category? = table[pkg] ?: prefixes.entries.firstOrNull { pkg.startsWith(it.key) }?.value

    private fun byName(pkg: String): Category? {
        val p = pkg.lowercase()
        return when {
            listOf("bank", "sparkasse", "finanz", "paypal", "broker", "depot", "trade").any { it in p } -> Category.FINANCE
            listOf("mail", "messag", "chat", "dialer", "contacts", "sms").any { it in p } -> Category.COMMUNICATION
            listOf("calendar", "kalender", "notes", "todo", "task", "office", "docs").any { it in p } -> Category.PRODUCTIVITY
            listOf("camera", "gallery", "photo").any { it in p } -> Category.PHOTO
            listOf("music", "video", "player", "podcast", "radio").any { it in p } -> Category.MEDIA
            listOf("news", "zeitung", "tagesschau").any { it in p } -> Category.NEWS
            listOf("sport", "fussball", "football", "soccer", "f1", "formula").any { it in p } -> Category.SPORT
            listOf("maps", "navi", "bahn", "transit", "travel", "flight", "hotel").any { it in p } -> Category.TRAVEL
            listOf("shop", "store").any { it in p } && "playstore" !in p -> Category.SHOPPING
            listOf("settings", "calculator", "clock", "files", "myfiles", "launcher", "vpn").any { it in p } -> Category.TOOLS
            else -> null
        }
    }

    private val prefixes = mapOf(
        "com.samsung.android.app.watchmanager" to Category.TOOLS,
        "de.penne." to Category.PRODUCTIVITY,
    )

    // Best-effort list of common packages; not every name is verified. Wrong guesses are fixed per app
    // in the long-press menu ("Kategorie ändern"), which always wins.
    private val table: Map<String, Category> = buildMap {
        fun put(c: Category, vararg pkgs: String) = pkgs.forEach { put(it, c) }
        put(Category.COMMUNICATION,
            "com.whatsapp", "org.thoughtcrime.securesms", "org.telegram.messenger", "com.google.android.gm",
            "com.samsung.android.email.provider", "com.samsung.android.messaging", "com.samsung.android.dialer",
            "com.google.android.apps.messaging", "com.google.android.dialer", "com.microsoft.teams", "com.Slack",
            "us.zoom.videomeetings", "com.microsoft.office.outlook", "com.threema.app", "com.discord")
        put(Category.SOCIAL,
            "com.instagram.android", "com.facebook.katana", "com.twitter.android", "com.zhiliaoapp.musically",
            "com.linkedin.android", "com.reddit.frontpage", "com.instagram.barcelona", "xyz.blueskyweb.app",
            "org.joinmastodon.android", "com.pinterest", "com.snapchat.android", "de.xing.android")
        put(Category.PRODUCTIVITY,
            "com.google.android.calendar", "com.samsung.android.calendar", "com.notion.id", "com.todoist",
            "com.ticktick.task", "com.google.android.keep", "com.samsung.android.app.notes",
            "com.microsoft.office.word", "com.microsoft.office.excel", "com.microsoft.office.powerpoint",
            "com.microsoft.office.onenote", "com.google.android.apps.docs", "com.google.android.apps.docs.editors.docs",
            "com.google.android.apps.docs.editors.sheets", "com.anthropic.claude", "com.openai.chatgpt",
            "com.google.android.apps.bard", "com.dropbox.android", "com.microsoft.skydrive", "com.evernote")
        put(Category.FINANCE,
            "com.paypal.android.p2pmobile", "de.dkb.portalapp", "com.starfinanz.smob.android.sfinanzstatus",
            "de.comdirect.android", "de.ingdiba.bankingapp", "de.number26.android", "com.trade_republic.app",
            "de.consorsbank", "com.scalable.capital", "de.fiducia.smartphone.android.banking.vr")
        put(Category.NEWS,
            "de.cellular.tagesschau", "de.spiegel.android.app.spon", "de.bild.android.app", "net.faz.FAZ",
            "de.zeit.online", "de.sueddeutsche.app", "com.google.android.apps.magazines", "flipboard.app",
            "de.heise.android.heiseonlineapp", "de.golem.app")
        put(Category.SPORT,
            "com.netbiscuits.kicker", "com.softpauer.f1timingapp2014.basic", "com.dazn", "de.sky.bw",
            "com.gotv.nflgamecenter.us.lite", "com.nfl.gamepass", "com.onefootball.android.core",
            "com.fotmob.android", "de.sportschau.app", "com.espn.score_center", "de.hsv.app", "com.dallascowboys")
        put(Category.MEDIA,
            "com.spotify.music", "com.google.android.youtube", "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient",
            "com.disney.disneyplus", "com.audible.application", "com.google.android.apps.youtube.music",
            "de.zdf.android.mediathek", "de.swr.ard.avp.mobile.android.amazon", "com.apple.android.music")
        put(Category.PHOTO,
            "com.sec.android.app.camera", "com.sec.android.gallery3d", "com.google.android.apps.photos",
            "com.adobe.lrmobile", "com.snapseed")
        put(Category.TRAVEL,
            "com.google.android.apps.maps", "de.hafas.android.db", "de.db.dbnavigator", "com.waze",
            "com.ubercab", "com.booking", "com.airbnb.android", "de.flixbus.app", "com.lufthansa.android.lufthansa",
            "com.ryanair.cheapflights", "com.here.app.maps")
        put(Category.SHOPPING,
            "com.amazon.mShop.android.shopping", "com.ebay.mobile", "de.zalando.mobile", "com.ebay.kleinanzeigen",
            "de.idealo.android", "com.android.vending")
        put(Category.TOOLS,
            "com.android.settings", "com.sec.android.app.popupcalculator", "com.sec.android.app.clockpackage",
            "com.sec.android.app.myfiles", "com.samsung.android.lool", "com.samsung.android.voc",
            "com.google.android.apps.authenticator2", "com.bitwarden", "com.x8bit.bitwarden", "com.lastpass.lpandroid",
            "com.agilebits.onepassword", "com.samsung.android.app.galaxyfinder", "com.samsung.android.goodlock")
    }
}
