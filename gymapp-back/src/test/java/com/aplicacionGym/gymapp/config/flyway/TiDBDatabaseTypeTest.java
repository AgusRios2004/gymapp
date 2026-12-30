package com.aplicacionGym.gymapp.config.flyway;

import org.flywaydb.core.internal.database.DatabaseTypeRegister;
import org.flywaydb.database.mysql.MySQLDatabaseType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * ADR-0013: la demo corre sobre TiDB y Flyway tiene que reconocerlo como TiDB, no como MySQL, para no hacer el
 * baseline con CREATE TABLE ... AS SELECT. La prueba contra un TiDB real está en {@code FlywayMotorRealTest} (CI).
 */
class TiDBDatabaseTypeTest {

    @Test
    @DisplayName("Flyway elige el tipo TiDB para una conexión que se presenta como MySQL 8.0.11-TiDB")
    void flywayEligeTiDBCuandoLaVersionLoDice() throws SQLException {
        Connection tidb = conexion("8.0.11-TiDB-v8.5.1", "8.0.11-TiDB-v8.5.1");

        assertThat(DatabaseTypeRegister.getDatabaseTypeForConnection(tidb, null)).isInstanceOf(TiDBDatabaseType.class);
    }

    @Test
    @DisplayName("También lo reconoce si solo SELECT version() dice TiDB (proxies que reescriben la versión)")
    void flywayEligeTiDBSiSoloSelectVersionLoDice() throws SQLException {
        Connection tidb = conexion("8.0.11", "8.0.11-TiDB-v7.5.2-serverless");

        assertThat(DatabaseTypeRegister.getDatabaseTypeForConnection(tidb, null)).isInstanceOf(TiDBDatabaseType.class);
    }

    @Test
    @DisplayName("Una MySQL 8 común sigue siendo MySQL")
    void unaMySQLComunSigueSiendoMySQL() throws SQLException {
        Connection mysql = conexion("8.0.40", "8.0.40");

        assertThat(DatabaseTypeRegister.getDatabaseTypeForConnection(mysql, null))
                .isExactlyInstanceOf(MySQLDatabaseType.class);
    }

    private static Connection conexion(String versionDelDriver, String selectVersion) throws SQLException {
        DatabaseMetaData metadatos = mock(DatabaseMetaData.class);
        when(metadatos.getDatabaseProductName()).thenReturn("MySQL");
        when(metadatos.getDatabaseProductVersion()).thenReturn(versionDelDriver);
        ResultSet resultado = mock(ResultSet.class);
        when(resultado.next()).thenReturn(true);
        when(resultado.getString(1)).thenReturn(selectVersion);
        PreparedStatement consulta = mock(PreparedStatement.class);
        when(consulta.executeQuery()).thenReturn(resultado);
        Connection conexion = mock(Connection.class);
        when(conexion.getMetaData()).thenReturn(metadatos);
        when(conexion.prepareStatement(anyString())).thenReturn(consulta);
        return conexion;
    }
}
