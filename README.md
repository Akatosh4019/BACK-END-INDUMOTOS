# Backend Indumotos

Esta es la API y la base de datos del sistema Indumotos. Las actualizaciones de Roberto Samuel Valencia Saavedra están en la rama `feature/roberto-indumotos`. Usa Java 21, Spring Boot, PostgreSQL, Flyway y Docker. La web y el gateway están en [SISTEMA-WEB-INDUMOTOS](https://github.com/Akatosh4019/SISTEMA-WEB-INDUMOTOS/tree/feature/roberto-indumotos).

## ¿Qué hace?

1. **Administración** crea cuentas y permisos, define marcas, modelos y colores, y registra sedes.
2. **Almacén** registra una llegada con los datos y fotos de su guía. La guía queda pendiente.
3. **Inventarios** revisa las sugerencias de lectura de las fotos, corrige los datos, guarda borradores de cada moto y finaliza la guía. Entonces las motos entran al inventario y la guía queda confirmada.
4. **Comercial** solicita motos del catálogo para una tienda. **Almacén** prepara chasis concretos y registra su salida. Comercial confirma la recepción; así cambia la ubicación confirmada de cada moto.
5. **Facturación** consulta la disponibilidad y puede reportar diferencias. **Inventarios** investiga y corrige esas diferencias con una fuente registrada.

La API comprueba el JWT, los permisos y las reglas de cada operación. Las fotos de guías y los borradores quedan en PostgreSQL, por lo que sobreviven a reinicios de contenedores. El OCR de Tesseract solo propone datos: una persona debe verificarlos. La base incluye migraciones Flyway **V1–V39**. Las tablas y API internas de ventas se conservan por compatibilidad, aunque **Modo tienda** y el registro de ventas se retiraron de la interfaz web de esta entrega. No hay cobro en línea.

En una base de práctica, Docker carga los datos ficticios con el perfil `demo` y `DEMO_USUARIOS_CLAVE` definida en `.env`. Incluye cuentas de todos los roles, 48 motos, guías pendientes y confirmadas, solicitudes, ventas y casos de inventario. Las dos guías pendientes tienen imágenes para practicar el registro y el OCR. [Detalles de los datos de demostración](src/main/resources/db/demo/README.md).

**Aporte incorporado de Luciana Gutiérrez:** Administración puede consultar el detalle, permisos e historial de una cuenta, y desactivarla o reactivarla con motivo. El cambio de estado conserva los registros e invalida sesiones anteriores. La consulta de disponibilidad indica quién registró el estado, por qué una moto no se puede ofrecer y si tiene una diferencia pendiente.

## Iniciar en Docker

Desde la raíz de este repositorio:

```powershell
Copy-Item .env.example .env
# Configura las credenciales y JWT_SECRET_BASE64 en .env
docker compose up -d --build api
docker compose ps
```

Si ya tienes un `.env`, conserva tus credenciales y agrega `DEMO_USUARIOS_CLAVE` tomando el valor de ejemplo de `.env.example` o eligiendo una clave de práctica. Vuelve a ejecutar `docker compose up -d --build api` para que la API cargue el escenario. Después entra con `ADMIN_USERNAME` (por defecto, `admin`) y tu `ADMIN_PASSWORD` para ver las cuentas en **Trabajadores**. Las cuentas ficticias usan la clave de práctica.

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

## Catálogo: modelos, tipos y ficha técnica (V40)

Base para la vitrina de tienda. Todo es aditivo: los modelos existentes conservan sus datos y los campos nuevos quedan vacíos hasta completarlos.

- **Motorización y tipo.** Cada modelo puede ser `COMBUSTION` o `ELECTRICA` y pertenecer a un **tipo de moto**. Los tipos se administran en la tabla `catalogo_tipo`. La migración carga una lista sugerida: Lineal, Scooter, Todo terreno, Deportiva, Semiautomática y Trimoto.
- **Ficha técnica.**
  - Combustión: cilindrada (cc) y rendimiento (km/gal).
  - Eléctrica: potencia (W), autonomía (km), batería y tiempo de carga (h).
  - Ambas: potencia (HP), transmisión, frenos, garantía, destacado y orden.
  - La base rechaza mezclar datos de una motorización con la otra, y cada cambio queda en `bitacora_cambio` (entidad `catalogo_ficha`).
- **Colores y fotos.** Cada color del modelo puede tener una muestra `#RRGGBB`. La imagen existente del modelo sigue siendo la portada, y además hay una galería de hasta 6 fotos JPG o PNG (3 MB, entre 200 y 5000 px por lado), opcionalmente asociadas a un color.
- **Permisos.** Se agregan el permiso de solo lectura `CATALOGO_VER` (Admin, Comercial, Vitrina) y el rol `VITRINA` para la pantalla de tienda. Una cuenta Vitrina puede tener una tienda asignada, igual que Comercial y Facturación.

| Método y ruta | Permiso | Uso |
|---|---|---|
| `GET /api/v1/catalogo-tipos` | `CATALOGO_GESTIONAR` o `CATALOGO_VER` | Tipos activos; `?incluirInactivos=true` solo para la administración |
| `POST /api/v1/catalogo-tipos` · `PUT /api/v1/catalogo-tipos/{id}` | `CATALOGO_GESTIONAR` | Crear o editar un tipo (`nombre`, `icono`, `orden`, `activo`) |
| `GET /api/v1/catalogo-modelos/{id}` | `CATALOGO_GESTIONAR` | Detalle: ficha técnica, colores con muestra y fotos |
| `PUT /api/v1/catalogo-modelos/{id}/ficha` | `CATALOGO_GESTIONAR` | Guardar la ficha técnica |
| `PUT /api/v1/catalogo-modelos/{id}/colores` | `CATALOGO_GESTIONAR` | Guardar la muestra de un color (`color`, `colorHex`) |
| `GET /api/v1/catalogo-modelos/{id}/fotos` · `GET …/fotos/{fotoId}` | `CATALOGO_GESTIONAR` | Lista de fotos y contenido de una foto |
| `POST /api/v1/catalogo-modelos/{id}/fotos` (multipart `imagen`, `color` opcional) | `CATALOGO_GESTIONAR` | Subir una foto |
| `PUT /api/v1/catalogo-modelos/{id}/fotos/orden` · `DELETE …/fotos/{fotoId}` | `CATALOGO_GESTIONAR` | Reordenar o eliminar fotos |

La consulta pública de la vitrina (modelos activos y disponibilidad por tienda) llega en una fase posterior.

## Trabajadores: datos completos, DNI y sedes (V42 y V43)

- **Datos del trabajador (V42).** Tipo de documento (DNI, carné de extranjería, pasaporte u otro), correo, quién creó la cuenta y obligación de cambiar la contraseña inicial. El DNI se valida con 8 dígitos y el correo es único.
- **Consulta de DNI.** `GET /api/v1/consulta-dni/{dni}` (permiso `USUARIOS_CREAR`) devuelve nombres y un usuario sugerido desde RENIEC mediante APIsPERU (`DNI_PROVEEDOR=apisperu`, por defecto) o JSON.pe (`DNI_PROVEEDOR=jsonpe`). El token va en `DNI_API_TOKEN` del `.env` y nunca llega al navegador. Sin token, el formulario se llena a mano.
- **Contraseñas.** Administración asigna una contraseña temporal con `PUT /api/v1/usuarios/{id}/clave`; se cierran las sesiones de la cuenta y debe cambiarla al ingresar.
- **Sedes (V43).** Un trabajador puede tener varias sedes (almacén, tienda o taller) y una principal: `GET/PUT /api/v1/usuarios/{id}/sedes`. Comercial, Facturación y Vitrina solo tienen tiendas; la principal se copia a `usuario_tienda` para los módulos por tienda. Administración no necesita sede.


## Recuperar el acceso (V44)

- **Administrador:** en el login, "¿Olvidaste tu contraseña?" envía un código de 6 dígitos a su correo registrado. El código vence en 15 minutos, sirve una sola vez y admite 5 intentos.
- **Trabajadores:** piden ayuda con su usuario y DNI. Administración ve la solicitud en Trabajadores → "Revisar solicitudes" y la aprueba o la rechaza. Si el trabajador tiene correo, recibe un código; si no, se muestra una contraseña temporal para entregársela en persona, y deberá cambiarla al ingresar.
- La respuesta nunca revela si una cuenta existe. Hay un límite de 3 solicitudes por hora por cuenta y 10 por IP. Los códigos se guardan como hash y cada recuperación queda en la auditoría.

### Configurar el envío con Gmail

1. En la cuenta de Google: Seguridad → activar **Verificación en 2 pasos**.
2. Seguridad → **Contraseñas de aplicaciones** → crear una llamada "Indumotos". Google muestra una clave de 16 letras.
3. En `.env` (nunca se sube a Git):
   ```
   CORREO_SERVIDOR=smtp.gmail.com
   CORREO_PUERTO=587
   CORREO_USUARIO=tu_correo@gmail.com
   CORREO_CLAVE=la_clave_de_16_letras_sin_espacios
   CORREO_TLS=true
   ```
4. Recrear la API: `docker compose up -d api`.
5. Registrar el correo del administrador en Trabajadores → su ficha → Editar datos.

Para revocar el acceso, borra la contraseña de aplicación en Google. La contraseña normal de Gmail nunca se usa.
