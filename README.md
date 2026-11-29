# Backend Indumotos

Esta es la API y la base de datos del sistema Indumotos. Las actualizaciones de Roberto Samuel Valencia Saavedra están en la rama `feature/roberto-indumotos`. Usa Java 21, Spring Boot, PostgreSQL, Flyway y Docker. La web y el gateway están en [SISTEMA-WEB-INDUMOTOS](https://github.com/Akatosh4019/SISTEMA-WEB-INDUMOTOS/tree/feature/roberto-indumotos).

## ¿Qué hace?

1. **Administración** crea cuentas y permisos, define marcas, modelos y colores, y registra sedes.
2. **Almacén** registra una llegada con los datos y fotos de su guía. La guía queda pendiente.
3. **Inventarios** revisa las sugerencias de lectura de las fotos, corrige los datos, guarda borradores de cada moto y finaliza la guía. Entonces las motos entran al inventario y la guía queda confirmada.
4. **Comercial** solicita motos del catálogo para una tienda. **Almacén** prepara chasis concretos y registra su salida. Comercial confirma la recepción; así cambia la ubicación confirmada de cada moto.
5. **Facturación** consulta la disponibilidad y puede reportar diferencias. **Inventarios** investiga y corrige esas diferencias con una fuente registrada.

La API comprueba el JWT, los permisos y las reglas de cada operación. Las fotos de guías y los borradores quedan en PostgreSQL, por lo que sobreviven a reinicios de contenedores. El OCR de Tesseract solo propone datos: una persona debe verificarlos. La base incluye migraciones Flyway **V1–V39**. Las tablas y API internas de ventas se conservan por compatibilidad, aunque **Modo tienda** y el registro de ventas se retiraron de la interfaz web de esta entrega. No hay cobro en línea.

Al iniciar Docker con el perfil `demo` se cargan automáticamente 20 motocicletas de prueba, un catálogo utilizable y dos guías **completamente ficticias** con imágenes para practicar el registro y el OCR. No son documentos comerciales. [Detalles de los datos de demostración](src/main/resources/db/demo/README.md).

**Aporte incorporado de Luciana Gutiérrez:** Administración puede consultar el detalle, permisos e historial de una cuenta, y desactivarla o reactivarla con motivo. El cambio de estado conserva los registros e invalida sesiones anteriores. La consulta de disponibilidad indica quién registró el estado, por qué una moto no se puede ofrecer y si tiene una diferencia pendiente.

## Iniciar en Docker

Desde la raíz de este repositorio:

```powershell
Copy-Item .env.example .env
# Configura las credenciales y JWT_SECRET_BASE64 en .env
docker compose up -d --build api
docker compose ps
```

Comprueba `http://127.0.0.1:8080/api/health`. Si hay un problema, ejecuta `docker compose logs --tail=100 api`. `compose.yaml` usa el perfil `demo` por defecto; establece `SPRING_PROFILES_ACTIVE=default` en `.env` para iniciar sin datos de ejemplo. PostgreSQL usa el volumen `indumotos_pgdata`; `docker compose down -v` lo eliminaría.

La API y PostgreSQL se publican solo en `127.0.0.1` del equipo. Al ejecutar Spring directamente, también escucha solo en `127.0.0.1`; Docker usa `SERVER_ADDRESS=0.0.0.0` dentro de su red privada. Las operaciones de negocio requieren JWT y permisos; login y salud están abiertos para iniciar sesión y comprobar el servicio. No subas `.env` ni credenciales al repositorio.

## Pruebas y alcance

Con Java 21 y Maven: `mvn test`. La última ejecución backend pasó **105 pruebas** y aplicó Flyway hasta **V39** en PostgreSQL local. La revisión visual por rol y una finalización de guía real autorizada siguen pendientes. Esto describe lo implementado; no declara terminado todo el producto.

Lee [cómo funciona el sistema](docs/SISTEMA_IMPLEMENTADO.md) para arquitectura, rutas, permisos y límites, y [el expediente de Sprint 2](docs/SPRINT%202/README.md) para las tareas y evidencias de ese sprint.

## Renovación de sesión

El JWT de acceso dura 15 minutos. `POST /api/v1/auth/login` también crea una cookie `indumotos_refresh` con `HttpOnly` y `SameSite=Strict`; en Docker local HTTP, `AUTH_COOKIE_SECURE=false`, mientras que en HTTPS debe usarse `AUTH_COOKIE_SECURE=true`. `POST /api/v1/auth/refresh` exige la cookie y la cabecera `X-Indumotos-Refresh: 1`, emite un JWT nuevo y rota la cookie. PostgreSQL guarda solo el hash del token renovable. La renovación termina tras 30 minutos sin usarla o a las 8 horas desde el login. Reutilizar una cookie ya rotada invalida esa familia de sesión. `POST /api/v1/auth/logout` revoca el JWT y toda la familia, por lo que sus JWT anteriores dejan de autorizar peticiones. Cambiar credenciales o desactivar la cuenta también invalida la sesión por `sesion_version`.

## Perfil personal

Cualquier cuenta activa puede consultar GET /api/v1/auth/perfil con su token. PUT /api/v1/auth/perfil/usuario y PUT /api/v1/auth/perfil/clave exigen la contraseña actual. Al cambiar credenciales se incrementa sesion_version: los tokens anteriores dejan de servir y hay que iniciar sesión de nuevo. El nombre de usuario es único y usa de 3 a 80 letras, números, puntos, guiones o guiones bajos. La contraseña nueva exige de 12 a 100 caracteres. Flyway V31 agrega la versión de sesión sin borrar cuentas existentes.

## Sede del personal

Al crear una cuenta de Comercial o Facturación, Administración puede enviar tiendaId junto con los datos del usuario. La API valida que sea una tienda activa y guarda cuenta y asignación en una sola transacción. Las cuentas existentes mantienen su asignación; Administración también puede cambiarla con PUT /api/v1/usuarios/{id}/tienda. El panel Modo compañía se retiró de la web, pero las API y tablas previas permanecen para compatibilidad.

## Mejoras de la revisión del 23/11

Flyway V34 agrega catálogo activo/inactivo, historial de ediciones de solicitudes y el permiso `REPORTES_CONSULTAR`. La sesión dura una hora. Hay nuevas rutas para editar y desactivar ubicaciones, editar solicitudes pendientes, ver el recorrido completo de una moto y consultar reportes de ventas y stock. El detalle está en [docs/SISTEMA_IMPLEMENTADO.md](docs/SISTEMA_IMPLEMENTADO.md).
