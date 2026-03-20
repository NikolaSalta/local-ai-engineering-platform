package com.localai.platform.ui

import kotlin.test.Test
import kotlin.test.assertTrue

class PluginXmlSmokeTest {

    @Test
    fun `plugin xml declares tool window and settings configurable`() {
        val pluginXml = requireNotNull(javaClass.classLoader.getResource("META-INF/plugin.xml")) {
            "plugin.xml must be present on the test classpath"
        }.readText()

        assertTrue(pluginXml.contains("factoryClass=\"com.localai.platform.ui.LocalAiToolWindowFactory\""))
        assertTrue(pluginXml.contains("instance=\"com.localai.platform.settings.LocalAiSettingsConfigurable\""))
    }
}
