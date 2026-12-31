package io.github.actimo360.helpcenter.internal

internal sealed interface TokenSource {

    suspend fun read(): String?

    class PlainText(private val token: String) : TokenSource {
        override suspend fun read() = token
    }

    class Function(private val getToken: suspend () -> String?) : TokenSource {
        override suspend fun read() = getToken()
    }
}

internal class HelpCenterTokens {
    var token: TokenSource? = null
    var refreshToken: TokenSource? = null
    var newToken: TokenSource? = null

    fun forgetPlainText() {
        if (token is TokenSource.PlainText) token = null
        if (refreshToken is TokenSource.PlainText) refreshToken = null
    }

    fun forgetAll() {
        token = null
        refreshToken = null
        newToken = null
    }
}
