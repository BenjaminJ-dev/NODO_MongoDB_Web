package cl.inventario;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.set;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Sorts;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.bson.Document;
import org.bson.conversions.Bson;

/**
 * CRUD de notas de reposición. Vive solo en MongoDB (colección notasReposicion):
 * no toca Oracle ni la sincronización, así que no afecta a los pedidos.
 *
 *   GET    /api/notas        lista las notas
 *   POST   /api/notas        crea una nota
 *   PUT    /api/notas/{id}   modifica prioridad, estado o comentario
 *   DELETE /api/notas/{id}   elimina una nota
 */
final class NotasApi {
  private NotasApi() {}

  private static final String BASE = "/api/notas";
  private static final String COLECCION = "notasReposicion";
  private static final Set<String> PRIORIDADES = Set.of("alta", "media", "baja");
  private static final Set<String> ESTADOS = Set.of("pendiente", "en_proceso", "resuelta");
  private static final int MAX_COMENTARIO = 500;

  private static MongoCollection<Document> notas() {
    return ConexionMongo.database().getCollection(COLECCION);
  }

  /** Punto de entrada: decide la operación según el método HTTP. */
  static void atender(HttpExchange x) throws Exception {
    String path = x.getRequestURI().getPath();
    if (!path.startsWith(BASE)) { error(x, 404, "No encontrado"); return; }
    String resto = path.substring(BASE.length());
    // El servidor HTTP enruta por prefijo: descarta rutas como /api/notasXYZ.
    if (!resto.isEmpty() && !resto.startsWith("/")) { error(x, 404, "No encontrado"); return; }
    String id = resto.replaceAll("^/+|/+$", "");

    switch (x.getRequestMethod()) {
      case "GET" -> {
        if (!id.isEmpty()) { error(x, 404, "No encontrado"); return; }
        listar(x);
      }
      case "POST" -> {
        if (!id.isEmpty()) { error(x, 404, "No encontrado"); return; }
        crear(x);
      }
      case "PUT" -> actualizar(x, id);
      case "DELETE" -> eliminar(x, id);
      default -> error(x, 405, "Método no permitido");
    }
  }

  // READ
  private static void listar(HttpExchange x) {
    StringJoiner arr = new StringJoiner(",", "[", "]");
    for (Document d : notas().find().sort(Sorts.descending("creadoEn")).limit(200)) arr.add(aJson(d));
    App.send(x, 200, arr.toString());
  }

  // CREATE
  private static void crear(HttpExchange x) throws IOException {
    Document body = leerCuerpo(x);
    Document producto = buscarProducto(body);
    String sku = txt(producto.get("sku"));

    String p = texto(body, "prioridad");
    String prioridad = vacio(p) ? "media" : elegir(p, PRIORIDADES, "prioridad");
    String comentario = validarComentario(texto(body, "comentario"));

    Date ahora = new Date();
    Document nota = new Document("_id", "nota-" + UUID.randomUUID())
      .append("sku", sku)
      .append("producto", txt(producto.get("nombre")))
      .append("prioridad", prioridad)
      .append("estado", "pendiente")
      .append("comentario", comentario)
      .append("creadoEn", ahora)
      .append("actualizadoEn", ahora);
    notas().insertOne(nota);
    App.send(x, 201, aJson(nota));
  }

  /** Acepta "sku" (texto) o "productoId" (el id numérico de la tienda, guardado como legacyId). */
  private static Document buscarProducto(Document body) {
    MongoCollection<Document> productos = ConexionMongo.database().getCollection("productos");
    String sku = texto(body, "sku"), idTienda = texto(body, "productoId");
    Document producto;
    if (!vacio(sku)) {
      producto = productos.find(eq("sku", sku)).first();
    } else if (!vacio(idTienda)) {
      try {
        producto = productos.find(eq("legacyId", Integer.parseInt(idTienda))).first();
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException("El identificador de producto no es válido.");
      }
    } else {
      throw new IllegalArgumentException("Selecciona un producto.");
    }
    if (producto == null) throw new IllegalArgumentException("El producto indicado no existe.");
    return producto;
  }

