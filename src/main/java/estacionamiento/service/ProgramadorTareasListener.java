package estacionamiento.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import estacionamiento.dto.ResultadoBatchSuscripcionesDTO;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraTipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.LugarRepositoryMySQL;
import estacionamiento.repository.mysql.PagoRepositoryMySQL;
import estacionamiento.repository.mysql.PagoSuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTPRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTVRepositoryMySQL;
import estacionamiento.repository.mysql.ReservaRepositoryMySQL;
import estacionamiento.repository.mysql.SuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.TipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.repository.mysql.VehiculoRepositoryMySQL;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JPAUtil;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public class ProgramadorTareasListener implements ServletContextListener {

    private static final ZoneId ZONA_ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final LocalTime HORA_BATCH_SUSCRIPCIONES = LocalTime.of(0, 5);

    private ScheduledExecutorService scheduler;
    private ReservaService reservaService;
    private SuscripcionService suscripcionService;

    /**
     * Calcula los segundos de espera inicial desde {@code ahora} hasta la próxima
     * ocurrencia de {@code horaObjetivo} en la misma zona horaria.
     * Si la hora objetivo ya ocurrió (o coincide exactamente con {@code ahora}),
     * programa la ejecución para el día siguiente.
     */
    public static long calcularDelayInicialSegundos(ZonedDateTime ahora, LocalTime horaObjetivo) {
        if (ahora == null || horaObjetivo == null) {
            throw new IllegalArgumentException("La fecha/hora actual y la hora objetivo son obligatorias.");
        }
        ZonedDateTime proximaEjecucion = ahora.toLocalDate()
                .atTime(horaObjetivo)
                .atZone(ahora.getZone());
        if (!proximaEjecucion.isAfter(ahora)) {
            proximaEjecucion = proximaEjecucion.plusDays(1);
        }
        return Duration.between(ahora, proximaEjecucion).getSeconds();
    }

    @Override
    public void contextInitialized(ServletContextEvent sce) {
    	
        System.out.println("[SISTEMA] Iniciando motor de tareas en segundo plano...");

        ReservaRepositoryMySQL reservaRepo = new ReservaRepositoryMySQL();
        LugarRepositoryMySQL lugarRepo = new LugarRepositoryMySQL();
        VehiculoRepositoryMySQL vehiculoRepo = new VehiculoRepositoryMySQL();
        UsuarioRepositoryMySQL usuarioRepo = new UsuarioRepositoryMySQL();
        TipoEstadiaRepositoryMySQL tipoEstadiaRepo = new TipoEstadiaRepositoryMySQL();
        PrecioHistoricoTVRepositoryMySQL precioRepo = new PrecioHistoricoTVRepositoryMySQL();
        PagoRepositoryMySQL pagoRepo = new PagoRepositoryMySQL();
        
        SuscripcionRepositoryMySQL suscripcionRepo = new SuscripcionRepositoryMySQL();
        TipoPlanRepositoryMySQL tipoPlanRepo = new TipoPlanRepositoryMySQL();
        PrecioHistoricoTPRepositoryMySQL precioHistRepo = new PrecioHistoricoTPRepositoryMySQL();
        PagoSuscripcionRepositoryMySQL pagoSuscRepo = new PagoSuscripcionRepositoryMySQL();
        
        NotificacionService notifService = new NotificacionService();
        this.suscripcionService = new SuscripcionService(
            suscripcionRepo, usuarioRepo, tipoPlanRepo, precioHistRepo, pagoSuscRepo,
            notifService, Clock.system(ZONA_ARGENTINA),
            new CocheraRepositoryMySQL(), lugarRepo, vehiculoRepo
        ); 

        this.reservaService = new ReservaService(
            reservaRepo, lugarRepo, vehiculoRepo, usuarioRepo, tipoEstadiaRepo, 
            precioRepo, this.suscripcionService, pagoRepo, notifService,
            new CocheraTipoEstadiaRepositoryMySQL()
        );

        // Pool de 2 hilos: evita que el batch diario de suscripciones bloquee las alertas de reservas
        scheduler = Executors.newScheduledThreadPool(2);

        // Tarea 1: Alertas y cancelaciones de reservas cada 1 minuto
        Runnable tareaAlertas = () -> {
            try {
                reservaService.notificarAlertasDeTiempo(); 
                reservaService.cancelarReservasNoPagadasPorVencer();
            } catch (Throwable t) {
                Exception ex = (t instanceof Exception) ? (Exception) t : new Exception(t);
                AppLogger.error("Error en tarea programada de reservas", ex);
            }
        };
        scheduler.scheduleAtFixedRate(tareaAlertas, 2, 1, TimeUnit.MINUTES);

        // Tarea 2: Batch diario de suscripciones y facturación a las 00:05 hora Argentina
        Runnable tareaBatchSuscripciones = () -> {
            try {
                ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();
                AppLogger.info("[BATCH SUSCRIPCIONES] Ejecución diaria finalizada: " + resultado);
            } catch (Throwable t) {
                Exception ex = (t instanceof Exception) ? (Exception) t : new Exception(t);
                AppLogger.error("Error fatal en batch diario de suscripciones", ex);
            }
        };

        long delayInicialSegundos = calcularDelayInicialSegundos(
            ZonedDateTime.now(ZONA_ARGENTINA),
            HORA_BATCH_SUSCRIPCIONES
        );
        scheduler.scheduleAtFixedRate(
            tareaBatchSuscripciones,
            delayInicialSegundos,
            TimeUnit.DAYS.toSeconds(1),
            TimeUnit.SECONDS
        );
        AppLogger.info("[SISTEMA] Batch diario de suscripciones programado a las 00:05 AR (próxima ejecución en " + delayInicialSegundos + " s).");
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        // Es vital apagar el hilo cuando detenemos Tomcat para evitar fugas de memoria (Memory Leaks)
        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.shutdownNow();
            System.out.println("[SISTEMA] Motor de tareas en segundo plano detenido.");
        }
        if (JPAUtil.getEntityManagerFactory() != null && JPAUtil.getEntityManagerFactory().isOpen()) {
            JPAUtil.getEntityManagerFactory().close();
        }
    }
}