package com.c1632mjava.c1632mjava.Application.Configurations;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

@Configuration
public class MediaConfiguration implements WebMvcConfigurer {
    @Value("${app.media.profile-image-dir:uploads/profile-images}")
    private String imageDirectory;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Paths.get(imageDirectory).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/media/profile-images/**")
                .addResourceLocations(location);
    }
}
