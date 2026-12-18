package net.serlith.jet.service

object RedactionScanner {

    const val PLACEHOLDER = "*** REDACTED ***"

    const val MAX_PATTERN_LENGTH = 128

    val DEFAULTS: List<String> = listOf(
        "database.url",
        "database.username",
        "database.user",
        "database.password",
        "database.schema",
        "bungeecord-addresses",
        "secret",
        "server-ip",
        "motd",
        "resource-pack",
        "rcon.password",
        "rcon.ip",
        "management-server-secret",
        "management-server-tls-keystore-password",
        "level-seed",
        "feature-seeds.*",
        "structure-seeds.*",
        "seed-*",
        "token",
        "sentry-dsn",
    )

    private val forbidden = charArrayOf(':', '=', '#')

    private val header = Regex("^(\\[\\[?)([^\\[\\]]+)(]]?)\\s*(#.*)?$")

    fun validate(pattern: String): String? {
        if (pattern.isEmpty() || pattern.length > MAX_PATTERN_LENGTH) {
            return "Pattern must be between 1 and $MAX_PATTERN_LENGTH characters long"
        }
        if (pattern.any(Char::isWhitespace)) {
            return "Pattern must not contain whitespace"
        }
        if (pattern.any { it in this.forbidden }) {
            return "Pattern must not contain ':', '=' or '#'"
        }
        if (pattern.split('.').any(String::isEmpty)) {
            return "Pattern must not contain empty segments"
        }
        return null
    }

    fun compile(pattern: String): Regex {
        val body = pattern.split('*').joinToString("[^.]*") { part -> Regex.escape(part) }
        return Regex("(?i)(^|\\.)$body$")
    }

    fun sanitize(content: String, rules: List<Regex>): String {
        if (rules.isEmpty() || content.isEmpty()) {
            return content
        }

        val out = StringBuilder(content.length)
        val stack = ArrayDeque<Pair<Int, String>>()
        var base = ""

        var start = 0
        while (start < content.length) {
            val newline = content.indexOf('\n', start)
            val end = if (newline < 0) content.length else newline
            val lineEnd = if (end > start && content[end - 1] == '\r') end - 1 else end
            val line = content.substring(start, lineEnd)
            val ending = content.substring(lineEnd, if (newline < 0) content.length else newline + 1)
            start = if (newline < 0) content.length else newline + 1

            val result = this.processLine(line, rules, stack, base)
            result.base?.let { header -> base = header }
            out.append(result.line).append(ending)
        }
        return out.toString()
    }

    private class LineResult(val line: String, val base: String? = null)

    private fun processLine(
        line: String,
        rules: List<Regex>,
        stack: ArrayDeque<Pair<Int, String>>,
        base: String,
    ): LineResult {
        var indent = 0
        while (indent < line.length && (line[indent] == ' ' || line[indent] == '\t')) {
            indent++
        }
        if (indent == line.length || line[indent] == '#' || line[indent] == '!') {
            return LineResult(line)
        }

        val trimmed = line.substring(indent).trimEnd()
        if (trimmed.startsWith('[')) {
            this.header.matchEntire(trimmed)?.let { match ->
                val open = match.groupValues[1]
                val close = match.groupValues[3]
                val inner = match.groupValues[2]
                // Reject `[a, b]` and mismatched brackets so YAML flow sequences on their own line are not headers
                if (open.length == close.length && ',' !in inner) {
                    val segments = inner.split('.').map { segment -> this.unquote(segment.trim()) }
                    if (segments.none(String::isEmpty)) {
                        stack.clear()
                        return LineResult(line, segments.joinToString("."))
                    }
                }
            }
        }

        var keyStart = indent
        if (keyStart + 1 < line.length && line[keyStart] == '-' && (line[keyStart + 1] == ' ' || line[keyStart + 1] == '\t')) {
            keyStart++
            while (keyStart < line.length && (line[keyStart] == ' ' || line[keyStart] == '\t')) {
                keyStart++
            }
        }

        var separator = -1
        for (i in keyStart until line.length) {
            if (line[i] == ':' || line[i] == '=') {
                separator = i
                break
            }
        }
        if (separator < 0) {
            return LineResult(line)
        }

        val key = this.unquote(line.substring(keyStart, separator).trim())
        if (key.isEmpty()) {
            return LineResult(line)
        }

        while (stack.isNotEmpty() && stack.last().first >= keyStart) {
            stack.removeLast()
        }
        val path = buildString {
            if (base.isNotEmpty()) {
                this.append(base).append('.')
            }
            for ((_, parent) in stack) {
                this.append(parent).append('.')
            }
            this.append(key)
        }
        stack.addLast(keyStart to key)

        val value = line.substring(separator + 1)
        if (this.isBlankValue(value) || rules.none { rule -> rule.containsMatchIn(path) }) {
            return LineResult(line)
        }
        return LineResult(line.substring(0, separator + 1) + " " + PLACEHOLDER)
    }

    /**
     * A value is blank when it is empty, whitespace or only a comment (`key: # comment`): a section or list header.
     */
    private fun isBlankValue(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            return true
        }
        return trimmed.startsWith('#') && (value[0] == ' ' || value[0] == '\t')
    }

    private fun unquote(key: String): String {
        if (key.length >= 2 && (key[0] == '"' || key[0] == '\'') && key.last() == key[0]) {
            return key.substring(1, key.length - 1).trim()
        }
        return key
    }

}
