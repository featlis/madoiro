package jp.featlis.madoiro.data.apps

import jp.featlis.madoiro.domain.model.AppKey
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppLauncherExecutorTest {

    @Test
    fun `launchApp refuses foreign userSerialNumber without falling back to PackageManager`() {
        val context = RuntimeEnvironment.getApplication()
        val foreignKey = AppKey(
            packageName = context.packageName,
            className = "jp.featlis.madoiro.MainActivity",
            userSerialNumber = 999L,
        )
        assertFalse(AppLauncherExecutor.launchApp(context, foreignKey))
    }
}
