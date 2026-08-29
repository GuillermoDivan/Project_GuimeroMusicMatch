package com.c1632mjava.c1632mjava.Application.Services;

import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.UserMapper;
import com.c1632mjava.c1632mjava.Domain.Dtos.User.UserReadDto;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ProfileImageServiceTest {
    @Mock UserRepository userRepository;
    @Mock UserMapper userMapper;
    @InjectMocks ProfileImageService service;
    @TempDir Path imageDirectory;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "imageDirectory", imageDirectory.toString());
        ReflectionTestUtils.setField(service, "maxFileSize", 100L);
    }

    @Test
    void replaceStoresValidPngAndUpdatesUserPhoto() throws Exception {
        User user = User.builder().userId(7L).build();
        UserReadDto expected = new UserReadDto(7L, null, null, null, null, null, null, null, null,
                false, null, null, null);
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.convertUserToRead(user)).thenReturn(expected);
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};

        assertEquals(expected, service.replace(7L,
                new MockMultipartFile("file", "avatar.png", "image/png", png)));

        assertEquals(true, user.getPhoto().startsWith("/media/profile-images/"));
        assertEquals(".png", user.getPhoto().substring(user.getPhoto().length() - 4));
        try (var files = Files.list(imageDirectory)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void replaceRejectsMissingUnsupportedOversizedAndUnsafeFiles() {
        assertThrows(ResponseStatusException.class, () -> service.replace(7L, null));
        assertThrows(ResponseStatusException.class, () -> service.replace(7L,
                new MockMultipartFile("file", "avatar.png", "image/png", new byte[0])));
        ReflectionTestUtils.setField(service, "maxFileSize", 1L);
        assertThrows(ResponseStatusException.class, () -> service.replace(7L,
                new MockMultipartFile("file", "avatar.png", "image/png", new byte[8])));
        ReflectionTestUtils.setField(service, "maxFileSize", 100L);
        assertThrows(ResponseStatusException.class, () -> service.replace(7L,
                new MockMultipartFile("file", "avatar.gif", "image/gif", new byte[]{1})));
        assertThrows(ResponseStatusException.class, () -> service.replace(7L,
                new MockMultipartFile("file", "../avatar.png", "image/png", pngHeader())));

        verify(userRepository, never()).findById(any());
    }

    @Test
    void replaceRejectsContentThatDoesNotMatchDeclaredFormat() {
        assertThrows(ResponseStatusException.class, () -> service.replace(7L,
                new MockMultipartFile("file", "avatar.png", "image/png", new byte[]{1, 2, 3})));
        assertThrows(ResponseStatusException.class, () -> service.replace(7L,
                new MockMultipartFile("file", "avatar.jpg", "image/jpeg", new byte[]{1, 2, 3})));
        assertThrows(ResponseStatusException.class, () -> service.replace(7L,
                new MockMultipartFile("file", "avatar.webp", "image/webp", new byte[12])));
    }

    @Test
    void replaceAcceptsJpegAndWebpHeaders() throws Exception {
        User user = User.builder().userId(7L).build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.convertUserToRead(user)).thenReturn(null);

        service.replace(7L, new MockMultipartFile("file", "avatar.jpg", "image/jpeg",
                new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0, 0, 0}));
        service.replace(7L, new MockMultipartFile("file", "avatar.webp", "image/webp",
                new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'}));
    }

    @Test
    void replaceRejectsBlankNullAndWrongExtensionFilenames() {
        assertThrows(ResponseStatusException.class, () -> service.replace(7L,
                new MockMultipartFile("file", "", "image/png", pngHeader())));
        assertThrows(ResponseStatusException.class, () -> service.replace(7L,
                new MockMultipartFile("file", null, "image/png", pngHeader())));
        assertThrows(ResponseStatusException.class, () -> service.replace(7L,
                new MockMultipartFile("file", "avatar.jpg", "image/png", pngHeader())));
    }

    @Test
    void replaceConvertsReadFailuresToBadRequest() throws Exception {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getSize()).thenReturn(10L);
        when(file.getContentType()).thenReturn("image/png");
        when(file.getOriginalFilename()).thenReturn("avatar.png");
        when(file.getInputStream()).thenThrow(new IOException("read failure"));

        assertThrows(ResponseStatusException.class, () -> service.replace(7L, file));
    }

    @Test
    void replaceRejectsMissingUser() {
        when(userRepository.findById(7L)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> service.replace(7L,
                new MockMultipartFile("file", "avatar.png", "image/png", pngHeader())));
    }

    private byte[] pngHeader() {
        return new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
    }
}
