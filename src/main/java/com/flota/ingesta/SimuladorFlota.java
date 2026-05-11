package com.flota.ingesta;

import com.flota.hbase.TelemetriaDAO;
import com.flota.model.TelemetriaEvento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Scanner;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Simulador de ingesta de telemetría para una flota de vehículos.
 *
 * Simula vehículos enviando datos de telemetría cada 2 segundos,
 * con variaciones realistas de posición GPS, velocidad y estado del motor.
 * Los datos se almacenan en lotes para mayor rendimiento.
 */
public class SimuladorFlota {

    private static final Logger logger = LoggerFactory.getLogger(SimuladorFlota.class);

    // ── Configuración de la simulación ────────────────────────────────────────
    private static final int INTERVALO_SEGUNDOS = 2;
    private static final int TAMANIO_LOTE       = 5;

    // Estado mutable de la simulación
    private final float[]  latActual;
    private final float[]  lonActual;
    private final float[]  altActual;
    private final int[]    velActual;
    private final int[]    combActual;
    private final float[]  tempActual;
    private final int[]    rpmActual;

    private final Random rnd = new Random();
    private final TelemetriaDAO dao;
    private final AtomicInteger contadorTotal = new AtomicInteger(0);
    private final AtomicBoolean activo        = new AtomicBoolean(true);

    private final List<TelemetriaEvento> flotaRegistrada;

    public SimuladorFlota(TelemetriaDAO dao) {
        this.dao = dao;
        this.flotaRegistrada = cargarFlotaDesdeHBase();

        latActual  = new float[flotaRegistrada.size()];
        lonActual  = new float[flotaRegistrada.size()];
        altActual  = new float[flotaRegistrada.size()];
        velActual  = new int[flotaRegistrada.size()];
        combActual = new int[flotaRegistrada.size()];
        tempActual = new float[flotaRegistrada.size()];
        rpmActual  = new int[flotaRegistrada.size()];

        for (int i = 0; i < flotaRegistrada.size(); i++) {
            TelemetriaEvento e = flotaRegistrada.get(i);
            latActual[i]  = e.getLat();
            lonActual[i]  = e.getLon();
            altActual[i]  = e.getAlt();
            velActual[i]  = e.getVel();
            combActual[i] = e.getCombustible();
            tempActual[i] = e.getTempMotor();
            rpmActual[i]  = e.getRpm();
        }
    }

