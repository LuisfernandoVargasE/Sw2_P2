# Guía rápida: PostgreSQL + pgAdmin

Esta guía deja tu entorno PostgreSQL listo para usar el microservicio Spring Boot + GraphQL.

## 1. Instalar PostgreSQL

1. Visita https://www.postgresql.org/download/
2. Descarga el instalador para tu sistema operativo.
3. Durante la instalación:
   - Define la contraseña del usuario `postgres`.
   - Mantén el puerto 5432 (o anótalo si lo cambias).
   - Incluye **pgAdmin 4**.

## 2. Verificar con pgAdmin

1. Abre **pgAdmin 4**.
2. Conéctate al servidor local:
   - Host: `localhost`
   - Puerto: `5432`
   - Usuario: `postgres`
   - Contraseña: la del instalador.

## 3. Crear la base `facturas_agua`

### Opción A – pgAdmin
1. Clic derecho en **Databases** → **Create** → **Database…**
2. Nombre: `facturas_agua`
3. Owner: `postgres` (o tu usuario)
4. Guarda los cambios.

### Opción B – Terminal (`psql`)
```bash
createdb facturas_agua
```

## 4. Probar conexión

```bash
psql -h localhost -U postgres -d facturas_agua -c "SELECT NOW();"
```

Si obtienes un timestamp, la conexión está operativa.

## 5. Variables para el microservicio

Spring Boot usa estas claves (con valores por defecto):

```
DB_HOST=localhost
DB_PORT=5432
DB_DATABASE=facturas_agua
DB_USER=postgres
DB_PASSWORD=postgres
```

Exporta las variables en tu terminal si tus datos son distintos, o edita `application.properties`.

## 6. Problemas frecuentes

- **`psql` no se reconoce**  
  Agrega `PostgreSQL\<versión>\bin` al PATH o abre “SQL Shell (psql)”.

- **Error de contraseña**  
  Verifica la clave de `postgres`. Puedes cambiarla desde pgAdmin (Object → Create → Login/Group Role) o reinstalar.

- **Servicio detenido**  
  Revisa en *Servicios* (Windows) que “postgresql-x64-…” esté iniciado, o usa `pg_ctl start`.

- **Necesitas otro usuario**  
  ```sql
  CREATE USER facturas_user WITH PASSWORD 'mi_password';
  GRANT ALL PRIVILEGES ON DATABASE facturas_agua TO facturas_user;
  ```

Con esto, PostgreSQL queda listo para el microservicio de facturas.

