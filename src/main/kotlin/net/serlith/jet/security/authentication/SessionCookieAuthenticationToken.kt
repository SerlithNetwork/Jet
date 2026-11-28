package net.serlith.jet.security.authentication

import net.serlith.jet.service.WebSessionService
import org.springframework.security.authentication.AbstractAuthenticationToken

class SessionCookieAuthenticationToken(
    val kind: WebSessionService.Kind,
    private val value: String,
) : AbstractAuthenticationToken(null as Collection<org.springframework.security.core.GrantedAuthority>?) {

    override fun getPrincipal(): Any? = null
    override fun getCredentials(): String = this.value

}
