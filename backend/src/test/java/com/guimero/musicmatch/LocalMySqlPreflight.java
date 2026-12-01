package com.guimero.musicmatch;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Objects;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;

/** Guardia de prueba anterior al refresh: nunca abrir el datasource opt-in sin identidad Docker. */
public final class LocalMySqlPreflight implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    @Override
    public void initialize(ConfigurableApplicationContext context) {
        String url = System.getenv("MUSICMATCH_MYSQL031_URL");
        if (!"jdbc:mysql://127.0.0.1:13306/musicmatch_qa031?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true".equals(url)
            && !"jdbc:mysql://127.0.0.1:13306/musicmatch_qa031?forceConnectionTimeZoneToSession=true&connectionTimeZone=UTC".equals(url)) {
            throw new IllegalStateException("Destino MySQL opt-in rechazado antes de Spring/JPA");
        }
        // Receta cerrada: Hikari se configura DESPUÉS del initializer. No admitir
        // configuración adicional del pool, JNDI, XA, type u otras fábricas.
        // Normalizar nombres, no valores, cubre aliases relaxed ENV/JVM/JSON/YAML.
        var allowed = Set.of("springdatasourceurl", "springdatasourceusername",
            "springdatasourcepassword", "springdatasourcedriverclassname");
        for (var source : context.getEnvironment().getPropertySources()) {
            if (source instanceof EnumerablePropertySource<?> enumerable) {
                for (String name : enumerable.getPropertyNames()) {
                    String normalized = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
                    if ((normalized.startsWith("springdatasource") && !allowed.contains(normalized))
                        || (normalized.startsWith("springjpaproperties") && !normalized.equals("springjpapropertieshibernateformatsql"))
                        || normalized.startsWith("hibernateconnection") || normalized.startsWith("hibernatehbm2ddlconnection")
                        || normalized.startsWith("jakartapersistencejdbc") || normalized.startsWith("javaxpersistencejdbc")
                        || normalized.equals("hikaricpconfigurationfile")) {
                        throw new IllegalStateException("Overrides de pool/factory no admitidos antes de Hikari/JPA");
                    }
                }
            }
        }
        // Mismo relaxed binding de las propiedades básicas de Boot, sin crear pool.
        var configured = Binder.get(context.getEnvironment()).bind("spring.datasource",
            Bindable.of(DataSourceProperties.class)).orElseThrow(() ->
                new IllegalStateException("Configuración datasource ausente antes de Hikari/JPA"));
        if (!url.equals(configured.getUrl()) || !"root".equals(configured.getUsername())
            || !"com.mysql.cj.jdbc.Driver".equals(configured.getDriverClassName())
            || !Objects.equals(System.getenv("MUSICMATCH_MYSQL031_PASSWORD"), configured.getPassword())) {
            throw new IllegalStateException("Datasource efectivo no coincide con el destino opt-in");
        }
        String manifest = System.getenv("MUSICMATCH_MYSQL036_MANIFEST");
        if (manifest == null || manifest.isBlank()) {
            throw new IllegalStateException("Ejecutar el preparador público verify-local-mysql.ps1");
        }
        try {
            Path shell = Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
            var process = new ProcessBuilder(shell.toString(), "-NoLogo", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
                "-File", Path.of("src/test/scripts/verify-local-mysql.ps1").toAbsolutePath().toString(),
                "-ValidateOnly", "-Manifest", manifest).redirectErrorStream(true).start();
            // No volcar metadata/configuración/credenciales a los logs del contexto.
            process.getInputStream().transferTo(OutputStream.nullOutputStream());
            if (process.waitFor() != 0) throw new IllegalStateException("Identidad MySQL rechazada antes de Spring/JPA");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Preflight MySQL interrumpido", e);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo ejecutar el preflight MySQL", e);
        }
    }
}
