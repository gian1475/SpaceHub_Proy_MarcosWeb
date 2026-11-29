package com.spacehub.model;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

/** Reglas de horario compartidas por formularios y casos de uso. */
public final class HorarioReserva {

    private HorarioReserva() {}

    public static boolean fechaCompatible(LocalDate fecha) {
        return fecha == null || (fecha.getYear() >= 1000 && fecha.getYear() <= 9999);
    }

    public static boolean precisionValida(LocalTime hora) {
        return hora == null || (hora.getSecond() == 0 && hora.getNano() == 0);
    }

    public static boolean ordenValido(LocalTime inicio, LocalTime fin) {
        return inicio == null || fin == null || fin.isAfter(inicio);
    }

    public static boolean duracionValida(LocalTime inicio, LocalTime fin) {
        return (
            inicio == null ||
            fin == null ||
            !fin.isAfter(inicio) ||
            Duration.between(inicio, fin).compareTo(Duration.ofHours(1)) >= 0
        );
    }

    public static String duracionTexto(LocalTime inicio, LocalTime fin) {
        long minutos =
            inicio == null || fin == null ? 0 : Duration.between(inicio, fin).toMinutes();
        return minutos / 60 + " h" + (minutos % 60 == 0 ? "" : " " + (minutos % 60) + " min");
    }
}