  // UPDATE
  private static void actualizar(HttpExchange x, String id) throws IOException {
    validarId(id);
    Document body = leerCuerpo(x);
    List<Bson> cambios = new ArrayList<>();

    String prioridad = texto(body, "prioridad"), estado = texto(body, "estado");
    if (!vacio(prioridad)) cambios.add(set("prioridad", elegir(prioridad, PRIORIDADES, "prioridad")));
    if (!vacio(estado)) cambios.add(set("estado", elegir(estado, ESTADOS, "estado")));
    if (body.containsKey("comentario")) cambios.add(set("comentario", validarComentario(texto(body, "comentario"))));
    if (cambios.isEmpty()) throw new IllegalArgumentException("No hay cambios que guardar.");
    cambios.add(set("actualizadoEn", new Date()));

    Document actualizada = notas().findOneAndUpdate(eq("_id", id), combine(cambios),
      new FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER));
    if (actualizada == null) { error(x, 404, "La nota no existe."); return; }
    App.send(x, 200, aJson(actualizada));
  }

  // DELETE
  private static void eliminar(HttpExchange x, String id) {
    validarId(id);
    var resultado = notas().deleteOne(eq("_id", id));
    if (resultado.getDeletedCount() == 0) { error(x, 404, "La nota no existe."); return; }
    App.send(x, 200, "{\"message\":\"Nota eliminada\"}");
  }

  // ---- utilidades ----

  private static Document leerCuerpo(HttpExchange x) throws IOException {
    String cuerpo = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    if (cuerpo.isBlank()) throw new IllegalArgumentException("Falta el cuerpo de la petición.");
    try {
      return Document.parse(cuerpo);
    } catch (RuntimeException e) {
      throw new IllegalArgumentException("El JSON enviado no es válido.");
    }
  }

  private static String texto(Document d, String clave) {
    Object v = d.get(clave);
    return v == null ? null : v.toString().trim();
  }

  private static boolean vacio(String s) { return s == null || s.isEmpty(); }

  private static String txt(Object o) { return o == null ? "" : o.toString(); }

  private static String fecha(Object o) { return o instanceof Date f ? f.toInstant().toString() : ""; }

  private static String elegir(String valor, Set<String> permitidos, String campo) {
    String v = valor.toLowerCase(Locale.ROOT);
    if (!permitidos.contains(v)) throw new IllegalArgumentException("Valor no válido para " + campo + ".");
    return v;
  }

  private static String validarComentario(String c) {
    if (c == null) return "";
    if (c.length() > MAX_COMENTARIO) {
      throw new IllegalArgumentException("El comentario no puede superar los " + MAX_COMENTARIO + " caracteres.");
    }
    return c;
  }

  private static void validarId(String id) {
    if (!id.matches("nota-[0-9a-fA-F-]{36}")) throw new IllegalArgumentException("Identificador de nota no válido.");
  }

  private static String aJson(Document d) {
    return "{\"id\":" + App.json(txt(d.get("_id")))
      + ",\"sku\":" + App.json(txt(d.get("sku")))
      + ",\"producto\":" + App.json(txt(d.get("producto")))
      + ",\"prioridad\":" + App.json(txt(d.get("prioridad")))
      + ",\"estado\":" + App.json(txt(d.get("estado")))
      + ",\"comentario\":" + App.json(txt(d.get("comentario")))
      + ",\"creadoEn\":" + App.json(fecha(d.get("creadoEn")))
      + ",\"actualizadoEn\":" + App.json(fecha(d.get("actualizadoEn"))) + "}";
  }

  private static void error(HttpExchange x, int status, String mensaje) {
    App.send(x, status, "{\"error\":" + App.json(mensaje) + "}");
  }
}
