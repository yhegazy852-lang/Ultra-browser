package com.agon.app.privacy

import com.agon.app.data.CustomFilters

/**
 * Fast domain-based request blocker.
 * Built-in curated list + EasyList-compatible domain rules (||domain^ syntax,
 * $third-party option, @@ exceptions and hosts-file lines are supported;
 * element-hiding and complex regex rules are intentionally ignored — WebView
 * cannot apply cosmetic filters efficiently).
 */
class TrackerBlocker {

    @Volatile
    var builtInEnabled: Boolean = true

    @Volatile
    var customEnabled: Boolean = true

    @Volatile
    var custom: CustomFilters = CustomFilters()

    val builtInCount: Int get() = BUILT_IN.size + FINGERPRINTERS.size + MINERS.size

    /** Returns a block category, or null if the request should proceed. */
    fun blockedCategory(
        requestHost: String,
        path: String,
        query: String?,
        isMainFrame: Boolean,
        pageHost: String?,
    ): String? {
        if (isMainFrame || requestHost.isEmpty()) return null
        val host = requestHost.lowercase()
        if (matches(host, custom.exceptions)) return null
        val thirdParty = pageHost.isNullOrEmpty() || registrable(host) != registrable(pageHost.lowercase())
        if (builtInEnabled) {
            if (matches(host, MINERS)) return "Cryptominer"
            if (matches(host, FINGERPRINTERS)) return "Fingerprinter"
            if (matches(host, BUILT_IN)) return "Tracker"
        }
        if (customEnabled) {
            if (matches(host, custom.domains)) return "Filter list"
            if (thirdParty && matches(host, custom.thirdPartyOnly)) return "Filter list"
        }
        if (thirdParty && isPixelRequest(path, query)) return "Tracking pixel"
        return null
    }

    private fun matches(host: String, set: Set<String>): Boolean {
        if (set.isEmpty()) return false
        var h = host
        while (true) {
            if (set.contains(h)) return true
            val dot = h.indexOf('.')
            if (dot < 0) return false
            val next = h.substring(dot + 1)
            if (!next.contains('.')) return false // never match a bare TLD
            h = next
        }
    }

    private fun registrable(host: String): String {
        val parts = host.split('.')
        if (parts.size <= 2) return host
        val sld = parts[parts.size - 2]
        val tld = parts.last()
        return if (tld.length == 2 && sld in SECOND_LEVEL) {
            parts.takeLast(3).joinToString(".")
        } else {
            parts.takeLast(2).joinToString(".")
        }
    }

    private fun isPixelRequest(path: String, query: String?): Boolean {
        val p = path.lowercase()
        for (marker in PIXEL_PATHS) if (p.contains(marker)) return true
        if (query != null) {
            val q = query.lowercase()
            for (marker in PIXEL_QUERIES) if (q.contains(marker)) return true
        }
        return false
    }

