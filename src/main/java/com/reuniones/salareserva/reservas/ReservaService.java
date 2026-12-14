package com.reuniones.salareserva.reservas;

import com.reuniones.salareserva.reservas.domain.EstadoReserva;
import com.reuniones.salareserva.reservas.domain.Reserva;
import com.reuniones.salareserva.reservas.domain.ReservaRepository;
import com.reuniones.salareserva.reservas.dto.CrearReservaRequest;
import com.reuniones.salareserva.reservas.dto.ReservaResponse;
import com.reuniones.salareserva.salas.domain.Sala;
import com.reuniones.salareserva.salas.domain.SalaRepository;
import com.reuniones.salareserva.shared.exception.RecursoNoEncontradoException;
import com.reuniones.salareserva.shared.exception.ReglaNegocioException;
import com.reuniones.salareserva.shared.exception.SolapeReservaException;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lógica de negocio de reservas. */
@Service
public class ReservaService {

    private final ReservaRepository reservaRepository;
    private final SalaRepository salaRepository;
    private final ReglasReservaProperties reglas;

    public ReservaService(ReservaRepository reservaRepository, SalaRepository salaRepository,
            ReglasReservaProperties reglas) {
        this.reservaRepository = reservaRepository;
        this.salaRepository = salaRepository;
        this.reglas = reglas;
    }

    /**
     * Crea una reserva ACTIVA. Valida que la sala exista (404) y esté activa (400), que el fin
     * sea posterior al inicio, que el inicio no esté en el pasado, que la duración no supere el
     * máximo y que la franja respete el horario permitido dentro de un mismo día (400), y que no
     * haya solape con otra reserva activa (409). La exclusion constraint de la base de datos actúa
     * como red de seguridad ante concurrencia.
     */
    @Transactional
    public ReservaResponse crear(CrearReservaRequest request) {
        Sala sala = salaRepository.findById(request.salaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Sala", request.salaId()));

        validarReglas(sala, request);

        if (reservaRepository.existeSolape(sala.getId(), request.inicio(), request.fin())) {
            throw new SolapeReservaException();
        }

        Reserva reserva = Reserva.builder()
                .sala(sala)
                .responsable(request.responsable())
                .inicio(request.inicio())
                .fin(request.fin())
                .estado(EstadoReserva.ACTIVA)
                .build();

        try {
            return ReservaResponse.from(reservaRepository.saveAndFlush(reserva));
        } catch (DataIntegrityViolationException ex) {
            // Red de seguridad: la exclusion constraint detectó un solape por concurrencia.
            throw new SolapeReservaException();
        }
    }

    /**
     * Reglas de negocio de una reserva nueva (todas lanzan 400 vía {@link ReglaNegocioException}):
     * sala activa, fin posterior al inicio, inicio no en el pasado, duración dentro del máximo y
     * franja dentro del horario permitido en un mismo día. La ventana horaria se evalúa sobre la
     * hora local del offset enviado en la petición.
     */
    private void validarReglas(Sala sala, CrearReservaRequest request) {
        OffsetDateTime inicio = request.inicio();
        OffsetDateTime fin = request.fin();

        if (!Boolean.TRUE.equals(sala.getActiva())) {
            throw new ReglaNegocioException("La sala no está activa");
        }

        if (!fin.isAfter(inicio)) {
            throw new ReglaNegocioException("El fin debe ser posterior al inicio");
        }

        if (inicio.isBefore(OffsetDateTime.now())) {
            throw new ReglaNegocioException("No se pueden crear reservas en el pasado");
        }

        Duration duracion = Duration.between(inicio, fin);
        if (duracion.compareTo(reglas.duracionMaxima()) > 0) {
            throw new ReglaNegocioException(
                    "La reserva supera la duración máxima de " + reglas.duracionMaxima().toHours() + " horas");
        }

        if (!inicio.toLocalDate().equals(fin.toLocalDate())) {
            throw new ReglaNegocioException("La reserva debe comenzar y terminar el mismo día");
        }

        if (inicio.toLocalTime().isBefore(reglas.horaApertura())
                || fin.toLocalTime().isAfter(reglas.horaCierre())) {
            throw new ReglaNegocioException(
                    "La reserva debe estar dentro del horario permitido ("
                            + reglas.horaApertura() + " a " + reglas.horaCierre() + ")");
        }
    }

    /**
     * Lista reservas con filtros opcionales por sala y por fecha, paginadas. El día del filtro
     * {@code fecha} se interpreta en la zona horaria {@code zona} (IANA zone id); si es {@code null}
     * o en blanco se usa la zona por defecto configurada. Una zona inválida produce un 400.
     */
    @Transactional(readOnly = true)
    public Page<ReservaResponse> listar(Long salaId, LocalDate fecha, String zona, Pageable pageable) {
        ZoneId zonaId = resolverZona(zona);
        Specification<Reserva> spec = Specification
                .where(ReservaSpecifications.deSala(salaId))
                .and(ReservaSpecifications.enFecha(fecha, zonaId));
        return reservaRepository.findAll(spec, pageable).map(ReservaResponse::from);
    }

    /** Resuelve la zona de la petición (o la de por defecto); una zona inválida produce 400. */
    private ZoneId resolverZona(String zona) {
        if (zona == null || zona.isBlank()) {
            return reglas.zona();
        }
        try {
            return ZoneId.of(zona.trim());
        } catch (DateTimeException ex) {
            throw new ReglaNegocioException("Zona horaria inválida: " + zona);
        }
    }

    /** Cancela una reserva (borrado lógico). Idempotente; 404 si no existe. */
    @Transactional
    public void cancelar(Long id) {
        Reserva reserva = reservaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Reserva", id));
        reserva.setEstado(EstadoReserva.CANCELADA);
        reservaRepository.save(reserva);
    }
}
