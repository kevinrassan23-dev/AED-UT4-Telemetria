package com.flota.dashboard;

import com.flota.hbase.TelemetriaDAO;
import com.flota.ingesta.SimuladorFlota;
import com.flota.model.TelemetriaEvento;
import org.fusesource.jansi.Ansi;
import org.fusesource.jansi.AnsiConsole;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Scanner;

import static org.fusesource.jansi.Ansi.Color.*;
import static org.fusesource.jansi.Ansi.ansi;

/**
 * Dashboard de consola para el monitoreo en tiempo real de la flota.
 * Muestra el "Último Estado Conocido" de cada vehículo con actualización periódica.
 * Usamos la librería Jansi para colores ANSI en la terminal.
 */
public class DashboardConsola {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int ANCHO = 155;    // Ancho total del marco

    private static final int W_TIPO  = 8;     // Ancho columna TIPO
    private static final int W_ID    = 8;     // Ancho columna ID
    private static final int W_VEL   = 10;    // Ancho columna VEL
    private static final int W_LAT   = 10;    // Ancho columna LAT
    private static final int W_LON   = 10;    // Ancho columna LON
    private static final int W_ALT   = 8;     // Ancho columna ALT(m)
    private static final int W_COMB  = 12;    // Ancho columna COMB%
    private static final int W_TEMP  = 10;    // Ancho columna MOTOR°C
    private static final int W_RPM   = 6;     // Ancho columna RPM
    private static final int W_ALERTA= 28;    // Ancho columna ALERTA
    private static final int W_COND  = 12;    // Ancho columna CONDUCTOR
    private static final int W_RUTA  = 10;    // Ancho columna RUTA
    private static final int W_MODEL = 18;    // Ancho columna MODELO

    private final TelemetriaDAO dao;

    public DashboardConsola(TelemetriaDAO dao) {
        this.dao = dao;
        AnsiConsole.systemInstall();
    }

    /**
     * Muestra el dashboard una vez.
     */
    public void mostrar() throws IOException {
        // Obtener todos los vehículos reales de HBase, no solo los de la flota fija
        List<TelemetriaEvento> estados = dao.obtenerUltimoEstadoTodos();

        System.out.println(encabezado());

        if (estados.isEmpty()) {
            System.out.println(ansi().fg(YELLOW)
                    .a("  ⚠  No hay datos en la base de datos. Ejecuta primero la simulación.")
                    .reset());
        } else {
            for (TelemetriaEvento e : estados) {
                System.out.println(filaVehiculo(e));
            }
        }
        System.out.println(pie(estados.size()));
    }

    // Y actualiza pie() para recibir el total real:
    private String pie(int total) {
        return ansi().fg(CYAN)
                .a("╚" + "═".repeat(ANCHO - 2) + "╝\n")
                .reset()
                .fg(WHITE)
                .a(String.format("  Última actualización: %s  |  Vehículos monitorizados: %d  |  HBase OK%n",
                        LocalDateTime.now().format(FMT), total))
                .reset()
                .toString();
    }

    /**
     * Muestra el dashboard en modo auto-refresh cada N segundos.
     *
     * @param intervalSegundos  Segundos entre actualizaciones.
     * @param ciclos            -1 para infinito.
     */
    public void iniciarModoLive(int intervalSegundos, int ciclos) throws IOException, InterruptedException {
        System.out.println("  (Escribe 'q' + Enter para volver al menú)\n");

        // Hilo que escucha input del usuario
        Thread[] parar = {null};
        final boolean[] salir = {false};

        Thread lector = new Thread(() -> {
            try {
                Scanner sc = new Scanner(System.in);
                while (!salir[0]) {
                    if (sc.hasNextLine()) {
                        String linea = sc.nextLine().trim().toLowerCase();
                        if (linea.equals("q") || linea.equals("cancel")) {
                            salir[0] = true;
                        }
                    }
                }
            } catch (Exception ignored) {}
        });
        lector.setDaemon(true);
        lector.start();

        int ejecutados = 0;
        while ((ciclos < 0 || ejecutados < ciclos) && !salir[0]) {
            System.out.print(ansi().eraseScreen().cursor(1, 1));
            mostrar();
            if (ciclos >= 0) ejecutados++;

            // Espera interrumpible en trozos pequeños
            for (int i = 0; i < intervalSegundos * 10 && !salir[0]; i++) {
                Thread.sleep(100);
            }
        }

        salir[0] = true;
        System.out.println("\n  ⏹  Dashboard detenido. Volviendo al menú...\n");
    }

    // ── Renderizado ───────────────────────────────────────────────────────────

