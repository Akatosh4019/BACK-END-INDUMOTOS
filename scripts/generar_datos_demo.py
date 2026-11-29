"""Genera src/main/resources/db/demo/datos_demo.sql (datos ficticios del perfil demo).

Uso, desde la raíz del backend:  python scripts/generar_datos_demo.py src/main/resources/db/demo/datos_demo.sql
"""

def q(s):
    return "NULL" if s is None else "'" + str(s).replace("'", "''") + "'"

def U(user):
    if user == "@admin":
        return "v_admin"
    return f"(SELECT id_usuario FROM usuario WHERE nombre_usuario={q(user)})"

def S(code):
    return f"(SELECT id_ubicacion FROM ubicacion WHERE codigo={q(code)})"

def T(days, hours=0):
    """Momento relativo a la carga: hace `days` días (y horas)."""
    return f"(CURRENT_TIMESTAMP - interval '{days} days {hours} hours')"

out = []
w = out.append

# ------------------------------------------------------------------ Sedes
SEDES = [
    ("ATE_TIENDA", "Tienda Ate", "TIENDA", "Av. Nicolás Ayllón (referencia ficticia)"),
    ("SJL_TIENDA", "Tienda San Juan de Lurigancho", "TIENDA", "Av. Próceres (referencia ficticia)"),
    ("PURUCHUCO_TALLER", "Taller Puruchuco", "TALLER", "Junto al almacén (ficticio)"),
    ("ATE_DESPACHO", "Despacho Ate", "DESPACHO", "Zona de carga (ficticia)"),
]

# ------------------------------------------------------------------ Trabajadores (inventados)
# usuario, nombre, rol, dni, teléfono, correo, sede
USUARIOS = [
    ("rquispe", "Raúl Quispe Mamani", "ALMACEN", "70412358", "912 345 601", "rquispe@indumotos.test", "PURUCHUCO_ALM"),
    ("psalazar", "Pedro Salazar Huerta", "ALMACEN", "71523469", "912 345 602", None, "ATE_DESPACHO"),
    ("jflores", "Jorge Flores Díaz", "ENSAMBLAJE", "72634570", "912 345 603", None, "PURUCHUCO_TALLER"),
    ("lparedes", "Luis Paredes Chávez", "ENSAMBLAJE", "73745681", "912 345 604", None, "PURUCHUCO_ALM"),
    ("rhuaman", "Rosa Huamán Torres", "INVENTARIOS", "74856792", "912 345 605", "rhuaman@indumotos.test", None),
    ("mramos", "María Ramos Quispe", "COMERCIAL", "75967803", None, "mramos@indumotos.test", "PURUCHUCO_TIENDA"),
    ("dvargas", "Diego Vargas León", "COMERCIAL", "76078914", "912 345 607", "dvargas@indumotos.test", "ATE_TIENDA"),
    ("ksoto", "Karen Soto Ríos", "COMERCIAL", "77189025", "912 345 608", None, "SJL_TIENDA"),
    ("lcastro", "Lucía Castro Vega", "FACTURACION", "78290136", "912 345 609", "lcastro@indumotos.test", "PURUCHUCO_TIENDA"),
    ("arojas", "Andrés Rojas Peña", "FACTURACION", "79301247", "912 345 610", None, "ATE_TIENDA"),
    ("vitrina.puruchuco", "Mostrador Tienda Puruchuco", "VITRINA", None, None, None, "PURUCHUCO_TIENDA"),
    ("vitrina.ate", "Mostrador Tienda Ate", "VITRINA", None, None, None, "ATE_TIENDA"),
    ("egalvez", "Ernesto Gálvez Ruiz", "COMERCIAL", "70123456", "912 345 611", None, "SJL_TIENDA"),  # se desactiva
]
ROLES_TIENDA = {"COMERCIAL", "FACTURACION", "VITRINA"}

