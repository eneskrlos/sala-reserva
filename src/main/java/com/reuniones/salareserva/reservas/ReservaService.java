package com.reuniones.salareserva.reservas;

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
import java.time.DateTimeException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Set;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
            // Red de seguridad: la exclusion constraint detectó un solape por concurrencia
            // (violación del constraint, SQLSTATE 23P01).
            throw new SolapeReservaException();
        } catch (CannotAcquireLockException ex) {
            // Bajo concurrencia alta, dos inserciones que compiten por el mismo rango del índice
            // GiST de la exclusion constraint pueden provocar un interbloqueo (deadlock, SQLSTATE
            // 40P01) en lugar de una violación directa del constraint. En este flujo de inserción
            // el único punto de contención es ese índice, así que el perdedor del interbloqueo
            // también falló por solape: se traduce igualmente a 409 (y no a un 500 genérico).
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

    /** Campos por los que se permite ordenar el listado (lista blanca; evita 500 y filtra internos). */
    private static final Set<String> CAMPOS_ORDEN = Set.of("id", "inicio", "fin", "responsable", "estado");

    /**
     * Lista reservas aplicando los filtros opcionales de {@link ReservaFiltro} (sala, día único,
     * rango de días, responsable y estado), paginadas y ordenadas. Las fechas se interpretan en la
     * zona del filtro (o la de por defecto). Una zona o un estado inválidos, o un campo de orden no
     * permitido, producen un 400.
     */
    @Transactional(readOnly = true)
    public Page<ReservaResponse> listar(ReservaFiltro filtro, Pageable pageable) {
        ZoneId zonaId = resolverZona(filtro.zona());
        EstadoReserva estado = resolverEstado(filtro.estado());
        validarOrden(pageable);
        Specification<Reserva> spec = Specification
                .where(ReservaSpecifications.deSala(filtro.salaId()))
                .and(ReservaSpecifications.enFecha(filtro.fecha(), zonaId))
                .and(ReservaSpecifications.enRango(filtro.desde(), filtro.hasta(), zonaId))
                .and(ReservaSpecifications.deResponsable(filtro.responsable()))
                .and(ReservaSpecifications.conEstado(estado));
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

    /** Resuelve el estado del filtro (o {@code null}); un valor inválido produce 400. */
    private EstadoReserva resolverEstado(String estado) {
        if (estado == null || estado.isBlank()) {
            return null;
        }
        try {
            return EstadoReserva.valueOf(estado.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ReglaNegocioException("Estado inválido: " + estado + " (valores: ACTIVA, CANCELADA)");
        }
    }

    /** Verifica que el orden solicitado use solo campos permitidos; si no, produce 400. */
    private void validarOrden(Pageable pageable) {
        for (Sort.Order orden : pageable.getSort()) {
            if (!CAMPOS_ORDEN.contains(orden.getProperty())) {
                throw new ReglaNegocioException(
                        "No se puede ordenar por '" + orden.getProperty() + "'. Campos permitidos: " + CAMPOS_ORDEN);
            }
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
