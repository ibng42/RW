package com.example.vidgrab

object AdBlock {
    private val domains = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "google-analytics.com", "googletagmanager.com",
        "adnxs.com", "taboola.com", "outbrain.com", "popads.net", "popcash.net",
        "propellerads.com", "exoclick.com", "juicyads.com", "trafficjunky.com",
        "adsterra.com", "clickadu.com", "hilltopads.net", "onclickads.net",
        "adcash.com", "mgid.com", "revcontent.com", "pubmatic.com",
        "rubiconproject.com", "criteo.com", "amazon-adsystem.com",
        "ads-twitter.com", "adsrvr.org", "yandex.ru", "mc.yandex.ru",
        "histats.com", "statcounter.com", "scorecardresearch.com",
        "popunder.net", "tsyndicate.com", "realsrv.com", "a-ads.com",
        "ad-maven.com", "adskeeper.com", "bidvertiser.com", "zedo.com",
        "monetag.com", "pushame.com", "richpush.co", "acscdn.com"
    )

    fun isAd(host: String): Boolean {
        val h = host.lowercase()
        return domains.any { h == it || h.endsWith(".$it") }
    }
}