# ------------------------------------------------------------------ Catálogo
# marca, modelo, tipo, motorización, cc, km/gal, hp, W, autonomía, batería, carga h, transmisión, freno del., freno tras., garantía, destacado, descripción, colores
MODELOS = [
    ("Honda", "CB 190R", "Deportiva", "COMBUSTION", 184, 105, 16.4, None, None, None, None, "Mecánica de 5 velocidades",
     "Disco", "Disco", "2 años o 20 000 km", True, "Deportiva ágil para ciudad y carretera.",
     [("Rojo", "#C62828"), ("Negro", "#212121"), ("Azul", "#1565C0")]),
    ("Honda", "XR 150L", "Todo terreno", "COMBUSTION", 149, 115, 12.5, None, None, None, None, "Mecánica de 5 velocidades",
     "Disco", "Tambor", "2 años o 20 000 km", False, "Doble propósito, resistente para trocha.",
     [("Rojo", "#D32F2F"), ("Blanco", "#F5F5F5")]),
    ("Honda", "Wave 110S", "Semiautomática", "COMBUSTION", 109, 150, 8.3, None, None, None, None, "Semiautomática de 4 velocidades",
     "Tambor", "Tambor", "2 años o 20 000 km", False, "Económica para trabajo y reparto.",
     [("Rojo", "#B71C1C"), ("Negro", "#1B1B1B")]),
    ("Bajaj", "Pulsar NS 200", "Deportiva", "COMBUSTION", 199, 95, 23.5, None, None, None, None, "Mecánica de 6 velocidades",
     "Disco", "Disco", "2 años o 20 000 km", True, "La más potente de la tienda en su rango.",
     [("Rojo", "#C62828"), ("Gris", "#616161"), ("Azul", "#0D47A1")]),
    ("Bajaj", "Boxer 150", "Lineal", "COMBUSTION", 145, 140, 12.0, None, None, None, None, "Mecánica de 5 velocidades",
     "Tambor", "Tambor", "1 año o 15 000 km", False, "Robusta y de bajo consumo.",
     [("Negro", "#212121"), ("Rojo", "#C62828")]),
    ("Yamaha", "FZ 25", "Lineal", "COMBUSTION", 249, 100, 20.5, None, None, None, None, "Mecánica de 5 velocidades",
     "Disco", "Disco", "2 años o 25 000 km", True, "Naked de 250 cc cómoda para el día a día.",
     [("Negro", "#111111"), ("Azul", "#1E3A8A")]),
    ("Yamaha", "XTZ 125", "Todo terreno", "COMBUSTION", 124, 130, 10.0, None, None, None, None, "Mecánica de 5 velocidades",
     "Disco", "Tambor", "2 años o 20 000 km", False, "Liviana para caminos difíciles.",
     [("Negro", "#1A1A1A"), ("Blanco", "#FAFAFA")]),
    ("Ronco", "Fénix 150", "Lineal", "COMBUSTION", 149, 120, 11.5, None, None, None, None, "Mecánica de 5 velocidades",
     "Disco", "Tambor", "1 año o 12 000 km", False, "Modelo de ingreso con buen precio.",
     [("Rojo", "#E53935"), ("Negro", "#212121")]),
    ("Ronco", "Carguera 200", "Trimoto", "COMBUSTION", 197, 85, 14.0, None, None, None, None, "Mecánica de 5 velocidades con retro",
     "Tambor", "Tambor", "1 año o 12 000 km", False, "Trimoto de carga para negocio.",
     [("Azul", "#1565C0"), ("Rojo", "#C62828")]),
    ("Ronco", "E-Urban 3000", "Scooter", "ELECTRICA", None, None, None, 3000, 75, "Litio 72 V 30 Ah", 6, "Automática",
     "Disco", "Tambor", "1 año (batería 1 año)", True, "Scooter eléctrica silenciosa para la ciudad.",
     [("Blanco", "#F5F5F5"), ("Gris", "#757575")]),
]
CODIGO = {m[1]: i for i, m in enumerate(MODELOS)}

# ------------------------------------------------------------------ Guías y motos
GUIAS = [
    # número, hace días, cantidad, observación
    ("GR-2025-0412", 400, 12, "Lote del año pasado; todas vendidas (alimenta Reportes)."),
    ("GR-2026-0118", 75, 14, "Llegó completa. Dos cajas con cinta reforzada."),
    ("GR-2026-0153", 40, 12, "Llegó completa."),
    ("GR-2026-0187", 10, 10, "Llegó completa; pendiente armar parte del lote."),
]

# Cada moto: guía, modelo, color, destino final, preparación, venta (días atrás, tienda, importe) o None
M = []
def moto(guia, modelo, color, sede, prep, venta=None):
    M.append(dict(guia=guia, modelo=modelo, color=color, sede=sede, prep=prep, venta=venta))

# Lote vendido del año pasado (Reportes por mes y año)
for (mod, col, dias, tienda, precio) in [
    ("CB 190R", "Rojo", 330, "PURUCHUCO_TIENDA", 9800), ("Pulsar NS 200", "Gris", 300, "ATE_TIENDA", 11200),
    ("FZ 25", "Negro", 270, "PURUCHUCO_TIENDA", 14500), ("Boxer 150", "Negro", 240, "SJL_TIENDA", 6900),
    ("Wave 110S", "Rojo", 200, "SJL_TIENDA", 5900), ("XR 150L", "Rojo", 170, "ATE_TIENDA", 10400),
    ("Fénix 150", "Negro", 140, "PURUCHUCO_TIENDA", 5600), ("CB 190R", "Negro", 110, "ATE_TIENDA", 9800),
    ("E-Urban 3000", "Blanco", 80, "PURUCHUCO_TIENDA", 8900), ("Carguera 200", "Azul", 60, "SJL_TIENDA", 12800),
    ("Pulsar NS 200", "Rojo", 45, "PURUCHUCO_TIENDA", 11200), ("XTZ 125", "Negro", 35, "ATE_TIENDA", 9300)]:
    moto("GR-2025-0412", mod, col, tienda, "ARMADA", (dias, tienda, precio))

