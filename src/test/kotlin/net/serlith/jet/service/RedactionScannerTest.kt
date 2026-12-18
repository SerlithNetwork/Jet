package net.serlith.jet.service

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RedactionScannerTest {

    private val defaults = RedactionScanner.DEFAULTS.map(RedactionScanner::compile)

    private fun sanitize(content: String, vararg rules: String): String {
        val compiled = if (rules.isEmpty()) this.defaults else rules.map(RedactionScanner::compile)
        return RedactionScanner.sanitize(content, compiled)
    }

    private val r = RedactionScanner.PLACEHOLDER

    @Test
    fun `flat properties key`() {
        assertEquals(
            "enable-rcon=true\nrcon.password= $r\nrcon.port=25575\n",
            this.sanitize("enable-rcon=true\nrcon.password=hunter2\nrcon.port=25575\n"),
        )
    }

    @Test
    fun `properties output keeps a space before the placeholder`() {
        assertEquals("rcon.password= $r", this.sanitize("rcon.password=hunter2"))
    }

    @Test
    fun `nested yaml section header and sibling untouched`() {
        val input = """
            database:
              driver: postgres
              password: x
              port: 5432
        """.trimIndent()
        val expected = """
            database:
              driver: postgres
              password: $r
              port: 5432
        """.trimIndent()
        assertEquals(expected, this.sanitize(input))
    }

    @Test
    fun `tail match at depth`() {
        val input = """
            settings:
              velocity-support:
                enabled: true
                secret: abc
                online-mode: true
        """.trimIndent()
        val expected = """
            settings:
              velocity-support:
                enabled: true
                secret: $r
                online-mode: true
        """.trimIndent()
        assertEquals(expected, this.sanitize(input))
    }

    @Test
    fun `full path rule does not match a different parent`() {
        val input = """
            proxies:
              velocity:
                secret: a
              bungee-cord:
                secret: b
        """.trimIndent()
        val expected = """
            proxies:
              velocity:
                secret: $r
              bungee-cord:
                secret: b
        """.trimIndent()
        assertEquals(expected, this.sanitize(input, "proxies.velocity.secret"))
    }

    @Test
    fun `seed prefix`() {
        val input = "seed-village: 1\nseed-desert-pyramid: 2\nseedless: 3\nother-seed-x: 4\n"
        val expected = "seed-village: $r\nseed-desert-pyramid: $r\nseedless: 3\nother-seed-x: 4\n"
        assertEquals(expected, this.sanitize(input))
    }

    @Test
    fun `section wildcard redacts children but not grandchildren`() {
        val input = """
            feature-seeds:
              generate-random-seeds-for-all: false
              village: 12345
              nested:
                deep: 1
            other: 2
        """.trimIndent()
        val expected = """
            feature-seeds:
              generate-random-seeds-for-all: $r
              village: $r
              nested:
                deep: 1
            other: 2
        """.trimIndent()
        assertEquals(expected, this.sanitize(input))
    }

    @Test
    fun `popping out of a section`() {
        val input = """
            database:
              password: x
            password: y
        """.trimIndent()
        val expected = """
            database:
              password: $r
            password: y
        """.trimIndent()
        assertEquals(expected, this.sanitize(input, "database.password"))
    }

    @Test
    fun `toml table`() {
        val input = """
            [database]
            username = "flare"
            password = "x"

            [other]
            password = "y"
        """.trimIndent()
        val expected = """
            [database]
            username = $r
            password = $r

            [other]
            password = "y"
        """.trimIndent()
        assertEquals(expected, this.sanitize(input))
    }

    @Test
    fun `toml array of tables and quoted header segments`() {
        val input = """
            [[servers]]
            name = "lobby"
            token = "abc"
            [ "servers" . "extra" ] # comment
            token = "def"
            name = "x"
        """.trimIndent()
        val expected = """
            [[servers]]
            name = "lobby"
            token = $r
            [ "servers" . "extra" ] # comment
            token = $r
            name = "x"
        """.trimIndent()
        assertEquals(expected, this.sanitize(input))
        assertEquals(
            "[[servers]]\nname = $r\n",
            this.sanitize("[[servers]]\nname = \"lobby\"\n", "servers.name"),
        )
        assertEquals(
            "[servers.extra]\nname = $r\n[ \"servers\" . \"extra\" ]\nname = $r\n[servers]\nname = \"c\"\n",
            this.sanitize("[servers.extra]\nname = \"a\"\n[ \"servers\" . \"extra\" ]\nname = \"b\"\n[servers]\nname = \"c\"\n", "servers.extra.name"),
        )
    }

    @Test
    fun `yaml flow list is not a header`() {
        val input = """
            bungeecord-addresses: [a, b]
            proxy:
              addresses: [a, b]
              secret: s
        """.trimIndent()
        val expected = """
            bungeecord-addresses: $r
            proxy:
              addresses: [a, b]
              secret: $r
        """.trimIndent()
        assertEquals(expected, this.sanitize(input))
        // A flow sequence alone on its own line does not reset the path either
        assertEquals(
            "proxy:\n  [a, b]\n  secret: $r\n",
            this.sanitize("proxy:\n  [a, b]\n  secret: s\n", "proxy.secret"),
        )
    }

    @Test
    fun `list under a matched key is left alone`() {
        val input = """
            bungeecord-addresses:
              - 127.0.0.1
              - 10.0.0.1
            motd: hello
        """.trimIndent()
        val expected = """
            bungeecord-addresses:
              - 127.0.0.1
              - 10.0.0.1
            motd: $r
        """.trimIndent()
        assertEquals(expected, this.sanitize(input))
    }

    @Test
    fun `list item keys use the column of the key as indent`() {
        val input = """
            servers:
              - name: a
                token: t1
              - name: b
                token: t2
            token-free: 1
        """.trimIndent()
        val expected = """
            servers:
              - name: a
                token: $r
              - name: b
                token: $r
            token-free: 1
        """.trimIndent()
        assertEquals(expected, this.sanitize(input))
        assertEquals(
            "servers:\n  - name: $r\n    token: t1\n",
            this.sanitize("servers:\n  - name: a\n    token: t1\n", "servers.name"),
        )
    }

    @Test
    fun `comments and blank lines preserved`() {
        val input = "# header comment\n\n! properties comment\n   \n  # indented secret: x\nsecret: x # trailing\ndatabase: # comment\n  password: y\n"
        val expected = "# header comment\n\n! properties comment\n   \n  # indented secret: x\nsecret: $r\ndatabase: # comment\n  password: $r\n"
        assertEquals(expected, this.sanitize(input))
    }

    @Test
    fun `crlf preserved`() {
        val input = "database:\r\n  password: x\r\n  driver: pg\r\n\r\nmotd=hi\r\n"
        val expected = "database:\r\n  password: $r\r\n  driver: pg\r\n\r\nmotd= $r\r\n"
        assertEquals(expected, this.sanitize(input))
    }

    @Test
    fun `missing trailing newline preserved`() {
        assertEquals("a: 1\nsecret: $r", this.sanitize("a: 1\nsecret: x"))
        assertEquals("a: 1\nb: 2", this.sanitize("a: 1\nb: 2"))
        assertEquals("a: 1\r\n", this.sanitize("a: 1\r\n"))
        assertEquals("", this.sanitize(""))
        assertEquals("\n\n", this.sanitize("\n\n"))
    }

    @Test
    fun `case insensitive`() {
        assertEquals("DATABASE:\n  PassWord: $r\nSECRET: $r\n", this.sanitize("DATABASE:\n  PassWord: x\nSECRET: y\n"))
        assertEquals("rcon.password: $r\n", this.sanitize("rcon.password: x\n", "RCON.Password"))
    }

    @Test
    fun `quoted keys`() {
        assertEquals("\"secret\": $r\n'token' : $r\n", this.sanitize("\"secret\": x\n'token' : y\n"))
    }

    @Test
    fun `tabs count as one column each`() {
        assertEquals("database:\n\tpassword: $r\npassword: y\n", this.sanitize("database:\n\tpassword: x\npassword: y\n", "database.password"))
    }

    @Test
    fun `no rules returns content unchanged`() {
        val input = "secret: x\n"
        assertEquals(input, RedactionScanner.sanitize(input, listOf()))
    }

    /**
     * Documents the actual behaviour on pretty-printed JSON: quoted keys are unquoted, so a matching key IS redacted
     * and the trailing comma is lost. JSON is not special-cased by design.
     */
    @Test
    fun `json behaviour with the specified algorithm`() {
        val input = "{\n  \"token\": \"abc\",\n  \"name\": \"x\"\n}\n"
        val expected = "{\n  \"token\": $r\n  \"name\": \"x\"\n}\n"
        assertEquals(expected, this.sanitize(input))

        val nested = "{\n  \"database\": {\n    \"password\": \"x\"\n  }\n}\n"
        assertEquals("{\n  \"database\": {\n    \"password\": $r\n  }\n}\n", this.sanitize(nested))

        val untouched = "{\n  \"name\": \"x\",\n  \"port\": 1\n}\n"
        assertEquals(untouched, this.sanitize(untouched))
    }

    @Test
    fun `pattern validation`() {
        for (valid in listOf("secret", "database.password", "seed-*", "feature-seeds.*", "*", "a.*.b", "x".repeat(128))) {
            assertNull(RedactionScanner.validate(valid), "expected valid: $valid")
        }
        for (invalid in listOf("", "x".repeat(129), "a b", "a\tb", "a:b", "a=b", "a#b", ".a", "a.", "a..b", ".")) {
            assertNotNull(RedactionScanner.validate(invalid), "expected invalid: $invalid")
        }
    }

    @Test
    fun `compiled patterns`() {
        val star = RedactionScanner.compile("*")
        assertTrue(star.containsMatchIn("a"))
        assertTrue(star.containsMatchIn("a.b"))
        val section = RedactionScanner.compile("feature-seeds.*")
        assertTrue(section.containsMatchIn("world.feature-seeds.village"))
        assertTrue(!section.containsMatchIn("feature-seeds.a.b"))
        assertTrue(!section.containsMatchIn("feature-seeds"))
        val url = RedactionScanner.compile("database.url")
        assertTrue(url.containsMatchIn("storage.database.url"))
        assertTrue(!url.containsMatchIn("mydatabase.url"))
        // Regex metacharacters in a pattern are literal
        assertTrue(!RedactionScanner.compile("a+b").containsMatchIn("aab"))
        assertTrue(RedactionScanner.compile("a+b").containsMatchIn("a+b"))
    }

    @Test
    fun `defaults all validate and compile`() {
        assertEquals(20, RedactionScanner.DEFAULTS.size)
        assertEquals(20, RedactionScanner.DEFAULTS.toSet().size)
        for (pattern in RedactionScanner.DEFAULTS) {
            assertNull(RedactionScanner.validate(pattern), "default should be valid: $pattern")
            RedactionScanner.compile(pattern)
        }
    }

}
