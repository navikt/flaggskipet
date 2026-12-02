package no.nav.flaggskipet.infrastructure.clients.texas

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.server.config.MapApplicationConfig
import java.net.URI

class ConfigTest :
    FunSpec({
        test("toTexasConfig reads valid endpoints") {
            config().toTexasConfig() shouldBe TexasConfig(
                introspectionEndpoint = URI("http://localhost:3000/api/v1/introspect"),
                tokenExchangeEndpoint = URI("http://localhost:3000/api/v1/token/exchange"),
            )
        }

        test("toTexasConfig rejects missing or empty token exchange endpoint") {
            shouldThrow<IllegalStateException> {
                config(tokenExchangeEndpoint = "").toTexasConfig()
            }.message shouldBe "Invalid texas configuration: texas.tokenExchangeEndpoint must be set"
        }

        test("toTexasConfig rejects missing or empty introspection endpoint") {
            shouldThrow<IllegalStateException> {
                config(introspectionEndpoint = "").toTexasConfig()
            }.message shouldBe "Invalid texas configuration: texas.introspectionEndpoint must be set"

            shouldThrow<IllegalStateException> {
                MapApplicationConfig().toTexasConfig()
            }.message shouldBe "Invalid texas configuration: texas.introspectionEndpoint must be set"
        }
    })

private fun config(
    introspectionEndpoint: String = "http://localhost:3000/api/v1/introspect",
    tokenExchangeEndpoint: String = "http://localhost:3000/api/v1/token/exchange",
): MapApplicationConfig = MapApplicationConfig(
    "texas.introspectionEndpoint" to introspectionEndpoint,
    "texas.tokenExchangeEndpoint" to tokenExchangeEndpoint,
)