# GR-2026-0118 (hace 75 días): mayoría ya en tiendas
for (mod, col, sede, prep, venta) in [
    ("CB 190R", "Rojo", "PURUCHUCO_TIENDA", "ARMADA", (20, "PURUCHUCO_TIENDA", 9800)),
    ("CB 190R", "Azul", "PURUCHUCO_TIENDA", "ARMADA", None),
    ("Pulsar NS 200", "Azul", "PURUCHUCO_TIENDA", "ARMADA", None),   # garantía (bloqueada)
    ("FZ 25", "Azul", "ATE_TIENDA", "ARMADA", (12, "ATE_TIENDA", 14500)),
    ("FZ 25", "Negro", "ATE_TIENDA", "ARMADA", None),
    ("Boxer 150", "Rojo", "ATE_TIENDA", "ARMADA", None),
    ("Wave 110S", "Negro", "SJL_TIENDA", "ARMADA", (6, "SJL_TIENDA", 5900)),
    ("Wave 110S", "Rojo", "SJL_TIENDA", "ARMADA", None),
    ("XR 150L", "Blanco", "SJL_TIENDA", "ARMADA", None),
    ("E-Urban 3000", "Gris", "PURUCHUCO_TIENDA", "ARMADA", None),
    ("Carguera 200", "Rojo", "ATE_DESPACHO", "EN_CAJA", None),
    ("Fénix 150", "Rojo", "PURUCHUCO_TIENDA", "ARMADA", (2, "PURUCHUCO_TIENDA", 5600)),
    ("XTZ 125", "Blanco", "ATE_TIENDA", "ARMADA", None),
    ("Boxer 150", "Negro", "PURUCHUCO_ALM", "EN_CAJA", None)]:
    moto("GR-2026-0118", mod, col, sede, prep, venta)

# GR-2026-0153 (hace 40 días)
for (mod, col, sede, prep, venta) in [
    ("CB 190R", "Negro", "PURUCHUCO_TIENDA", "ARMADA", None),       # diferencia de datos pendiente
    ("Pulsar NS 200", "Rojo", "PURUCHUCO_TIENDA", "ARMADA", None),
    ("FZ 25", "Negro", "SJL_TIENDA", "ARMADA", None),
    ("XR 150L", "Rojo", "PURUCHUCO_TALLER", "EN_ENSAMBLAJE", None),
    ("XTZ 125", "Negro", "PURUCHUCO_TALLER", "EN_ENSAMBLAJE", None),
    ("Fénix 150", "Negro", "PURUCHUCO_ALM", "EN_ESPERA", None),
    ("Carguera 200", "Azul", "ATE_DESPACHO", "EN_CAJA", None),
    ("E-Urban 3000", "Blanco", "ATE_TIENDA", "ARMADA", None),
    ("Wave 110S", "Negro", "PURUCHUCO_ALM", "EN_CAJA", None),
    ("Boxer 150", "Rojo", "PURUCHUCO_ALM", "EN_CAJA", None),
    ("CB 190R", "Rojo", "PURUCHUCO_ALM", "ARMADA", None),            # en camino a SJL (envío abierto)
    ("Pulsar NS 200", "Gris", "PURUCHUCO_ALM", "ARMADA", None)]:      # en camino a SJL (envío abierto)
    moto("GR-2026-0153", mod, col, sede, prep, venta)

# GR-2026-0187 (hace 10 días): casi todo en almacén
for (mod, col, sede, prep) in [
    ("CB 190R", "Rojo", "PURUCHUCO_ALM", "EN_CAJA"),     # asignada a solicitud en preparación
    ("FZ 25", "Negro", "PURUCHUCO_ALM", "EN_ENSAMBLAJE"),  # asignada a solicitud en preparación
    ("CB 190R", "Azul", "PURUCHUCO_ALM", "EN_CAJA"),
    ("Pulsar NS 200", "Azul", "PURUCHUCO_ALM", "EN_CAJA"),
    ("XR 150L", "Blanco", "PURUCHUCO_ALM", "EN_CAJA"),
    ("Wave 110S", "Rojo", "PURUCHUCO_ALM", "EN_CAJA"),
    ("Fénix 150", "Rojo", "PURUCHUCO_ALM", "EN_CAJA"),
    ("E-Urban 3000", "Gris", "PURUCHUCO_ALM", "EN_CAJA"),
    ("XTZ 125", "Blanco", "PURUCHUCO_TALLER", "EN_ENSAMBLAJE"),
    ("Boxer 150", "Negro", "PURUCHUCO_ALM", "EN_CAJA")]:
    moto("GR-2026-0187", mod, col, sede, prep)

