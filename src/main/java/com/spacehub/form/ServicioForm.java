package com.spacehub.form;

import com.spacehub.model.EstadoEspacio;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

/** Formulario de espacios, compartido por el administrador y el propietario. */
public class ServicioForm {

    private static final int MAX_IMAGENES = 20;
    private static final int MAX_COMODIDADES = 30;

    private Long id;
    private Long version;

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(min = 3, max = 100, message = "Use entre 3 y 100 caracteres.")
    private String nombre;

    @NotNull(message = "Seleccione una categoría.")
    private Long categoriaId;

    @NotBlank(message = "El distrito es obligatorio.")
    @Size(max = 50)
    private String distrito;

    @NotBlank(message = "La dirección es obligatoria.")
    @Size(max = 150)
    private String direccion;

    @Size(max = 150)
    private String referencia;

    @NotNull
    @DecimalMin(value = "1.00", message = "El precio mínimo es S/ 1.00.")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal precioPorHora;

    @NotNull
    @Min(1)
    @Max(1000)
    private Integer capacidad;

    @NotBlank
    @Pattern(regexp = EstadoEspacio.PATRON, message = "Seleccione un estado válido.")
    private String estado = "Disponible";

    @Size(max = 200)
    private String descripcionCorta;

    @Size(max = 10000)
    private String descripcion;

    @Size(max = 20000)
    private String imagenes;

    @Size(max = 10000)
    private String comodidades;

    /** Divide un texto en líneas no vacías y sin espacios a los lados. */
    public static List<String> lineas(String texto) {
        return texto == null
            ? List.of()
            : texto
                  .lines()
                  .map(String::trim)
                  .filter(s -> !s.isEmpty())
                  .toList();
    }

    @AssertTrue(
        message = "Cada imagen debe ser una URL http o https de hasta 255 caracteres, una por línea (máximo 20)."
    )
    public boolean isImagenesValidas() {
        List<String> urls = lineas(imagenes);
        return urls.size() <= MAX_IMAGENES && urls.stream().allMatch(ServicioForm::urlValida);
    }

    @AssertTrue(
        message = "Use icono|texto para cada comodidad, por ejemplo bi-wifi|WiFi. Máximo 30 comodidades; icono hasta 50 y texto hasta 100 caracteres."
    )
    public boolean isComodidadesValidas() {
        List<String> filas = lineas(comodidades);
        return (
            filas.size() <= MAX_COMODIDADES &&
            filas.stream().allMatch(ServicioForm::comodidadValida)
        );
    }

    private static boolean urlValida(String url) {
        try {
            URI uri = URI.create(url);
            boolean http =
                "https".equalsIgnoreCase(uri.getScheme()) ||
                "http".equalsIgnoreCase(uri.getScheme());
            return url.length() <= 255 && http && uri.getHost() != null;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static boolean comodidadValida(String linea) {
        String[] partes = linea.split("\\|", -1);
        if (partes.length != 2) {
            return false;
        }
        String icono = partes[0].trim();
        String texto = partes[1].trim();
        return (
            icono.length() <= 50 &&
            icono.matches("bi-[a-z0-9-]+") &&
            !texto.isEmpty() &&
            texto.length() <= 100
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public Long getCategoriaId() {
        return categoriaId;
    }

    public void setCategoriaId(Long categoriaId) {
        this.categoriaId = categoriaId;
    }

    public String getDistrito() {
        return distrito;
    }

    public void setDistrito(String distrito) {
        this.distrito = distrito;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public String getReferencia() {
        return referencia;
    }

    public void setReferencia(String referencia) {
        this.referencia = referencia;
    }

    public BigDecimal getPrecioPorHora() {
        return precioPorHora;
    }

    public void setPrecioPorHora(BigDecimal precioPorHora) {
        this.precioPorHora = precioPorHora;
    }

    public Integer getCapacidad() {
        return capacidad;
    }

    public void setCapacidad(Integer capacidad) {
        this.capacidad = capacidad;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getDescripcionCorta() {
        return descripcionCorta;
    }

    public void setDescripcionCorta(String descripcionCorta) {
        this.descripcionCorta = descripcionCorta;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getImagenes() {
        return imagenes;
    }

    public void setImagenes(String imagenes) {
        this.imagenes = imagenes;
    }

    public String getComodidades() {
        return comodidades;
    }

    public void setComodidades(String comodidades) {
        this.comodidades = comodidades;
    }
}
