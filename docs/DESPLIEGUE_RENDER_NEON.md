# Despliegue de la API en Render (gratis) con la base de datos en Neon

Objetivo: que la API funcione en internet con HTTPS para usar el aplicativo móvil desde un celular físico
(con datos móviles o cualquier Wi-Fi) y que la web y el móvil compartan los mismos datos.

```
Celular (APK) ── https://<servicio>.onrender.com ──► Render: API Spring Boot (Docker) ──SSL──► Neon: PostgreSQL
```

Probado antes de publicar (simulación local con los mismos valores de `render.yaml`): base vacía → 62 migraciones
hasta V65 y datos de práctica en 12 s; inicio de sesión, rutas del móvil, fotos y OCR correctos; memoria máxima
≈ 263 MB de los 512 MB del plan gratuito.

## 1. Neon (base de datos)

1. Crear cuenta en https://neon.tech y un proyecto: **PostgreSQL 17**, región **AWS US East 1 (N. Virginia)**.
2. En *Connection Details* desactivar **Connection pooling** (usar la conexión **directa**, sin `-pooler` en el host).
   Flyway necesita una conexión directa para las migraciones.
3. Anotar: **host**, **base** (por defecto `neondb`), **usuario** y **contraseña**.
4. No crear tablas: la API las crea al arrancar.

La dirección para la API queda así (sin usuario ni contraseña dentro):

```
jdbc:postgresql://<host-de-neon>/<base>?sslmode=require
```

## 2. Render (API)

1. Crear cuenta en https://render.com con GitHub y dar acceso al repositorio `BACK-END-INDUMOTOS`.
2. **New → Blueprint** → elegir el repositorio. Render lee `render.yaml` (servicio `indumotos-api`, plan gratuito,
   Docker, rama `feature/mejoras-funcionales-indumotos`, chequeo de salud `/api/health`).
3. Render pide los valores marcados como `sync: false`:

| Variable | Qué escribir |
|---|---|
| `DB_URL` | `jdbc:postgresql://<host-de-neon>/<base>?sslmode=require` |
| `DB_USER` | Usuario de Neon |
| `DB_PASSWORD` | Contraseña de Neon |
| `ADMIN_USERNAME` | Usuario del administrador (por ejemplo `admin`) |
| `ADMIN_PASSWORD` | Contraseña del administrador: **mínimo 12 caracteres**, distinta a la local |
| `DEMO_USUARIOS_CLAVE` | Contraseña de las cuentas de práctica (la misma que usa el equipo en local) |
| `DNI_API_TOKEN` | Token de APIsPERU si se usará la consulta de DNI; si no, dejar vacío |

   `JWT_SECRET_BASE64` lo genera Render; el resto ya viene en `render.yaml`.
4. **Apply** y esperar el primer despliegue (la construcción tarda varios minutos).
5. Comprobar en el navegador: `https://<servicio>.onrender.com/api/health` debe responder.

Nunca escribir contraseñas en el repositorio ni en `render.yaml`: solo en el panel de Render.

## 3. Aplicativo móvil

1. Compilar el APK con la dirección de Render (HTTPS):
   `indumotos.backendUrl=https://<servicio>.onrender.com` en `~/.gradle/gradle.properties` del equipo que compila.
2. Instalar en el celular desde Android Studio (*Run*, con depuración USB) o copiando el `.apk`.
3. Ingresar: arriba debe decir **Datos del servidor**.

## Plan gratuito: lo que hay que saber

- **Render duerme la API** tras 15 minutos sin uso; despertarla tarda hasta un minuto. El móvil espera al servidor
  antes de iniciar sesión ("Conectando con el servidor…") y, mientras está abierto, le avisa que sigue en uso para
  que no se duerma.
- Para una presentación, abrir `https://<servicio>.onrender.com/api/health` unos minutos antes.
- **Neon gratuito** se suspende sin uso y despierta en alrededor de un segundo. Tiene 0,5 GB: las fotos de guías,
  de motos y los comprobantes se guardan en la base.
- Con `SPRING_PROFILES_ACTIVE=demo` se cargan los datos de práctica la primera vez. Para uso real con la empresa,
  quitar el perfil demo y la variable `DEMO_USUARIOS_CLAVE`.