GUIA_DIAS = {g[0]: g[1] for g in GUIAS}
for i, m in enumerate(M, start=1):
    m["n"] = i
    m["chasis"] = f"LXDM26{chr(65 + (i % 20))}{i:010d}"[:17]
    m["motor"] = f"MT{(i * 7919) % 1000000:06d}{i:03d}"
    m["dua"] = "118-2025-10-04120" if m["guia"] == "GR-2025-0412" else f"118-2026-10-{GUIA_DIAS[m['guia']] * 911 % 1000000:06d}"
    m["item"] = str(sum(1 for x in M[:i] if x["guia"] == m["guia"]))

def C(n):
    """Id de la moto n del lote demo."""
    return f"(SELECT id_motocicleta FROM motocicleta WHERE chasis_completo={q(M[n - 1]['chasis'])})"

def find(guia, modelo, color, k=1):
    hits = [m["n"] for m in M if m["guia"] == guia and m["modelo"] == modelo and m["color"] == color]
    return hits[k - 1]

# ------------------------------------------------------------------ SQL
w("-- Datos de demostración de Indumotos (perfil demo). Todo es ficticio: personas, documentos, guías, chasis y ventas.")
w("-- Generado por un script; se carga una sola vez en una base nueva (si ya existe la guía GR-2026-0118, no hace nada).")
w("-- Requiere: el administrador (indumotos.demo_admin) y el hash de la contraseña común (indumotos.demo_clave_hash).")
w("DO $demo$")
w("DECLARE")
w("    v_admin bigint;")
w("    v_sol bigint;")
w("    v_sv bigint;")
w("BEGIN")
w("    IF EXISTS (SELECT 1 FROM llegada WHERE numero_guia='GR-2026-0118') THEN")
w("        RAISE NOTICE 'Datos demo ya cargados';")
w("        RETURN;")
w("    END IF;")
w("    SELECT id_usuario INTO v_admin FROM usuario WHERE nombre_usuario=current_setting('indumotos.demo_admin');")
w("    IF v_admin IS NULL OR coalesce(current_setting('indumotos.demo_clave_hash', true), '') = '' THEN")
w("        RAISE NOTICE 'Datos demo omitidos: falta el administrador o DEMO_USUARIOS_CLAVE';")
w("        RETURN;")
w("    END IF;")
w("    UPDATE usuario SET nombre_completo='Patricia Medina Salas', tipo_documento='DNI', documento='40112233', "
  "telefono='912 345 600', correo='admin@indumotos.test' WHERE id_usuario=v_admin AND nombre_completo='Administrador inicial';")
w("")
w("    -- Sedes")
for c, n, t, r in SEDES:
    w(f"    INSERT INTO ubicacion(codigo,nombre,tipo,referencia) VALUES ({q(c)},{q(n)},{q(t)},{q(r)}) ON CONFLICT DO NOTHING;")
w("")
w("    -- Trabajadores (contraseña común de demo; no deben cambiarla al ingresar)")
for (u, n, rol, dni, tel, mail, sede) in USUARIOS:
    w(f"    INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash,tipo_documento,documento,telefono,correo,id_creador,creado_en)"
      f" SELECT id_rol,{q(n)},{q(u)},current_setting('indumotos.demo_clave_hash'),{q('DNI' if dni else None)},{q(dni)},{q(tel)},{q(mail)},v_admin,{T(90)}"
      f" FROM rol WHERE codigo={q(rol)} ON CONFLICT DO NOTHING;")
    if sede:
        w(f"    INSERT INTO usuario_sede(id_usuario,id_ubicacion,principal,id_asignador) VALUES ({U(u)},{S(sede)},true,v_admin) ON CONFLICT DO NOTHING;")
        if rol in ROLES_TIENDA:
            w(f"    INSERT INTO usuario_tienda(id_usuario,id_tienda,id_asignador) VALUES ({U(u)},{S(sede)},v_admin) ON CONFLICT DO NOTHING;")
