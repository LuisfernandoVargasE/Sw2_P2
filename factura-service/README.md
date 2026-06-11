# Microservicio de Facturas (Spring Boot + GraphQL + PostgreSQL)

Este proyecto expone el microservicio de facturas con Spring Boot, GraphQL y PostgreSQL. Mantiene la misma lógica de negocio solicitada originalmente (facturas y estados), pero listo para integrarse con los otros microservicios implementados en Spring + GraphQL.

## Requisitos

- Java 21 (coincide con la versión que ya usas en este PC)
- Maven 3.9+
- PostgreSQL 13+ (puedes administrarlo con pgAdmin)

## Instalación rápida

1. **Clonar o copiar el proyecto**
   ```
   git clone <repositorio> facturas-service
   cd facturas-service
   ```

2. **Configurar base de datos**
   - Crea la base `facturas_agua` en PostgreSQL:
     ```bash
     createdb facturas_agua
     ```
     o desde pgAdmin → *Create → Database…*
   - Guía detallada de PostgreSQL: `GUIA-POSTGRESQL.md`

3. **Configurar variables de entorno (opcional)**
   - Spring Boot usa estas claves, con valores por defecto si no las asignas:
     ```
     DB_HOST=localhost
     DB_PORT=5432
     DB_DATABASE=facturas_agua
     DB_USER=postgres
     DB_PASSWORD=postgres
     ```
   - Puedes declararlas en tu terminal antes de iniciar el proyecto o editar `src/main/resources/application.properties`.

4. **Ejecutar migraciones y arrancar**
   ```bash
   mvn spring-boot:run
   ```
   Flyway ejecutará las migraciones y el servicio quedará disponible en `http://localhost:8080/graphql`.

5. **Abrir GraphiQL**
   - Navega a `http://localhost:8080/graphiql` para probar queries y mutations.

## Esquema GraphQL

```
type Estado {
  estadoId: ID!
  nombre: String!
}

type Factura {
  facturaId: ID!
  clienteId: Int!
  fechaLectura: String!
  descripcion: String!
  monto: Float!
  estado: Estado!
}

type Query {
  getAllFacturas: [Factura!]!
  getFacturasByClienteId(clienteId: Int!): [Factura!]!
  getFacturaById(facturaId: ID!): Factura
  getAllEstados: [Estado!]!
}

type Mutation {
  createFactura(
    clienteId: Int!
    fechaLectura: String!
    descripcion: String!
    monto: Float!
    estadoId: ID
    estadoNombre: String
  ): Factura!

  updateFactura(
    facturaId: ID!
    clienteId: Int
    fechaLectura: String
    descripcion: String
    monto: Float
    estadoId: ID
    estadoNombre: String
  ): Factura!

  deleteFactura(facturaId: ID!): Boolean!
}
```

### Ejemplos de uso en GraphiQL

**Crear una factura**
```
mutation {
  createFactura(
    clienteId: 100,
    fechaLectura: "2025-01-15",
    descripcion: "Factura demo enero",
    monto: 120.50,
    estadoNombre: "Pendiente"
  ) {
    facturaId
    descripcion
    monto
    estado { nombre }
  }
}
```

**Listar facturas**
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

**Actualizar una factura**
```
mutation {
  updateFactura(
    facturaId: 1,
    descripcion: "Factura ajustada",
    monto: 130.0,
    estadoNombre: "Pagada"
  ) {
    facturaId
    descripcion
    monto
    estado { nombre }
  }
}
```

**Eliminar una factura**
```
mutation {
  deleteFactura(facturaId: 1)
}
```

## Estructura del proyecto

```
src/
└── main/
    ├── java/com/facturas/
    │   ├── FacturasApplication.java      # Clase principal
    │   ├── entity/                       # Entidades JPA (Factura, Estado)
    │   ├── repository/                   # Repositorios Spring Data JPA
    │   ├── service/                      # Lógica de negocio (estilo pago-service)
    │   └── graphql/                      # Controlador GraphQL
    └── resources/
        ├── application.properties        # Configuración (DB, GraphQL, logging)
        ├── graphql/schema.graphqls       # Definición del esquema GraphQL
        └── db/migration/V1__create_tables.sql  # Migraciones Flyway
```

## Estructura de base de datos

- **Tabla `tbl_estado`**
  - `id_estado` (PK, serial)
  - `nombre` (varchar 50, único)

- **Tabla `tbl_factura`**
  - `id_factura` (PK, serial)
  - `id_cliente` (int, requerido)
  - `fecha_lectura` (date, requerido)
  - `descripcion` (varchar 500, requerido)
  - `monto` (numeric, requerido)
  - `id_estado` (FK hacia `tbl_estado`)

Se reutiliza la misma base PostgreSQL que otros microservicios del proyecto.

## Configuración de PostgreSQL

1. Instala PostgreSQL desde https://www.postgresql.org/download/
2. Durante la instalación define usuario/contraseña (ej. `postgres/postgres`)
3. Crea la base `facturas_agua`
4. Verifica desde pgAdmin que exista:
   - `facturas_agua → Schemas → public → Tables`
   - Después de iniciar el microservicio deberías ver `tbl_estado` y `tbl_factura`

## Variables de entorno disponibles

| Clave            | Descripción                            | Valor por defecto        |
|------------------|----------------------------------------|--------------------------|
| `DB_HOST`        | Host de PostgreSQL                     | `localhost`              |
| `DB_PORT`        | Puerto de PostgreSQL                   | `5432`                   |
| `DB_DATABASE`    | Base de datos                          | `facturas_agua`          |
| `DB_USER`        | Usuario                                | `postgres`               |
| `DB_PASSWORD`    | Contraseña                             | `postgres`               |

Ejemplo en PowerShell:
```
$Env:DB_PASSWORD="mi_clave"
mvn spring-boot:run
```

## Comandos útiles

- `mvn spring-boot:run` → compila y arranca el microservicio (ejecuta migraciones)
- `mvn clean package` → genera el `jar` (`target/microservicio-facturas-1.0.0.jar`)
- `java -jar target/microservicio-facturas-1.0.0.jar` → ejecutar el jar generado

## Integración con otros microservicios

- Consuman este microservicio mediante peticiones HTTP a `http://HOST:8080/graphql`
- GraphQL permite combinar consultas en una sola petición; compartan los ejemplos de arriba como referencia
- El equipo de pagos/usuarios puede usar el mismo PostgreSQL y relacionarse por `id_cliente` o el identificador que decidan

## Solución de problemas

- **No arranca la aplicación**: revisa que tengas Java 21 y Maven instalados (`java -version`, `mvn -version`)
- **Error de conexión a PostgreSQL**: confirma host/puerto/usuario/clave (`psql -h localhost -U postgres -d facturas_agua`)
- **Migraciones fallidas**: elimina la tabla `flyway_schema_history` si hiciste pruebas y vuelve a ejecutar
- **GraphiQL no abre**: confirma que la app esté corriendo (`http://localhost:8080/actuator/health`)

## Resumen para tu compañero

1. Instala Java 21 + Maven + PostgreSQL
2. Clona el proyecto y crea la base `facturas_agua`
3. Ejecuta `mvn spring-boot:run`
4. Abre `http://localhost:8080/graphiql`
5. Usa las queries/mutations de ejemplo para probar

Con esto el microservicio queda listo para que el resto del equipo (Spring Boot + GraphQL) lo consuma sin depender de Node.js ni librerías adicionales.***
