package com.flota.hbase;

import com.flota.model.TelemetriaEvento;
import org.apache.hadoop.hbase.CompareOperator;
import org.apache.hadoop.hbase.client.*;
import org.apache.hadoop.hbase.filter.*;
import org.apache.hadoop.hbase.util.Bytes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * DAO (Data Access Object) para las operaciones CRUD y consultas avanzadas
 * sobre la tabla telemetria_flota en HBase.
 */
public class TelemetriaDAO {

    private static final Logger logger = LoggerFactory.getLogger(TelemetriaDAO.class);

    // ── Bytes de los nombres de column families ────────────────────────────────
    private static final byte[] CF_POSICION = Bytes.toBytes(HBaseConexion.CF_POSICION);
    private static final byte[] CF_ESTADO   = Bytes.toBytes(HBaseConexion.CF_ESTADO);
    private static final byte[] CF_INFO     = Bytes.toBytes(HBaseConexion.CF_INFO);

    // ── Bytes de las columnas ─────────────────────────────────────────────────
    private static final byte[] COL_LAT         = Bytes.toBytes(HBaseConexion.COL_LAT);
    private static final byte[] COL_LON         = Bytes.toBytes(HBaseConexion.COL_LON);
    private static final byte[] COL_ALT         = Bytes.toBytes(HBaseConexion.COL_ALT);
    private static final byte[] COL_VEL         = Bytes.toBytes(HBaseConexion.COL_VEL);
    private static final byte[] COL_COMBUSTIBLE = Bytes.toBytes(HBaseConexion.COL_COMBUSTIBLE);
    private static final byte[] COL_TEMP_MOTOR  = Bytes.toBytes(HBaseConexion.COL_TEMP_MOTOR);
    private static final byte[] COL_RPM         = Bytes.toBytes(HBaseConexion.COL_RPM);
    private static final byte[] COL_ALERTA      = Bytes.toBytes(HBaseConexion.COL_ALERTA);
    private static final byte[] COL_CONDUCTOR   = Bytes.toBytes(HBaseConexion.COL_CONDUCTOR_ID);
    private static final byte[] COL_RUTA        = Bytes.toBytes(HBaseConexion.COL_RUTA_ID);
    private static final byte[] COL_MODELO      = Bytes.toBytes(HBaseConexion.COL_MODELO);

    // ==========================================================================
    //  CREATE - Insertar un evento de telemetría
    // ==========================================================================
    /**
     * Inserta un evento de telemetría en HBase.
     * El Row Key se construye automáticamente con timestamp reverso.
     *
     * @param evento  Objeto TelemetriaEvento con todos los datos del vehículo.
     */
    public void insertar(TelemetriaEvento evento) throws IOException {
        String rowKey = RowKeyUtil.construir(
                evento.getTipoVehiculo(),
                evento.getIdVehiculo(),
                evento.getTimestamp()
        );

        Put put = new Put(Bytes.toBytes(rowKey));

        // CF: posicion
        put.addColumn(CF_POSICION, COL_LAT, Bytes.toBytes(evento.getLat()));
        put.addColumn(CF_POSICION, COL_LON, Bytes.toBytes(evento.getLon()));
        put.addColumn(CF_POSICION, COL_ALT, Bytes.toBytes(evento.getAlt()));
        put.addColumn(CF_POSICION, COL_VEL, Bytes.toBytes(evento.getVel()));

        // CF: estado
        put.addColumn(CF_ESTADO, COL_COMBUSTIBLE, Bytes.toBytes(evento.getCombustible()));
        put.addColumn(CF_ESTADO, COL_TEMP_MOTOR,  Bytes.toBytes(evento.getTempMotor()));
        put.addColumn(CF_ESTADO, COL_RPM,         Bytes.toBytes(evento.getRpm()));
        String alerta = evento.getAlerta() != null ? evento.getAlerta() : "OK";
        put.addColumn(CF_ESTADO, COL_ALERTA,      Bytes.toBytes(alerta));

        // CF: info (metadatos estáticos)
        if (evento.getConductorId() != null)
            put.addColumn(CF_INFO, COL_CONDUCTOR, Bytes.toBytes(evento.getConductorId()));
        if (evento.getRutaId() != null)
            put.addColumn(CF_INFO, COL_RUTA,      Bytes.toBytes(evento.getRutaId()));
        if (evento.getModelo() != null)
            put.addColumn(CF_INFO, COL_MODELO,    Bytes.toBytes(evento.getModelo()));

        try (Table tabla = HBaseConexion.getInstance().getTabla()) {
            tabla.put(put);
        }
        logger.debug("Evento insertado → RowKey: {}", rowKey);
    }

