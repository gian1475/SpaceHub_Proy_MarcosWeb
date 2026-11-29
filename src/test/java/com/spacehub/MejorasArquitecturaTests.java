package com.spacehub;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.spacehub.form.SolicitudReservaForm;
import com.spacehub.model.MensajeContacto;
import com.spacehub.model.Servicio;
import com.spacehub.repository.CategoriaRepository;
import com.spacehub.repository.ReservaRepository;
import com.spacehub.repository.ServicioRepository;
import com.spacehub.service.ServicioService;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;

class MejorasArquitecturaTests {

    @Test
    void recursosEstaticosNoConsultanUsuarioPeroLasPaginasSi() throws Exception {
        var usuarios = mock(com.spacehub.repository.UsuarioRepository.class);
        var filtro = new com.spacehub.config.FiltroSesionUsuario(usuarios);
        for (String ruta : java.util.List.of("/css/styles.css", "/js/script.js", "/servicios")) {
            var request = new org.springframework.mock.web.MockHttpServletRequest("GET", ruta);
            request.setServletPath(ruta);
            request.getSession().setAttribute("usuarioId", 1L);
            request.getSession().setAttribute("versionSesion", 0L);
            filtro.doFilter(
                request,
                new org.springframework.mock.web.MockHttpServletResponse(),
                mock(jakarta.servlet.FilterChain.class)
            );
        }
        verify(usuarios, times(1)).findOneById(1L);
    }

    @Test
    void solicitudNoExponeCamposAdministrativos() {
        var propiedades = java.util.Arrays.stream(SolicitudReservaForm.class.getMethods())
            .map(java.lang.reflect.Method::getName)
            .toList();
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