    /** Parses EasyList-style text into domain sets. Runs off the main thread. */
    fun parse(text: String): CustomFilters {
        val domains = HashSet<String>()
        val thirdParty = HashSet<String>()
        val exceptions = HashSet<String>()
        val ruleRegex = Regex("""^\|\|([a-z0-9][a-z0-9._-]*\.[a-z0-9-]{2,})\^?(\$.*)?$""", RegexOption.IGNORE_CASE)
        val bareRegex = Regex("^[a-z0-9][a-z0-9.-]*\\.[a-z]{2,}$", RegexOption.IGNORE_CASE)
        text.lineSequence().forEach { raw ->
            if (domains.size + thirdParty.size > 150_000) return@forEach
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) return@forEach
            if (line.contains("##") || line.contains("#@#") || line.contains("#$#") || line.contains("#?#")) return@forEach
            if (line.startsWith("/") && line.endsWith("/")) return@forEach
            val isException = line.startsWith("@@")
            val body = if (isException) line.substring(2) else line
            // hosts-file style
            if (body.startsWith("0.0.0.0 ") || body.startsWith("127.0.0.1 ")) {
                val h = body.substringAfter(' ').trim().lowercase()
                if (bareRegex.matches(h) && h != "localhost") domains.add(h)
                return@forEach
            }
            val m = ruleRegex.matchEntire(body)
            if (m != null) {
                val hostPart = m.groupValues[1].lowercase()
                if (hostPart.contains('*') || hostPart.contains('_')) return@forEach
                val options = m.groupValues.getOrNull(2)?.removePrefix("$") ?: ""
                if (options.contains("domain=")) return@forEach // initiator-restricted: too broad to enforce
                if (isException) {
                    exceptions.add(hostPart)
                } else {
                    val opts = options.split(',')
                    if (opts.contains("third-party") || opts.contains("3p")) thirdParty.add(hostPart)
                    else domains.add(hostPart)
                }
                return@forEach
            }
            if (!isException && bareRegex.matches(body)) {
                domains.add(body.lowercase())
            }
        }
        return CustomFilters(domains, thirdParty, exceptions)
    }

    companion object {
        private val SECOND_LEVEL = setOf("co", "com", "org", "net", "ac", "gov", "edu", "or", "ne", "gen")

        private val PIXEL_PATHS = listOf(
            "/pixel", "/beacon", "/gen204", "/g/collect", "/collect?", "/track/", "/tracking/",
            "/telemetry", "/analytics.js", "/ga.js", "/gtag/js", "/fbevents.js", "/matomo.js",
            "/piwik.js", "/__utm.gif", "/1x1.gif", "/1x1.png", "/imp.gif", "/impression",
        )
        private val PIXEL_QUERIES = listOf("google_conversion", "tid=ua-", "tid=gtm", "pagead", "fbclid=", "_utm.gif")

        val MINERS = setOf(
            "coinhive.com", "coin-hive.com", "authedmine.com", "cryptoloot.pro", "crypto-loot.com",
            "minero.cc", "webminepool.com", "jsecoin.com", "coinimp.com", "monerominer.rocks",
            "browsermine.com", "cryptonoter.com", "mutuza.win", "cfcdist.gdn", "hostingcloud.racing",
        )

        val FINGERPRINTERS = setOf(
            "fpjs.io", "fpnpmcdn.net", "fingerprintjs.com", "ipapi.co", "ip-api.com", "ipdata.co",
            "ipstack.com", "deviceatlas.com", "51degrees.com", "wurfl.io", "scientiamobile.com",
            "augur.io", "adentifi.com", "maxmind.com", "ipinfo.io", "ipgeolocation.io",
        )

        val BUILT_IN = setOf(
            // Google ads / analytics
            "doubleclick.net", "googleadservices.com", "googlesyndication.com", "google-analytics.com",
            "googletagmanager.com", "googletagservices.com", "adservice.google.com", "ads.google.com",
            "2mdn.net", "admob.com", "app-measurement.com", "admeld.com", "invitemedia.com",
            // Programmatic / exchanges
            "adnxs.com", "adsrvr.org", "adform.net", "casalemedia.com", "pubmatic.com", "rubiconproject.com",
            "openx.net", "criteo.com", "criteo.net", "taboola.com", "outbrain.com", "moatads.com",
            "scorecardresearch.com", "quantserve.com", "quantcount.com", "imrworldwide.com", "adnxs-simple.com",
            "contextweb.com", "conversantmedia.com", "districtm.io", "sharethrough.com", "smartadserver.com",
            "sovrn.com", "lijit.com", "sonobi.com", "teads.tv", "tremorhub.com", "triplelift.com", "3lift.com",
            "undertone.com", "yieldmo.com", "gumgum.com", "justpremium.com", "kargo.com", "mgid.com",
            "revcontent.com", "zergnet.com", "adblade.com", "content.ad", "bidswitch.net", "bidr.io",
            "adroll.com", "perfectaudience.com", "steelhouse.com", "adgrx.com", "doubleverify.com",
            "adsafeprotected.com", "iasds01.com", "integralads.com", "adcolony.com", "applovin.com",
            "applvn.com", "unityads.unity3d.com", "vungle.com", "mopub.com", "inmobi.com", "smaato.net",
            "startappservice.com", "fyber.com", "inner-active.mobi", "chartboost.com", "nexage.com",
            "admarvel.com", "smaato.com", "leadbolt.net", "propellerads.com", "popads.net", "popcash.net",
            "exoclick.com", "juicyads.com", "trafficjunky.net", "trafficfactory.biz", "ero-advertising.com",
            "adsterra.com", "hilltopads.com", "clickadu.com", "adcash.com", "a-ads.com", "coinzilla.com",
            "cointraffic.io", "bitmedia.io", "zeropark.com", "voluumtrk.com", "clicktripz.com", "admedo.com",
            "zemanta.com", "plista.com", "ligatus.com", "engageya.com", "adspirit.de", "adscale.de",
            "yieldlab.net", "adition.com", "smartclip.net", "emediate.eu", "flashtalking.com", "sizmek.com",
            "celtra.com", "adhigh.net", "admixer.net", "adriver.ru", "adfox.ru", "yandexadexchange.net",
            "awaps.yandex.net", "an.yandex.ru", "mc.yandex.ru", "top-fwz1.mail.ru", "adtimaserver.vn",
            // Data brokers / identity graphs
            "bluekai.com", "krxd.net", "exelator.com", "demdex.net", "everesttech.net", "rfihub.com",
            "mathtag.com", "media.net", "mookie1.com", "owneriq.net", "agkn.com", "advertising.com",
            "atwola.com", "adtech.de", "adtechus.com", "adsymptotic.com", "company-target.com",
            "drawbrid.ge", "eyeota.net", "intentiq.com", "liadm.com", "liveintent.com", "liveramp.com",
            "pippio.com", "rlcdn.com", "semasio.net", "sitescout.com", "tapad.com", "turn.com", "w55c.net",
            "zeotap.com", "acxiom.com", "acxiomapac.com", "coremetrics.com", "ib-ibi.com", "ixiaa.com",
            // Session recording / product analytics
            "amplitude.com", "mixpanel.com", "mxpnl.com", "segment.io", "segment.com", "fullstory.com",
            "hotjar.com", "hotjar.io", "mouseflow.com", "crazyegg.com", "luckyorange.com", "inspectlet.com",
            "clicktale.net", "chartbeat.com", "chartbeat.net", "parsely.com", "parse.ly", "newrelic.com",
            "nr-data.net", "optimizely.com", "abtasty.com", "vwo.com", "wingify.com", "convert.com",
            "contentsquare.net", "smartlook.com", "logrocket.io", "lr-ingest.com", "lr-ingest.io",
            "sessioncam.com", "decibelinsight.net", "userreport.com", "usabilla.com", "qualaroo.com",
            "medallia.com", "foresee.com", "forsee.com", "iperceptions.com", "opinionlab.com", "kampyle.com",
            "clarity.ms", "bat.bing.com", "c.bing.com", "browser.events.data.msn.com",
            "events.data.microsoft.com", "vortex.data.microsoft.com", "watson.telemetry.microsoft.com",
            // Social pixels / widgets
            "facebook.net", "pixel.facebook.com", "analytics.twitter.com", "ads-twitter.com", "ads-api.twitter.com",
            "syndication.twitter.com", "ads.linkedin.com", "px.ads.linkedin.com", "snap.licdn.com",
            "ads.pinterest.com", "ct.pinterest.com", "log.pinterest.com", "analytics.tiktok.com",
            "ads.tiktok.com", "analytics.snapchat.com", "tr.snapchat.com", "sc-static.net",
            "addthis.com", "sharethis.com", "shareaholic.com", "po.st",
            // Mobile attribution / marketing
            "flurry.com", "localytics.com", "kochava.com", "adjust.com", "adjust.io", "appsflyer.com",
            "branch.io", "singular.net", "tenjin.io", "crashlytics.com", "bugsnag.com", "rollbar.com",
            "raygun.io", "trackjs.com", "errorception.com", "airbrake.io", "honeybadger.io",
            "datadoghq.com", "browser-intake-datadoghq.com", "dynatrace.com", "instana.io", "appdynamics.com",
            "eum-appdynamics.com", "pingdom.net", "speedcurve.com", "mparticle.com", "appboy.com",
            "leanplum.com", "clevertap.com", "webengage.com", "hs-scripts.com", "hs-analytics.net",
            "marketo.net", "pardot.com", "eloqua.com", "en25.com", "exacttarget.com", "actonsoftware.com",
            "actonservice.com", "sharpspring.com", "klaviyo.com", "omnisnippet1.com", "getdrip.com",
            "activehosted.com", "sailthru.com", "sail-horizon.com", "bronto.com", "bluecore.com",
            "btttag.com", "bounceexchange.com", "listrakbi.com", "cpx.to", "cxense.com",
            // Affiliate / retargeting wrappers
            "amazon-adsystem.com", "assoc-amazon.com", "ads.yahoo.com", "analytics.yahoo.com",
            "gemini.yahoo.com", "oath.com", "verizonmedia.com", "aolcloud.net", "mediaplex.com",
            "valueclick.com", "fastclick.net", "dotomi.com", "specificmedia.net", "specificclick.net",
            "tradedoubler.com", "awin1.com", "zanox.com", "affiliatefuture.com", "impactradius-event.com",
            "cj.com", "linksynergy.com", "linkshare.com", "rakutenmarketing.com", "pepperjam.com",
            "skimresources.com", "skimlinks.com", "viglink.com", "rewardstyle.com",
            // Tag managers / consent trackers
            "omtrdc.net", "2o7.net", "adobedtm.com", "ensighten.com", "tiqcdn.com", "tealiumiq.com",
            // Regional analytics
            "hm.baidu.com", "pos.baidu.com", "cpro.baidu.com", "eclick.baidu.com", "cnzz.com",
            "umeng.com", "talkingdata.com", "growingio.com", "wcs.naver.net",
        )
    }
}
