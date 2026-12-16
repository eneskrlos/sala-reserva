package com.reuniones.salareserva.reservas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.reuniones.salareserva.reservas.domain.EstadoReserva;
import com.reuniones.salareserva.reservas.domain.Reserva;
import com.reuniones.salareserva.reservas.domain.ReservaRepository;
import com.reuniones.salareserva.reservas.dto.CrearReservaRequest;
import com.reuniones.salareserva.reservas.dto.ReservaFiltro;
import com.reuniones.salareserva.reservas.dto.ReservaResponse;
import com.reuniones.salareserva.salas.domain.Sala;
import com.reuniones.salareserva.salas.domain.SalaRepository;
import com.reuniones.salareserva.shared.exception.RecursoNoEncontradoException;
import com.reuniones.salareserva.shared.exception.ReglaNegocioException;
import com.reuniones.salareserva.shared.exception.SolapeReservaException;
import java.time.Duration;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

/** Pruebas unitarias de la lógica de {@link ReservaService} (con Mockito). */
@ExtendWith(MockitoExtension.class)
class ReservaServiceTest {

    @Mock
    private ReservaRepository reservaRepository;

    @Mock
    private SalaRepository salaRepository;

    private ReservaService reservaService;

    // Mismos límites que application.yml: 09:00–18:00, 4 h máx. y zona por defecto.
    private final ReglasReservaProperties reglas = new ReglasReservaProperties(
            LocalTime.of(9, 0), LocalTime.of(18, 0), Duration.ofHours(4), "America/Sao_Paulo");

    // Fecha futura (evita chocar con la regla de "no en el pasado"); franja 10:00–11:00 UTC válida.
    private final OffsetDateTime inicio =
            OffsetDateTime.now(ZoneOffset.UTC).plusDays(7).withHour(10).withMinute(0).withSecond(0).withNano(0);
    private final OffsetDateTime fin = inicio.plusHours(1);

    @BeforeEach
    void setUp() {
        reservaService = new ReservaService(reservaRepository, salaRepository, reglas);
    }

    private Sala salaExistente() {
        return Sala.builder().id(1L).nombre("Sala A").activa(true).build();
    }

    private CrearReservaRequest request(OffsetDateTime ini, OffsetDateTime f) {
        return new CrearReservaRequest(1L, "Ana", ini, f);
    }

