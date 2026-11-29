# Datos de demostración de Indumotos

Con el perfil `demo` (activo por defecto en Docker Compose) y `DEMO_USUARIOS_CLAVE` definida en `.env`, la aplicación carga **una sola vez, en una base nueva**, una simulación completa para probar todas las pantallas. Todo es **ficticio**: personas, documentos, teléfonos, guías, chasis, comprobantes y ventas.

- Los datos están en `datos_demo.sql`. Lo genera un script a partir de listas legibles; si lo editas a mano, mantén el bloque `DO` completo.
- Si la base ya tiene la guía `GR-2026-0118`, no se vuelve a cargar nada.
- Para empezar desde cero: `docker compose down -v` y `docker compose up -d --build`. **Esto borra toda la base local.**
- Sin `DEMO_USUARIOS_CLAVE` no se carga nada. Para trabajar sin datos demo, usa `SPRING_PROFILES_ACTIVE=default`.

## Cuentas

El administrador usa `ADMIN_USERNAME` / `ADMIN_PASSWORD` del `.env`. Los demás usan la contraseña de `DEMO_USUARIOS_CLAVE` (el equipo usa `pollit77`) y no deben cambiarla al ingresar. **Es una contraseña débil a propósito: solo para el entorno local; nunca en producción.**

| Usuario | Rol | Nombre | Sede |
|---|---|---|---|
| (ADMIN_USERNAME) | Administración | Patricia Medina Salas | Todas |
| `rquispe` | Almacén | Raúl Quispe Mamani | Almacén Puruchuco |
| `psalazar` | Almacén | Pedro Salazar Huerta | Despacho Ate |
| `jflores` | Ensamblaje | Jorge Flores Díaz | Taller Puruchuco |
| `lparedes` | Ensamblaje | Luis Paredes Chávez | Almacén Puruchuco |
| `rhuaman` | Inventarios | Rosa Huamán Torres | Todas |
| `mramos` | Comercial | María Ramos Quispe (sin teléfono) | Tienda Puruchuco |
| `dvargas` | Comercial | Diego Vargas León | Tienda Ate |
| `ksoto` | Comercial | Karen Soto Ríos (pidió recuperar acceso) | Tienda San Juan de Lurigancho |
| `lcastro` | Facturación | Lucía Castro Vega | Tienda Puruchuco |
| `arojas` | Facturación | Andrés Rojas Peña | Tienda Ate |
| `vitrina.puruchuco` | Vitrina | Mostrador Tienda Puruchuco | Tienda Puruchuco |
| `vitrina.ate` | Vitrina | Mostrador Tienda Ate | Tienda Ate |
| `egalvez` | Comercial | Ernesto Gálvez Ruiz (**inactivo**) | Tienda San Juan de Lurigancho |

## Qué se puede probar

- **Sedes:** Almacén Puruchuco, Tienda Puruchuco, Tienda Ate, Tienda San Juan de Lurigancho, Taller Puruchuco y Despacho Ate.
- **Catálogo:** 10 modelos (Honda, Bajaj, Yamaha, Ronco; incluye una trimoto y una scooter eléctrica) con ficha técnica, tipo y 22 colores. Las fichas son ilustrativas.
- **Llegadas:**
  - Cuatro guías confirmadas (`GR-2025-0412`, `GR-2026-0118`, `GR-2026-0153`, `GR-2026-0187`).
  - Dos pendientes con foto para practicar el registro y la lectura automática (`GUIA-DEMO-001`, `GUIA-DEMO-002`).
- **Inventario (48 motos):**
  - **Estado:** en caja, en espera, en ensamblaje o armadas.
  - **Dónde están:** en almacén, taller, despacho o tiendas.
  - **Casos especiales:**
    - vendidas;
    - una en garantía (bloqueada);
    - una bloqueada y luego habilitada;
    - una en revisión por diferencia de datos;
    - dos en camino a la Tienda SJL;
    - dos asignadas a una solicitud en preparación.
- **Solicitudes de ensamblaje:** una de cada estado (pendiente, en preparación, atendida y en camino, rechazada, anulada).
- **Ventas:**
  - **Solicitudes de venta:** pendientes (una moto pedida por dos vendedores), en atención, cancelación pedida, vendida, rechazada y cancelada.
  - **Ventas registradas:** 16 con boleta y pago, repartidas en el último año y en las tres tiendas, para que Reportes muestre semana, mes y año.
- **Diferencias de datos:** una pendiente y una resuelta con su fuente (DUA).
- **Trabajadores:**
  - una cuenta inactiva con su motivo;
  - una solicitud de recuperación de acceso pendiente;
  - historial de contraseña.

Las fechas son relativas al momento de la carga (por ejemplo, "hace 3 días"), así que la simulación siempre se ve actual en una base nueva.
