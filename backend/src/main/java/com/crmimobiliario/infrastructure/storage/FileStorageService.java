package com.crmimobiliario.infrastructure.storage;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Abstrai onde os arquivos enviados (documentos de leads, fotos/vídeos de
 * imóveis) são guardados. A implementação padrão grava em disco local; uma
 * implementação equivalente para um object storage (S3-compatible) pode
 * substituí-la sem tocar em nenhum outro ponto do sistema.
 */
public interface FileStorageService {

    String store(UUID tenantId, MultipartFile file);

    Resource load(String storagePath);

    void delete(String storagePath);
}
