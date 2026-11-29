package com.spacehub;

import static org.junit.jupiter.api.Assertions.*;

import com.spacehub.model.EstadoEspacio;
import com.spacehub.model.EstadoReserva;
import com.spacehub.model.Reserva;
import com.spacehub.model.Servicio;
import com.spacehub.model.TipoRol;
import org.junit.jupiter.api.Test;

class EstadosTests {

    @Test
    void conservaTextosPersistidosYRechazaEstadosDesconocidos() {
        assertEquals(EstadoReserva.PENDIENTE, EstadoReserva.desde("Pendiente"));
        assertEquals(EstadoEspacio.DISPONIBLE, EstadoEspacio.desde("Disponible"));
        assertEquals(TipoRol.ADMIN, TipoRol.desde("ADMIN"));
        assertThrows(IllegalArgumentException.class, () -> new Reserva().setEstado("Inventado"));
        assertThrows(IllegalArgumentException.class, () -> new Servicio().setEstado("Inventado"));
        assertThrows(IllegalArgumentException.class, () -> TipoRol.desde(null));
    }
}