w(f"    UPDATE usuario SET estado='INACTIVO', actualizado_en={T(15)} WHERE nombre_usuario='egalvez';")
w(f"    INSERT INTO usuario_estado_evento(id_usuario,estado_anterior,estado_nuevo,motivo,id_actor,registrado_en)"
  f" VALUES ({U('egalvez')},'ACTIVO','INACTIVO','Dejó la empresa a fin de mes',v_admin,{T(15)});")
w(f"    INSERT INTO solicitud_acceso(id_usuario,solicitada_en) VALUES ({U('ksoto')},{T(0, 3)});")
w("")
w("    -- Tipos y modelos del catálogo con ficha técnica")
w("    INSERT INTO catalogo_tipo(nombre,icono,orden) VALUES ('Scooter','bike',2) ON CONFLICT DO NOTHING;")
for i, (marca, mod, tipo, mot, cc, kmg, hp, wt, aut, bat, carga, trans, fd, ft, gar, dest, desc, colores) in enumerate(MODELOS):
    w(f"    INSERT INTO catalogo_modelo(marca,modelo,descripcion,motorizacion,id_tipo,cilindrada_cc,rendimiento_km_gal,potencia_hp,"
      f"potencia_w,autonomia_km,bateria,tiempo_carga_h,transmision,freno_delantero,freno_trasero,garantia,destacado,orden)"
      f" VALUES ({q(marca)},{q(mod)},{q(desc)},{q(mot)},(SELECT id_tipo FROM catalogo_tipo WHERE lower(nombre)=lower({q(tipo)})),"
      f"{cc if cc else 'NULL'},{kmg if kmg else 'NULL'},{hp if hp else 'NULL'},{wt if wt else 'NULL'},{aut if aut else 'NULL'},"
      f"{q(bat)},{carga if carga else 'NULL'},{q(trans)},{q(fd)},{q(ft)},{q(gar)},{str(dest).lower()},{i})"
      f" ON CONFLICT DO NOTHING;")
    for col, hx in colores:
        w(f"    INSERT INTO catalogo_motocicleta(marca,modelo,color,color_hex,id_creador) VALUES ({q(marca)},{q(mod)},{q(col)},{q(hx)},v_admin)"
          f" ON CONFLICT DO NOTHING;")
w("")
w("    -- Guías confirmadas y sus motos (recibidas en el Almacén Puruchuco)")
for (num, dias, cant, obs) in GUIAS:
    w(f"    INSERT INTO llegada(numero_guia,fecha_llegada,id_receptor,cantidad_declarada,cantidad_recibida,observacion,estado_registro,id_almacen_recepcion)"
      f" VALUES ({q(num)},{T(dias)},{U('rquispe')},{cant},{cant},{q(obs)},'CONFIRMADA',{S('PURUCHUCO_ALM')});")
    w(f"    INSERT INTO registro_guia(id_llegada,terminado_en,terminado_por) SELECT id_llegada,{T(dias - 1 if dias > 1 else 0)},{U('rhuaman')} FROM llegada WHERE numero_guia={q(num)};")
MARCA = {m[1]: m[0] for m in MODELOS}
for m in M:
    dias = GUIA_DIAS[m["guia"]]
    w(f"    INSERT INTO motocicleta(id_llegada,marca,modelo,color,chasis_completo,numero_motor,dua,item_dua,id_creador,creado_en)"
      f" SELECT id_llegada,{q(MARCA[m['modelo']])},{q(m['modelo'])},{q(m['color'])},{q(m['chasis'])},{q(m['motor'])},{q(m['dua'])},{q(m['item'])},"
      f"{U('rhuaman')},{T(dias - 1 if dias > 1 else 0)} FROM llegada WHERE numero_guia={q(m['guia'])};")
    # Ubicación inicial en el almacén al registrar la guía
    w(f"    INSERT INTO movimiento_motocicleta(id_motocicleta,tipo,id_destino,id_registrador,ocurrido_en,observacion)"
      f" VALUES ({C(m['n'])},'UBICACION',{S('PURUCHUCO_ALM')},{U('rhuaman')},{T(dias - 1 if dias > 1 else 0)},'Ubicación al registrar la guía');")
    w(f"    INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor,fecha)"
      f" VALUES ({C(m['n'])},'EN_CAJA','Recibida en caja',{U('rquispe')},{T(dias - 1 if dias > 1 else 0)});")
    sede = m["sede"]
    if m["venta"]:
        sede = m["venta"][1]
    if sede != "PURUCHUCO_ALM":
        hace = (m["venta"][0] + 3) if m["venta"] else max(1, dias - 5)
        hace = min(hace, dias - 1) if dias > 1 else 0
        if m["prep"] == "ARMADA":
            w(f"    INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor,fecha)"
              f" VALUES ({C(m['n'])},'ARMADA','Armada en el taller',{U('jflores')},{T(hace, 4)});")
        elif m["prep"] == "EN_ENSAMBLAJE":
            w(f"    INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor,fecha)"
              f" VALUES ({C(m['n'])},'EN_ENSAMBLAJE','En armado',{U('jflores')},{T(hace, 2)});")
        actor = "psalazar" if sede == "ATE_DESPACHO" else "rquispe"
        w(f"    INSERT INTO movimiento_motocicleta(id_motocicleta,tipo,id_origen,id_destino,id_registrador,ocurrido_en,observacion)"
          f" VALUES ({C(m['n'])},'TRASLADO',{S('PURUCHUCO_ALM')},{S(sede)},{U(actor)},{T(hace)},'Traslado registrado');")
    elif m["prep"] in ("EN_ESPERA", "ARMADA", "EN_ENSAMBLAJE"):
        w(f"    INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor,fecha)"
          f" VALUES ({C(m['n'])},{q(m['prep'])},'Actualizado en almacén',{U('lparedes')},{T(max(0, dias - 3), 1)});")
    if m["venta"]:
        d, tienda, precio = m["venta"]
        fact = "lcastro" if tienda == "PURUCHUCO_TIENDA" else "arojas"
        w(f"    INSERT INTO venta_motocicleta(id_motocicleta,id_tienda,id_registrador,referencia_comprobante,referencia_pago,importe,vendida_en)"
          f" VALUES ({C(m['n'])},{S(tienda)},{U(fact)},{q('B001-%06d' % (m['n'] * 37))},{q('OP-%08d' % (m['n'] * 7331))},{precio},{T(d)});")

