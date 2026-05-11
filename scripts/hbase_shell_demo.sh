#!/bin/bash
# ══════════════════════════════════════════════════════════════════════════════
#  Script de comandos HBase Shell para demostración
#  ABP NoSQL - AED UT4 | CIFP Villa de Agüimes
#
#  Ejecutar dentro del contenedor:
#    docker exec -it flota-hbase hbase shell < scripts/hbase_shell_demo.sh
#
#  O interactivo:
#    docker exec -it flota-hbase hbase shell
# ══════════════════════════════════════════════════════════════════════════════

echo "=== DEMO HBase Shell - Telemetría de Flota ==="

# ── Listar tablas existentes ──────────────────────────────────────────────────
list

# ── Descripción de la tabla ───────────────────────────────────────────────────
describe 'telemetria_flota'

# ── Ver el número total de filas ──────────────────────────────────────────────
# Nota: en HBase no hay COUNT(*) eficiente; se usa un Scan con COUNTER
count 'telemetria_flota'

# ── Scan de las primeras 5 filas de CAMION/V101 ───────────────────────────────
scan 'telemetria_flota', {
  STARTROW => 'CAMION#V101#',
  FILTER => "PrefixFilter('CAMION#V101#')",
  LIMIT => 5
}

# ── Obtener el registro más reciente de un vehículo (primer row con prefijo) ──
scan 'telemetria_flota', {
  STARTROW => 'VAN#V203#',
  FILTER => "PrefixFilter('VAN#V203#')",
  LIMIT => 1
}

# ── Consulta estrella: velocidad > 100 usando SingleColumnValueFilter ─────────
# Nota: en HBase Shell los tipos de datos enteros se encodifican en bytes.
# Desde Java usamos Bytes.toBytes(int). En Shell usamos comparador de bytes.
scan 'telemetria_flota', {
  COLUMNS => ['posicion:vel'],
  FILTER => "SingleColumnValueFilter('posicion', 'vel', >, 'binary:\x00\x00\x00\x64')"
}
# 0x00000064 = 100 en big-endian int

# ── Ver una fila específica por Row Key ───────────────────────────────────────
# Sustituir el ROW KEY real de una fila existente:
# get 'telemetria_flota', 'CAMION#V101#9223372034707292615'

# ── Estadísticas de la tabla ──────────────────────────────────────────────────
# (Requiere que el servidor tenga habilitado el coprocessor Stats)
# status 'detailed'

exit
