package com.flota.model;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Modelo de dominio que representa un evento de telemetría de un vehículo.
 * Mapea directamente las column families y columnas de HBase.
 */
public class TelemetriaEvento {
    public static final String ALERTA_OK                  = "OK";
    public static final String ALERTA_SOBRECALENTAMIENTO  = "ERR_SOBRECALENTAMIENTO";
    public static final String ALERTA_COMBUSTIBLE_BAJO    = "LOW_COMBUSTIBLE";
    public static final String ALERTA_VELOCIDAD           = "W_LIM_VELOCIDAD";

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    // Identificación (se codifica en el Row Key)
    private String tipoVehiculo;    // CAMION, VAN, MOTO
    private String idVehiculo;      // V101, V204...
    private long   timestamp;       // Milisegundos Unix

    // CF: posicion
    private float  lat;
    private float  lon;
    private float  alt;
    // km/h
    private int    vel;

    // ── CF: estado ────────────────────────────────────────────────────────────
    private int    combustible;     // 0-100%
    private float  tempMotor;       // °C
    private int    rpm;
    private String alerta;          // Código de error o null

    // ── CF: info ──────────────────────────────────────────────────────────────
    private String conductorId;
    private String rutaId;
    private String modelo;

    public TelemetriaEvento() {}

    // ── Getters y Setters ─────────────────────────────────────────────────────

    public String getTipoVehiculo() { return tipoVehiculo; }
    public void setTipoVehiculo(String tipoVehiculo) { this.tipoVehiculo = tipoVehiculo; }

    public String getIdVehiculo() { return idVehiculo; }
    public void setIdVehiculo(String idVehiculo) { this.idVehiculo = idVehiculo; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public float getLat() { return lat; }
    public void setLat(float lat) { this.lat = lat; }

    public float getLon() { return lon; }
    public void setLon(float lon) { this.lon = lon; }

    public float getAlt() { return alt; }
    public void setAlt(float alt) { this.alt = alt; }

    public int getVel() { return vel; }
    public void setVel(int vel) { this.vel = vel; }

    public int getCombustible() { return combustible; }
    public void setCombustible(int combustible) { this.combustible = combustible; }

    public float getTempMotor() { return tempMotor; }
    public void setTempMotor(float tempMotor) { this.tempMotor = tempMotor; }

    public int getRpm() { return rpm; }
    public void setRpm(int rpm) { this.rpm = rpm; }

    public String getAlerta() { return alerta; }
    public void setAlerta(String alerta) { this.alerta = alerta; }

    public String getConductorId() { return conductorId; }
    public void setConductorId(String conductorId) { this.conductorId = conductorId; }

    public String getRutaId() { return rutaId; }
    public void setRutaId(String rutaId) { this.rutaId = rutaId; }

    public String getModelo() { return modelo; }
    public void setModelo(String modelo) { this.modelo = modelo; }

    // ── Utilidades ────────────────────────────────────────────────────────────

    public String getFechaFormateada() {
        return LocalDateTime.ofInstant(
                Instant.ofEpochMilli(timestamp),
                ZoneId.systemDefault()
        ).format(FORMATO_FECHA);
    }

    public boolean tieneAlerta() {
        return alerta != null && !alerta.isEmpty() && !alerta.equals("OK");
    }

    @Override
    public String toString() {
        return String.format(
                "[%s] %s/%s | Vel:%d km/h | Lat:%.4f Lon:%.4f Alt:%.1fm | Comb:%d%% | Motor:%.1f°C | RPM:%d | Alerta:%s | Conductor:%s | Ruta:%s | Modelo:%s",
                getFechaFormateada(), tipoVehiculo, idVehiculo,
                vel, lat, lon, alt, combustible, tempMotor, rpm,
                alerta != null ? alerta : "OK",
                conductorId != null ? conductorId : "-",
                rutaId != null ? rutaId : "-",
                modelo != null ? modelo : "-"
        );
    }
}