w("")
w("    -- Disponibilidad: una moto en garantía (bloqueada) y otra rehabilitada")
garantia = find("GR-2026-0118", "Pulsar NS 200", "Azul")
w(f"    INSERT INTO disponibilidad_evento(id_motocicleta,estado,motivo,id_registrador,registrado_en)"
  f" VALUES ({C(garantia)},'BLOQUEADA','Garantía: ruido en la caja de cambios, en revisión técnica',{U('lcastro')},{T(4)});")
rehab = find("GR-2026-0118", "Boxer 150", "Rojo")
w(f"    INSERT INTO disponibilidad_evento(id_motocicleta,estado,motivo,id_registrador,registrado_en)"
  f" VALUES ({C(rehab)},'BLOQUEADA','Raspón en el tanque, se pide repintado',{U('arojas')},{T(20)});")
w(f"    INSERT INTO disponibilidad_evento(id_motocicleta,estado,motivo,id_registrador,registrado_en)"
  f" VALUES ({C(rehab)},'HABILITADA','Repintado y revisado',{U('arojas')},{T(14)});")
w("")
w("    -- Diferencias de datos: una pendiente (moto en revisión) y una resuelta")
dif = find("GR-2026-0153", "CB 190R", "Negro")
w(f"    INSERT INTO diferencia_datos(id_motocicleta,campo,valor_observado,descripcion,id_reportante,reportada_en)"
  f" VALUES ({C(dif)},'numeroMotor','MT-NO-COINCIDE','El número de motor de la placa no coincide con la ficha',{U('lcastro')},{T(1, 5)});")
res = find("GR-2026-0118", "FZ 25", "Negro")
w(f"    INSERT INTO diferencia_datos(id_motocicleta,campo,valor_observado,descripcion,id_reportante,reportada_en,estado,"
  f"valor_anterior,valor_corregido,fuente,resolucion,id_resolutor,resuelta_en)"
  f" VALUES ({C(res)},'color','Azul','En tienda se ve azul oscuro',{U('arojas')},{T(30)},'RESUELTA','Negro','Negro','Reporte DUA',"
  f"'La DUA declara negro; se mantiene el dato declarado',{U('rhuaman')},{T(29)});")

