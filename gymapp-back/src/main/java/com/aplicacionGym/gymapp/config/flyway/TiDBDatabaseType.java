package com.aplicacionGym.gymapp.config.flyway;

import org.flywaydb.core.api.configuration.Configuration;
import org.flywaydb.core.internal.database.base.Database;
import org.flywaydb.core.internal.jdbc.JdbcConnectionFactory;
import org.flywaydb.core.internal.jdbc.StatementInterceptor;
import org.flywaydb.database.mysql.MySQLDatabaseType;

import java.sql.Connection;

/**
 * Le enseña a Flyway a reconocer TiDB (la base de la demo, TiDB Cloud) en vez de tratarlo como un MySQL 8.
 *
 * <p>TiDB se presenta como MySQL ("8.0.11-TiDB-v8.5.1"). Flyway 11 de código abierto ya no trae el plugin de
 * TiDB (flyway-database-tidb se publicó hasta la 10.26.5), así que lo trata como MySQL y hace el baseline con
 * {@code CREATE TABLE ... AS SELECT}, que TiDB no implementa: el arranque de la demo falló así el 30/12/2026.
 * Este tipo replica lo mínimo de aquel plugin. Se registra en
 * {@code META-INF/services/org.flywaydb.core.extensibility.Plugin}. Ver ADR-0013.
 */
public class TiDBDatabaseType extends MySQLDatabaseType {

    @Override
    public String getName() {
        return "TiDB";
    }

    /** Se evalúa antes que MySQL (prioridad 0), que también acepta a TiDB porque se llama "MySQL". */
    @Override
    public int getPriority() {
        return 1;
    }

    @Override
    public boolean handlesDatabaseProductNameAndVersion(String databaseProductName, String databaseProductVersion,
                                                        Connection connection) {
        return databaseProductName.contains("MySQL")
                && (databaseProductVersion.contains("TiDB") || getSelectVersionOutput(connection).contains("TiDB"));
    }

    @Override
    public Database createDatabase(Configuration configuration, JdbcConnectionFactory jdbcConnectionFactory,
                                   StatementInterceptor statementInterceptor) {
        return new TiDBDatabase(configuration, jdbcConnectionFactory, statementInterceptor);
    }
}
