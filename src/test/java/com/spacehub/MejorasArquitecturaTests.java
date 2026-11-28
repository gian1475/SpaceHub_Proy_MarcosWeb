package com.spacehub;

import com.spacehub.form.SolicitudReservaForm;
import com.spacehub.model.MensajeContacto;
import com.spacehub.model.Servicio;
import com.spacehub.service.ServicioService;
import com.spacehub.repository.CategoriaRepository;
import com.spacehub.repository.ReservaRepository;
import com.spacehub.repository.ServicioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MejorasArquitecturaTests {
    @Test
    void solicitudNoExponeCamposAdministrativos() {
        var propiedades = java.util.Arrays.stream(SolicitudReservaForm.class.getMethods())
                .map(java.lang.reflect.Method::getName).toList();
        assertFalse(propiedades.contains("setEstado"));
        assertFalse(propiedades.contains("setId"));
    }

    @Test
    void entidadContactoNoDependeDelFormularioWeb() {
        for (var constructor : MensajeContacto.class.getConstructors()) {
            for (var parametro : constructor.getParameterTypes()) {
                assertFalse(parametro.getPackageName().equals("com.spacehub.form"));
            }
        }
    }

    @Test
    void formularioAntiguoNoSobrescribeUnaEdicionMasReciente() {
        var repositorio = mock(ServicioRepository.class);
        var categorias = mock(CategoriaRepository.class);
        var servicio = new ServicioService(repositorio, categorias, mock(ReservaRepository.class));
        var espacio = new Servicio();
        espacio.setId(1L);
        var categoria = new com.spacehub.model.Categoria(1L, "Salas", "bi-house", "");
        espacio.setCategoria(categoria);
        espacio.setNombre("Nombre actual");
        when(repositorio.findById(1L)).thenReturn(java.util.Optional.of(espacio));
        when(categorias.findById(1L)).thenReturn(java.util.Optional.of(categoria));
        var formulario = servicio.formulario(1L);
        formulario.setNombre("Nombre obsoleto");
        // Simula otra edición ya confirmada mientras el navegador conservaba el formulario.
        org.springframework.test.util.ReflectionTestUtils.setField(espacio, "version", 1L);
        assertThrows(OptimisticLockingFailureException.class, () -> servicio.guardar(formulario));
        assertEquals("Nombre actual", espacio.getNombre());
        verify(repositorio, never()).saveAndFlush(any());
    }
}
