package watch.toob.youtubeapi.notifications

import watch.toob.googlecommon.common.helpers.RetrofitHelper
import watch.toob.googlecommon.common.helpers.RetrofitOkHttpHelper
import watch.toob.googlecommon.common.helpers.tests.TestHelpers
import watch.toob.youtubeapi.notifications.gen.NotificationsResult
import watch.toob.youtubeapi.notifications.gen.getItems
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import org.junit.Assert.assertNotNull
import org.junit.Ignore

@Ignore("Won't work with TV auth headers")
@RunWith(RobolectricTestRunner::class)
class NotificationsApiTest {
    private var mService: NotificationsApi? = null

    @Before
    fun setUp() {
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")
        ShadowLog.stream = System.out
        mService = RetrofitHelper.create(NotificationsApi::class.java)
        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.getAuthorization()
        RetrofitOkHttpHelper.disableCompression = true
    }

    @Test
    fun testThatNotificationsContainNeededItems() {
        val notifications: NotificationsResult? = getNotifications()

        assertNotNull("Contains content", notifications?.getItems())
    }

    private fun getNotifications(): NotificationsResult? {
        val result = mService?.getNotifications(NotificationsApiHelper.getNotificationsQuery())

        return RetrofitHelper.get(result)
    }
}