package com.aplicacionGym.gymapp.config.flyway;

import org.flywaydb.core.api.configuration.Configuration;
import org.flywaydb.core.internal.jdbc.JdbcConnectionFactory;
import org.flywaydb.core.internal.jdbc.StatementInterceptor;
import org.flywaydb.database.mysql.MySQLDatabase;

/** Un MySQL para Flyway, salvo que el baseline se hace con CREATE TABLE + INSERT (ver {@link TiDBDatabaseType}). */
public class TiDBDatabase extends MySQLDatabase {

    public TiDBDatabase(Configuration configuration, JdbcConnectionFactory jdbcConnectionFactory,
                        StatementInterceptor statementInterceptor) {
        super(configuration, jdbcConnectionFactory, statementInterceptor);
    }

    /** TiDB responde "'CREATE TABLE ... SELECT' is not implemented yet" (error 1105). */
    @Override
    protected boolean isCreateTableAsSelectAllowed() {
        return false;
    }
}
