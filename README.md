# NODO — Inventario web con Oracle y MongoDB

**Asignatura:** BDY1103 Taller de Base de Datos

**Integrantes:**

- Benjamin Jaña
- Matias Bustos

Aplicación web de inventario que combina dos motores de base de datos:

- **Oracle (PL/SQL):** fuente de verdad para ventas y stock. Los pedidos se procesan con el package `pkg_gestion_nodo` (procedimientos, funciones y triggers).
- **MongoDB:** copia de lectura del catálogo y de los pedidos, y almacenamiento de las notas de reposición. Las colecciones son `productos`, `clientes`, `pedidos`, `auditoriaStock` y `notasReposicion` en la base `nodo_inventario`.

El backend está hecho en Java (servidor HTTP simple) y la interfaz web se sirve desde `src/main/resources/static`.

## Funcionalidades

- **Resumen:** indicadores de referencias, productos bajo el mínimo, unidades y valor del inventario, y cobertura por categoría.
- **Inventario:** búsqueda por producto, categoría o proveedor, y filtros por categoría y estado.
- **Reposición:** productos cuyo stock actual es menor que el mínimo.
- **Pedidos:** registro de ventas procesadas en Oracle.
- **Notas de reposición:** crear, listar, cambiar prioridad o estado y eliminar notas.

Las notas están ocultas al abrir la página. Se muestran con el botón **Mostrar notas** o desde **Notas** en el menú lateral.

## Estructura del proyecto

| Carpeta o archivo | Contenido |
|---|---|
| `sql/` | Scripts de Oracle (usuario, tablas, datos y PL/SQL) |
| `mongo/` | Preparación de datos y demostración CRUD |
| `src/main/java/cl/inventario/` | Servidor, conexiones, API y sincronización |
| `src/main/resources/static/` | Interfaz web (`index.html`, `app.js`, `styles.css`) |
| `pom.xml` | Dependencias y configuración de Maven |

## Notas de reposición (CRUD en MongoDB)

Se guardan solo en MongoDB, en la colección `notasReposicion`. No modifican Oracle ni el stock. La colección se crea al agregar la primera nota.

Cada nota tiene producto y SKU, prioridad (`alta`, `media`, `baja`), estado (`pendiente`, `en_proceso`, `resuelta`), comentario (máximo 500 caracteres) y fechas de creación y actualización.

| Operación | Método y ruta | En la web |
|---|---|---|
| Create | `POST /api/notas` | Botón **Agregar nota** |
| Read | `GET /api/notas` | Tabla de notas |
| Update | `PUT /api/notas/{id}` | Selectores de prioridad y estado |
| Delete | `DELETE /api/notas/{id}` | Botón **Eliminar** |

El comentario también se puede modificar mediante `PUT`, aunque la web no tiene un campo para editarlo.

## Cómo funciona un pedido

1. La web envía el pedido a `POST /api/orders`.
2. Java llama al procedimiento `pkg_gestion_nodo.sp_procesar_venta` en **Oracle**, que valida cliente y stock, descuenta unidades y registra la venta.
3. Java copia esa venta a **MongoDB** (pedido, stock del producto y auditoría).
4. La interfaz recarga el catálogo.

> **Importante:** ambos motores deben estar activos. Si Oracle confirma la venta pero falla la copia a MongoDB, la aplicación avisa. En ese caso **no repitas el pedido**: ejecuta la sincronización (ver más abajo).

## Requisitos

- **JDK 17** y **Maven**.
- **Oracle Database XE**, activo, con el servicio `XEPDB1` en el puerto `1521`.
- **MongoDB Community Server**, activo, en `127.0.0.1:27017`. MongoDB Compass sirve para revisar los datos, pero la aplicación necesita el servidor iniciado.
- **Conexión a internet la primera vez**, para que Maven descargue los drivers de Oracle y MongoDB. Después puede funcionar sin conexión (`mvn -o`).

## Preparación inicial (una sola vez)

### 1. Oracle

1. Con Oracle XE activo, ejecuta `sql/00_crear_usuario.sql` como `SYSTEM`. Crea el usuario `NODO_DB` (clave `nodo123`) en `XEPDB1`.
2. Conéctate como `NODO_DB` al servicio `XEPDB1` y ejecuta los scripts `sql/01` a `sql/07` **en orden** (F5 en SQL Developer):

| Script | Contenido |
|---|---|
| `01_creacion_tablas.sql` | Tablas |
| `02_poblamiento_datos.sql` | Datos iniciales |
| `03_bloques_plsql.sql` | Bloques PL/SQL |
| `04_procedimientos_funciones.sql` | Procedimientos y funciones |
| `05_package_nodo.sql` | Package `pkg_gestion_nodo` |
| `06_triggers.sql` | Triggers |
| `07_pruebas_y_demo.sql` | Pruebas y demostración |

