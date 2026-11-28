package net.serlith.jet.types.management

abstract class AuthenticationForm {

    data class Password(
        val username: String,
        val password: String,
    ) : AuthenticationForm()

    data class UserToken(
        val token: String,
    ) : AuthenticationForm()

}
