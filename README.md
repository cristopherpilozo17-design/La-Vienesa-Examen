# La Vienesa con PostgreSQL

Proyecto del examen de Persistencia de Datos. Reutiliza el CRUD de Producto de la Unidad 1, las entidades de la Unidad 2 y las consultas de la Unidad 3. La entrada del examen es Examen.java.

## 1 Crear la base en pgAdmin

1. Abre pgAdmin y conéctate a tu servidor PostgreSQL. En **Properties > Connection** verifica el host, el puerto y el usuario. La contraseña de la aplicación es la del usuario de PostgreSQL, que puede ser distinta de la contraseña maestra de pgAdmin.
2. En **Databases**, haz clic derecho y selecciona **Create > Database**. Escribe **vienesa_examen** como nombre y deja como propietario el usuario con el que ejecutarás el proyecto. Guarda.
3. También puedes crearla desde **Query Tool**, abierto sobre una base existente como postgres. Ejecuta la instrucción de 01_crear_base.sql una sola vez. Elige uno de los dos métodos.

La aplicación espera una base dedicada para el examen. En la primera ejecución Hibernate crea las tablas en esa base mediante hibernate.hbm2ddl.auto=update y carga datos académicos en una base con el catálogo vacío. Los cambios se conservan al cerrar. Deja que termine de iniciar la primera ventana antes de abrir otra.

## 2 Ejecutar en NetBeans

1. Extrae el ZIP y abre en NetBeans la carpeta que contiene pom.xml. Configura un JDK 17 o superior si NetBeans lo solicita.
2. Selecciona **Run Project**. Cuando aparezca la ventana, escribe la contraseña del usuario PostgreSQL. La conexión predeterminada es jdbc:postgresql://localhost:5432/vienesa_examen con usuario postgres.
3. Si usas otro puerto o usuario, abre PowerShell en la carpeta del proyecto y configura los valores reales antes de ejecutar Maven. Ejemplo para puerto 5433:

       $env:DB_URL = 'jdbc:postgresql://localhost:5433/vienesa_examen'
       $env:DB_USER = 'postgres'
       mvn compile exec:java

   Inicia Maven en esa misma terminal. Para que NetBeans herede esas variables, ciérralo e inícialo desde un entorno que ya tenga esos valores. La contraseña se pide en la ventana y no está escrita en el proyecto.

## 3 Comprobar la conexión y hacer la demo

1. En **CRUD de productos**, registra Salchicha Demo, presentación 450 g, precio 3.50 y stock 100. Consulta, selecciona su fila y actualiza el stock a 90.
2. Vuelve a seleccionar la fila, marca la confirmación y pulsa **Desactivar**. En pgAdmin, abre Query Tool dentro de **vienesa_examen** y ejecuta:

       SELECT id, nombre, precio, stock, activo
       FROM producto
       WHERE nombre = 'Salchicha Demo'
       ORDER BY id DESC;

   La fila debe seguir guardada con stock 90 y activo=false. La lista del CRUD muestra solo registros activos. Cierra y vuelve a abrir la aplicación para comprobar que PostgreSQL conserva el cambio.
3. En **Consultas JPQL**, prueba Catálogo activo (Embutidos), Ventas desde una fecha (2026-11-01) y Productos más vendidos (Embutidos).
4. En **Filtro, orden y paginación**, escribe a en el filtro y pulsa **Siguiente**. La tabla muestra hasta cinco productos por página en orden de precio.

## Si no abre

- **Connection refused**. Verifica que el servidor esté iniciado y que DB_URL use su puerto real.
- **Database does not exist**. Crea vienesa_examen en el mismo servidor al que se conecta la aplicación.
- **Password authentication failed**. Revisa el usuario y la contraseña que usas para conectar al servidor en pgAdmin.
- **Permission denied for schema public**. En pgAdmin, verifica que el usuario configurado sea propietario de la base dedicada o tenga permiso para crear tablas en ese esquema.

## Archivos para explicar en la defensa

- **Examen.java** abre la conexión, carga los datos iniciales y monta las tres pestañas.
- **ProductoPanel.java** lee el formulario. **ProductoRepository.java** usa EntityManager para consultar y guardar.
- **ConsultasU3.java** contiene las tres consultas JPQL. En **Examen.java** está la consulta de filtro, orden y paginación.
- **persistence.xml** registra vienesaPU y las seis entidades. **pom.xml** incluye el controlador JDBC de PostgreSQL.
- **mvn test** ejecuta las pruebas de las unidades anteriores en H2, separadas de la base de PostgreSQL.
