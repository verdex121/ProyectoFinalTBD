# Sistema de biblioteca con MySQL

Aplicación de escritorio Java Swing que utiliza la base de datos `biblioteca`, los procedimientos almacenados y la función `fn_dias_retraso` del script SQL proporcionado.

## Requisitos

- JDK 17 o posterior.
- MySQL 8.0 o posterior.
- Maven 3.9 o posterior.

## Preparar MySQL

1. Inicia el servidor MySQL y crea la base de datos antes de ejecutar el script, si todavía no existe:

   ```sql
   CREATE DATABASE biblioteca;
   ```

2. Ejecuta una vez el script de biblioteca compartido para crear tablas, procedimientos, función, triggers, datos de prueba y el usuario `biblioteca_app`. Ejecútalo con una cuenta administradora; el script contiene `FLUSH PRIVILEGES`.
3. La configuración inicial de la aplicación usa `localhost:3306`, base `biblioteca`, usuario `biblioteca_app` y contraseña `biblioteca123`, según el usuario de aplicación del script. Cambia estos valores para entornos distintos.

## Compilar y ejecutar en PowerShell

Desde la carpeta del proyecto:

```powershell
$env:BIBLIOTECA_DB_URL = 'jdbc:mysql://localhost:3306/biblioteca?serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true'
$env:BIBLIOTECA_DB_USER = 'biblioteca_app'
$env:BIBLIOTECA_DB_PASSWORD = 'biblioteca123'
mvn clean compile exec:java
```

Maven descarga `mysql-connector-j` declarado en `pom.xml`. En IntelliJ IDEA, abre el proyecto como Maven y ejecuta `Main` o `ui.LibraryApplication`.

Al iniciar sesión se valida `usuarios.contrasena_hash` usando SHA-256, como en el script SQL. Las cuentas inactivas o suspendidas no pueden entrar. Si se cargaron los datos de prueba del script, las contraseñas corresponden a `contr1` (`cayala`), `contr2` (`alopez`), `contr3` (`ltorres`), `contr4` (`smendoza`) y `contr5` (`jsqlgonzalez`).

Los lectores solo consultan sus préstamos y su propio resumen. Bibliotecarios y administradores pueden consultar todos los préstamos, registrar préstamos y devoluciones y abrir los reportes. Solo las cuentas con `rol = 'administrador'` pueden consultar el catálogo completo y el directorio de usuarios; el directorio nunca muestra hashes de contraseñas. La autorización se valida también en el servicio, además de ocultar las funciones no permitidas en la interfaz.

Las variables `BIBLIOTECA_DB_URL`, `BIBLIOTECA_DB_USER` y `BIBLIOTECA_DB_PASSWORD` permiten configurar una instancia diferente sin editar el código. Cierra sesión para volver a la pantalla de acceso.