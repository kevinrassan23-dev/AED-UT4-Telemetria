package com.flota;

import com.flota.dashboard.DashboardConsola;
import com.flota.hbase.EsquemaHBase;
import com.flota.hbase.HBaseConexion;
import com.flota.hbase.TelemetriaDAO;
import com.flota.ingesta.SimuladorFlota;
import com.flota.model.TelemetriaEvento;
import com.flota.view.vistaPanel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Scanner;

/**
 * Punto de entrada principal del proyecto.
 * @author Hector Fleitas Martin, Pablo Vega Álamo, Kevin Raseg Sánchez 2ºA-DAM
 * @version 1.0
 */
public class Main {

    private static final Logger logger = LoggerFactory.getLogger(Main.class);
    private static final TelemetriaDAO dao = new TelemetriaDAO();
    private static final Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        vistaPanel.mostrarBienvenida();

        // Registrar cierre limpio
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            HBaseConexion.getInstance().cerrar();
        }));

        boolean salir = false;
        while (!salir) {
            vistaPanel.mostrarMenu();
            String opcion = sc.nextLine().trim();

            try {
                switch (opcion) {
                    case "1" -> inicializarTabla();
                    case "2" -> menuCRUD();
                    case "3" -> ejecutarSimulacion();
                    case "4" -> consulta1UltimosRegistros();
                    case "5" -> consulta2VelocidadAlta();
                    case "6" -> dashboard();
                    case "7" -> limpiarTabla();
                    case "0" -> salir = true;
                    default  -> System.out.println("  ⚠  Opción no válida.\n");
                }
            } catch (Exception e) {
                logger.error("Error en operación: {}", e.getMessage(), e);
                System.out.println("  ✗  Error: " + e.getMessage() + "\n");
            }
        }
        System.out.println("Cerrando sesión...");
        System.out.println("¡Hasta pronto!\n");
        HBaseConexion.getInstance().cerrar();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  MENÚ CRUD INTERACTIVO
    // ══════════════════════════════════════════════════════════════════════════

    private static void menuCRUD() throws Exception {
        boolean volver = false;
        while (!volver) {
            vistaPanel.mostrarMenuCRUD();
            String op = sc.nextLine().trim().toUpperCase();
            System.out.println();
            switch (op) {
                case "C" -> crudCreate();
                case "R" -> crudRead();
                case "U" -> crudUpdate();
                case "D" -> crudDelete();
                case "A" -> crudAuto();
                case "L" -> crudListarPorTipo();
                case "0" -> volver = true;
                default  -> System.out.println("  ⚠  Opción no válida.\n");
            }
        }
    }

    // ── CREATE ────────────────────────────────────────────────────────────────

    private static void crudCreate() throws Exception {
        System.out.println("── [CREATE] Registrar nuevo vehículo ─────────────────");

        String tipo;
        while (true) {
            tipo = pedirString("  Tipo (CAMION/VAN/MOTO) (q=salir): ", "");
            if (tipo == null) { System.out.println("  Cancelado.\n"); return; }
            if (tipo.equalsIgnoreCase("CAMION") || tipo.equalsIgnoreCase("VAN") || tipo.equalsIgnoreCase("MOTO")) break;
            System.out.println("  ⚠  Tipo inválido. Solo se permite: CAMION, VAN, MOTO.");
        }

        String id;
        while (true) {
            id = pedirString("  ID vehículo (ej. V101) (q=salir): ", "");
            if (id == null) { System.out.println("  Cancelado.\n"); return; }
            if (id.isEmpty()) { System.out.println("  ⚠  ID obligatorio."); continue; }
            if (!id.toUpperCase().matches("V\\d{1,4}")) {
                System.out.println("  ⚠  Formato inválido. Debe ser V seguido de 1 a 4 dígitos (ej. V101).");
                continue;
            }
            if (validarIdPorTipo(tipo, id.toUpperCase())) break;
        }

        List<TelemetriaEvento> existente = dao.obtenerUltimosRegistros(tipo.toUpperCase(), id.toUpperCase(), 1);
        if (!existente.isEmpty()) {
            System.out.println("  ⚠  Ya existe " + tipo.toUpperCase() + "/" + id.toUpperCase() + ". Usa UPDATE.\n");
            return;
        }

        float lat;
        while (true) {
            lat = pedirFloat("  Latitud [28.1234] (q=salir): ", 28.1234f);
            if (lat == Float.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            if (lat >= -90 && lat <= 90) break;
            System.out.println("  ⚠  Latitud fuera de rango [-90, 90].");
        }

        float lon;
        while (true) {
            lon = pedirFloat("  Longitud [-15.4321] (q=salir): ", -15.4321f);
            if (lon == Float.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            if (lon >= -180 && lon <= 180) break;
            System.out.println("  ⚠  Longitud fuera de rango [-180, 180].");
        }

        float alt;
        while (true) {
            alt = pedirFloat("  Altitud metros [55.0] (q=salir): ", 55.0f);
            if (alt == Float.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            if (alt >= 0 && alt <= 8848) break;
            System.out.println("  ⚠  Altitud fuera de rango [0-8848] metros.");
        }

        int vel;
        while (true) {
            vel = pedirInt("  Velocidad km/h [70] (q=salir): ", 70, 200);
            if (vel == Integer.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            break;
        }

        int comb;
        while (true) {
            comb = pedirInt("  Combustible % [65] (q=salir): ", 65, 100);
            if (comb == Integer.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            break;
        }

        float temp;
        while (true) {
            temp = pedirFloat("  Temperatura motor °C [88.5] (q=salir): ", 88.5f);
            if (temp == Float.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            if (temp >= 0 && temp <= 200) break;
            System.out.println("  ⚠  Temperatura fuera de rango [0-200] °C.");
        }

        int rpm;
        while (true) {
            rpm = pedirInt("  RPM [1950] (q=salir): ", 1950, 10000);
            if (rpm == Integer.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            break;
        }

        String conductor;
        while (true) {
            conductor = pedirString("  Conductor ID [EMP-001] (q=salir): ", "EMP-001");
            if (conductor == null) { System.out.println("  Cancelado.\n"); return; }
            if (conductor.matches("(EMP|CON)-\\d+")) break;
            System.out.println("  ⚠  Formato inválido. Debe ser EMP-XXX o CON-XXX (ej. EMP-001).");
        }

        String ruta;
        while (true) {
            ruta = pedirString("  Ruta ID [RUTA-01] (q=salir): ", "RUTA-01");
            if (ruta == null) { System.out.println("  Cancelado.\n"); return; }
            if (ruta.matches("RUTA-[A-Z0-9-]+")) break;
            System.out.println("  ⚠  Formato inválido. Debe ser RUTA-XXX (ej. RUTA-01).");
        }

        String modelo;
        while (true) {
            modelo = pedirString("  Modelo [Modelo Demo] (q=salir): ", "Modelo Demo");
            if (modelo == null) { System.out.println("  Cancelado.\n"); return; }
            if (!modelo.isEmpty()) break;
            System.out.println("  ⚠  Modelo obligatorio.");
        }

        TelemetriaEvento evento = new TelemetriaEvento();
        evento.setTipoVehiculo(tipo.toUpperCase());
        evento.setIdVehiculo(id.toUpperCase());
        evento.setTimestamp(System.currentTimeMillis());
        evento.setLat(lat); evento.setLon(lon); evento.setAlt(alt);
        evento.setVel(vel); evento.setCombustible(comb);
        evento.setTempMotor(temp); evento.setRpm(rpm);
        evento.setAlerta(TelemetriaEvento.ALERTA_OK);
        evento.setConductorId(conductor);
        evento.setRutaId(ruta); evento.setModelo(modelo);

        dao.insertar(evento);
        System.out.println("\n  ✓  Vehículo registrado: " + evento);
        System.out.println();
    }

    // ── READ ──────────────────────────────────────────────────────────────────

    private static void crudRead() throws Exception {
        System.out.println("── [READ] Leer registros de un vehículo ──────────────");

        String tipo;
        while (true) {
            tipo = pedirString("  Tipo (CAMION/VAN/MOTO) (q=salir): ", "CAMION");
            if (tipo == null) { System.out.println("  Cancelado.\n"); return; }
            if (tipo.equalsIgnoreCase("CAMION") || tipo.equalsIgnoreCase("VAN") || tipo.equalsIgnoreCase("MOTO")) break;
            System.out.println("  ⚠  Tipo inválido. Solo se permite: CAMION, VAN, MOTO.");
        }

        String id;
        while (true) {
            id = pedirString("  ID vehículo (ej. V101) (q=salir): ", "V101");
            if (id == null) { System.out.println("  Cancelado.\n"); return; }
            if (id.toUpperCase().matches("V\\d{1,4}")) break;
            System.out.println("  ⚠  Formato inválido. Debe ser V seguido de 1 a 4 dígitos (ej. V101).");
        }

        int n = pedirInt("  ¿Cuántos registros? [5] (q=salir): ", 5, 100);
        if (n == Integer.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }

        List<TelemetriaEvento> resultados = dao.obtenerUltimosRegistros(tipo.toUpperCase(), id.toUpperCase(), n);

        if (resultados.isEmpty()) {
            System.out.println("\n  ⚠  No se encontraron registros para " + tipo + "/" + id);
        } else {
            System.out.printf("\n  ✓  %d registro(s) encontrados:%n%n", resultados.size());
            System.out.println("  " + "─".repeat(80));
            for (int i = 0; i < resultados.size(); i++)
                System.out.printf("  [%2d] %s%n", i + 1, resultados.get(i));
            System.out.println("  " + "─".repeat(80));
        }
        System.out.println();
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────

    private static void crudUpdate() throws Exception {
        System.out.println("── [UPDATE] Actualizar vehículo ──────────────────────");

        String tipo;
        while (true) {
            tipo = pedirString("  Tipo (CAMION/VAN/MOTO) (q=salir): ", "");
            if (tipo == null) { System.out.println("  Cancelado.\n"); return; }
            if (tipo.equalsIgnoreCase("CAMION") || tipo.equalsIgnoreCase("VAN") || tipo.equalsIgnoreCase("MOTO")) break;
            System.out.println("  ⚠  Tipo inválido. Solo se permite: CAMION, VAN, MOTO.");
        }

        String id;
        while (true) {
            id = pedirString("  ID vehículo (ej. V101) (q=salir): ", "");
            if (id == null) { System.out.println("  Cancelado.\n"); return; }
            if (id.isEmpty()) { System.out.println("  ⚠  ID obligatorio."); continue; }
            if (!id.toUpperCase().matches("V\\d{1,4}")) {
                System.out.println("  ⚠  Formato inválido. Debe ser V seguido de 1 a 4 dígitos (ej. V101).");
                continue;
            }
            // Verificar que existe en HBase en lugar de validar rango
            List<TelemetriaEvento> check = dao.obtenerUltimosRegistros(tipo.toUpperCase(), id.toUpperCase(), 1);
            if (check.isEmpty()) {
                System.out.println("  ⚠  No existe ningún registro para " + tipo.toUpperCase() + "/" + id.toUpperCase() + ".");
                continue;
            }
            break;
        }

        List<TelemetriaEvento> actual = dao.obtenerUltimosRegistros(tipo.toUpperCase(), id.toUpperCase(), 1);
        if (actual.isEmpty()) {
            System.out.println("\n  ⚠  No existe ningún registro para " + tipo + "/" + id + ". Usa CREATE.\n");
            return;
        }

        TelemetriaEvento base = actual.get(0);
        System.out.println("\n  Estado actual: " + base);

        float lat;
        while (true) {
            lat = pedirFloat("\n  Nueva latitud [Enter=sin cambio] (q=salir): ", base.getLat());
            if (lat == Float.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            if (lat >= -90 && lat <= 90) break;
            System.out.println("  ⚠  Latitud fuera de rango [-90, 90].");
        }

        float lon;
        while (true) {
            lon = pedirFloat("  Nueva longitud [Enter=sin cambio] (q=salir): ", base.getLon());
            if (lon == Float.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            if (lon >= -180 && lon <= 180) break;
            System.out.println("  ⚠  Longitud fuera de rango [-180, 180].");
        }

        float alt;
        while (true) {
            alt = pedirFloat("  Altitud metros [55.0] (q=salir): ", 55.0f);
            if (alt == Float.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            if (alt >= 0 && alt <= 8848) break;
            System.out.println("  ⚠  Altitud fuera de rango [0-8848] metros.");
        }

        int vel;
        while (true) {
            vel = pedirInt("  Nueva velocidad km/h [Enter=sin cambio] (q=salir): ", base.getVel(), 200);
            if (vel == Integer.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            break;
        }

        int comb;
        while (true) {
            comb = pedirInt("  Nuevo combustible % [Enter=sin cambio] (q=salir): ", base.getCombustible(), 100);
            if (comb == Integer.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            break;
        }

        float temp;
        while (true) {
            temp = pedirFloat("  Nueva temperatura motor °C [Enter=sin cambio] (q=salir): ", base.getTempMotor());
            if (temp == Float.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            if (temp >= 0 && temp <= 200) break;
            System.out.println("  ⚠  Temperatura fuera de rango [0-200] °C.");
        }

        int rpm;
        while (true) {
            rpm = pedirInt("  Nuevos RPM [Enter=sin cambio] (q=salir): ", base.getRpm(), 10000);
            if (rpm == Integer.MIN_VALUE) { System.out.println("  Cancelado.\n"); return; }
            break;
        }

        String conductor;
        while (true) {
            conductor = pedirString("  Nuevo conductor ID [Enter=sin cambio] (q=salir): ", null);
            if (conductor == null) break;
            if (conductor.matches("(EMP|CON)-\\d+")) break;
            System.out.println("  ⚠  Formato inválido. Debe ser EMP-XXX o CON-XXX (ej. EMP-001).");
        }

        String ruta;
        while (true) {
            ruta = pedirString("  Nueva ruta ID [Enter=sin cambio] (q=salir): ", null);
            if (ruta == null) break;
            if (ruta.matches("RUTA-[A-Z0-9-]+")) break;
            System.out.println("  ⚠  Formato inválido. Debe ser RUTA-XXX (ej. RUTA-01).");
        }

        String modelo;
        while (true) {
            modelo = pedirString("  Nuevo modelo [Enter=sin cambio] (q=salir): ", null);
            if (modelo == null || !modelo.isEmpty()) break;
            System.out.println("  ⚠  Modelo no puede estar vacío si se introduce.");
        }

        TelemetriaEvento updated = new TelemetriaEvento();
        updated.setTipoVehiculo(base.getTipoVehiculo());
        updated.setIdVehiculo(base.getIdVehiculo());
        updated.setTimestamp(System.currentTimeMillis());
        updated.setLat(lat); updated.setLon(lon); updated.setAlt(alt);
        updated.setVel(vel); updated.setCombustible(comb);
        updated.setTempMotor(temp); updated.setRpm(rpm);
        updated.setAlerta(base.getAlerta());
        updated.setConductorId(conductor == null ? base.getConductorId() : conductor);
        updated.setRutaId(ruta == null ? base.getRutaId() : ruta);
        updated.setModelo(modelo == null ? base.getModelo() : modelo);

        dao.insertar(updated);
        System.out.println("\n  ✓  Registro actualizado:");
        System.out.println("     " + updated);
        System.out.println();
    }

    // ── DELETE ────────────────────────────────────────────────────────────────

    private static void crudDelete() throws Exception {
        System.out.println("── [DELETE] Eliminar registros de un vehículo ────────");

        String tipo;
        while (true) {
            tipo = pedirString("  Tipo (CAMION/VAN/MOTO) (q=salir): ", "");
            if (tipo == null) { System.out.println("  Cancelado.\n"); return; }
            if (tipo.equalsIgnoreCase("CAMION") || tipo.equalsIgnoreCase("VAN") || tipo.equalsIgnoreCase("MOTO")) break;
            System.out.println("  ⚠  Tipo inválido. Solo se permite: CAMION, VAN, MOTO.");
        }

        String id;
        while (true) {
            id = pedirString("  ID vehículo (ej. V101) (q=salir): ", "");
            if (id == null) { System.out.println("  Cancelado.\n"); return; }
            if (id.isEmpty()) { System.out.println("  ⚠  ID obligatorio."); continue; }
            if (!id.toUpperCase().matches("V\\d{1,4}")) {
                System.out.println("  ⚠  Formato inválido. Debe ser V seguido de 1 a 4 dígitos (ej. V101).");
                continue;
            }
            // Verificar que existe en HBase en lugar de validar rango
            List<TelemetriaEvento> check = dao.obtenerUltimosRegistros(tipo.toUpperCase(), id.toUpperCase(), 1);
            if (check.isEmpty()) {
                System.out.println("  ⚠  No existe ningún registro para " + tipo.toUpperCase() + "/" + id.toUpperCase() + ".");
                continue;
            }
            break;
        }

        // Verificar que existe antes de intentar eliminar
        List<TelemetriaEvento> existente = dao.obtenerUltimosRegistros(tipo.toUpperCase(), id.toUpperCase(), 1);
        if (existente.isEmpty()) {
            System.out.println("\n  ⚠  No existe ningún registro para " + tipo + "/" + id + ".\n");
            return;
        }

        System.out.println("  ¿Qué deseas eliminar?");
        System.out.println("    A = Solo el último registro");
        System.out.println("    B = Todos los registros del vehículo");
        System.out.print("  Opción (q=salir): ");
        String solo = sc.nextLine().trim().toLowerCase();
        if (solo.equalsIgnoreCase("q")) { System.out.println("  Cancelado.\n"); return; }

        if (solo.equalsIgnoreCase("a")) {
            boolean ok = dao.eliminarUltimoRegistro(tipo.toUpperCase(), id.toUpperCase());
            System.out.println(ok
                    ? "\n  ✓  Último registro eliminado."
                    : "\n  ⚠  No se encontró registro para eliminar.");
        } else if (solo.equalsIgnoreCase("b")) {
            int n = dao.eliminarTodosRegistros(tipo.toUpperCase(), id.toUpperCase());
            if (n > 0) {
                System.out.printf("\n  ✓  Vehículo %s/%s eliminado correctamente. %d registro(s) borrado(s).%n",
                        tipo.toUpperCase(), id.toUpperCase(), n);
            } else {
                System.out.println("\n  ⚠  No se encontraron registros para eliminar.");
            }
        } else {
            System.out.println("\n  ⚠  Opción inválida. Usa A o B.");
        }
        // Salto de línea
        System.out.println();
    }

    // ── CRUD AUTO ─────────────────────────────────────────────────────────────

    private static void crudAuto() throws Exception {
        System.out.println("── [CRUD AUTO] 5 vehículos aleatorios ───────────────");

        // ── FASE INSERT ───────────────────────────────────────
        System.out.print("\n  ¿Insertar 5 nuevos vehículos aleatorios? [s/N]: ");
        String respInsert = sc.nextLine().trim().toLowerCase();
        if (!respInsert.equals("s") && !respInsert.equals("si")) {
            System.out.println("  CRUD automático cancelado.\n");
            return;
        }

        String[] tiposDisp = {"CAMION", "VAN", "MOTO"};
        Random rnd = new Random();
        List<TelemetriaEvento> insertados = new ArrayList<>();

        System.out.println("\n  [CREATE] Insertando 5 vehículos...");
        for (int v = 0; v < 5; v++) {
            String tipo = tiposDisp[rnd.nextInt(tiposDisp.length)];
            String idNuevo = null;

            // Generar ID aleatorio según el tipo de vehículo
            int rangoMin = switch (tipo) {
                case "CAMION" -> 100;
                case "VAN"    -> 200;
                case "MOTO"   -> 400;
                default       -> 100;
            };
            int rangoMax = rangoMin + 99;

            for (int n = rangoMin; n <= rangoMax; n++) {
                String candidato = "V" + n;
                boolean yaUsado = insertados.stream()
                        .anyMatch(e -> e.getTipoVehiculo().equals(tipo)
                                && e.getIdVehiculo().equals(candidato));
                if (!yaUsado) {
                    List<TelemetriaEvento> check = dao.obtenerUltimosRegistros(tipo, candidato, 1);
                    if (check.isEmpty()) {
                        idNuevo = candidato;
                        break;
                    }
                }
            }

            if (idNuevo == null) {
                System.out.println("  ⚠  Rango de IDs para " + tipo + " completamente ocupado (V"
                        + rangoMin + "-V" + rangoMax + "). No se pueden insertar más vehículos de este tipo.");
                continue;
            }

            TelemetriaEvento nuevo = new TelemetriaEvento();
            nuevo.setTipoVehiculo(tipo);
            nuevo.setIdVehiculo(idNuevo);
            nuevo.setTimestamp(System.currentTimeMillis());
            nuevo.setLat(27.8f + rnd.nextFloat() * 0.4f);
            nuevo.setLon(-15.7f + rnd.nextFloat() * 0.3f);
            nuevo.setAlt(20.0f + rnd.nextFloat() * 200f);
            nuevo.setVel(30 + rnd.nextInt(100));
            nuevo.setCombustible(20 + rnd.nextInt(80));
            nuevo.setTempMotor(75.0f + rnd.nextFloat() * 35f);
            nuevo.setRpm(800 + rnd.nextInt(2800));

            float nuevaTemp = nuevo.getTempMotor();

            if (nuevaTemp > 110f) {
                nuevo.setAlerta(TelemetriaEvento.ALERTA_SOBRECALENTAMIENTO);
            } else if (nuevo.getCombustible() <= 10) {
                nuevo.setAlerta(TelemetriaEvento.ALERTA_COMBUSTIBLE_BAJO);
            } else if (nuevo.getVel() > 120) {
                nuevo.setAlerta(TelemetriaEvento.ALERTA_VELOCIDAD);
            } else {
                nuevo.setAlerta(TelemetriaEvento.ALERTA_OK);
            }

            nuevo.setConductorId("CON-" + (100 + rnd.nextInt(900)));
            nuevo.setRutaId("RUTA-" + (1 + rnd.nextInt(50)));
            nuevo.setModelo(new String[]{
                    "Volvo FH16","Mercedes Actros","Ford Transit",
                    "VW Transporter","BMW R1250 GS","Renault Master",
                    "Iveco Daily","MAN TGX","Scania R500","DAF XF"
            }[rnd.nextInt(10)]);
            dao.insertar(nuevo);
            insertados.add(nuevo);
            System.out.println("  ✓  [" + (v + 1) + "] " + nuevo);
        }

        if (insertados.isEmpty()) {
            System.out.println("  ⚠  No se pudo insertar ningún vehículo.\n");
            return;
        }

        // ── FASE READ ─────────────────────────────────────────
        Thread.sleep(200);
        System.out.println("\n  [READ] Registros insertados:");
        System.out.println("  " + "─".repeat(80));
        for (TelemetriaEvento e : insertados) {
            List<TelemetriaEvento> leido = dao.obtenerUltimosRegistros(e.getTipoVehiculo(), e.getIdVehiculo(), 1);
            if (!leido.isEmpty()) System.out.println("  → " + leido.get(0).toString());
        }
        System.out.println("  " + "─".repeat(80));

        // ── FASE UPDATE ───────────────────────────────────────
        System.out.print("\n  ¿Actualizar los 5 registros automáticamente? [s/N]: ");
        String respUpdate = sc.nextLine().trim().toLowerCase();
        List<TelemetriaEvento> actualizados = new ArrayList<>(insertados);

        if (respUpdate.equals("s") || respUpdate.equals("si")) {
            System.out.println("\n  [UPDATE] Actualizando registros...");
            actualizados.clear();
            for (TelemetriaEvento e : insertados) {
                TelemetriaEvento upd = new TelemetriaEvento();
                upd.setTipoVehiculo(e.getTipoVehiculo());
                upd.setIdVehiculo(e.getIdVehiculo());
                upd.setTimestamp(System.currentTimeMillis());
                upd.setLat(27.8f + rnd.nextFloat() * 0.4f);
                upd.setLon(-15.7f + rnd.nextFloat() * 0.3f);
                upd.setAlt(20.0f + rnd.nextFloat() * 200f);
                upd.setVel(30 + rnd.nextInt(100));
                upd.setCombustible(20 + rnd.nextInt(80));
                upd.setTempMotor(75.0f + rnd.nextFloat() * 35f);
                upd.setRpm(800 + rnd.nextInt(2800));

                float nuevaTemp = upd.getTempMotor();

                if (nuevaTemp > 110f) {
                    upd.setAlerta(TelemetriaEvento.ALERTA_SOBRECALENTAMIENTO);
                } else if (upd.getCombustible() <= 10) {
                    upd.setAlerta(TelemetriaEvento.ALERTA_COMBUSTIBLE_BAJO);
                } else if (upd.getVel() > 120) {
                    upd.setAlerta(TelemetriaEvento.ALERTA_VELOCIDAD);
                } else {
                    upd.setAlerta(TelemetriaEvento.ALERTA_OK);
                }

                upd.setConductorId("CON-" + (100 + rnd.nextInt(900)));
                upd.setRutaId("RUTA-" + (1 + rnd.nextInt(50)));
                upd.setModelo(new String[]{
                        "Volvo FH16","Mercedes Actros","Ford Transit",
                        "VW Transporter","BMW R1250 GS","Renault Master",
                        "Iveco Daily","MAN TGX","Scania R500","DAF XF"
                }[rnd.nextInt(10)]);
                dao.insertar(upd);
                actualizados.add(upd);
                System.out.println("  ✓  " + upd);
            }

            Thread.sleep(200);
            System.out.println("\n  [READ] Estado tras actualización:");
            System.out.println("  " + "─".repeat(80));
            for (TelemetriaEvento e : actualizados) {
                List<TelemetriaEvento> leido = dao.obtenerUltimosRegistros(e.getTipoVehiculo(), e.getIdVehiculo(), 1);
                if (!leido.isEmpty()) System.out.println("  → " + leido.get(0));
            }
            System.out.println("  " + "─".repeat(80));
        }

        // ── FASE DELETE ───────────────────────────────────────
        System.out.print("\n  ¿Eliminar los " + insertados.size() + " vehículos de demo? [s/N]: ");
        String respDelete = sc.nextLine().trim().toLowerCase();
        if (respDelete.equals("s") || respDelete.equals("si")) {
            System.out.println("\n  [DELETE] Eliminando registros...");
            for (TelemetriaEvento e : insertados) {
                int n = dao.eliminarTodosRegistros(e.getTipoVehiculo(), e.getIdVehiculo());
                System.out.printf("  ✓  %s/%s → %d registro(s) eliminado(s).%n",
                        e.getTipoVehiculo(), e.getIdVehiculo(), n);
            }
        } else {
            System.out.println("  Los registros se mantienen. Usa la opción D para eliminarlos manualmente.");
        }

        System.out.println("\n CRUD automático completado.\n");
    }

    // ── Listar registros ─────────────────────────────────────────────────────────────
    private static void crudListarPorTipo() throws Exception {
        System.out.println("── [LISTAR] Registros por tipo de vehículo ───────────");

        System.out.print("  Tipo (CAMION/VAN/MOTO/ALL) [ALL] (q=salir): ");
        String tipo = sc.nextLine().trim();
        if (tipo.equalsIgnoreCase("q")) { System.out.println("  Cancelado.\n"); return; }
        if (tipo.isEmpty()) tipo = "ALL";

        System.out.print("  ¿Cuántos registros por vehículo? [3]: ");
        String nStr = sc.nextLine().trim();
        int n = nStr.isEmpty() ? 3 : Integer.parseInt(nStr);

        // Obtener todos los vehículos directamente de HBase
        List<TelemetriaEvento> todosVehiculos = dao.obtenerUltimoEstadoTodos();

        if (todosVehiculos.isEmpty()) {
            System.out.println("\n  ⚠  No hay vehículos registrados en HBase.\n");
            return;
        }

        boolean hayDatos = false;
        for (TelemetriaEvento v : todosVehiculos) {
            if (!tipo.equalsIgnoreCase("ALL") && !v.getTipoVehiculo().equalsIgnoreCase(tipo)) continue;

            List<TelemetriaEvento> registros = dao.obtenerUltimosRegistros(
                    v.getTipoVehiculo(), v.getIdVehiculo(), n);
            if (registros.isEmpty()) continue;

            hayDatos = true;
            System.out.println("\n  ── " + v.getTipoVehiculo() + "/" + v.getIdVehiculo() + " ──");
            for (int i = 0; i < registros.size(); i++)
                System.out.printf("  [%d] %s%n", i + 1, registros.get(i));
        }

        if (!hayDatos)
            System.out.println("\n  ⚠  No hay registros para el tipo: " + tipo);
        System.out.println();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  RESTO DE OPCIONES DEL MENÚ PRINCIPAL
    // ══════════════════════════════════════════════════════════════════════════

    private static void inicializarTabla() throws Exception {
        System.out.println("\n── Inicializando esquema HBase ───────────────────────");
        EsquemaHBase.inicializarTabla();
        System.out.println("  ✓  Tabla lista.\n");
    }

    private static void ejecutarSimulacion() {
        System.out.println("\n── Simulación de Ingesta ─────────────────────────────");
        System.out.print("  ¿Cuántos ciclos? (-1 = continuo, num > 0 = cantidad, Enter = 30, q o 0 = salir): ");
        String input = sc.nextLine().trim().toLowerCase();

        if (input.equals("q") || input.equals("cancel")) return;

        try {
            int ciclos = input.isEmpty() ? 30 : Integer.parseInt(input);

            // Control estricto: solo permitimos -1 o números positivos
            if (ciclos < -1) {
                System.out.println(" ⚠ Opción no válida. Use -1 para continuo o números positivos.");
                return;
            }

            // Si ciclos es 0, quizás también quieras avisar
            if (ciclos == 0) {
                System.out.println(" Ejecución terminada (0 ciclos solicitados).");
                return;
            }

            SimuladorFlota simulador = new SimuladorFlota(dao);
            simulador.iniciar(ciclos);

        } catch (NumberFormatException e) {
            System.out.println("⚠ Opción no válida, Por favor, introduce una opción válida.");
        }
    }

    private static void consulta1UltimosRegistros() throws Exception {
        System.out.println("\n── Consulta 1: Últimos registros de un vehículo ──────");

        System.out.print("  Tipo (CAMION/VAN/MOTO) [CAMION] (q = salir): ");
        String tipo = sc.nextLine().trim();
        if (tipo.equalsIgnoreCase("q")) { System.out.println("  Consulta cancelada.\n"); return; }
        if (tipo.isEmpty()) tipo = "CAMION";

        System.out.print("  ID vehículo [V101] (q=salir): ");
        String id = sc.nextLine().trim();
        if (id.equalsIgnoreCase("q")) { System.out.println("  Consulta cancelada.\n"); return; }
        if (id.isEmpty()) id = "V101";

        System.out.print("  ¿Cuántos registros? [10] (q=salir): ");
        String nStr = sc.nextLine().trim();
        if (nStr.equalsIgnoreCase("q")) { System.out.println("  Consulta cancelada.\n"); return; }
        int n = nStr.isEmpty() ? 10 : Integer.parseInt(nStr);

        System.out.println();
        List<TelemetriaEvento> resultados = dao.obtenerUltimosRegistros(tipo, id, n);

        if (resultados.isEmpty()) {
            System.out.println("  ⚠  No se encontraron registros para " + tipo + "/" + id);
        } else {
            System.out.printf("  ✓  %d registros encontrados para %s/%s:%n%n", resultados.size(), tipo, id);
            System.out.println("  " + "─".repeat(80));
            for (int i = 0; i < resultados.size(); i++)
                System.out.printf("  [%2d] %s%n", i + 1, resultados.get(i));
            System.out.println("  " + "─".repeat(80));
        }
        System.out.println();
    }

    private static void consulta2VelocidadAlta() throws Exception {
        System.out.println("\n── Consulta 2: Vehículos con alta velocidad ───────");

        System.out.print("  Umbral velocidad km/h [100] (q = salir): ");
        String umbralStr = sc.nextLine().trim();
        if (umbralStr.equalsIgnoreCase("q")) { System.out.println("  Consulta cancelada.\n"); return; }
        int umbral = umbralStr.isEmpty() ? 100 : Integer.parseInt(umbralStr);

        System.out.print("  Ventana temporal en minutos [60] (q=salir): ");
        String minStr = sc.nextLine().trim();
        if (minStr.equalsIgnoreCase("q")) { System.out.println("  Consulta cancelada.\n"); return; }
        int minutos = minStr.isEmpty() ? 60 : Integer.parseInt(minStr);

        System.out.println();
        List<TelemetriaEvento> resultados = dao.buscarVelocidadSuperior(umbral, minutos);

        if (resultados.isEmpty()) {
            System.out.printf("  ⚠  Sin vehículos con vel>%d km/h en los últimos %d min.%n", umbral, minutos);
        } else {
            System.out.printf("  ✓  %d registro(s) con vel>%d km/h en los últimos %d minutos:%n%n",
                    resultados.size(), umbral, minutos);
            System.out.println("  " + "─".repeat(80));
            for (TelemetriaEvento e : resultados) {
                String marca = e.getVel() > 120 ? " CRÍTICO" : " ALERTA";
                System.out.printf("  %s → %s | Vel: %d km/h%s%n",
                        e.getTipoVehiculo() + "/" + e.getIdVehiculo(),
                        e.getFechaFormateada(), e.getVel(), marca);
            }
            System.out.println("  " + "─".repeat(80));
        }
        System.out.println();
    }

    private static void dashboard() throws Exception {
        System.out.println("\n── Dashboard: Último Estado de la Flota ─────────────");
        System.out.print("  Modo live (auto-refresh)? [s/N]: ");
        String live = sc.nextLine().trim().toLowerCase();

        DashboardConsola dash = new DashboardConsola(dao);

        if (live.equals("s") || live.equals("si") || live.equals("y")) {
            System.out.print("  Intervalo de refresco en segundos [5]: ");
            String intervStr = sc.nextLine().trim();
            int interv = intervStr.isEmpty() ? 5 : Integer.parseInt(intervStr);
            System.out.println("  (Escribe 'q' + Enter para volver al menú)");
            Thread.sleep(1500);
            dash.iniciarModoLive(interv, -1);
        } else {
            dash.mostrar();
        }
    }

    private static void limpiarTabla() throws Exception {
        System.out.println("\n── Limpiar tabla ─────────────────────────────────────");
        System.out.print("  ⚠  Esto ELIMINARÁ TODOS los datos. Confirmar (SI/NO): ");
        String conf = sc.nextLine().trim();
        if (conf.equalsIgnoreCase("SI") || conf.equalsIgnoreCase("si")) {
            EsquemaHBase.eliminarTabla();
            EsquemaHBase.inicializarTabla();
            System.out.println("  ✓  Tabla reiniciada (vacía).\n");
        } else {
            System.out.println("  Operación cancelada.\n");
        }
    }

    private static float pedirFloat(String mensaje, float defecto) {
        while (true) {
            System.out.print(mensaje);
            String input = sc.nextLine().trim();
            if (input.isEmpty()) return defecto;
            if (input.equalsIgnoreCase("q")) return Float.MIN_VALUE;
            try {
                return Float.parseFloat(input.replace(",", "."));
            } catch (NumberFormatException e) {
                System.out.println("  ⚠  Número decimal inválido (ej. 28.1234).");
            }
        }
    }

    private static int pedirInt(String mensaje, int defecto, int max) {
        while (true) {
            System.out.print(mensaje);
            String input = sc.nextLine().trim();
            if (input.isEmpty()) return defecto;
            if (input.equalsIgnoreCase("q")) return Integer.MIN_VALUE;
            try {
                int val = Integer.parseInt(input);
                if (val < 0 || val > max) {
                    System.out.println("  ⚠  Valor fuera de rango [0-" + max + "].");
                } else {
                    return val;
                }
            } catch (NumberFormatException e) {
                System.out.println("  ⚠  Número entero inválido.");
            }
        }
    }

    private static String pedirString(String mensaje, String defecto) {
        while (true) {
            System.out.print(mensaje);
            String input = sc.nextLine().trim();
            if (input.isEmpty()) return defecto;
            if (input.equalsIgnoreCase("q")) return null;
            if (input.matches("[a-zA-Z0-9áéíóúÁÉÍÓÚñÑ\\s\\-.]+")) return input;
            System.out.println("  ⚠  Caracteres no permitidos. Usa letras, números, guiones y espacios.");
        }
    }

    private static boolean validarIdPorTipo(String tipo, String id) {
        if (!id.matches("V\\d{1,4}")) {
            System.out.println("  ⚠  ID inválido. Formato: V seguido de 1 a 4 dígitos (ej. V101).");
            return false;
        }
        int numero = Integer.parseInt(id.substring(1));
        return switch (tipo.toUpperCase()) {
            case "CAMION" -> {
                if (numero < 100 || numero > 199) {
                    System.out.println("  ⚠  CAMION: ID debe estar entre V100 y V199.");
                    yield false;
                }
                yield true;
            }
            case "VAN" -> {
                if (numero < 200 || numero > 299) {
                    System.out.println("  ⚠  VAN: ID debe estar entre V200 y V299.");
                    yield false;
                }
                yield true;
            }
            case "MOTO" -> {
                if (numero < 400 || numero > 499) {
                    System.out.println("  ⚠  MOTO: ID debe estar entre V400 y V499.");
                    yield false;
                }
                yield true;
            }
            default -> false;
        };
    }
}