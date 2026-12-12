package cl.inventario;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Una conexión por petición: si Oracle está apagado, MongoDB sigue funcionando. */
final class ConexionOracle {
  private ConexionOracle() {}

  static Connection abrir() throws SQLException {
    try {
      Class.forName("oracle.jdbc.OracleDriver");
    } catch (ClassNotFoundException e) {
      throw new SQLException("No se encontró el driver de Oracle (ojdbc11).", e);
    }
    DriverManager.setLoginTimeout(5);
    return DriverManager.getConnection(
      System.getenv().getOrDefault("ORACLE_URL", "jdbc:oracle:thin:@//localhost:1521/XEPDB1"),
      System.getenv().getOrDefault("ORACLE_USER", "NODO_DB"),
      System.getenv().getOrDefault("ORACLE_PASSWORD", "nodo123"));
  }
}