package com.reuniones.salareserva.reservas;

import com.reuniones.salareserva.reservas.domain.Reserva;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.springframework.data.jpa.domain.Specification;

/**
 * Specifications para filtrar reservas de forma dinámica y componible.
 * Cada método devuelve {@code null} cuando el parámetro es nulo, de modo que puede
 * encadenarse con {@code .and(...)} sin afectar la consulta.
 */
public final class ReservaSpecifications {

    private ReservaSpecifications() {
    }

    /** Filtra por sala. */
    public static Specification<Reserva> deSala(Long salaId) {
        if (salaId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("sala").get("id"), salaId);
    }

    /**
     * Filtra las reservas que intersectan el día indicado, interpretado en la zona horaria
     * {@code zona}: {@code inicio < finDelDia AND fin > inicioDelDia}. El fin del día se obtiene
     * sumando un día sobre el {@link ZonedDateTime} inicial, de modo que se respeta un eventual
     * cambio de horario de verano (días de 23 o 25 h).
     */
    public static Specification<Reserva> enFecha(LocalDate fecha, ZoneId zona) {
        if (fecha == null) {
            return null;
        }
        ZonedDateTime inicioZdt = fecha.atStartOfDay(zona);
        OffsetDateTime inicioDia = inicioZdt.toOffsetDateTime();
        OffsetDateTime finDia = inicioZdt.plusDays(1).toOffsetDateTime();
        return (root, query, cb) -> cb.and(
                cb.lessThan(root.get("inicio"), finDia),
                cb.greaterThan(root.get("fin"), inicioDia));
    }
}
