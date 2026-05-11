package com.flota.view;

public class vistaPanel {

    public static void mostrarBienvenida() {
        System.out.println("""
                
                ╔══════════════════════════════════════════════════════════════════════════════╗
                ║  SISTEMA DE TELEMETRÍA DE ADMINISTRACIÓN Y MONITOREO DE VEHÍCULOS CON HBASE  ║
                ║                     ABP NoSQL - AED UT4 | CIFP Villa de Agüimes              ║
                ╚══════════════════════════════════════════════════════════════════════════════╝
                
                  Motor: Apache HBase (Columnar / Wide-column)
                  Paradigma: NoSQL orientado a columnas - CAP: CP
                  Caso de uso: Telemetría en tiempo real para 500 vehículos
                """);
    }

    public static void mostrarMenu() {
        System.out.println("""
              ┌─────────────────────────────────────────────┐
              │  MENÚ PRINCIPAL                             │
              ├─────────────────────────────────────────────┤
              │  1 → Inicializar tabla HBase                │
              │  2 → CRUD de vehículos (registrar flota)    │
              │  3 → Iniciar ingesta                        │
              │  4 → Consulta 1: Últimos N registros        │
              │  5 → Consulta 2: Velocidad alta (1h)        │
              │  6 → Dashboard: Estado de la flota          │
              │  7 → Limpiar/reiniciar tabla                │
              │  0 → Salir                                  │
              └─────────────────────────────────────────────┘
              Opción:\s""");
    }

    public static void mostrarMenuCRUD() {
        System.out.println("""
              ┌─────────────────────────────────────────────┐
              │  CRUD INTERACTIVO                           │
              ├─────────────────────────────────────────────┤
              │  C → Insertar vehículo  (Create)            │
              │  R → Leer registros     (Read)              │
              │  U → Actualizar vehículo (Update)           │
              │  D → Eliminar registros (Delete)            │
              │  A → CRUD automático    (todas las ops)     │
              │  L → Listar por tipo de vehículo            │
              │  0 → Volver al menú principal               │
              └─────────────────────────────────────────────┘
              Opción:\s""");
    }
}
