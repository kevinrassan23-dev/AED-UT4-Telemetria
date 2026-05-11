package com.flota.hbase;

import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.*;
import org.apache.hadoop.hbase.io.compress.Compression;
import org.apache.hadoop.hbase.regionserver.BloomType;
import org.apache.hadoop.hbase.util.Bytes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/**
 * Inicializador del esquema de la tabla HBase.
 * Se encarga de crear la tabla telemetria_flota con sus column families
 * si no existe, o de verificar su configuración.
 */
public class EsquemaHBase {

    private static final Logger logger = LoggerFactory.getLogger(EsquemaHBase.class);

    /**
     * Crea la tabla telemetria_flota en HBase si no existe.
     * Define las column families con su configuración de TTL, versiones y bloom filters.
     */
    public static void inicializarTabla() throws IOException {
        HBaseConexion hbase = HBaseConexion.getInstance();
        Admin admin = hbase.getAdmin();
        TableName tableName = TableName.valueOf(HBaseConexion.TABLA_NOMBRE);

        if (admin.tableExists(tableName)) {
            logger.info("✓ Tabla '{}' ya existe. Continuando...", HBaseConexion.TABLA_NOMBRE);
            admin.close();
            return;
        }

        logger.info("Creando tabla '{}'...", HBaseConexion.TABLA_NOMBRE);

        TableDescriptorBuilder tableBuilder = TableDescriptorBuilder.newBuilder(tableName);

        // ── CF: posicion ──────────────────────────────────────────────────────
        // Alta frecuencia de escritura → TTL corto (7 días), más versiones
        ColumnFamilyDescriptor cfPosicion = ColumnFamilyDescriptorBuilder
                .newBuilder(Bytes.toBytes(HBaseConexion.CF_POSICION))
                .setMaxVersions(10)                          // Guarda 10 versiones históricas
                .setTimeToLive(7 * 24 * 3600)               // TTL: 7 días en segundos
                .setBloomFilterType(BloomType.ROW)           // Bloom filter para lecturas rápidas
                .setCompressionType(Compression.Algorithm.NONE)
                .build();

        // ── CF: estado ────────────────────────────────────────────────────────
        // Datos de diagnóstico → TTL 30 días, versiones para histórico
        ColumnFamilyDescriptor cfEstado = ColumnFamilyDescriptorBuilder
                .newBuilder(Bytes.toBytes(HBaseConexion.CF_ESTADO))
                .setMaxVersions(5)
                .setTimeToLive(30 * 24 * 3600)              // TTL: 30 días
                .setBloomFilterType(BloomType.ROW)
                .build();

        // ── CF: info ──────────────────────────────────────────────────────────
        // Metadatos semi-estáticos → sin TTL, 1 versión (siempre el actual)
        ColumnFamilyDescriptor cfInfo = ColumnFamilyDescriptorBuilder
                .newBuilder(Bytes.toBytes(HBaseConexion.CF_INFO))
                .setMaxVersions(1)
                .setBloomFilterType(BloomType.ROW)
                .build();

        tableBuilder.setColumnFamily(cfPosicion);
        tableBuilder.setColumnFamily(cfEstado);
        tableBuilder.setColumnFamily(cfInfo);

        admin.createTable(tableBuilder.build());
        admin.close();

        logger.info("✓ Tabla '{}' creada exitosamente con 3 column families: posicion, estado, info",
                HBaseConexion.TABLA_NOMBRE);
    }

    /**
     * Elimina la tabla (útil para resetear el entorno de pruebas).
     */
    public static void eliminarTabla() throws IOException {
        HBaseConexion hbase = HBaseConexion.getInstance();
        Admin admin = hbase.getAdmin();
        TableName tableName = TableName.valueOf(HBaseConexion.TABLA_NOMBRE);

        if (admin.tableExists(tableName)) {
            admin.disableTable(tableName);
            admin.deleteTable(tableName);
            logger.warn(" Tabla '{}' eliminada.", HBaseConexion.TABLA_NOMBRE);
        } else {
            logger.info("La tabla '{}' no existe, nada que eliminar.", HBaseConexion.TABLA_NOMBRE);
        }
        admin.close();
    }
}