    /**
     * Inserción en lote (batch) para mayor rendimiento.
     * Ideal para el script de ingesta masiva.
     */
    public void insertarLote(List<TelemetriaEvento> eventos) throws IOException {
        List<Put> puts = new ArrayList<>();

        for (TelemetriaEvento evento : eventos) {
            String rowKey = RowKeyUtil.construir(
                    evento.getTipoVehiculo(), evento.getIdVehiculo(), evento.getTimestamp());

            Put put = new Put(Bytes.toBytes(rowKey));
            put.addColumn(CF_POSICION, COL_LAT, Bytes.toBytes(evento.getLat()));
            put.addColumn(CF_POSICION, COL_LON, Bytes.toBytes(evento.getLon()));
            put.addColumn(CF_POSICION, COL_ALT, Bytes.toBytes(evento.getAlt()));
            put.addColumn(CF_POSICION, COL_VEL, Bytes.toBytes(evento.getVel()));
            put.addColumn(CF_ESTADO, COL_COMBUSTIBLE, Bytes.toBytes(evento.getCombustible()));
            put.addColumn(CF_ESTADO, COL_TEMP_MOTOR,  Bytes.toBytes(evento.getTempMotor()));
            put.addColumn(CF_ESTADO, COL_RPM,         Bytes.toBytes(evento.getRpm()));
            String alerta = evento.getAlerta() != null ? evento.getAlerta() : "OK";
            put.addColumn(CF_ESTADO, COL_ALERTA,      Bytes.toBytes(alerta));
            if (evento.getConductorId() != null)
                put.addColumn(CF_INFO, COL_CONDUCTOR, Bytes.toBytes(evento.getConductorId()));
            if (evento.getRutaId() != null)
                put.addColumn(CF_INFO, COL_RUTA,      Bytes.toBytes(evento.getRutaId()));
            if (evento.getModelo() != null)
                put.addColumn(CF_INFO, COL_MODELO,    Bytes.toBytes(evento.getModelo()));

            puts.add(put);
        }

        try (Table tabla = HBaseConexion.getInstance().getTabla()) {
            tabla.put(puts);
        }
        logger.info("Lote de {} eventos insertado.", puts.size());
    }

    // ==========================================================================
    //  READ - Consulta 1: Últimos N registros de un vehículo
    // ==========================================================================
    /**
     * Obtiene los últimos N registros de telemetría de un vehículo específico.
     * Aprovecha el Row Key con timestamp reverso para que el Scan
     * devuelva los más recientes primero.
     *
     * @param tipoVehiculo  Tipo del vehículo (CAMION, VAN, MOTO).
     * @param idVehiculo    ID del vehículo (V101, V204...).
     * @param limite        Número máximo de registros a devolver.
     * @return              Lista de eventos ordenados del más reciente al más antiguo.
     */
    public List<TelemetriaEvento> obtenerUltimosRegistros(
            String tipoVehiculo, String idVehiculo, int limite) throws IOException {

        List<TelemetriaEvento> resultados = new ArrayList<>();

        String prefijo = RowKeyUtil.prefijoPorVehiculo(tipoVehiculo, idVehiculo);

        // PrefixFilter garantiza que solo escaneamos filas con ese prefijo exacto
        PrefixFilter filtro = new PrefixFilter(Bytes.toBytes(prefijo));

        Scan scan = new Scan()
                .withStartRow(Bytes.toBytes(prefijo))
                .setFilter(filtro)
                .setLimit(limite)
                .setCaching(limite);            // Pre-fetch en el cliente

        try (Table tabla = HBaseConexion.getInstance().getTabla();
             ResultScanner scanner = tabla.getScanner(scan)) {

            for (Result result : scanner) {
                resultados.add(mapearResultado(result));
            }
        }

        logger.info("Consulta 1 → {} registros obtenidos para {}/{}", resultados.size(), tipoVehiculo, idVehiculo);
        return resultados;
    }

