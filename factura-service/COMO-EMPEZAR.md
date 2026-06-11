# ¿Cómo empezar? (Spring Boot + GraphQL)

## 1. Preparar PostgreSQL

### 1.1 Crear la base de datos

- **Con psql**
  ```bash
  createdb facturas_agua
  ```
- **Con pgAdmin**
  1. Clic derecho en *Databases* → *Create* → *Database…*
  2. Nombre: `facturas_agua`
  3. Owner: tu usuario (por defecto `postgres`)
  4. Guardar cambios

### 1.2 Verificar en pgAdmin

1. Conéctate a tu servidor PostgreSQL
2. Expande `facturas_agua → Schemas → public → Tables`
3. Al inicio estará vacío; se llenará al ejecutar el microservicio (Flyway crea `estado` y `factura`)

## 2. Configurar el proyecto

### 2.1 Requisitos

- Java 21
- Maven 3.9 o superior

Verifica en terminal:
```bash
java -version
mvn -version
```

### 2.2 Variables de entorno (opcional)

Spring Boot usa estos valores por defecto:

```
DB_HOST=localhost
DB_PORT=5432
DB_DATABASE=facturas_agua
DB_USER=postgres
DB_PASSWORD=postgres
```

Si necesitas cambiarlos, puedes exportarlos en la terminal antes de ejecutar `mvn spring-boot:run`.

## 3. Ejecutar el microservicio

```bash
mvn spring-boot:run
```

- Flyway aplica la migración `V1__create_tables.sql`
- La app queda escuchando en `http://localhost:8080/graphql`
- GraphiQL disponible en `http://localhost:8080/graphiql`

## 4. Probar la API GraphQL

### 4.1 Crear factura

```
mutation {
  createFactura(
    clienteId: 1,
    fechaLectura: "2025-01-15",
    descripcion: "Factura demo",
    monto: 150.75,
    estadoNombre: "Pendiente"
  ) {
    facturaId
    descripcion
    monto
    estado { nombre }
  }
}
```

### 4.2 Listar facturas

```
query {
  getAllFacturas {
    facturaId
    descripcion
    fechaLectura
    monto
    estado { nombre }
  }
}
```

### 4.3 Verificar datos en pgAdmin

1. Actualiza `facturas_agua → Tables`
2. Abre `tbl_factura` → *View/Edit Data*
3. Visualiza las filas insertadas

## 5. Problemas comunes

- **Aplicación no inicia**  
  Revisa que Java 21 y Maven estén instalados y en el PATH.

- **Falla conexión a PostgreSQL**  
  - Confirma credenciales (`psql -h localhost -U postgres -d facturas_agua`)
  - Revisa que el servicio esté en ejecución

- **Migración ya aplicada y deseas reiniciar**  
  Borra la base `facturas_agua` y créala de nuevo, o limpia la tabla `flyway_schema_history`.

- **Cambiar puerto**  
  Ejecuta con `mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=9090`.

## 6. Resumen rápido

1. Instala Java 21, Maven y PostgreSQL  
2. Crea la base `facturas_agua`  
3. `mvn spring-boot:run`  
4. Abre `http://localhost:8080/graphiql`  
5. Ejecuta las queries/mutations de ejemplo  
6. Verifica en pgAdmin que se están guardando los datos  

Con estos pasos el microservicio queda listo para conectarse con el resto de servicios en Spring Boot + GraphQL.***

