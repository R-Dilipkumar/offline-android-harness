package io.github.rdilipkumar.companion.connectors.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.XmlResourceParser
import android.net.Uri
import android.util.Log
import org.xmlpull.v1.XmlPullParser

private const val TAG = "Companion"
private const val ANDROID = "http://schemas.android.com/apk/res/android"
private const val MANIFEST = "AndroidManifest.xml"
private const val MAX_COOKIE = 8

/** Reads what an app offers other apps from its own manifest, which every app can read from the app's APK file. */
class AppManifest(private val context: Context) {
  /** The app's parts, or null when its manifest can't be read (then [probe] tries the common doors one by one). */
  fun read(packageName: String): AppParts? {
    val assets = try {
      context.packageManager.getResourcesForApplication(packageName).assets
    } catch (e: PackageManager.NameNotFoundException) {
      return null
    }
    // The app's APK sits behind one of the first few cookies, after the system's own; the package check picks it.
    for (cookie in 1..MAX_COOKIE) {
      try {
        assets.openXmlResourceParser(cookie, MANIFEST).use { parser -> parse(parser, packageName) }?.let { return it }
      } catch (e: java.io.IOException) {
        continue
      } catch (e: RuntimeException) {
        // A manifest this reader can't follow is no reason to fail: the probes still work.
        Log.w(TAG, "Couldn't read the manifest of $packageName (cookie $cookie)", e)
      }
    }
    Log.w(TAG, "No readable manifest for $packageName; probing its doors instead")
    return null
  }

  private fun parse(parser: XmlResourceParser, packageName: String): AppParts? {
    val doors = mutableListOf<Door>()
    val services = mutableListOf<String>()
    val authorities = mutableListOf<String>()
    var component: String? = null
    var exportedSaid: Boolean? = null
    var needsPermission = false
    var filter: FilterBuilder? = null
    val filters = mutableListOf<FilterBuilder>()
    while (true) {
      when (parser.next()) {
        XmlPullParser.END_DOCUMENT -> break
        XmlPullParser.START_TAG -> when (parser.name) {
          // Another APK's manifest (the system's, or one of the app's split APKs, which declare no screens).
          "manifest" -> if (parser.getAttributeValue(null, "package") != packageName || parser.getAttributeValue(null, "split") != null) return null
          "activity", "activity-alias", "service" -> {
            component = parser.name
            exportedSaid = parser.getAttributeValue(ANDROID, "exported")?.let { it == "true" }
            needsPermission = !parser.getAttributeValue(ANDROID, "permission").isNullOrEmpty()
            filters.clear()
          }
          "provider" -> if (parser.getAttributeBooleanValue(ANDROID, "exported", false)) {
            parser.getAttributeValue(ANDROID, "authorities")?.split(';')?.filter { it.isNotBlank() }?.let(authorities::addAll)
          }
          "intent-filter" -> filter = FilterBuilder().also(filters::add)
          "action" -> parser.getAttributeValue(ANDROID, "name")?.let { filter?.actions?.add(it) }
          "data" -> filter?.let { f ->
            parser.getAttributeValue(ANDROID, "scheme")?.let(f.schemes::add)
            parser.getAttributeValue(ANDROID, "host")?.let(f.hosts::add)
            parser.getAttributeValue(ANDROID, "mimeType")?.let(f.mimeTypes::add)
          }
        }
        XmlPullParser.END_TAG -> when (parser.name) {
          "intent-filter" -> filter = null
          "activity", "activity-alias", "service" -> {
            // With no exported attribute, filters make it open to other apps (apps built for Android 11 and older).
            if ((exportedSaid ?: filters.isNotEmpty()) && !needsPermission) {
              val accepted = filters.flatMap { it.doors() }
              if (component == "service") services += accepted.map { it.action } else doors += accepted
            }
            component = null
            filters.clear()
          }
        }
      }
    }
    return AppParts(doors.distinct(), services.distinct(), authorities.distinct())
  }

  private class FilterBuilder {
    val actions = mutableListOf<String>()
    val schemes = mutableSetOf<String>()
    val hosts = mutableSetOf<String>()
    val mimeTypes = mutableSetOf<String>()

    fun doors(): List<Door> = actions.map { Door(it, schemes.toSet(), hosts.toSet(), mimeTypes.toSet()) }
  }

  /** The common doors the app has, checked one by one, for when its manifest can't be read. */
  fun probe(packageName: String): AppParts {
    val pm = context.packageManager
    fun takes(intent: Intent): Boolean = pm.queryIntentActivities(intent.setPackage(packageName), 0).isNotEmpty()
    val probes = listOf(
      Door(Doors.SEND, mimeTypes = setOf("text/plain")) to Intent(Intent.ACTION_SEND).setType("text/plain"),
      Door(Doors.SENDTO, schemes = setOf("smsto")) to Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:1")),
      Door(Doors.SENDTO, schemes = setOf("mailto")) to Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")),
      Door(Doors.DIAL, schemes = setOf("tel")) to Intent(Intent.ACTION_DIAL, Uri.parse("tel:1")),
      Door(Doors.VIEW, schemes = setOf("geo")) to Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")),
      Door(Doors.VIEW, schemes = setOf("https")) to Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
      Door(Doors.SEARCH) to Intent(Intent.ACTION_SEARCH),
      Door("android.intent.action.INSERT", mimeTypes = setOf("vnd.android.cursor.dir/event")) to
        Intent(Intent.ACTION_INSERT).setType("vnd.android.cursor.dir/event"),
      Door("android.intent.action.INSERT", mimeTypes = setOf("vnd.android.cursor.dir/contact")) to
        Intent(Intent.ACTION_INSERT).setType("vnd.android.cursor.dir/contact"),
      Door("android.intent.action.SET_ALARM") to Intent("android.intent.action.SET_ALARM"),
      Door("android.intent.action.SET_TIMER") to Intent("android.intent.action.SET_TIMER"),
      Door("android.media.action.IMAGE_CAPTURE") to Intent("android.media.action.IMAGE_CAPTURE"),
    )
    @Suppress("DEPRECATION")
    val authorities = try {
      pm.getPackageInfo(packageName, PackageManager.GET_PROVIDERS).providers.orEmpty().filter { it.exported }
        .flatMap { it.authority.orEmpty().split(';') }.filter { it.isNotBlank() }
    } catch (e: PackageManager.NameNotFoundException) {
      emptyList()
    }
    return AppParts(probes.filter { (_, intent) -> takes(intent) }.map { it.first }, emptyList(), authorities)
  }
}
