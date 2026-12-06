package app.loba.keyboard

import android.content.Context
import android.content.pm.ApplicationInfo
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The month's sponsor. It ships inside the app (assets/sponsor.json) and
 * changes with app updates, so the app never goes online: the keyboard
 * keeps its no-internet promise, ads included.
 *
 * Shown on the L.O.B.A app screen only, never in the keyboard. Nothing in
 * the first week, then at most once a day. Test builds skip the free week
 * so the ad can be checked straight away.
 */
data class Sponsor(
    val brand: String,
    val headline: String,
    val body: String,
    val cta: String,
    val link: String,
    val seconds: Int,
) {
    companion object {
        const val FREE_DAYS = 7
        private const val DAY_MS = 86_400_000L

        fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        private fun load(context: Context): Sponsor? = runCatching {
            val j = JSONObject(context.assets.open("sponsor.json").bufferedReader().use { it.readText() })
            val link = j.getString("link")
            require(link.startsWith("https://") || link.startsWith("mailto:"))
            Sponsor(
                brand = j.getString("brand"),
                headline = j.getString("headline"),
                body = j.optString("body"),
                cta = j.getString("cta"),
                link = link,
                seconds = j.optInt("seconds", 15).coerceIn(5, 15),
            )
        }.getOrNull()

        /** Today's sponsor if one is due, else null. */
        fun dueToday(context: Context, prefs: Prefs): Sponsor? {
            if (prefs.sponsorDay == today()) return null
            val testBuild = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
            val installed = context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
            val days = (System.currentTimeMillis() - installed) / DAY_MS
            if (!testBuild && days < FREE_DAYS) return null
            return load(context)
        }
    }
}
