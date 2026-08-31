package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.TokenHasher;
import com.crmimobiliario.shared.exception.BusinessException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Leitura de CSV/Excel inteiramente em memória (sem gravar em disco — o
 * arquivo enviado só existe durante a request) e mapeamento de colunas
 * livre, escolhido pelo usuário. Cada linha vira uma mensagem na mesma fila
 * de ingestão dos webhooks (dedup e distribuição automática incluídos).
 */
@Service
public class LeadImportService {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final int PREVIEW_ROWS = 5;

    private final LeadIngestionService leadIngestionService;

    public LeadImportService(LeadIngestionService leadIngestionService) {
        this.leadIngestionService = leadIngestionService;
    }

    public ImportPreviewResponse preview(MultipartFile file) {
        List<Map<String, String>> rows = parseFile(file, PREVIEW_ROWS);
        List<String> columns = rows.isEmpty() ? List.of() : List.copyOf(rows.get(0).keySet());
        List<List<String>> sample = rows.stream()
                .map(row -> columns.stream().map(row::get).toList())
                .toList();
        return new ImportPreviewResponse(columns, sample);
    }

    public ImportResultResponse importFile(MultipartFile file, ImportMappingRequest mapping, AuthenticatedUser actor) {
        if (mapping.mapping() == null || mapping.mapping().isEmpty()) {
            throw new BusinessException("Selecione ao menos uma coluna para mapear");
        }
        // Lote = nome do arquivo: reimportar o mesmo CSV (mesmo nome, mesma
        // linha) gera o mesmo external_id de idempotência linha a linha, então
        // nada é duplicado. Um arquivo com nome diferente (ainda que conteúdo
        // idêntico) é tratado como um lote novo de propósito — é o único jeito
        // de, por exemplo, reimportar de propósito uma planilha corrigida sem
        // ficar bloqueado pelo lote anterior.
        String batch = file.getOriginalFilename() != null ? file.getOriginalFilename() : "arquivo-sem-nome";
        List<Map<String, String>> rows = parseFile(file, Integer.MAX_VALUE);
        int queued = 0;
        int duplicates = 0;
        int errors = 0;
        for (Map<String, String> row : rows) {
            try {
                String rowExternalId = TokenHasher.sha256Hex(batch + "|" + canonicalRow(row));
                IngestionOutcome outcome = leadIngestionService.submitImportRow(
                        actor.tenantId(), toPayload(row, mapping), rowExternalId);
                if (outcome.duplicate()) {
                    duplicates++;
                } else {
                    queued++;
                }
            } catch (BusinessException ex) {
                errors++;
            }
        }
        return new ImportResultResponse(rows.size(), queued, duplicates, errors);
    }

    private String canonicalRow(Map<String, String> row) {
        StringBuilder canonical = new StringBuilder();
        row.forEach((key, value) -> canonical.append(key).append('=').append(value == null ? "" : value).append(';'));
        return canonical.toString();
    }

    private List<Map<String, String>> parseFile(MultipartFile file, int maxRows) {
        if (file.isEmpty()) {
            throw new BusinessException("Envie um arquivo válido");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BusinessException("Arquivo excede o limite de 10MB");
        }
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase(Locale.ROOT) : "";
        try {
            if (filename.endsWith(".xlsx") || filename.endsWith(".xls")) {
                return parseExcel(file, maxRows);
            }
            return parseCsv(file, maxRows);
        } catch (IOException ex) {
            throw new BusinessException("Não foi possível ler o arquivo: " + ex.getMessage());
        }
    }

    private List<Map<String, String>> parseCsv(MultipartFile file, int maxRows) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setTrim(true).build();
        try (Reader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8)) {
            CSVParser parser = format.parse(reader);
            List<Map<String, String>> result = new ArrayList<>();
            for (CSVRecord record : parser) {
                if (result.size() >= maxRows) break;
                result.add(new LinkedHashMap<>(record.toMap()));
            }
            return result;
        }
    }

    private List<Map<String, String>> parseExcel(MultipartFile file, int maxRows) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                return List.of();
            }
            List<String> headers = new ArrayList<>();
            for (Cell cell : headerRow) {
                headers.add(cellToString(cell));
            }

            List<Map<String, String>> result = new ArrayList<>();
            for (int i = 1; i <= sheet.getLastRowNum() && result.size() < maxRows; i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                Map<String, String> map = new LinkedHashMap<>();
                for (int c = 0; c < headers.size(); c++) {
                    map.put(headers.get(c), cellToString(row.getCell(c)));
                }
                result.add(map);
            }
            return result;
        }
    }

    private String cellToString(Cell cell) {
        if (cell == null) {
            return "";
        }
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? cell.getLocalDateTimeCellValue().toString()
                    : stripTrailingZero(cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> cell.getCellFormula();
            default -> "";
        };
    }

    private String stripTrailingZero(double value) {
        if (value == Math.floor(value) && !Double.isInfinite(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }

    private GenericLeadIngestionPayload toPayload(Map<String, String> row, ImportMappingRequest mapping) {
        return new GenericLeadIngestionPayload(
                value(row, mapping.mapping().get("name")),
                value(row, mapping.mapping().get("email")),
                value(row, mapping.mapping().get("phone")),
                mapping.defaultSource(),
                null,
                value(row, mapping.mapping().get("interest")),
                value(row, mapping.mapping().get("city")),
                value(row, mapping.mapping().get("state")));
    }

    private String value(Map<String, String> row, String column) {
        if (column == null) {
            return null;
        }
        String value = row.get(column);
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
