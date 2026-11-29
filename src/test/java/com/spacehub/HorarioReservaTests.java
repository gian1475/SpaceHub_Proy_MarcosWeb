package com.spacehub;

import static org.junit.jupiter.api.Assertions.*;

import com.spacehub.model.HorarioReserva;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class HorarioReservaTests {

    @Test
    void horarioRespetaPrecisionDuracionYOrden() {
        var inicio = LocalTime.of(10, 0);
        assertFalse(HorarioReserva.duracionValida(inicio, LocalTime.of(10, 59)));
        assertTrue(HorarioReserva.duracionValida(inicio, LocalTime.of(11, 0)));
        assertFalse(HorarioReserva.ordenValido(inicio, inicio));
        assertFalse(HorarioReserva.precisionValida(LocalTime.of(10, 0, 1)));
        assertFalse(HorarioReserva.fechaCompatible(LocalDate.of(999, 12, 31)));
        assertEquals("1 h 30 min", HorarioReserva.duracionTexto(inicio, LocalTime.of(11, 30)));
    }
}
