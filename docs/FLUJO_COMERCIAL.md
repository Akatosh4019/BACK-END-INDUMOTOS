# Solicitudes de venta y disponibilidad

Las migraciones **V45** (solicitudes, eventos y preparación), **V46** (varias solicitudes por moto, una activa por vendedor) y **V47** (tienda de cada solicitud) incorporan las solicitudes de venta vinculadas a motocicletas existentes. No duplican fichas ni modifican migraciones anteriores.

## Acceso

COMERCIAL_BUSCAR permite opciones y búsqueda. VENTA_SOLICITAR permite crear y consultar o cancelar solicitudes propias. VENTA_ATENDER corresponde inicialmente a Administración y Facturación. PREPARACION_ACTUALIZAR corresponde inicialmente a Administración, Almacén, Ensamblaje e Inventarios. Los permisos efectivos se siguen verificando en el servidor y admiten las reglas existentes de excepciones.

La bandeja del equipo requiere atención o preparación. Conocer un identificador de otra solicitud no concede acceso al vendedor. La preparación puede ser registrada por el equipo autorizado, sin asumir que un nombre de usuario corresponde a un cargo fijo.

## Reglas

Buscar consulta marca, modelo y color de las motos registradas. Chasis admite coincidencia completa o los últimos cuatro caracteres. Se exige al menos un filtro y se pagina en grupos de diez.

Crear solicita una moto concreta sin reservarla ni cambiar su disponibilidad, preparación, ubicación o stock. Se comprueba su disponibilidad al enviar. Un índice único por moto y solicitante evita solicitudes activas duplicadas del mismo vendedor. Otro vendedor puede solicitar la misma moto. Después de cancelar, el solicitante puede enviar una nueva solicitud.

PENDIENTE puede pasar a EN_ATENCION, CANCELADA o RECHAZADA. El solicitante puede cancelar una pendiente con motivo. En atención solo puede pedir CANCELACION_SOLICITADA; el equipo acepta y cancela o continúa con motivo. No se borra el historial ni se altera una venta por cancelar un pedido.

La preparación se registra por unidad y conserva responsable, motivo y fecha. No se deduce a partir de una ubicación. Los registros antiguos sin evento se devuelven como SIN_CONFIRMAR. Es un dato de la moto, no de la solicitud: lo escribe `PreparacionMotos` (fuente única) desde dos lugares: la solicitud de venta y la Solicitud de ensamblaje, que al pasar a ATENDIDA deja armadas las motos asignadas.

La venta reutiliza VentasService: tienda autorizada, referencias de pago y comprobante, importe positivo, moto físicamente en esa tienda, sin tránsito, bloqueo, diferencia pendiente ni venta anterior. Registrar la venta marca VENDIDA únicamente la solicitud atendida y rechaza las otras solicitudes activas de esa unidad con un motivo explícito, dentro de la misma transacción. Se vuelve a validar y bloquear la moto para evitar una venta doble. El pago y la emisión del comprobante son externos.

No se reserva una moto por enviar, atender o cancelar una solicitud. Solo los responsables autorizados registran la preparación o venta. La entrega final al cliente no forma parte de este cambio. Una moto vendida puede permanecer físicamente en tienda y no se afirma que haya sido entregada.

## Pruebas

ComercialPostgresTest crea un esquema temporal independiente, ejecuta todas las migraciones y comprueba filtros, duplicados, inventario sin alteraciones, privacidad, cancelaciones, preparación y venta. Las operaciones de cada caso se revierten y el esquema temporal se elimina al finalizar. Usa COMERCIAL_TEST_DB_URL, COMERCIAL_TEST_DB_USER y COMERCIAL_TEST_DB_PASSWORD de un PostgreSQL local de pruebas; no contiene credenciales.

También se comprobó el recorrido HTTP con una unidad ficticia de la demo: envío y cancelación. No se registró una venta sobre datos reales durante esa comprobación.

## Organización y alcance (29/11/2026)

- Código: `application/ventas/solicitudes` (`SolicitudesVenta` y `FlujoSolicitudVenta`, que concentra los estados y sus transiciones) y `presentation/ventas/SolicitudVentaController`. Las rutas siguen en `/api/v1/comercial`.
- Privacidad: la búsqueda y las solicitudes muestran el chasis oculto (`**** 1234`). El chasis completo, el motor y la DUA solo se ven en la ficha de Inventario.
- Cada moto indica cuántas solicitudes activas tiene (`solicitudesActivas`), para que el vendedor sepa si otro ya la pidió.
- Bandeja del equipo por sede: quien atiende ve las solicitudes de sus tiendas; quien prepara, las de motos ubicadas en sus sedes. Cada trabajador trabaja en una sola sede (`PoliticaSedes`); Administración e Inventarios ven todas, y una cuenta de otro rol sin sede no ve la bandeja hasta que se la asignen. La misma regla se aplica al ver el detalle y al atender, preparar o vender.
- Rendimiento: cada página se resuelve con pocas consultas; la disponibilidad se calcula con `DisponibilidadService` hasta que exista la vista SQL de estado.
