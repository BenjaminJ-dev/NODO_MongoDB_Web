package cl.inventario;

import com.sun.net.httpserver.HttpExchange;
import java.nio.charset.StandardCharsets;
import java.sql.*;

/** Endpoints que reutilizan los objetos PL/SQL. */
final class OracleApi {
  private OracleApi() {}

  static void resumen(HttpExchange x) {
    if (!x.getRequestMethod().equals("GET")) { error(x, 405, "Método no permitido"); return; }
    try (Connection c = ConexionOracle.abrir();
         CallableStatement cs = c.prepareCall("{? = call fn_valorizacion_inventario}")) {
      cs.registerOutParameter(1, Types.NUMERIC);
      cs.execute();
      App.send(x, 200, "{\"valorizacionNeta\":" + cs.getLong(1) + "}");
    } catch (SQLException e) { fallo(x, e); }
  }

  static void pedido(HttpExchange x) throws Exception {
    if (!x.getRequestMethod().equals("POST")) { error(x, 405, "Método no permitido"); return; }
    String body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    int cliente = App.number(body, "customerId"), producto = App.number(body, "productId"),
        cantidad = App.number(body, "quantity");
    try (Connection c = ConexionOracle.abrir();
         CallableStatement cs = c.prepareCall("{call pkg_gestion_nodo.sp_procesar_venta(?,?,?,?,?)}")) {
      cs.setInt(1, cliente);
      cs.setInt(2, producto);
      cs.setInt(3, cantidad);
      cs.registerOutParameter(4, Types.NUMERIC);
      cs.registerOutParameter(5, Types.NUMERIC);
      cs.execute();
      long id = cs.getLong(4), total = cs.getLong(5);
      try {
        Sincronizacion.sincronizar(c, id);
      } catch (Exception e) {
        e.printStackTrace();
        error(x, 502, "La venta " + id + " quedó en Oracle pero no en MongoDB. No la repitas: sincroniza.");
        return;
      }
      App.send(x, 201, "{\"orderId\":" + id + ",\"total\":" + total + "}");
    } catch (SQLException e) { fallo(x, e); }
  }

  static void sincronizar(HttpExchange x) throws Exception {
    if (!x.getRequestMethod().equals("POST")) { error(x, 405, "Método no permitido"); return; }
    try (Connection c = ConexionOracle.abrir()) {
      Sincronizacion.sincronizar(c, null);
      App.send(x, 200, "{\"message\":\"MongoDB sincronizado con Oracle\"}");
    } catch (SQLException e) { fallo(x, e); }
  }

  private static void fallo(HttpExchange x, SQLException e) {
    int codigo = e.getErrorCode();
    boolean negocio = codigo >= 20001 && codigo <= 20003;
    String mensaje = negocio
      ? e.getMessage().split("\n")[0].replaceFirst("^ORA-\\d+: ", "")
      : "No se pudo completar la operación en Oracle";
    if (!negocio) e.printStackTrace();
    error(x, negocio ? 400 : 503, mensaje);
  }

  private static void error(HttpExchange x, int status, String mensaje) {
    App.send(x, status, "{\"error\":" + App.json(mensaje) + "}");
  }
}
