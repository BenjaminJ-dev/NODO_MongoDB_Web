package cl.inventario;

import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import java.util.*;
import org.bson.Document;

/** Adapta los documentos MongoDB al formato que consume la tienda web. */
final class MongoInventory implements App.Inventory {
  private static final Map<Integer,String> PRODUCT_IDS=Map.ofEntries(
    Map.entry(1,"prod-ryzen7800"),Map.entry(2,"prod-i514600"),Map.entry(3,"prod-rtx4070"),Map.entry(4,"prod-rtx4060"),
    Map.entry(5,"prod-rx7800"),Map.entry(6,"prod-kingston32"),Map.entry(7,"prod-corsair16"),Map.entry(8,"prod-samsung990"),
    Map.entry(9,"prod-wdsn850"),Map.entry(10,"prod-seagate2tb"));

  private MongoCollection<Document> collection(String name){return ConexionMongo.database().getCollection(name);}
  private static int integer(Object value){return value instanceof Number n?n.intValue():0;}
  private static long longValue(Object value){return value instanceof Number n?n.longValue():0L;}
  private static String text(Object value){return value==null?"":value.toString();}

  @Override public List<App.Product> products(){
    List<App.Product> result=new ArrayList<>();
    for(Document d:collection("productos").find().sort(new Document("sku",1))){
      String id=text(d.get("_id"));
      int legacy=integer(d.get("legacyId"));
      if(legacy==0) legacy=PRODUCT_IDS.entrySet().stream().filter(e->e.getValue().equals(id)).map(Map.Entry::getKey).findFirst().orElse(0);
      Document category=d.get("categoria",Document.class),supplier=d.get("proveedor",Document.class);
      String categoryName=category==null?"Sin categoría":text(category.get("nombre"));
      String supplierName=supplier==null?"Sin proveedor":text(supplier.get("nombre"));
      result.add(new App.Product(legacy,text(d.get("nombre")),categoryName,supplierName,integer(d.get("stockActual")),integer(d.get("stockMinimo")),longValue(d.get("precio"))));
    }
    result.removeIf(p->p.id()==0);
    return result;
  }
}