### 2. MongoDB

1. Abre MongoDB Compass y conecta con `mongodb://127.0.0.1:27017`.
2. Abre MongoDB Shell y ejecuta, en este orden:
   - `mongo/01_preparar_datos.mongodb.js`
   - `mongo/03_asociar_ids_tienda.mongodb.js`

   El script 01 carga los valores iniciales de los productos con los mismos `_id`. No lo ejecutes de nuevo si necesitas conservar cambios de stock o de mínimo.
3. El script `mongo/02_demostracion_crud.mongodb.js` es solo una demostración de operaciones CRUD. No es necesario para iniciar la aplicación.

## Iniciar la aplicación

Con Oracle y MongoDB activos, desde la carpeta del proyecto:

```powershell
mvn compile exec:java
```

Cuando aparezca `MongoDB conectado: nodo_inventario`, abre [http://localhost:8080](http://localhost:8080).

Entra siempre por esa dirección. Abrir `index.html` directamente usa un modo de demostración local del navegador, que no se conecta a las bases de datos.

### Primera ejecución: sincronizar

Con la aplicación corriendo, en otra terminal PowerShell:

```powershell
Invoke-RestMethod -Method Post http://localhost:8080/api/oracle/sincronizar
```

Vuelve a sincronizar:

- después de reponer stock directamente en Oracle,
- después de ejecutar el CRUD de demostración (`mongo/02`),
- si falla la copia de un pedido a MongoDB.

La sincronización se puede repetir sin duplicar datos.

## Configuración opcional

Por defecto la aplicación usa estos valores. Para cambiarlos sin editar el código, define las variables antes de ejecutar:

| Variable | Valor por defecto |
|---|---|
| `MONGODB_URI` | `mongodb://127.0.0.1:27017` |
| `MONGODB_DATABASE` | `nodo_inventario` |
| `ORACLE_URL` | `jdbc:oracle:thin:@//localhost:1521/XEPDB1` |
| `ORACLE_USER` | `NODO_DB` |
| `ORACLE_PASSWORD` | `nodo123` |
| `PORT` | `8080` |

Ejemplo en PowerShell:

```powershell
$env:ORACLE_PASSWORD="otra_clave"
mvn compile exec:java
```

## Endpoints

| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/api/status` | Estado de la conexión y base de datos |
| `GET` | `/api/products` | Catálogo de productos (desde MongoDB) |
| `POST` | `/api/orders` | Registra un pedido: `{"customerId":1,"productId":1,"quantity":1}` |
| `POST` | `/api/oracle/pedidos` | Igual que `/api/orders` |
| `GET` | `/api/oracle/resumen` | Valorización neta del inventario (Oracle) |
| `POST` | `/api/oracle/sincronizar` | Copia a MongoDB lo confirmado en Oracle |
| `GET`, `POST` | `/api/notas` | Lista y crea notas de reposición |
| `PUT`, `DELETE` | `/api/notas/{id}` | Modifica o elimina una nota |

## Solución de problemas

| Síntoma | Causa probable | Qué hacer |
|---|---|---|
| "No se pudo completar la operación en Oracle" | Oracle apagado, scripts SQL sin ejecutar, o usuario/clave distintos | Revisa que Oracle XE esté activo, que los scripts `00` a `07` estén ejecutados y las variables `ORACLE_*`. La causa exacta aparece en la consola de Maven |
| "Error de conexión" al cargar el catálogo | MongoDB apagado | Inicia MongoDB Community Server |
| "No se encontró el cliente/producto en MongoDB" | Falta el script `03_asociar_ids_tienda` | Ejecútalo en Compass |
| La venta "quedó en Oracle pero no en MongoDB" | Falló la copia a MongoDB | No repitas el pedido; ejecuta la sincronización |
| La página queda en "Conectando" y "Cargando inventario…" | `app.js` no se está cargando o tiene otro nombre (por ejemplo `app(1).js`) | Verifica el nombre en `src/main/resources/static`, recompila y recarga con Ctrl+F5 |
| Aviso `SLF4J not found on the classpath` | El proyecto no incluye una librería de registro | No es un error; se puede ignorar |
| El puerto 8080 está ocupado | Hay un servidor anterior corriendo | Cierra Java: `Get-Process java \| Stop-Process -Force` |

## Notas técnicas

- Se carga el driver con `Class.forName("oracle.jdbc.OracleDriver")` en `ConexionOracle`, porque `mvn exec:java` ejecuta la aplicación con un classloader propio y `DriverManager` no registra el driver automáticamente.
- Cada petición abre su propia conexión a Oracle. Si Oracle está apagado, el catálogo (que se lee desde MongoDB) sigue cargando, pero no se pueden registrar pedidos.