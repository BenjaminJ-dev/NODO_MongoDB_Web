package cl.inventario;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.set;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.ReplaceOptions;
import java.sql.*;
import java.util.List;
import org.bson.Document;

/** Copia a MongoDB lo que Oracle ya confirmó. Se puede repetir sin duplicar datos. */
final class Sincronizacion {
  private Sincronizacion() {}

  private static final String PEDIDOS = """
    SELECT pedi.id_pedido, pedi.fecha_pedido, pedi.estado, pedi.total_neto, pedi.iva, pedi.total_pedido,
           clien.email, clien.nombre AS cliente, prod.sku, prod.nombre AS producto,
           deta.cantidad, deta.precio_unitario, deta.subtotal
    FROM pedido pedi
    JOIN cliente clien ON clien.id_cliente = pedi.id_cliente
    JOIN detalle_pedido deta ON deta.id_pedido = pedi.id_pedido
    JOIN producto prod ON prod.id_producto = deta.id_producto
    """;

  /** idPedido null = todos los pedidos. */
  static synchronized void sincronizar(Connection c, Long idPedido) throws SQLException {
    MongoDatabase db = ConexionMongo.database();
    ReplaceOptions upsert = new ReplaceOptions().upsert(true);
    try (PreparedStatement ps = c.prepareStatement(PEDIDOS + (idPedido == null ? "" : " WHERE pedi.id_pedido = ?"))) {
      if (idPedido != null) ps.setLong(1, idPedido);
      try (ResultSet r = ps.executeQuery()) {
        while (r.next()) {
          String sku = r.getString("sku"), key = "ped-ora-" + r.getLong("id_pedido");
          Document cliente = db.getCollection("clientes").find(eq("email", r.getString("email"))).first();
          Document producto = db.getCollection("productos").find(eq("sku", sku)).first();
          if (cliente == null || producto == null) throw new IllegalStateException("Faltan datos base en MongoDB");
          Document item = new Document("productoId", producto.get("_id")).append("sku", sku)
            .append("nombre", r.getString("producto")).append("cantidad", r.getInt("cantidad"))
            .append("precioUnitario", r.getLong("precio_unitario")).append("subtotal", r.getLong("subtotal"));
          Timestamp fecha = r.getTimestamp("fecha_pedido");
          db.getCollection("pedidos").replaceOne(eq("_id", key), new Document("_id", key)
            .append("numero", r.getLong("id_pedido")).append("fechaPedido", fecha)
            .append("estado", r.getString("estado"))
            .append("cliente", new Document("id", cliente.get("_id")).append("nombre", r.getString("cliente"))
              .append("email", r.getString("email")))
            .append("items", List.of(item)).append("totalNeto", r.getLong("total_neto"))
            .append("iva", r.getLong("iva")).append("total", r.getLong("total_pedido")), upsert);
          db.getCollection("auditoriaStock").replaceOne(eq("_id", "aud-ora-" + key),
            new Document("_id", "aud-ora-" + key).append("productoId", producto.get("_id")).append("sku", sku)
              .append("tipo", "salida_por_pedido").append("cantidad", r.getInt("cantidad"))
              .append("pedidoId", key).append("fechaEvento", fecha), upsert);
        }
      }
    }
    try (Statement st = c.createStatement();
         ResultSet r = st.executeQuery("SELECT sku, stock_actual, stock_minimo FROM producto")) {
      while (r.next()) {
        db.getCollection("productos").updateOne(eq("sku", r.getString(1)), set("stockActual", r.getInt(2)));
        db.getCollection("productos").updateOne(eq("sku", r.getString(1)), set("stockMinimo", r.getInt(3)));
      }
    }
  }
}
