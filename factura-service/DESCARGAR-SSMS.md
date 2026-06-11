# Cómo Descargar pgAdmin (sin herramientas extra)

Con PostgreSQL es recomendable usar **pgAdmin** para administrar la base de datos. No necesitas Visual Studio ni herramientas de SQL Server.

## Descarga directa

1. Ve a: https://www.pgadmin.org/download/
2. Elige tu sistema operativo (Windows/macOS/Linux).
3. Descarga el instalador más reciente (ej. pgadmin4-<version>-x64.exe).
4. Ejecuta el instalador.
5. Acepta los términos y continúa con la instalación (solo “Siguiente” hasta finalizar).

## Durante la primera ejecución

1. Abre **pgAdmin 4** (desde el menú Inicio).
2. La primera vez te pedirá una contraseña maestra para proteger tus conexiones guardadas (no es la de PostgreSQL; es solo para pgAdmin).
3. Para agregar tu servidor PostgreSQL:
   - Clic derecho en *Servers* → *Create* → *Server...*
   - Pestaña *General*: Nombre (ej. PostgreSQL Local).
   - Pestaña *Connection*:
     - Host: localhost
     - Port: 5432
     - Username: postgres (o tu usuario)
     - Password: la contraseña que definiste al instalar PostgreSQL
   - Guarda. Ahora podrás ver tus bases de datos, tablas, etc.

## Verificar instalaciones

- Si pgAdmin abre sin errores y puedes conectarte, la instalación está lista.
- Si olvidaste la contraseña de postgres, reinstala PostgreSQL o crea un nuevo usuario.

## Resumen

- **pgAdmin es gratis** y viene con PostgreSQL, pero también puedes descargarlo aparte.
- No necesitas Visual Studio ni SSMS para este proyecto.
- Con pgAdmin puedes crear la base `facturas_agua`, ejecutar consultas y revisar tablas fácilmente.