w("")
w("    -- Solicitudes de ensamblaje (Comercial pide modelo y color para su tienda)")
def sol(solicitante, destino, dias, obs, lineas, eventos, unidades=(), envio=None):
    w(f"    INSERT INTO solicitud_ensamblaje(id_solicitante,id_destino,creada_en,observacion) VALUES ({U(solicitante)},{S(destino)},{T(dias)},{q(obs)})"
      f" RETURNING id_solicitud INTO v_sol;")
    for (mod, col, cant) in lineas:
        w(f"    INSERT INTO solicitud_ensamblaje_detalle(id_solicitud,marca,modelo,color,cantidad) VALUES (v_sol,{q(MARCA[mod])},{q(mod)},{q(col)},{cant});")
    for (estado, actor, hace, motivo) in eventos:
        if estado in ("EN_PREPARACION", "ATENDIDA"):
            # Facturación envía la reposición a Almacén antes de prepararla (regla de la base de datos).
            w(f"    UPDATE solicitud_ensamblaje SET enviada_almacen_en={T(*hace)}, id_coordinador=v_admin WHERE id_solicitud=v_sol AND enviada_almacen_en IS NULL;")
        w(f"    INSERT INTO solicitud_ensamblaje_evento(id_solicitud,estado,id_registrador,registrado_en,motivo) VALUES (v_sol,{q(estado)},{U(actor)},{T(*hace)},{q(motivo)});")
    for (n, actor, hace) in unidades:
        mod, col = M[n - 1]["modelo"], M[n - 1]["color"]
        w(f"    INSERT INTO solicitud_ensamblaje_unidad(id_detalle,id_motocicleta,id_asignador,asociada_en)"
          f" SELECT id_detalle,{C(n)},{U(actor)},{T(*hace)} FROM solicitud_ensamblaje_detalle WHERE id_solicitud=v_sol AND modelo={q(mod)} AND color={q(col)};")
    if envio:
        for (n, origen, dest, hace_d, recibido) in envio:
            if recibido:
                w(f"    INSERT INTO envio_solicitud_motocicleta(id_solicitud,id_motocicleta,id_origen,id_destino,despachado_por,despachado_en,recibido_por,recibido_en)"
                  f" VALUES (v_sol,{C(n)},{S(origen)},{S(dest)},{U('rquispe')},{T(hace_d)},{U(recibido)},{T(hace_d - 1)});")
            else:
                w(f"    INSERT INTO envio_solicitud_motocicleta(id_solicitud,id_motocicleta,id_origen,id_destino,despachado_por,despachado_en)"
                  f" VALUES (v_sol,{C(n)},{S(origen)},{S(dest)},{U('rquispe')},{T(0, hace_d)});")

# 1. Pendiente
sol("dvargas", "ATE_TIENDA", 1, "Clientes preguntan por la CB 190R roja", [("CB 190R", "Rojo", 2), ("FZ 25", "Negro", 1)],
    [("PENDIENTE", "dvargas", (1, 0), None)])
# 2. En preparación con unidades asignadas
sol("mramos", "PURUCHUCO_TIENDA", 3, "Reponer exhibición", [("CB 190R", "Rojo", 1), ("FZ 25", "Negro", 1)],
    [("PENDIENTE", "mramos", (3, 0), None), ("EN_PREPARACION", "rquispe", (2, 0), None)],
    unidades=[(find("GR-2026-0187", "CB 190R", "Rojo"), "rquispe", (2, 0)), (find("GR-2026-0187", "FZ 25", "Negro"), "rquispe", (2, 0))])
# 3. Atendida y en camino (envío abierto)
cbr = find("GR-2026-0153", "CB 190R", "Rojo"); ns = find("GR-2026-0153", "Pulsar NS 200", "Gris")
sol("ksoto", "SJL_TIENDA", 6, "Para la campaña de fin de mes", [("CB 190R", "Rojo", 1), ("Pulsar NS 200", "Gris", 1)],
    [("PENDIENTE", "ksoto", (6, 0), None), ("EN_PREPARACION", "rquispe", (5, 0), None), ("ATENDIDA", "rquispe", (1, 0), None)],
    unidades=[(cbr, "rquispe", (5, 0)), (ns, "rquispe", (5, 0))],
    envio=[(cbr, "PURUCHUCO_ALM", "SJL_TIENDA", 3, None), (ns, "PURUCHUCO_ALM", "SJL_TIENDA", 3, None)])
# 4. Rechazada
sol("dvargas", "ATE_TIENDA", 12, None, [("Carguera 200", "Rojo", 2)],
    [("PENDIENTE", "dvargas", (12, 0), None), ("RECHAZADA", "rquispe", (11, 0), "Las Carguera rojas en stock ya están comprometidas para despacho en caja")])
# 5. Anulada por quien la pidió
sol("mramos", "PURUCHUCO_TIENDA", 9, "Pedido duplicado", [("Wave 110S", "Negro", 1)],
    [("PENDIENTE", "mramos", (9, 0), None), ("ANULADA", "mramos", (9, -2), "La registré dos veces por error")])

w("")
w("    -- Solicitudes de venta (el vendedor pide una moto concreta; Facturación atiende)")
def sv(moto_n, vendedor, tienda, estado, req, obs, dias, eventos, responsable=None):
    w(f"    INSERT INTO solicitud_venta(id_motocicleta,id_solicitante,id_responsable,estado,requiere_armado,observacion,creada_en,actualizada_en,id_tienda)"
      f" VALUES ({C(moto_n)},{U(vendedor)},{U(responsable) if responsable else 'NULL'},{q(estado)},{str(req).lower()},{q(obs)},{T(dias)},{T(eventos[-1][2][0], eventos[-1][2][1])},{S(tienda)})"
      f" RETURNING id_solicitud INTO v_sv;")
    for (est, actor, hace, motivo) in eventos:
        w(f"    INSERT INTO solicitud_venta_evento(id_solicitud,estado,motivo,id_actor,fecha) VALUES (v_sv,{q(est)},{q(motivo)},{U(actor)},{T(*hace)});")