    // ==========================================================================
    //  READ - Consulta 2: Vehículos con velocidad > umbral en la última hora
    // ==========================================================================

    /**
     * Consulta avanzada:
     * Busca todos los registros de la última hora donde la velocidad
     * supere el umbral indicado.
     *
     * Técnica: Scan con FilterList que combina:
     *   1. SingleColumnValueFilter sobre vel para comparar > umbral
     *   2. Los timestamps de HBase para limitar a la ventana temporal
     *
     * @param umbralVelocidad  Velocidad mínima en km/h (ej. 100).
     * @param minutosAtras     Ventana temporal hacia atrás (ej. 60 para 1 hora).
     * @return                 Lista de eventos que cumplen el criterio.
     */
    public List<TelemetriaEvento> buscarVelocidadSuperior(int umbralVelocidad, int minutosAtras) throws IOException {
        List<TelemetriaEvento> resultados = new ArrayList<>();

        long ahora      = System.currentTimeMillis();
        long inicio     = ahora - (minutosAtras * 60_000L);

        // Timestamps reversos: dado que el Row Key usa timestamp_reverso,
        // el tiempo MÁS RECIENTE tiene el valor MENOR en el Row Key.
        // El scan va de TS_reverso(ahora) a TS_reverso(inicio)
        long tsRevAhora  = RowKeyUtil.timestampReverso(ahora);
        long tsRevInicio = RowKeyUtil.timestampReverso(inicio);

        // Filtro por velocidad superior al umbral
        SingleColumnValueFilter filtroVelocidad = new SingleColumnValueFilter(
                CF_POSICION,
                COL_VEL,
                CompareOperator.GREATER,
                Bytes.toBytes(umbralVelocidad)
        );
        // Excluir filas sin la columna vel
        filtroVelocidad.setFilterIfMissing(true);

        // El Scan con timestamp range limita a la ventana temporal
        // Nota: HBase filtra por el timestamp de la celda, no del Row Key.
        // Usamos también el rango de Row Keys como optimización.
        Scan scan = new Scan()
                .setFilter(filtroVelocidad)
                // Ventana temporal en el timestamp de celda
                .setTimeRange(inicio, ahora + 1)
                .setCaching(100);

        try (Table tabla = HBaseConexion.getInstance().getTabla();
             ResultScanner scanner = tabla.getScanner(scan)) {

            for (Result result : scanner) {
                if (!result.isEmpty()) {
                    resultados.add(mapearResultado(result));
                }
            }
        }

        logger.info("Consulta 2 → {} vehículos con vel>{} en los últimos {} min.",
                resultados.size(), umbralVelocidad, minutosAtras);
        return resultados;
    }

    // ==========================================================================
    //  READ - Último estado conocido de toda la flota
    // ==========================================================================

    /**
     * Obtiene el registro más reciente de cada vehículo de la flota.
     * Para cada vehículo, aprovecha el timestamp reverso: el primer resultado
     * del Scan con prefijo es siempre el más reciente.
     *
     * @param vehiculos  Lista de pares [tipo, id] de la flota completa.
     * @return           Lista con el último estado de cada vehículo.
     */
    public List<TelemetriaEvento> obtenerUltimoEstadoFlota(List<String[]> vehiculos) throws IOException {
        List<TelemetriaEvento> estados = new ArrayList<>();

        try (Table tabla = HBaseConexion.getInstance().getTabla()) {
            for (String[] v : vehiculos) {
                String prefijo = RowKeyUtil.prefijoPorVehiculo(v[0], v[1]);

                Scan scan = new Scan()
                        .withStartRow(Bytes.toBytes(prefijo))
                        .setFilter(new PrefixFilter(Bytes.toBytes(prefijo)))
                        // Solo el más reciente
                        .setLimit(1);

                try (ResultScanner scanner = tabla.getScanner(scan)) {
                    Result result = scanner.next();
                    if (result != null && !result.isEmpty()) {
                        estados.add(mapearResultado(result));
                    }
                }
            }
        }

        return estados;
    }

    // ==========================================================================
    //  UPDATE - Actualizar campo alerta de un vehículo
    // ==========================================================================

