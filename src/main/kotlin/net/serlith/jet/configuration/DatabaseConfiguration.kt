package net.serlith.jet.configuration

import io.r2dbc.spi.ConnectionFactory
import net.serlith.jet.database.SchemaInitializer
import org.jooq.DSLContext
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.DependsOn
import org.springframework.r2dbc.connection.TransactionAwareConnectionFactoryProxy


@Configuration
class DatabaseConfiguration {

    @Bean
    @DependsOn(SchemaInitializer.BEAN_NAME)
    fun dslContext(factory: ConnectionFactory): DSLContext {
        return DSL.using(
            TransactionAwareConnectionFactoryProxy(factory),
            SQLDialect.POSTGRES
        )
    }

}