cb_azul = find("GR-2026-0118", "CB 190R", "Azul")
sv(cb_azul, "mramos", "PURUCHUCO_TIENDA", "PENDIENTE", False, "Cliente vuelve el sábado con su DNI", 0,
   [("PENDIENTE", "mramos", (0, 5), "Solicitud enviada a Facturación")])
sv(cb_azul, "ksoto", "SJL_TIENDA", "PENDIENTE", True, "La quiere armada", 0,
   [("PENDIENTE", "ksoto", (0, 2), "Solicitud enviada a Facturación")])
fz = find("GR-2026-0118", "FZ 25", "Negro")
sv(fz, "dvargas", "ATE_TIENDA", "EN_ATENCION", False, "Pagará con transferencia", 2,
   [("PENDIENTE", "dvargas", (2, 0), "Solicitud enviada a Facturación"), ("EN_ATENCION", "arojas", (1, 20), "Verificando el pago")],
   responsable="arojas")
xtz = find("GR-2026-0118", "XTZ 125", "Blanco")
sv(xtz, "dvargas", "ATE_TIENDA", "CANCELACION_SOLICITADA", False, None, 4,
   [("PENDIENTE", "dvargas", (4, 0), "Solicitud enviada a Facturación"), ("EN_ATENCION", "arojas", (3, 22), "Atendiendo"),
    ("CANCELACION_SOLICITADA", "dvargas", (3, 2), "El cliente eligió otro modelo")], responsable="arojas")
fenix = find("GR-2026-0118", "Fénix 150", "Rojo")
sv(fenix, "mramos", "PURUCHUCO_TIENDA", "VENDIDA", False, None, 3,
   [("PENDIENTE", "mramos", (3, 0), "Solicitud enviada a Facturación"), ("EN_ATENCION", "lcastro", (2, 23), "Atendiendo"),
    ("VENDIDA", "lcastro", (2, 0), "Venta registrada con boleta")], responsable="lcastro")
emoto = find("GR-2026-0118", "E-Urban 3000", "Gris")
sv(emoto, "mramos", "PURUCHUCO_TIENDA", "RECHAZADA", False, None, 7,
   [("PENDIENTE", "mramos", (7, 0), "Solicitud enviada a Facturación"), ("RECHAZADA", "lcastro", (6, 20), "El cliente no completó el pago")],
   responsable="lcastro")
boxer = find("GR-2026-0118", "Boxer 150", "Rojo")
sv(boxer, "dvargas", "ATE_TIENDA", "CANCELADA", False, None, 8,
   [("PENDIENTE", "dvargas", (8, 0), "Solicitud enviada a Facturación"), ("CANCELADA", "dvargas", (7, 22), "El cliente desistió")])
wave = find("GR-2026-0118", "Wave 110S", "Rojo")
sv(wave, "ksoto", "SJL_TIENDA", "PENDIENTE", False, "El cliente la recoge el lunes", 1,
   [("PENDIENTE", "ksoto", (1, 0), "Solicitud enviada a Facturación")])

w("")
w("    -- Historial de contraseñas (sin la contraseña): una cambiada en Mi perfil")
w(f"    INSERT INTO bitacora_cambio(entidad,entidad_id,accion,datos_despues,actor,registrado_en)"
  f" VALUES ('usuario',{U('mramos')},'CLAVE','{{\"origen\": \"PERFIL\"}}'::jsonb,'mramos',{T(20)});")
w("")
w("    -- Dos guías pendientes de registrar (con foto) para practicar el registro y la lectura automática")
for num, cant in (("GUIA-DEMO-001", 2), ("GUIA-DEMO-002", 3)):
    w(f"    INSERT INTO llegada(numero_guia,id_receptor,cantidad_declarada,cantidad_recibida,observacion)"
      f" SELECT {q(num)},{U('rquispe')},{cant},{cant},'Guía ficticia para practicar el registro'"
      f" WHERE NOT EXISTS (SELECT 1 FROM llegada WHERE numero_guia={q(num)});")
w("END")
w("$demo$;")

import sys
open(sys.argv[1], "w", encoding="utf-8", newline="\r\n").write("\n".join(out) + "\n")
print(len(M), "motos;", len(out), "líneas")