    @Test
    @DisplayName("Crea la reserva cuando no hay solape")
    void crearOk() {
        when(salaRepository.findById(1L)).thenReturn(Optional.of(salaExistente()));
        when(reservaRepository.existeSolape(1L, inicio, fin)).thenReturn(false);
        when(reservaRepository.saveAndFlush(any(Reserva.class)))
                .thenAnswer(inv -> {
                    Reserva r = inv.getArgument(0);
                    r.setId(99L);
                    return r;
                });

        ReservaResponse res = reservaService.crear(request(inicio, fin));

        assertThat(res.id()).isEqualTo(99L);
        assertThat(res.estado()).isEqualTo("ACTIVA");
        assertThat(res.salaId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Lanza 409 (SolapeReservaException) cuando la sala está ocupada")
    void crearSolape() {
        when(salaRepository.findById(1L)).thenReturn(Optional.of(salaExistente())); // esto se lee como "la sala existe y está activa"
        when(reservaRepository.existeSolape(1L, inicio, fin)).thenReturn(true); // esto se lee como "la sala está ocupada en la franja solicitada"

        assertThatThrownBy(() -> reservaService.crear(request(inicio, fin)))
                .isInstanceOf(SolapeReservaException.class); // Esto se lee como "lanza SolapeReservaException"

        verify(reservaRepository, never()).saveAndFlush(any()); // esto se lee como "nunca se llama a saveAndFlush" 
    }

    @Test
    @DisplayName("Lanza 400 (ReglaNegocioException) cuando fin no es posterior al inicio")
    void crearFinAntesDeInicio() {
        when(salaRepository.findById(1L)).thenReturn(Optional.of(salaExistente())); // esto se lee como "la sala existe y está activa"

        assertThatThrownBy(() -> reservaService.crear(request(fin, inicio)))
                .isInstanceOf(ReglaNegocioException.class); // Esto se lee como "lanza ReglaNegocioException"

        verify(reservaRepository, never()).existeSolape(anyLong(), any(), any()); // esto se lee como "nunca se llama a existeSolape"
    }

    @Test
    @DisplayName("Lanza 404 (RecursoNoEncontradoException) cuando la sala no existe")
    void crearSalaInexistente() {
        when(salaRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reservaService.crear(request(inicio, fin)))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Lanza 400 cuando la sala está inactiva")
    void crearSalaInactiva() {
        Sala inactiva = Sala.builder().id(1L).nombre("Sala A").activa(false).build();
        when(salaRepository.findById(1L)).thenReturn(Optional.of(inactiva));

        assertThatThrownBy(() -> reservaService.crear(request(inicio, fin)))
                .isInstanceOf(ReglaNegocioException.class);

        verify(reservaRepository, never()).existeSolape(anyLong(), any(), any());
    }

    @Test
    @DisplayName("Lanza 400 cuando el inicio está en el pasado")
    void crearEnPasado() {
        when(salaRepository.findById(1L)).thenReturn(Optional.of(salaExistente()));
        OffsetDateTime pasadoIni = OffsetDateTime.now(ZoneOffset.UTC).minusHours(2);
        OffsetDateTime pasadoFin = OffsetDateTime.now(ZoneOffset.UTC).minusHours(1);

        assertThatThrownBy(() -> reservaService.crear(request(pasadoIni, pasadoFin)))
                .isInstanceOf(ReglaNegocioException.class);

        verify(reservaRepository, never()).existeSolape(anyLong(), any(), any());
    }

    @Test
    @DisplayName("Lanza 400 cuando la duración supera el máximo (4 h)")
    void crearDuracionExcesiva() {
        when(salaRepository.findById(1L)).thenReturn(Optional.of(salaExistente()));
        // 10:00–15:00 (5 h): dentro del horario pero supera las 4 h permitidas.
        assertThatThrownBy(() -> reservaService.crear(request(inicio, inicio.plusHours(5))))
                .isInstanceOf(ReglaNegocioException.class);

        verify(reservaRepository, never()).existeSolape(anyLong(), any(), any());
    }

    @Test
    @DisplayName("Lanza 400 cuando la franja está fuera del horario permitido")
    void crearFueraDeHorario() {
        when(salaRepository.findById(1L)).thenReturn(Optional.of(salaExistente()));
        // 08:00–09:00: el inicio es anterior a la hora de apertura (09:00).
        OffsetDateTime temprano = inicio.withHour(8);
        assertThatThrownBy(() -> reservaService.crear(request(temprano, temprano.plusHours(1))))
                .isInstanceOf(ReglaNegocioException.class);

        verify(reservaRepository, never()).existeSolape(anyLong(), any(), any());
    }

    @Test
    @DisplayName("Borde: una duración de exactamente 4 h es válida")
    void crearDuracionExactaEnElLimite() {
        OffsetDateTime finCuatroHoras = inicio.plusHours(4); // 10:00–14:00
        when(salaRepository.findById(1L)).thenReturn(Optional.of(salaExistente()));
        when(reservaRepository.existeSolape(1L, inicio, finCuatroHoras)).thenReturn(false);
        when(reservaRepository.saveAndFlush(any(Reserva.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReservaResponse res = reservaService.crear(request(inicio, finCuatroHoras));

        assertThat(res.estado()).isEqualTo("ACTIVA");
    }

    @Test
    @DisplayName("Borde: una reserva que termina exactamente a la hora de cierre es válida")
    void crearFinEnLimiteDeHorario() {
        OffsetDateTime ini = inicio.withHour(15); // 15:00
        OffsetDateTime fin18 = inicio.withHour(18); // 18:00 exactas
        when(salaRepository.findById(1L)).thenReturn(Optional.of(salaExistente()));
        when(reservaRepository.existeSolape(1L, ini, fin18)).thenReturn(false);
        when(reservaRepository.saveAndFlush(any(Reserva.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReservaResponse res = reservaService.crear(request(ini, fin18));

        assertThat(res.estado()).isEqualTo("ACTIVA");
    }

    @Test
    @DisplayName("Lanza 400 cuando la reserva cruza la medianoche (distinto día)")
    void crearCruzaMedianoche() {
        when(salaRepository.findById(1L)).thenReturn(Optional.of(salaExistente()));
        OffsetDateTime ini = inicio.withHour(23);        // día D 23:00
        OffsetDateTime finOtroDia = ini.plusHours(2);    // día D+1 01:00 (duración 2 h)

        assertThatThrownBy(() -> reservaService.crear(request(ini, finOtroDia)))
                .isInstanceOf(ReglaNegocioException.class);

        verify(reservaRepository, never()).existeSolape(anyLong(), any(), any());
    }

    @Test
    @DisplayName("Listar con una zona horaria inválida lanza 400")
    void listarZonaInvalida() {
        ReservaFiltro filtro = new ReservaFiltro(null, null, null, null, null, null, "Zona/Inexistente");
        assertThatThrownBy(() -> reservaService.listar(filtro, Pageable.unpaged()))
                .isInstanceOf(ReglaNegocioException.class);

        verify(reservaRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("Listar con un estado inválido lanza 400")
    void listarEstadoInvalido() {
        ReservaFiltro filtro = new ReservaFiltro(null, null, null, null, null, "PENDIENTE", null);
        assertThatThrownBy(() -> reservaService.listar(filtro, Pageable.unpaged()))
                .isInstanceOf(ReglaNegocioException.class);

        verify(reservaRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("Listar ordenando por un campo no permitido lanza 400")
    void listarOrdenNoPermitido() {
        ReservaFiltro filtro = new ReservaFiltro(null, null, null, null, null, null, null);
        Pageable conOrdenInvalido = PageRequest.of(0, 20, Sort.by("password"));
        assertThatThrownBy(() -> reservaService.listar(filtro, conOrdenInvalido))
                .isInstanceOf(ReglaNegocioException.class);

        verify(reservaRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("Cancelar cambia el estado a CANCELADA (borrado lógico)")
    void cancelar() {
        Reserva reserva = Reserva.builder()
                .id(5L).sala(salaExistente()).responsable("Ana")
                .inicio(inicio).fin(fin).estado(EstadoReserva.ACTIVA).build();
        when(reservaRepository.findById(5L)).thenReturn(Optional.of(reserva));

        reservaService.cancelar(5L);

        assertThat(reserva.getEstado()).isEqualTo(EstadoReserva.CANCELADA);
        verify(reservaRepository).save(reserva);
    }

    @Test
    @DisplayName("Cancelar una reserva inexistente lanza 404")
    void cancelarInexistente() {
        when(reservaRepository.findById(123L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reservaService.cancelar(123L))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }
}
