package com.reuniones.salareserva.reservas;

import static org.assertj.core.api.Assertions.assertThat;

import com.reuniones.salareserva.reservas.dto.CrearReservaRequest;
import com.reuniones.salareserva.salas.SalaService;
import com.reuniones.salareserva.salas.dto.CrearSalaRequest;
import com.reuniones.salareserva.shared.exception.SolapeReservaException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Escenario de <b>concurrencia real</b> sobre PostgreSQL (Testcontainers): varios hilos intentan
 * crear a la vez reservas totalmente solapadas en la misma sala. La red de seguridad de la base de
 * datos (la <i>exclusion constraint</i> {@code excl_reservas_solape}) debe garantizar que solo
 * una tenga éxito; el resto recibe {@link SolapeReservaException}, aunque todas pasen la
 * validación previa {@code existeSolape} por no haber confirmado todavía ninguna transacción.
 * El servicio traduce a 409 tanto la violación directa del constraint
 * ({@code DataIntegrityViolationException}, SQLSTATE 23P01) como el interbloqueo que puede
 * producir la contención sobre el índice GiST ({@code CannotAcquireLockException}, SQLSTATE 40P01).
 */
@SpringBootTest
@Testcontainers
class ReservaConcurrenciaIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private ReservaService reservaService;

    @Autowired
    private SalaService salaService;

    @Test
    @DisplayName("Con N hilos reservando el mismo horario, solo uno lo consigue (409 el resto)")
    void soloUnaReservaConcurrenteTriunfa() throws Exception {
        long salaId = salaService.crear(new CrearSalaRequest("Sala Concurrencia", null, null)).id();

        LocalDate dia = LocalDate.now().plusDays(14);
        OffsetDateTime inicio = dia.atTime(10, 0).atOffset(ZoneOffset.UTC);
        OffsetDateTime fin = inicio.plusHours(1);
        CrearReservaRequest request = new CrearReservaRequest(salaId, "Concurrente", inicio, fin);

        int hilos = 8;
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        CountDownLatch listos = new CountDownLatch(hilos);
        CountDownLatch salida = new CountDownLatch(1);
        AtomicInteger exitos = new AtomicInteger();
        AtomicInteger solapes = new AtomicInteger();
        List<Throwable> inesperadas = new CopyOnWriteArrayList<>();

        for (int i = 0; i < hilos; i++) {
            pool.submit(() -> {
                listos.countDown();
                try {
                    salida.await();               // todos arrancan a la vez
                    reservaService.crear(request);
                    exitos.incrementAndGet();
                } catch (SolapeReservaException e) {
                    solapes.incrementAndGet();
                } catch (Throwable t) {
                    inesperadas.add(t);
                }
            });
        }

        listos.await(10, TimeUnit.SECONDS);
        salida.countDown();                       // disparo simultáneo
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        assertThat(inesperadas)
                .as("ninguna excepción inesperada (solo se admite SolapeReservaException)")
                .isEmpty();
        assertThat(exitos.get()).as("exactamente una reserva creada").isEqualTo(1);
        assertThat(solapes.get()).as("el resto rechazadas por solape").isEqualTo(hilos - 1);
    }
}
