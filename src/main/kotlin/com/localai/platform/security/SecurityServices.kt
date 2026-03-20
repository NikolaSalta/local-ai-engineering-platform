package com.localai.platform.security

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.localai.platform.settings.PluginSettingsState
import java.net.URI

@Service(Service.Level.APP)
open class PermissionGateService {

    open fun isExternalLookupAllowed(): Boolean {
        val application = ApplicationManager.getApplication() ?: return false
        return application
            .getService(PluginSettingsState::class.java)
            .state
            .allowExternalLookups
    }
}

@Service(Service.Level.APP)
class SecurityPolicyService(
    private val permissionGateService: PermissionGateService = PermissionGateService(),
) {

    fun mayCallExternalUri(uri: URI): Boolean {
        val host = uri.host ?: return false
        val localHost = host == "127.0.0.1" || host == "localhost"
        return localHost || permissionGateService.isExternalLookupAllowed()
    }

    fun sanitizeTraceDetail(detail: String): String {
        return detail
            .replace(Regex("""(?i)token=\S+"""), "token=<redacted>")
            .replace(Regex("""(?i)secret=\S+"""), "secret=<redacted>")
    }
}
