package watch.toob.youtubeapi.app.potokennp2.visitor

import watch.toob.youtubeapi.app.potokennp2.visitor.data.getVisitorData
import watch.toob.googlecommon.common.helpers.RetrofitHelper
import org.junit.Assert
import org.junit.Before
import org.junit.Test

class VisitorApiTest {
    private lateinit var mApi: VisitorApi

    @Before
    fun setUp() {
        mApi = RetrofitHelper.create(VisitorApi::class.java)
    }

    @Test
    fun testThatVisitorDataNotNull() {
        val visitorResult = RetrofitHelper.get(mApi.getVisitorId(VisitorApiHelper.getVisitorQuery()), false)

        Assert.assertNotNull("Visitor not empty", visitorResult?.getVisitorData())
    }
}