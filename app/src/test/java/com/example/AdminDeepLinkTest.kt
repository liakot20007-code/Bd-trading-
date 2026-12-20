package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import android.os.Bundle
import com.example.ui.admin.AdminDeepLink
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminDeepLinkTest {

    @Before
    fun setUpFirebase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:1061318584657:android:11e540682cc1328cea4b70")
                    .setApiKey("AIzaSyTestKeyForUnitTestsOnly00000000000")
                    .setProjectId("gen-lang-client-0727926689")
                    .build()
            )
        }
    }

    @Test
    fun matchesExactAdminDeepLinkAndTrailingSlash() {
        val exact = Intent(Intent.ACTION_VIEW, Uri.parse("bdtrading://secure-admin-panel"))
        val trailingSlash = Intent(Intent.ACTION_VIEW, Uri.parse("bdtrading://secure-admin-panel/"))
        val upperCase = Intent(Intent.ACTION_VIEW, Uri.parse("BDTRADING://SECURE-ADMIN-PANEL"))

        assertTrue(AdminDeepLink.isAdminDeepLink(exact))
        assertTrue(AdminDeepLink.isAdminDeepLink(trailingSlash))
        assertTrue(AdminDeepLink.isAdminDeepLink(upperCase))
    }

    @Test
    fun rejectsWrongSchemeHostPathOrAction() {
        val wrongScheme = Intent(Intent.ACTION_VIEW, Uri.parse("https://secure-admin-panel"))
        val wrongHost = Intent(Intent.ACTION_VIEW, Uri.parse("bdtrading://home"))
        val extraPath = Intent(Intent.ACTION_VIEW, Uri.parse("bdtrading://secure-admin-panel/bypass"))
        val wrongAction = Intent(Intent.ACTION_MAIN, Uri.parse("bdtrading://secure-admin-panel"))

        assertFalse(AdminDeepLink.isAdminDeepLink(null))
        assertFalse(AdminDeepLink.isAdminDeepLink(wrongScheme))
        assertFalse(AdminDeepLink.isAdminDeepLink(wrongHost))
        assertFalse(AdminDeepLink.isAdminDeepLink(extraPath))
        assertFalse(AdminDeepLink.isAdminDeepLink(wrongAction))
    }

    @Test
    fun manifestResolvesAdminDeepLinkToMainActivity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AdminDeepLink.URI_STRING)).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val resolved = pm.resolveActivity(intent, 0)
        assertEquals(MainActivity::class.java.name, resolved?.activityInfo?.name)
    }

    @Test
    fun mainActivityLaunchesAndConsumesDeepLinkAcrossRecreateAndNewIntent() {
        val deepLinkIntent = Intent(Intent.ACTION_VIEW, Uri.parse(AdminDeepLink.URI_STRING))
        val controller = Robolectric.buildActivity(MainActivity::class.java, deepLinkIntent)
        val activity = controller.setup().get()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

        // Intent should be replaced so rotation won't re-trigger after exiting
        assertEquals(Intent.ACTION_MAIN, activity.intent.action)
        assertEquals(null, activity.intent.data)

        // Save state & recreate (simulate rotation while inside admin gate)
        val saved = Bundle()
        controller.saveInstanceState(saved)
        controller.pause().stop().destroy()

        val recreatedController = Robolectric.buildActivity(
            MainActivity::class.java,
            Intent(Intent.ACTION_MAIN)
        )
        val recreated = recreatedController.create(saved).start().resume().get()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(Intent.ACTION_MAIN, recreated.intent.action)

        // Deliver a new deep link via singleTop onNewIntent
        val secondLink = Intent(Intent.ACTION_VIEW, Uri.parse(AdminDeepLink.URI_STRING))
        recreatedController.newIntent(secondLink)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(Intent.ACTION_MAIN, recreated.intent.action)
        assertEquals(null, recreated.intent.data)
        recreatedController.pause().stop().destroy()
    }

    @Test
    fun mainActivityColdLaunchesWithStandardLauncherIntent() {
        val launchIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val controller = Robolectric.buildActivity(MainActivity::class.java, launchIntent)
        val activity = controller.setup().get()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(Intent.ACTION_MAIN, activity.intent.action)
        controller.pause().stop().destroy()
    }
}