    /**
     * Actualiza el código de alerta del registro más reciente de un vehículo.
     * En HBase no hay UPDATE nativo: sino que se hace un Put sobre el mismo Row Key
     * que sobreescribe el valor anterior (o añade una nueva versión si hay varias).
     *
     * Para actualizar el registro MÁS RECIENTE, primero hacemos un Get
     * del Row Key actual, y luego un Put con el nuevo valor de alerta.
     *
     * @param tipoVehiculo  Tipo del vehículo.
     * @param idVehiculo    ID del vehículo.
     * @param codigoAlerta  Nuevo código de alerta (ej. "ERR_001" o "OK").
     * @return              true si se actualizó con éxito, false si no hay registro.
     */
    public boolean actualizarAlerta(String tipoVehiculo, String idVehiculo, String codigoAlerta) throws IOException {
        // Obtener el Row Key del registro más reciente
        String prefijo = RowKeyUtil.prefijoPorVehiculo(tipoVehiculo, idVehiculo);
        Scan scan = new Scan()
                .withStartRow(Bytes.toBytes(prefijo))
                .setFilter(new PrefixFilter(Bytes.toBytes(prefijo)))
                .setLimit(1);

        String rowKeyActual = null;
        try (Table tabla = HBaseConexion.getInstance().getTabla();
             ResultScanner scanner = tabla.getScanner(scan)) {
            Result result = scanner.next();
            if (result != null && !result.isEmpty()) {
                rowKeyActual = Bytes.toString(result.getRow());
            }
        }

        if (rowKeyActual == null) {
            logger.warn("No se encontró registro para actualizar: {}/{}", tipoVehiculo, idVehiculo);
            return false;
        }

        // PUT sobre el mismo Row Key → actualiza el campo alerta
        Put put = new Put(Bytes.toBytes(rowKeyActual));
        put.addColumn(CF_ESTADO, COL_ALERTA, Bytes.toBytes(codigoAlerta));

        try (Table tabla = HBaseConexion.getInstance().getTabla()) {
            tabla.put(put);
        }

        logger.info("✓ Alerta actualizada → {}/{}: '{}'", tipoVehiculo, idVehiculo, codigoAlerta);
        return true;
    }

    // ==========================================================================
    //  DELETE - Eliminar registros de un vehículo
    // ==========================================================================

    /**
     * Elimina el registro más reciente de un vehículo específico.
     *
     * @param tipoVehiculo  Tipo del vehículo.
     * @param idVehiculo    ID del vehículo.
     * @return              true si se eliminó, false si no había registro.
     */
    public boolean eliminarUltimoRegistro(String tipoVehiculo, String idVehiculo) throws IOException {
        String prefijo = RowKeyUtil.prefijoPorVehiculo(tipoVehiculo, idVehiculo);
        Scan scan = new Scan()
                .withStartRow(Bytes.toBytes(prefijo))
                .setFilter(new PrefixFilter(Bytes.toBytes(prefijo)))
                .setLimit(1);

        String rowKeyAEliminar = null;
        try (Table tabla = HBaseConexion.getInstance().getTabla();
             ResultScanner scanner = tabla.getScanner(scan)) {
            Result result = scanner.next();
            if (result != null && !result.isEmpty()) {
                rowKeyAEliminar = Bytes.toString(result.getRow());
            }
        }

        if (rowKeyAEliminar == null) {
            logger.warn("No se encontró registro para eliminar: {}/{}", tipoVehiculo, idVehiculo);
            return false;
        }

        Delete delete = new Delete(Bytes.toBytes(rowKeyAEliminar));
        try (Table tabla = HBaseConexion.getInstance().getTabla()) {
            tabla.delete(delete);
        }

        logger.info("✓ Registro eliminado → RowKey: {}", rowKeyAEliminar);
        return true;
    }

    /**
     * Elimina todos los registros de un vehículo (útil para pruebas).
     */
    public int eliminarTodosRegistros(String tipoVehiculo, String idVehiculo) throws IOException {
        String prefijo = RowKeyUtil.prefijoPorVehiculo(tipoVehiculo, idVehiculo);
        Scan scan = new Scan()
                .withStartRow(Bytes.toBytes(prefijo))
                .setFilter(new PrefixFilter(Bytes.toBytes(prefijo)));

        List<Delete> deletes = new ArrayList<>();
        try (Table tabla = HBaseConexion.getInstance().getTabla();
             ResultScanner scanner = tabla.getScanner(scan)) {
            for (Result result : scanner) {
                deletes.add(new Delete(result.getRow()));
            }
            if (!deletes.isEmpty()) {
                tabla.delete(deletes);
            }
        }

        logger.info("✓ {} registros eliminados para {}/{}", deletes.size(), tipoVehiculo, idVehiculo);
        return deletes.size();
    }

