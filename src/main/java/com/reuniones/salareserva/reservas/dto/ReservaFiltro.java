package com.reuniones.salareserva.reservas.dto;

import java.time.LocalDate;

/**
 * Criterios de filtrado para listar reservas. Todos los campos son opcionales y se combinan con
 * {@code AND}. Las fechas ({@code fecha}, {@code desde}, {@code hasta}) se interpretan en la zona
 * horaria {@code zona} (IANA zone id); si {@code zona} es nula se usa la zona por defecto.
 *
 * @param salaId      filtra por sala
 * @param fecha       día único (se solapa con ese día)
 * @param desde       inicio del rango de días (inclusive)
 * @param hasta       fin del rango de días (inclusive)
 * @param responsable texto a buscar en el responsable (contiene, sin distinguir mayúsculas)
 * @param estado      estado exacto: {@code ACTIVA} o {@code CANCELADA}
 * @param zona        zona horaria para interpretar fecha/desde/hasta
 */
public record ReservaFiltro(
        Long salaId,
        LocalDate fecha,
        LocalDate desde,
        LocalDate hasta,
        String responsable,
        String estado,
        String zona) {
}
