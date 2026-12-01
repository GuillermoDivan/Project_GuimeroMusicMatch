package com.guimero.musicmatch.application.helpers.profile;

import com.guimero.musicmatch.domain.dtos.mappers.UserMapper;
import com.guimero.musicmatch.domain.dtos.user.UserReadDto;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class ProfileImageService {
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Value("${app.media.profile-image-dir:uploads/profile-images}")
    private String imageDirectory;

    @Value("${app.media.max-profile-image-size:5242880}")
    private long maxFileSize;

    public ProfileImageService(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    public UserReadDto replace(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > maxFileSize) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La imagen supera el tamaño permitido.");
        }
        String extension = EXTENSIONS.get(file.getContentType());
        if (extension == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El formato debe ser JPG, PNG o WEBP.");
        }
        validateFilename(file.getOriginalFilename(), extension);
        validateContent(file, extension);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
        Path directory = Paths.get(imageDirectory).toAbsolutePath().normalize();
        String filename = UUID.randomUUID() + extension;
        try {
            Files.createDirectories(directory);
            // Raíz de configuración confiable; el cliente no elige ni directorios ni nombre final.
            Path destination = directory.toRealPath().resolve(filename);
            try (InputStream input = file.getInputStream()) {
                // Sin REPLACE_EXISTING: tampoco se sigue/sobrescribe un enlace preexistente.
                Files.copy(input, destination);
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo guardar la imagen.", exception);
        }

        user.setPhoto("/media/profile-images/" + filename);
        return userMapper.convertUserToRead(userRepository.save(user));
    }

    private void validateFilename(String filename, String extension) {
        if (filename == null || filename.isBlank()
                || filename.contains("/") || filename.contains("\\") || filename.contains(":")
                || filename.chars().anyMatch(Character::isISOControl)
                || !filename.equals(Paths.get(filename).getFileName().toString())
                || !filename.toLowerCase(Locale.ROOT).endsWith(extension)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre de la imagen no es válido.");
        }
    }

    private void validateContent(MultipartFile file, String extension) {
        try (InputStream inputStream = file.getInputStream()) {
            byte[] header = inputStream.readNBytes(12);
            boolean valid = switch (extension) {
                case ".jpg" -> header.length >= 3
                        && (header[0] & 0xff) == 0xff
                        && (header[1] & 0xff) == 0xd8
                        && (header[2] & 0xff) == 0xff;
                case ".png" -> header.length >= 8
                        && (header[0] & 0xff) == 0x89
                        && header[1] == 0x50 && header[2] == 0x4e && header[3] == 0x47
                        && header[4] == 0x0d && header[5] == 0x0a && header[6] == 0x1a && header[7] == 0x0a;
                case ".webp" -> header.length >= 12
                        && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                        && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
                default -> false;
            };
            if (!valid) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El contenido no coincide con el formato declarado.");
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo leer la imagen.", exception);
        }
    }
}
