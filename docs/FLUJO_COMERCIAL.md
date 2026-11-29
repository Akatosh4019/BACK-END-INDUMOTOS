# Solicitudes de venta y disponibilidad

La migración V45 incorpora solicitudes de venta vinculadas a motocicletas existentes, historial y eventos de preparación. No duplica fichas ni modifica migraciones oficiales anteriores.

## Acceso

COMERCIAL_BUSCAR permite opciones y búsqueda. VENTA_SOLICITAR permite crear y consultar o cancelar solicitudes propias. VENTA_ATENDER corresponde inicialmente a Administración y Facturación. PREPARACION_ACTUALIZAR corresponde inicialmente a Administración, Almacén, Ensamblaje e Inventarios. Los permisos efectivos se siguen verificando en el servidor y admiten las reglas existentes de excepciones.

La bandeja del equipo requiere atención o preparación. Conocer un identificador de otra solicitud no concede acceso al vendedor. La preparación puede ser registrada por el equipo autorizado, sin asumir que un nombre de usuario corresponde a un cargo fijo.

## Reglas

Buscar consulta marca, modelo y color de las motos registradas. Chasis admite coincidencia completa o los últimos cuatro caracteres. Se exige al menos un filtro y se pagina en grupos de diez.

Crear solicita una moto concreta sin reservarla ni cambiar su disponibilidad, preparación, ubicación o stock. Se comprueba su disponibilidad al enviar. Un índice único por moto y solicitante evita solicitudes activas duplicadas del mismo vendedor. Otro vendedor puede solicitar la misma moto. Después de cancelar, el solicitante puede enviar una nueva solicitud.

PENDIENTE puede pasar a EN_ATENCION, CANCELADA o RECHAZADA. El solicitante puede cancelar una pendiente con motivo. En atención solo puede pedir CANCELACION_SOLICITADA; el equipo acepta y cancela o continúa con motivo. No se borra el historial ni se altera una venta por cancelar un pedido.

La preparación se registra por unidad y conserva responsable, motivo y fecha. No se deduce a partir de una ubicación. Los registros antiguos sin evento se devuelven como SIN_CONFIRMAR.

La venta reutiliza VentasService: tienda responsable autorizada, referencias de pago y comprobante, importe positivo, moto en esa tienda o en un almacén activo, sin tránsito, bloqueo, diferencia pendiente ni venta anterior. Registrar la venta marca VENDIDA únicamente la solicitud atendida y rechaza las otras solicitudes activas de esa unidad con un motivo explícito, dentro de la misma transacción. Se vuelve a validar y bloquear la moto para evitar una venta doble. El pago y la emisión del comprobante son externos.

No se reserva una moto por enviar, atender o cancelar una solicitud. Solo los responsables autorizados registran la preparación o venta. La entrega final al cliente no forma parte de este cambio. Una moto vendida puede permanecer físicamente en tienda y no se afirma que haya sido entregada.

## Pruebas

ComercialPostgresTest crea un esquema temporal independiente, ejecuta todas las migraciones y comprueba filtros, duplicados, inventario sin alteraciones, privacidad, cancelaciones, preparación y venta. Las operaciones de cada caso se revierten y el esquema temporal se elimina al finalizar. Usa COMERCIAL_TEST_DB_URL, COMERCIAL_TEST_DB_USER y COMERCIAL_TEST_DB_PASSWORD de un PostgreSQL local de pruebas; no contiene credenciales.

También se comprobó el recorrido HTTP con una unidad ficticia de la demo: envío y cancelación. No se registró una venta sobre datos reales durante esa comprobación.

## Verificación desde una solicitud

V47 conserva la primera lectura de Facturación (usuario y fecha). El navegador la registra con POST al abrir el detalle; los GET siguen siendo consultas. Si estaba pendiente pasa a EN_ATENCION con una explicación de lectura, sin reservar la unidad. Abrir no confirma que la venta o el armado hayan terminado.

La solicitud se identifica como venta; la reposición se mantiene en Distribución con su destino y cantidades. Verificar esta moto abre el buscador con marca, modelo, color y chasis completo y ejecuta la consulta. En el detalle se copia cada valor por separado.

Iniciar venta abre el registro de la unidad con los campos del control de ventas proporcionado por la empresa. La identificación se completa desde el inventario y se conserva con el registro. Cliente, teléfono, fecha, vendedor, precio, forma de pago, comprobante de origen (GAR) y los tres estados son obligatorios. Solo observación, comprobante actual, regalos y detalle son opcionales. No existe un campo IT: era el icono de tipo de dato de la hoja.

V48 permite preparar un pedido de armado para un mecánico activo de Ensamblaje y con permiso de preparación. Requiere unidad disponible, confirmada EN_CAJA y sin pedido activo; vuelve a validar todo al guardar. La fecha procede del servidor y los datos de identificación se toman del inventario. La asignación no modifica disponibilidad ni afirma que la moto esté armada. V50 incorpora la bandeja de Almacén y el avance; el mecánico queda identificado por su nombre en el pedido.

## Registro y consulta de ventas

