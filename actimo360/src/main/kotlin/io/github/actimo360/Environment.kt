package io.github.actimo360

/** The Actimo360 server to use. */
public enum class Environment(internal val serverAddress: String) {
    PROD("https://dash.actimo360.com"),
    DEV("https://d-dash.actbee.xyz"),
}
