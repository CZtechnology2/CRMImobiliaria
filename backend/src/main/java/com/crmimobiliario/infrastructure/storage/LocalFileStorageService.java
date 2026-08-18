package com.crmimobiliario.infrastructure.storage;

import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class LocalFileStorageService implements FileStorageService {

    private final Path basePath;

    public LocalFileStorageService(@Value("${app.storage.base-path:/data/uploads}") String basePath) {
        this.basePath = Path.of(basePath).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.basePath);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível preparar o diretório de armazenamento", e);
        }
    }

    @Override
    public String store(UUID tenantId, MultipartFile file) {
        String extension = extensionOf(file.getOriginalFilename());
        String storedName = UUID.randomUUID() + extension;
        String relativePath = tenantId + "/" + storedName;
        Path target = resolveWithinBase(relativePath);

        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target);
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao salvar o arquivo enviado", e);
        }

        return relativePath;
    }

    @Override
    public Resource load(String storagePath) {
        Path target = resolveWithinBase(storagePath);
        if (!Files.isRegularFile(target)) {
            throw new ResourceNotFoundException("Arquivo não encontrado");
        }
        try {
            return new UrlResource(target.toUri());
        } catch (MalformedURLException e) {
            throw new ResourceNotFoundException("Arquivo não encontrado");
        }
    }

    @Override
    public void delete(String storagePath) {
        Path target = resolveWithinBase(storagePath);
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao remover o arquivo", e);
        }
    }

    private Path resolveWithinBase(String relativePath) {
        Path resolved = basePath.resolve(relativePath).normalize();
        if (!resolved.startsWith(basePath)) {
            throw new BusinessException("Caminho de arquivo inválido");
        }
        return resolved;
    }

    private String extensionOf(String originalFilename) {
        if (originalFilename == null) return "";
        int dotIndex = originalFilename.lastIndexOf('.');
        return dotIndex >= 0 ? originalFilename.substring(dotIndex) : "";
    }
}