    private List<TelemetriaEvento> cargarFlotaDesdeHBase() {
        try {
            List<TelemetriaEvento> flota = dao.obtenerUltimoEstadoTodos();
            if (flota.isEmpty()) {
                logger.warn("⚠ No hay vehículos registrados en HBase. Registra vehículos primero (opción 2).");
            } else {
                logger.info("✓ Flota cargada desde HBase: {} vehículos", flota.size());
            }
            return flota;
        } catch (Exception e) {
            logger.error("Error cargando flota desde HBase: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Inicia la simulación durante el número de ciclos especificado.
     * Cada ciclo dura INTERVALO_SEGUNDOS y envía 1 evento por vehículo.
     *
     * @param ciclos  Número de ciclos a ejecutar. -1 para infinito.
     */
    public void iniciar(int ciclos) {
        if (flotaRegistrada.isEmpty()) {
            System.out.println("  ⚠  No hay vehículos registrados. Ve a la opción 2 primero.\n");
            return;
        }
        logger.info("Iniciando ingesta — {} vehículos", flotaRegistrada.size());

        final boolean[] salir = {false};

        // Hilo lector activo SIEMPRE (ciclos fijos o continuo)
        Thread lector = new Thread(() -> {
            try {
                Scanner sc = new Scanner(System.in);
                while (!salir[0]) {
                    if (sc.hasNextLine()) {
                        String linea = sc.nextLine().trim().toLowerCase();
                        if (linea.equals("q") || linea.equals("cancel")) {
                            salir[0] = true;
                            activo.set(false);
                        }
                    }
                }
            } catch (Exception ignored) {}
        });
        lector.setDaemon(true);
        lector.start();

        if (ciclos < 0) {
            System.out.println("  Modo continuo activo. Escribe 'q' + Enter para detener.\n");
        } else {
            System.out.println("  Escribe 'q' + Enter para detener en cualquier momento.\n");
        }

        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        final int[] ciclosEjecutados = {0};

        Runnable tarea = () -> {
            if (!activo.get() || salir[0]) {
                scheduler.shutdown();
                return;
            }
            if (ciclos >= 0 && ciclosEjecutados[0] >= ciclos) {
                activo.set(false);
                salir[0] = true;
                scheduler.shutdown();
                return;
            }
            try {
                List<TelemetriaEvento> lote = generarCiclo();
                dao.insertarLote(lote);
                contadorTotal.addAndGet(lote.size());
                ciclosEjecutados[0]++;
                System.out.printf("\r[Ciclo %3d/%s] %d eventos enviados (Total: %d) | 'q' + Enter para detener ",
                        ciclosEjecutados[0],
                        ciclos < 0 ? "∞" : String.valueOf(ciclos),
                        lote.size(),
                        contadorTotal.get());
                System.out.flush();
            } catch (IOException e) {
                logger.error("Error en ciclo: {}", e.getMessage());
            }
        };

        scheduler.scheduleAtFixedRate(tarea, 0, INTERVALO_SEGUNDOS, TimeUnit.SECONDS);

        try {
            while (activo.get() && !salir[0] && !scheduler.isShutdown()) {
                Thread.sleep(500);
            }
            scheduler.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        salir[0] = true;
        System.out.println();
        System.out.printf("  Simulación detenida. Ciclos completados: %d | Total eventos: %d%n",
                ciclosEjecutados[0], contadorTotal.get());
    }

    /**
     * Genera un lote de eventos para todos los vehículos de la flota.
     * Aplica variaciones aleatorias realistas al estado de cada vehículo.
     */
    private List<TelemetriaEvento> generarCiclo() {
        List<TelemetriaEvento> lote = new ArrayList<>();
        long ahora = System.currentTimeMillis();

        for (int i = 0; i < flotaRegistrada.size(); i++) {
            actualizarEstado(i);
            TelemetriaEvento base = flotaRegistrada.get(i);

            TelemetriaEvento evento = new TelemetriaEvento();
            evento.setTipoVehiculo(base.getTipoVehiculo());
            evento.setIdVehiculo(base.getIdVehiculo());
            evento.setTimestamp(ahora);
            evento.setLat(latActual[i]);
            evento.setLon(lonActual[i]);
            evento.setAlt(altActual[i]);
            evento.setVel(velActual[i]);
            evento.setCombustible(combActual[i]);
            evento.setTempMotor(tempActual[i]);
            evento.setRpm(rpmActual[i]);

            // Reemplaza el estado INHABILITADO inicial por el estado dinámico (OK o Alerta)
            evento.setAlerta(generarAlerta(i));

            evento.setConductorId(base.getConductorId());
            evento.setRutaId(base.getRutaId());
            evento.setModelo(base.getModelo());

            lote.add(evento);
        }
        return lote;
    }

    /**
     * Actualiza el estado del vehículo (i) con variaciones aleatorias realistas.
     */
    private void actualizarEstado(int i) {
        // Posición GPS: desplazamiento pequeño por cada ciclo
        latActual[i] += (rnd.nextFloat() - 0.5f) * 0.001f;
        lonActual[i] += (rnd.nextFloat() - 0.5f) * 0.001f;
        altActual[i] += (rnd.nextFloat() - 0.5f) * 2.0f;
        altActual[i]  = Math.max(0, altActual[i]);

        // Velocidad: variación ±15 km/h, rango 0-130
        velActual[i] += rnd.nextInt(31) - 15;
        velActual[i]  = Math.max(0, Math.min(130, velActual[i]));

        // Combustible: decrece lentamente
        if (rnd.nextInt(10) == 0) combActual[i] = Math.max(5, combActual[i] - 1);

        // Temperatura motor: varía ±3°C
        tempActual[i] += (rnd.nextFloat() - 0.5f) * 6.0f;
        tempActual[i]  = Math.max(70.0f, Math.min(115.0f, tempActual[i]));

        // RPM: correlación con velocidad
        rpmActual[i] = 800 + (velActual[i] * 25) + rnd.nextInt(300);
    }

    /**
     * Genera un código de alerta basado en el estado actual del vehículo.
     * Con probabilidad pequeña genera una alerta simulada.
     */
    private String generarAlerta(int i) {
        if (tempActual[i] > 110.0f)    return TelemetriaEvento.ALERTA_SOBRECALENTAMIENTO;
        if (combActual[i] <= 10)        return TelemetriaEvento.ALERTA_COMBUSTIBLE_BAJO;
        if (velActual[i]  > 120)        return TelemetriaEvento.ALERTA_VELOCIDAD;
        return TelemetriaEvento.ALERTA_OK;
    }

    /**
     * Devuelve la lista de vehículos de la flota como pares [tipo, id].
     * Útil para el dashboard.
     */
    public List<String[]> getVehiculosFlota() {
        List<String[]> lista = new ArrayList<>();
        for (TelemetriaEvento e : flotaRegistrada) {
            lista.add(new String[]{ e.getTipoVehiculo(), e.getIdVehiculo() });
        }
        return lista;
    }
}