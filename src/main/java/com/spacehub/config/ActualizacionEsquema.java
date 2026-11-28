package com.spacehub.config;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Actualiza una base MySQL creada con una entrega anterior sin borrar datos:
 * agrega las columnas y tablas nuevas antes de que Hibernate valide el esquema (ddl-auto=validate).
 */
@Configuration
public class ActualizacionEsquema {

    /** Hace que Hibernate (entityManagerFactory) espere a que termine actualizarEsquema. */
    @Bean
    static BeanFactoryPostProcessor ordenarActualizacion() {
        return factory -> {
            BeanDefinition definicion = factory.getBeanDefinition("entityManagerFactory");
            List<String> dependencias = new ArrayList<>();
            if (definicion.getDependsOn() != null) {
                dependencias.addAll(List.of(definicion.getDependsOn()));
            }
            dependencias.add("actualizarEsquema");
            definicion.setDependsOn(dependencias.toArray(String[]::new));
        };
    }

    @Bean
    InitializingBean actualizarEsquema(DataSource dataSource) {
        return () -> {
            try (Connection conexion = dataSource.getConnection(); Statement sql = conexion.createStatement()) {
                if (!"MySQL".equalsIgnoreCase(conexion.getMetaData().getDatabaseProductName())) {
                    return;
                }
                agregarSiFalta(conexion, sql, "usuarios", "activo",
                        "ALTER TABLE usuarios ADD COLUMN activo BIT NOT NULL DEFAULT 1");
                agregarSiFalta(conexion, sql, "usuarios", "version_token",
                        "ALTER TABLE usuarios ADD COLUMN version_token BIGINT NOT NULL DEFAULT 0");
                sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS mensajes_contacto (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY, nombre VARCHAR(100) NOT NULL,
                    correo VARCHAR(100) NOT NULL, motivo VARCHAR(20) NOT NULL,
                    mensaje VARCHAR(2000) NOT NULL, fecha DATETIME(6) NOT NULL,
                    atendido BIT NOT NULL DEFAULT 0) ENGINE=InnoDB
                    """);
                agregarSiFalta(conexion, sql, "servicios", "propietario_id", """
                    ALTER TABLE servicios ADD COLUMN propietario_id BIGINT NULL,
                    ADD CONSTRAINT fk_servicios_propietario FOREIGN KEY (propietario_id)
                    REFERENCES usuarios(id) ON DELETE RESTRICT ON UPDATE RESTRICT
                    """);
            }
        };
    }

    private static void agregarSiFalta(Connection conexion, Statement sql, String tabla, String columna,
            String alter) throws SQLException {
        try (var columnas = conexion.getMetaData().getColumns(conexion.getCatalog(), null, tabla, columna)) {
            if (columnas.next()) {
                return;
            }
        }
        sql.executeUpdate(alter);
    }
}
