# Arquitectura del backend — hexagonal (puertos y adaptadores)

Todo el backend se organiza **por módulo de negocio** y, dentro de cada módulo, **por capas hexagonales**.
La regla central: **las dependencias apuntan hacia adentro** (adaptadores → aplicación → dominio).
El dominio y los casos de uso no saben que existen PostgreSQL, HTTP ni Tesseract.

```
                    adapter.in  (REST, tareas programadas)
                        │  usa
                        ▼
              application.port.in   ◄── interfaces de los casos de uso
                        ▲  implementa
              application.service   ──► domain (reglas puras)
                        │  usa
                        ▼
              application.port.out  ◄── interfaces de lo que se necesita de afuera
                        ▲  implementa
                    adapter.out  (JDBC, OCR, consulta DNI, otros módulos)
```

## Módulos

| Módulo | Qué resuelve |
|---|---|
| `seguridad` | inicio de sesión, sesiones, roles, permisos, recuperación de acceso |
| `trabajadores` | cuentas de trabajadores, sede de cada uno, Mi perfil, consulta DNI |
| `catalogo` | modelos, ficha técnica, colores, fotos, tipos de moto |
| `llegadas` | guías de llegada, fotos, OCR, papelera de guías |
| `inventario` | fichas de motos, registro por guía, disponibilidad, diferencias, recorrido, preparación |
| `ubicaciones` | sedes (almacén, tienda, taller, despacho) y movimientos de cada moto |
| `solicitudes` | solicitudes de almacén a tienda: líneas, asignación, seguimiento, envíos |
| `ventas` | solicitudes de venta en tienda y registro de ventas |
| `reportes` | ventas, stock y rotación (solo lectura) |
| `sistema` | salud del servicio |
| `shared` | lo común: `ReglaNegocioException`, auditoría, seguridad de Spring, datos demo |

## Paquetes de cada módulo

```
pe.indumotos.<modulo>
├── domain/                 modelos (records) y reglas puras: sin Spring
├── application/
│   ├── port/in/            <CasoDeUso>UseCase: lo que el módulo ofrece (y los tipos que devuelve)
│   ├── port/out/           <Algo>Repository / <Algo>Port: lo que el módulo necesita
│   └── service/            implementa los UseCase usando solo puertos
└── adapter/
    ├── in/web/             controladores REST: dependen solo de port.in
    ├── in/programado/      tareas programadas (p. ej. limpiar la papelera de guías)
    └── out/
        ├── persistence/    Jdbc<Algo>Repository: TODO el SQL
        ├── ocr/            Tesseract (llegadas)
        ├── dni/            proveedores de consulta DNI (trabajadores)
        └── modulos/        adaptadores hacia otros módulos (ventas → inventario, seguridad)

pe.indumotos.shared
├── domain/                 ReglaNegocioException
├── application/port/out/   AuditoriaPort (quién hizo el cambio, para la bitácora)
├── adapter/in/web/         ManejadorReglasNegocio (errores del negocio → HTTP)
├── adapter/out/persistence/ JdbcAuditoria, DemoDataBootstrap
└── security/               configuración de Spring Security y JWT (usa puertos de seguridad)
```

## Reglas (las verifica `ArquitecturaHexagonalTest` en todos los módulos)

1. `domain` no importa Spring, `application` ni `adapter`.
2. `application` no importa `adapter`.
3. `application` no usa JDBC, excepciones de base de datos (`org.springframework.dao`), `java.sql` ni HTTP.
4. Nadie importa un servicio concreto de `application.service`: se usa su interfaz de `application.port.in`.
5. Cada servicio de `application.service` implementa un `UseCase`.
6. `adapter.in` no importa `application.port.out` ni `adapter.out`.
7. Solo `adapter.out` usa JDBC.
8. Todo archivo vive en una capa conocida.

En `application.service` se permiten `@Service` y `@Transactional`: son anotaciones de ensamblaje.
Si alguien rompe una regla, la prueba falla con el archivo y el import exactos.

## Errores del negocio

El dominio y los casos de uso lanzan `ReglaNegocioException` con un motivo; `ManejadorReglasNegocio`
lo traduce y responde `{"error": "mensaje claro"}`:

| Motivo | HTTP |
|---|---|
| `INVALIDO` | 400 |
| `PROHIBIDO` | 403 |
| `NO_ENCONTRADO` | 404 |
| `CONFLICTO` | 409 |
| `NO_PROCESABLE` | 422 |
| `NO_DISPONIBLE` | 503 |

Los adaptadores de persistencia traducen las excepciones de la base de datos (registro duplicado,
registro inexistente) a `ReglaNegocioException`, así la aplicación nunca ve detalles de JDBC.

## Auditoría

Los triggers de bitácora leen quién hizo el cambio. Los casos de uso llaman a `AuditoriaPort.registrarActor(actor)`
dentro de su transacción; el adaptador `JdbcAuditoria` lo guarda en la variable de sesión de PostgreSQL.

## Cómo agregar una funcionalidad

1. Reglas puras → `domain`.
2. Interfaz del caso de uso → `application/port/in/<Nombre>UseCase.java` (con los records que devuelve).
3. Lo que necesita de la base de datos → `application/port/out/<Nombre>Repository.java`.
4. SQL → `adapter/out/persistence/Jdbc<Nombre>Repository.java`.
5. Servicio → `application/service/<Nombre>.java implements <Nombre>UseCase`.
6. Endpoint → `adapter/in/web/<Nombre>Controller.java`, que recibe el `UseCase`.
7. Errores → `ReglaNegocioException`.
8. Migraciones nuevas desde `V53` (nunca editar una migración aplicada).

## Pruebas

- **Casos de uso**: con puertos simulados (Mockito) o con el adaptador JDBC sobre un `JdbcTemplate` simulado.
- **Adaptadores de persistencia**: contra PostgreSQL real (`*PostgresTest`).
- **Seguridad**: cadena de filtros completa con MockMvc (`HistorialMotocicletaAccesoTest`).
- **Arquitectura**: `ArquitecturaHexagonalTest`.
