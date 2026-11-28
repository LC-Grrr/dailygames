package com.dailyhub.app

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

/**
 * Built-in ad blocker (WebView can't run browser extensions).
 * - Network blocking: requests to known ad / tracker hosts get an empty response.
 * - Cosmetic: CSS that hides common leftover ad slots.
 * A host matches if it equals a listed domain or is a subdomain of one.
 */
object AdBlocker {

    private val BLOCKED = setOf(
        // Google ads
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "pagead2.googlesyndication.com", "googletagservices.com", "google-analytics.com",
        "googletagmanager.com", "adtrafficquality.google", "fundingchoicesmessages.google.com",
        "imasdk.googleapis.com",
        // big ad exchanges / SSPs
        "amazon-adsystem.com", "adnxs.com", "adsrvr.org", "criteo.com", "criteo.net",
        "pubmatic.com", "rubiconproject.com", "openx.net", "casalemedia.com", "indexww.com",
        "smartadserver.com", "teads.tv", "sharethrough.com", "triplelift.com", "3lift.com",
        "yieldmo.com", "media.net", "adform.net", "bidswitch.net", "contextweb.com",
        "sovrn.com", "lijit.com", "gumgum.com", "33across.com", "onetag-sys.com",
        "seedtag.com", "richaudience.com", "improvedigital.com", "smilewanted.com",
        "adsafeprotected.com", "moatads.com", "doubleverify.com", "id5-sync.com",
        "rlcdn.com", "adlightning.com", "confiant-integrations.net", "btloader.com",
        "adkernel.com", "e-planning.net", "minutemedia-prebid.com", "primis.tech",
        // header-bidding / ad-management wrappers common on game sites
        "nitropay.com", "playwire.com", "intergient.com", "adinplay.com", "venatus.com",
        "venatusmedia.com", "freestar.com", "freestar.io", "pub.network", "snigelweb.com",
        "ezoic.net", "ezojs.com", "ezodn.com", "mediavine.com", "adthrive.com",
        "raptive.com", "cafemedia.com", "monumetric.com", "setupad.net", "aniview.com",
        "vidazoo.com", "connatix.com", "cpx.to", "fuseplatform.net", "adpushup.com",
        "publift.com", "fusion.publift.com", "ad-delivery.net", "adsco.re",
        // native ad / content recommendation
        "taboola.com", "outbrain.com", "revcontent.com", "mgid.com", "zergnet.com",
        // popunder / pushy networks
        "propellerads.com", "popads.net", "popcash.net", "adsterra.com", "exoclick.com",
        "hilltopads.net", "onclickads.net", "adcash.com", "juicyads.com",
        // trackers
        "scorecardresearch.com", "quantserve.com", "quantcount.com", "hotjar.com",
        "clarity.ms", "facebook.net", "connect.facebook.net", "ads-twitter.com",
        "analytics.tiktok.com", "bat.bing.com", "adsymptotic.com", "crwdcntrl.net",
        "demdex.net", "everesttech.net", "bluekai.com", "krxd.net", "tapad.com",
        "agkn.com", "mathtag.com", "turn.com", "exelator.com", "eyeota.net",
        "lotame.com", "permutive.com", "permutive.app",
    )

    /** CSS that hides typical empty ad containers left behind after blocking. */
    val HIDE_CSS = """
        ins.adsbygoogle, .adsbygoogle, [id^="google_ads"], [id^="div-gpt-ad"],
        [class*="adsbygoogle"], iframe[src*="doubleclick"], iframe[src*="googlesyndication"],
        [id*="nitropay"], [class*="nitropay"], [id^="nn_"], .venatus-ad, .vm-placement,
        [data-ad-slot], [data-ad-unit], [data-freestar-ad], .ad-container, .ad-slot,
        .ad-banner, .ad-wrapper, #ad-banner, .adsense, .advertisement, .sticky-ad,
        [id^="ezoic-pub-ad"], .ezoic-ad, .taboola, [id^="taboola"], .OUTBRAIN
        { display: none !important; }
    """.trimIndent().replace("\n", " ")

    /** Injects HIDE_CSS into the page once. */
    val HIDE_JS: String =
        "(function(){if(document.getElementById('dg-adblock'))return;" +
            "var s=document.createElement('style');s.id='dg-adblock';s.textContent=" +
            "\"" + HIDE_CSS.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" +
            ";(document.head||document.documentElement).appendChild(s);})();"

    fun isBlocked(uri: Uri): Boolean {
        var host = uri.host?.lowercase() ?: return false
        while (true) {
            if (host in BLOCKED) return true
            val dot = host.indexOf('.')
            if (dot < 0) return false
            host = host.substring(dot + 1)
        }
    }

    fun emptyResponse() = WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
}