    private String encabezado() {
        StringBuilder sb = new StringBuilder();
        String ahora = LocalDateTime.now().format(FMT);

        sb.append(ansi().fg(CYAN).bold()
                .a("╔" + "═".repeat(ANCHO - 2) + "╗\n")
                .a("║")
                .a(centrar(" FLOTA TELEMETRÍA - DASHBOARD EN TIEMPO REAL  |  " + ahora, ANCHO - 2))
                .a("║\n")
                .a("╠" + "═".repeat(ANCHO - 2) + "╣\n")
                .reset());

        sb.append(ansi().fg(WHITE).bold()
                .a(String.format("║  %-"+W_TIPO+"s %-"+W_ID+"s %"+W_VEL+"s %"+W_LAT+"s %"+W_LON
                                +"s %"+W_ALT+"s %"+W_COMB+"s %"+W_TEMP+"s %"+W_RPM
                                +"s %-"+W_ALERTA+"s %-"+W_COND+"s %-"+W_RUTA+"s %-"+W_MODEL+"s ║\n",
                        "TIPO","ID","VEL","LAT","LON","ALT(m)",
                        "COMB%","MOTOR°C","RPM","ALERTA",
                        "CONDUCTOR","RUTA","MODELO"))
                .reset());

        sb.append(ansi().fg(CYAN)
                .a("╠" + "═".repeat(ANCHO - 2) + "╣\n")
                .reset());

        return sb.toString();
    }

    private String filaVehiculo(TelemetriaEvento e) {
        // Color de la fila según sean las alertas
        Ansi.Color color = GREEN;
        String icono = "✓";

        if (e.tieneAlerta() && !e.getAlerta().equals("OK")) {
            if (e.getAlerta().startsWith("ERR_")) {
                color = RED;
                icono = "✗";
            } else if (e.getAlerta().startsWith("WARN_")) {
                color = YELLOW;
                icono = "⚠";
            }
        }

        // Barra de combustible visual
        String barraComb = barraProgreso(e.getCombustible(), 100, 8);
        Ansi.Color colorComb = e.getCombustible() < 15 ? RED :
                e.getCombustible() < 30 ? YELLOW : GREEN;

        // Color velocidad
        Ansi.Color colorVel = e.getVel() > 100 ? RED :
                e.getVel() > 80  ? YELLOW : GREEN;

        // Color temperatura
        Ansi.Color colorTemp = e.getTempMotor() > 100 ? RED :
                e.getTempMotor() > 90  ? YELLOW : GREEN;

        return ansi()
                .a("║  ")
                .fg(color).bold().a(icono + " ").reset()
                .fg(WHITE).a(String.format("%-"+(W_TIPO-2)+"s", e.getTipoVehiculo())).reset()
                .a(" ")
                .fg(CYAN).bold().a(String.format("%-"+W_ID+"s", e.getIdVehiculo())).reset()
                .a(" ")
                .fg(colorVel).a(String.format("%"+(W_VEL-5)+"d km/h", e.getVel())).reset()
                .a(String.format(" %"+W_LAT+".4f %"+W_LON+".4f %"+(W_ALT-1)+".1fm", e.getLat(), e.getLon(), e.getAlt()))
                .a("  ")
                .fg(colorComb).a(String.format("[%-5s]%3d%%", barraComb.substring(0,5), e.getCombustible())).reset()
                .a("  ")
                .fg(colorTemp).a(String.format("%"+(W_TEMP-1)+".1f°C", e.getTempMotor())).reset()
                .a(String.format(" %"+W_RPM+"d", e.getRpm()))
                .a("  ")
                .fg(e.tieneAlerta() ? color : GREEN)
                .a(String.format("%-"+W_ALERTA+"s", e.getAlerta() != null ? e.getAlerta() : "OK"))
                .reset()
                .a(String.format("%-"+W_COND+"s ", e.getConductorId() != null ? e.getConductorId() : "-"))
                .a(String.format("%-"+W_RUTA+"s ", e.getRutaId() != null ? e.getRutaId() : "-"))
                .a(String.format("%-"+W_MODEL+"s", e.getModelo() != null ? e.getModelo() : "-"))
                .a(" ║")
                .toString();
    }

    private String barraProgreso(int valor, int maximo, int ancho) {
        int llenos = (int) ((valor / (double) maximo) * ancho);
        return "█".repeat(llenos) + "░".repeat(ancho - llenos);
    }

    private String centrar(String texto, int ancho) {
        int padding = Math.max(0, (ancho - texto.length()) / 2);
        return " ".repeat(padding) + texto + " ".repeat(ancho - padding - texto.length());
    }
}