    // ==========================================================================
    //  Mapeo de Resultados → TelemetriaEvento
    // ==========================================================================

    /**
     * Convierte un Result de HBase en un TelemetriaEvento.
     */
    private TelemetriaEvento mapearResultado(Result result) {
        TelemetriaEvento evento = new TelemetriaEvento();

        // Descomponer Row Key: TIPO#ID#TS_REVERSO
        String rowKey = Bytes.toString(result.getRow());
        String[] partes = RowKeyUtil.descomponer(rowKey);
        if (partes.length == 3) {
            evento.setTipoVehiculo(partes[0]);
            evento.setIdVehiculo(partes[1]);
            long tsReverso = Long.parseLong(partes[2]);
            evento.setTimestamp(RowKeyUtil.timestampOriginal(tsReverso));
        }

        // CF: posicion
        byte[] latBytes = result.getValue(CF_POSICION, COL_LAT);
        byte[] lonBytes = result.getValue(CF_POSICION, COL_LON);
        byte[] altBytes = result.getValue(CF_POSICION, COL_ALT);
        byte[] velBytes = result.getValue(CF_POSICION, COL_VEL);
        if (latBytes != null) evento.setLat(Bytes.toFloat(latBytes));
        if (lonBytes != null) evento.setLon(Bytes.toFloat(lonBytes));
        if (altBytes != null) evento.setAlt(Bytes.toFloat(altBytes));
        if (velBytes != null) evento.setVel(Bytes.toInt(velBytes));

        // CF: estado
        byte[] combBytes  = result.getValue(CF_ESTADO, COL_COMBUSTIBLE);
        byte[] tempBytes  = result.getValue(CF_ESTADO, COL_TEMP_MOTOR);
        byte[] rpmBytes   = result.getValue(CF_ESTADO, COL_RPM);
        byte[] alertBytes = result.getValue(CF_ESTADO, COL_ALERTA);
        if (combBytes  != null) evento.setCombustible(Bytes.toInt(combBytes));
        if (tempBytes  != null) evento.setTempMotor(Bytes.toFloat(tempBytes));
        if (rpmBytes   != null) evento.setRpm(Bytes.toInt(rpmBytes));
        if (alertBytes != null) evento.setAlerta(Bytes.toString(alertBytes));

        // CF: info
        byte[] condBytes  = result.getValue(CF_INFO, COL_CONDUCTOR);
        byte[] rutaBytes  = result.getValue(CF_INFO, COL_RUTA);
        byte[] modBytes   = result.getValue(CF_INFO, COL_MODELO);
        if (condBytes  != null) evento.setConductorId(Bytes.toString(condBytes));
        if (rutaBytes  != null) evento.setRutaId(Bytes.toString(rutaBytes));
        if (modBytes   != null) evento.setModelo(Bytes.toString(modBytes));

        return evento;
    }

    /**
     * Obtiene el último estado de TODOS los vehículos en HBase,
     * incluyendo los insertados manualmente desde el CRUD.
     */
    public List<TelemetriaEvento> obtenerUltimoEstadoTodos() throws IOException {
        List<TelemetriaEvento> estados = new ArrayList<>();
        Set<String> vehiculosVistos = new HashSet<>();

        Scan scan = new Scan().setCaching(100);

        try (Table tabla = HBaseConexion.getInstance().getTabla();
             ResultScanner scanner = tabla.getScanner(scan)) {

            for (Result result : scanner) {
                if (result.isEmpty()) continue;
                String rowKey = Bytes.toString(result.getRow());
                String[] partes = RowKeyUtil.descomponer(rowKey);
                if (partes.length < 3) continue;

                String clave = partes[0] + "#" + partes[1];
                if (!vehiculosVistos.contains(clave)) {
                    vehiculosVistos.add(clave);
                    estados.add(mapearResultado(result));
                }
            }
        }

        logger.info("Dashboard → {} vehículos únicos en HBase", estados.size());
        return estados;
    }
}
