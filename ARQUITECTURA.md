# Arquitectura del backend — hexagonal (puertos y adaptadores)

El backend se organiza **por módulo de negocio** y, dentro de cada módulo, **por capas hexagonales**.
La regla central: **las dependencias apuntan hacia adentro** (adaptadores → aplicación → dominio).
El dominio no sabe que existen Spring, PostgreSQL ni HTTP.

```
          ┌──────────── adapter.in.web ─────────────┐   (REST: controladores)
          │                    │                    │
          │          application.port.in            │   (casos de uso: interfaces)
          │                    │                    │
          │          application.service            │   (implementa los casos de uso)
          │             │              │            │
          │          domain     application.port.out│   (lo que el caso de uso necesita)
          │                            │            │
          └──────────── adapter.out.* ──────────────┘   (JDBC, otros módulos, servicios externos)
```

## Paquetes

```
pe.indumotos
├── shared/                     transversal a todos los módulos
│   ├── security/               JWT, filtros, SecurityConfig
│   ├── config/                 configuración de Spring
│   ├── domain/                 ReglaNegocioException (errores del negocio, sin HTTP)
│   └── adapter/in/web/         ManejadorReglasNegocio: traduce ReglaNegocioException a 400/403/404/409
└── <modulo>/                   seguridad, trabajadores, catalogo, llegadas, inventario,
    │                           ubicaciones, solicitudes, ventas, reportes, sistema
    ├── domain/                 modelos (records) y reglas puras
    ├── application/
    │   ├── port/in/            interfaces de los casos de uso (lo que el módulo ofrece)
    │   ├── port/out/           interfaces de repositorios y de otros módulos (lo que necesita)
    │   └── service/            implementación de los casos de uso
    └── adapter/
        ├── in/web/             controladores REST (@RestController)
        └── out/
            ├── persistence/    implementación JDBC de los puertos de salida
            ├── modulos/        adaptadores hacia otros módulos (p. ej. ventas → inventario)
            └── dni/            servicio externo de consulta DNI (trabajadores)
```

## Reglas (las verifica `ArquitecturaHexagonalTest`)

| Regla | Aplica a |
|---|---|
| `domain` no importa Spring, `application` ni `adapter` | todos los módulos |
| `application` no importa `adapter` | todos los módulos |
| `adapter.in` no importa `adapter.out` | todos los módulos |
| `application` no importa JDBC, `java.sql` ni Spring Web | módulos completos (`ventas`) |
| los controladores solo usan `application.port.in` | módulos completos (`ventas`) |
| todo archivo vive en una capa conocida | todos los módulos |

En `application.service` se permiten `@Service` y `@Transactional`: son anotaciones de ensamblaje,
no lógica de infraestructura.

## Errores del negocio

El dominio y los casos de uso lanzan `ReglaNegocioException` con un motivo:

| Motivo | HTTP |
|---|---|
| `INVALIDO` | 400 |
| `PROHIBIDO` | 403 |
| `NO_ENCONTRADO` | 404 |
| `CONFLICTO` | 409 |

`ManejadorReglasNegocio` (adaptador web compartido) hace la traducción. Así el dominio no depende de HTTP.

## Módulo de referencia: `ventas`

`ventas` está migrado por completo y sirve de modelo para los demás:

- `domain`: `SolicitudVenta`, `MotoVenta`, `Alcance`, `FlujoSolicitudVenta`, `ReglasVenta`…
- `application.port.in`: `SolicitudesVentaUseCase`, `VentasTiendaUseCase`
- `application.port.out`: `SolicitudVentaRepository`, `VentaRepository`,
  `DisponibilidadMotosPort`, `PermisosPort`, `PreparacionPort`
- `application.service`: `SolicitudesVentaService`, `VentasTiendaService` (solo usan puertos)
- `adapter.in.web`: `SolicitudVentaController`, `VentasController`
- `adapter.out.persistence`: `JdbcSolicitudVentaRepository`, `JdbcVentaRepository` (todo el SQL)
- `adapter.out.modulos`: adaptadores hacia inventario y seguridad

### Cómo migrar otro módulo

1. Mover los records y validaciones puras a `domain`.
2. Crear en `application.port.out` una interfaz con cada consulta SQL que usa el servicio.
3. Mover el SQL a `adapter.out.persistence/Jdbc<Nombre>Repository implements <Puerto>`.
4. Crear la interfaz del caso de uso en `application.port.in` y hacer que el servicio la implemente.
5. El controlador depende de la interfaz de `port.in`.
6. Cambiar `ResponseStatusException` por `ReglaNegocioException`.
7. Agregar el módulo a `MODULOS_COMPLETOS` en `ArquitecturaHexagonalTest`.

## Pruebas

- **Casos de uso**: con los puertos simulados (Mockito), sin base de datos
  (`SolicitudesVentaServiceTest`, `VentasTiendaServiceTest`).
- **Adaptadores de persistencia**: contra PostgreSQL real (`ComercialPostgresTest`).
- **Arquitectura**: `ArquitecturaHexagonalTest`.