V49 añade registro_venta_comercial. Guardar EN_PROCESO conserva la disponibilidad; FINALIZADO exige la confirmación expresa del pago y comprobante verificados fuera del sistema y reutiliza todas las validaciones de VentasService. No emite comprobantes ni cobra. La anulación de una venta confirmada requiere un procedimiento separado: elegir ANULADO o ANULAR no revierte una venta existente.

Vendedor y forma de pago ofrecen sugerencias filtradas al escribir y admiten texto propio. Los estados solo admiten las opciones definidas. ELECTRICA se conserva como valor del control entregado por la empresa, sin interpretarlo como trámite finalizado. GAR conserva el identificador del documento de origen; no se deduce que sea el DUA.

Cada guardado aparece en una tabla paginada con búsqueda por cliente, chasis o comprobante y filtro de fechas. Facturación consulta sus propios registros; Administración puede consultar todos. Se puede continuar un registro en proceso y actualizar seguimiento después de confirmar, conservando los datos económicos confirmados. La clave de envío evita duplicar un guardado repetido y solo se permite un registro activo por unidad.

La venta con pago y comprobante confirmados puede registrarse mientras la unidad permanece en un almacén activo, incluso EN_CAJA. La tienda de venta identifica al responsable comercial, no una ubicación física nueva. El registro no crea movimientos ni cambia la preparación. Se mantienen los controles de venta duplicada, tránsito, bloqueos y diferencias pendientes.

## Coordinación de reposición y ensamblaje

Facturación recibe la reposición de Comercial. En el detalle puede buscar unidades del inventario para ensamblaje o enviar la reposición a Almacén para preparación y traslado. Antes del envío de Facturación, Almacén no puede pasar esa reposición a EN_PREPARACION. Las reposiciones que ya se preparaban antes de V50 se conservan como enviadas para no detener el trabajo existente.

Iniciar ensamblaje permite también un pedido comunicado personalmente. Marca, modelo, color y chasis identifican una unidad real, seleccionada mediante búsqueda; cambiar los filtros no sobrescribe su ficha. No se añaden combinaciones de las capturas a un inventario donde esas motos no están registradas. La fecha procede del servidor, el mecánico se elige entre MOISES, JAIR, WILLIAM y GAEL y la observación es opcional. Estos nombres son un catálogo de mecánicos, no cuentas ni permisos nuevos.

Solo Facturación y Administración crean pedidos. Almacén los recibe en su bandeja y registra PENDIENTE → EN_PROCESO → TERMINADO. Al iniciar se registra EN_ENSAMBLAJE; al terminar, ARMADA. Cada avance guarda su actor y fecha en pedido_armado_evento. La creación, en cambio, conserva EN_CAJA. La unidad puede estar disponible o vendida pendiente de preparación; se rechazan bloqueos, tránsito, preparación distinta de EN_CAJA y pedidos activos duplicados. El ensamblaje no registra ventas, pagos ni movimientos físicos.

El pedido queda ligado a una reposición si se inicia desde su detalle. La preparación y el traslado continúan como operaciones distintas; una moto armada puede pasar directamente a la coordinación de traslado existente. La bandeja muestra los últimos 100 pedidos y permite filtrar por chasis, modelo, mecánico o estado.

## Bandeja personal y confirmación del mecánico

V51 vincula cada mecánico con una cuenta de usuario y conserva el destinatario en cada pedido. Moisés usa su cuenta de Almacén para sus funciones logísticas y recibe únicamente los ensamblajes asignados a su usuario. Un mecánico con rol Ensamblaje consulta sus propios pedidos sin recibir permisos de reposición o ventas. Facturación y Administración consultan el seguimiento general. Antes de enviar a otro mecánico debe existir una cuenta activa vinculada; crear una cuenta de Almacén o Ensamblaje con el nombre de usuario del catálogo la vincula automáticamente cuando está libre.

La tabla separa marca, modelo, color, chasis, fecha, mecánico, lectura, estado guardado e indicaciones. Ver pedido muestra esos datos y el historial. Abrirlo como destinatario guarda la primera lectura; Facturación no marca el pedido como leído por el mecánico. Ver no inicia el armado. La lista se consulta cada 10 segundos mientras la página está visible.

Los rótulos son En espera (PENDIENTE o EN_ESPERA), Armando (EN_PROCESO) y Armada (TERMINADO). Elegir una opción solo modifica la selección local. Guardar estado abre una confirmación con la unidad y el cambio; Armada exige una casilla explícita. Las solicitudes incluyen estado y versión revisados, por lo que repetir un envío antiguo no encadena avances. Corregir Armada o dejar En espera exige motivo y conserva el historial. Si ya se registró un traslado o existe otro pedido activo, la reapertura se bloquea para evitar inconsistencias. Un pedido no terminado permanece al día siguiente; no se reinicia ni se completa por fecha.

La opción Solicitudes de venta deja de mostrarse para Almacén y Ensamblaje, y la consulta HTTP exige permisos propios de Comercial o Facturación. Mantenimiento sigue fuera de lo implementado.
