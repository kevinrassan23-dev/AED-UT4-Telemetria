package com.flota.hbase;

import org.apache.hadoop.hbase.util.Bytes;

/**
 * Utilidades para construcción y decodificación del Row Key.
 *
 * Formato del Row Key:
 *   [TIPO_VEHICULO]#[ID_VEHICULO]#[TIMESTAMP_REVERSO]
 *
 * El timestamp reverso = Long.MAX_VALUE - timestamp_actual
 * Esto hace que HBase ordene las filas de MÁS RECIENTE a MÁS ANTIGUA,
 * permitiendo leer los últimos N registros con un simple Scan desde el prefijo.
 *
 * Ejemplo:
 *   CAMION#V101#9223372034707292615
 */
public class RowKeyUtil {

    public static final String SEPARADOR = "#";

    /**
     * Construye el Row Key para una lectura de telemetría.
     *
     * @param tipoVehiculo  Tipo: CAMION, VAN, MOTO, etc.
     * @param idVehiculo    ID único del vehículo: V101, V204, etc.
     * @param timestamp     Timestamp Unix en milisegundos del momento del registro.
     * @return              Row Key completo como String.
     */
    public static String construir(String tipoVehiculo, String idVehiculo, long timestamp) {
        long timestampReverso = Long.MAX_VALUE - timestamp;
        return tipoVehiculo + SEPARADOR + idVehiculo + SEPARADOR + timestampReverso;
    }

    /**
     * Construye el prefijo de Row Key para buscar todos los registros
     * de un vehículo específico sin importar el tiempo.
     * Se usa como start row en los Scans.
     */
    public static String prefijoPorVehiculo(String tipoVehiculo, String idVehiculo) {
        return tipoVehiculo + SEPARADOR + idVehiculo + SEPARADOR;
    }

    /**
     * Construye el prefijo de Row Key para buscar por tipo de vehículo.
     */
    public static String prefijoPorTipo(String tipoVehiculo) {
        return tipoVehiculo + SEPARADOR;
    }

    /**
     * Calcula el timestamp reverso para un momento dado.
     * Útil para construir rangos temporales en los Scans.
     *
     * @param timestamp  Timestamp Unix en milisegundos.
     * @return           Timestamp reverso (Long.MAX_VALUE - timestamp).
     */
    public static long timestampReverso(long timestamp) {
        return Long.MAX_VALUE - timestamp;
    }

    /**
     * Recupera el timestamp original a partir del timestamp reverso.
     */
    public static long timestampOriginal(long timestampReverso) {
        return Long.MAX_VALUE - timestampReverso;
    }

    /**
     * Extrae las partes del Row Key en un array [tipo, id, timestampReverso].
     */
    public static String[] descomponer(String rowKey) {
        return rowKey.split(SEPARADOR, 3);
    }

    /**
     * Versión bytes del Row Key para uso directo con la API de HBase.
     */
    public static byte[] construirBytes(String tipoVehiculo, String idVehiculo, long timestamp) {
        return Bytes.toBytes(construir(tipoVehiculo, idVehiculo, timestamp));
    }
}
