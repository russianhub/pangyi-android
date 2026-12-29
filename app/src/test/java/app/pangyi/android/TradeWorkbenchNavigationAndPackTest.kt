package app.pangyi.android

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class TradeWorkbenchNavigationAndPackTest {
    private fun resolveRepoFile(rel: String): File {
        val direct = File(rel)
        if (direct.exists()) return direct
        val fromApp = File("..", rel)
        if (fromApp.exists()) return fromApp
        return direct
    }

    @Test
    fun offlineTradeWorkbenchPackIsPresentAndWellFormed() {
        val packFile = resolveRepoFile("app/src/main/assets/offline_data/trade-workbench.json")
        assertTrue("trade-workbench.json must exist in assets/offline_data", packFile.exists())
        val raw = packFile.readText(Charsets.UTF_8)
        assertTrue(raw.contains("\"terms\""))
        assertTrue(raw.contains("\"templates\""))
        assertTrue(raw.contains("\"riskRules\""))
    }

    @Test
    fun tradeWorkbenchIsWiredIntoNavigationHubAndToolsScreen() {
        val navSrc = resolveRepoFile("app/src/main/java/app/pangyi/android/ui/navigation/PangyiApp.kt").readText(Charsets.UTF_8)
        assertTrue(navSrc.contains("composable(\"trade_workbench\")"))
        assertTrue(navSrc.contains("TradeWorkbenchScreen("))
        assertTrue(navSrc.contains("onLookupWord"))
        assertTrue(navSrc.contains("onOpenPrivateTranslate"))
        assertTrue(navSrc.contains("onBack = { navController.popBackStack() }"))

        val hubSrc = resolveRepoFile("app/src/main/java/app/pangyi/android/ui/learn/LearningHubScreen.kt").readText(Charsets.UTF_8)
        assertTrue(hubSrc.contains("onOpenTradeWorkbench"))
        assertTrue(hubSrc.contains("中俄经贸工作台"))

        val toolsSrc = resolveRepoFile("app/src/main/java/app/pangyi/android/ui/tools/ToolsAndAssistScreens.kt").readText(Charsets.UTF_8)
        assertTrue(toolsSrc.contains("onOpenTradeWorkbench"))
        assertTrue(toolsSrc.contains("经贸工作台"))
    }
}
