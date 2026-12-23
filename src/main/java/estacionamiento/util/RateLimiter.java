package estacionamiento.util;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Limitador de tasa (Rate Limiter) thread-safe en memoria basado en ventana deslizante.
 * Incluye limpieza periódica de entradas expiradas para evitar fugas de memoria e inyección
 * de {@link Clock} para pruebas unitarias determinísticas.
 */
public class RateLimiter {

    public static final int LIMPIEZA_CADA_N_VERIFICACIONES = 100;

    private final Clock clock;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final AtomicInteger contadorOperaciones = new AtomicInteger(0);

    private static final class Bucket {
        final Deque<Long> timestamps = new ArrayDeque<>();
        volatile long ventanaMs;

        Bucket(long ventanaMs) {
            this.ventanaMs = ventanaMs;
        }
    }

    public static final class Resultado {
        private final boolean permitido;
        private final long retryAfterSegundos;
        private final int restantes;

        public Resultado(boolean permitido, long retryAfterSegundos, int restantes) {
            this.permitido = permitido;
            this.retryAfterSegundos = retryAfterSegundos;
            this.restantes = restantes;
        }

        public boolean isPermitido() {
            return permitido;
        }

        public long getRetryAfterSegundos() {
            return retryAfterSegundos;
        }

        public int getRestantes() {
            return restantes;
        }
    }

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    public RateLimiter(Clock clock) {
        this.clock = (clock != null) ? clock : Clock.systemUTC();
    }

    /**
     * Evalúa de forma atómica si la clave puede consumir un intento dentro de la ventana.
     * Si está dentro del límite, registra el intento y retorna {@code permitido = true}.
     * Si excede el límite, no registra el intento y retorna {@code permitido = false}
     * con los segundos restantes en {@code retryAfterSegundos}.
     */
    public Resultado intentarConsumir(String clave, int maxIntentos, Duration ventana) {
        if (clave == null || clave.trim().isEmpty()) {
            throw new IllegalArgumentException("La clave de rate limit no puede estar vacía.");
        }
        if (maxIntentos <= 0) {
            throw new IllegalArgumentException("maxIntentos debe ser mayor a cero.");
        }
        if (ventana == null || ventana.isZero() || ventana.isNegative()) {
            throw new IllegalArgumentException("La ventana de tiempo debe ser positiva.");
        }

        if (contadorOperaciones.incrementAndGet() % LIMPIEZA_CADA_N_VERIFICACIONES == 0) {
            limpiarExpiradas();
        }

        long ahoraMs = clock.millis();
        long ventanaMs = ventana.toMillis();
        Bucket bucket = buckets.computeIfAbsent(clave, k -> new Bucket(ventanaMs));

        synchronized (bucket) {
            bucket.ventanaMs = Math.max(bucket.ventanaMs, ventanaMs);
            depurar(bucket.timestamps, ahoraMs, ventanaMs);

            if (bucket.timestamps.size() >= maxIntentos) {
                Long masAntiguo = bucket.timestamps.peekFirst();
                long restanteMs = (masAntiguo != null) ? (masAntiguo + ventanaMs) - ahoraMs : ventanaMs;
                long retrySec = Math.max(1L, (restanteMs + 999L) / 1000L);
                return new Resultado(false, retrySec, 0);
            }

            bucket.timestamps.addLast(ahoraMs);
            int restantes = Math.max(0, maxIntentos - bucket.timestamps.size());
            return new Resultado(true, 0L, restantes);
        }
    }

    /**
     * Elimina entradas cuya ventana ya venció para mantener acotado el uso de memoria.
     */
    public void limpiarExpiradas() {
        long ahoraMs = clock.millis();
        Iterator<Map.Entry<String, Bucket>> it = buckets.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Bucket> entry = it.next();
            Bucket bucket = entry.getValue();
            synchronized (bucket) {
                depurar(bucket.timestamps, ahoraMs, bucket.ventanaMs);
                if (bucket.timestamps.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    public int cantidadClavesActivas() {
        return buckets.size();
    }

    public void limpiarTodo() {
        buckets.clear();
    }

    private void depurar(Deque<Long> timestamps, long ahoraMs, long ventanaMs) {
        long limite = ahoraMs - ventanaMs;
        while (!timestamps.isEmpty() && timestamps.peekFirst() <= limite) {
            timestamps.pollFirst();
        }
    }
}
