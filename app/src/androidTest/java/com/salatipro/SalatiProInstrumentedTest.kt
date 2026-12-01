package com.salatipro

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.salatipro.data.local.assets.LocalAssetDataSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SalatiProInstrumentedTest {

    @Test
    fun appContextAndLocalAssetsLoadCorrectly() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(context.packageName.startsWith("com.salatipro"))
        val assets = LocalAssetDataSource(context)
        assertEquals(114, assets.getSurahList().size)
        assertEquals(99, assets.getAsmaUlHusna().size)
        assertTrue(assets.getCities().size >= 30)
        assertTrue(assets.getAdhkarBundle().items.isNotEmpty())
    }
}
