package com.flota.hbase;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/**
 * Gestor de conexión a HBase.
 * Implementa el patrón Singleton una (clave-valor) para reutilizar la conexión durante toda la aplicación.
 */
public class HBaseConexion {

    private static final Logger logger = LoggerFactory.getLogger(HBaseConexion.class);

    // ── Configuramos la conexión ──────────────────────────────────────────────
    private static final String HBASE_HOST = System.getenv().getOrDefault("HBASE_HOST", "localhost");
    private static final String HBASE_PORT = System.getenv().getOrDefault("HBASE_PORT", "16000");
    private static final String ZK_PORT    = System.getenv().getOrDefault("ZK_PORT", "2181");

    // ── Nombre de la tabla y column families ──────────────────────────────────
    public static final String TABLA_NOMBRE   = "telemetria_flota";
    public static final String CF_POSICION    = "posicion";
    public static final String CF_ESTADO      = "estado";
    public static final String CF_INFO        = "info";

    // ── Columnas: posicion ─────────────────────────────────────────────────────
    public static final String COL_LAT        = "lat";
    public static final String COL_LON        = "lon";
    public static final String COL_ALT        = "alt";
    public static final String COL_VEL        = "vel";

    // ── Columnas: estado ───────────────────────────────────────────────────────
    public static final String COL_COMBUSTIBLE  = "combustible";
    public static final String COL_TEMP_MOTOR   = "temp_motor";
    public static final String COL_RPM          = "rpm";
    public static final String COL_ALERTA       = "alerta";

    // ── Columnas: info ─────────────────────────────────────────────────────────
    public static final String COL_CONDUCTOR_ID = "conductor_id";
    public static final String COL_RUTA_ID      = "ruta_id";
    public static final String COL_MODELO       = "modelo";

    // ── Singleton ──────────────────────────────────────────────────────────────
    private static HBaseConexion instancia;
    private Connection connection;
    private Configuration config;

    private HBaseConexion() {
        config = HBaseConfiguration.create();
        config.set("hbase.zookeeper.quorum", HBASE_HOST);
        config.set("hbase.zookeeper.property.clientPort", ZK_PORT);
        config.set("hbase.master", HBASE_HOST + ":" + HBASE_PORT);
        // Timeouts para entorno Docker
        config.set("hbase.rpc.timeout", "30000");
        config.set("hbase.client.retries.number", "5");
        config.set("zookeeper.session.timeout", "30000");
    }

    public static synchronized HBaseConexion getInstance() {
        if (instancia == null) {
            instancia = new HBaseConexion();
        }
        return instancia;
    }

    /**
     * Abre (o devuelve) la conexión activa a HBase.
     */
    public Connection getConnection() throws IOException {
        if (connection == null || connection.isClosed()) {
            logger.info("Abriendo conexión a HBase en {}:{}", HBASE_HOST, ZK_PORT);
            connection = ConnectionFactory.createConnection(config);
            logger.info("Conexión establecida correctamente.");
        }
        return connection;
    }

    /**
     * Devuelve una referencia a la tabla de telemetría.
     */
    public Table getTabla() throws IOException {
        return getConnection().getTable(TableName.valueOf(TABLA_NOMBRE));
    }

    /**
     * Devuelve el Admin para operaciones DDL (crear/eliminar tablas).
     */
    public Admin getAdmin() throws IOException {
        return getConnection().getAdmin();
    }

    /**
     * Cierra la conexión al finalizar la aplicación.
     */
    public void cerrar() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
                logger.info("Conexión a HBase cerrada.");
            }
        } catch (IOException e) {
            logger.error("Error cerrando conexión: {}", e.getMessage());
        }
    }
}
