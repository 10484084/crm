package com.anfu.crm.module.lead.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.module.customer.entity.Customer;
import com.anfu.crm.module.customer.mapper.CustomerMapper;
import com.anfu.crm.module.lead.dto.LeadDtos.DuplicateSample;
import com.anfu.crm.module.lead.dto.LeadDtos.ImportRow;
import com.anfu.crm.module.lead.dto.LeadDtos.InvalidSample;
import com.anfu.crm.module.lead.dto.LeadDtos.PreviewPayload;
import com.anfu.crm.module.lead.dto.LeadDtos.PreviewResponse;
import com.anfu.crm.module.lead.entity.ImportBatch;
import com.anfu.crm.module.lead.entity.Lead;
import com.anfu.crm.module.lead.mapper.ImportBatchMapper;
import com.anfu.crm.module.lead.mapper.LeadMapper;
import com.anfu.crm.module.lead.util.LeadUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LeadImportService {

    private static final int MAX_ROWS = 5000;
    private static final String HEADER_CREDIT_CODE = "统一社会信用代码";
    private static final String HEADER_NAME = "字号名称";
    private static final String HEADER_ADDRESS = "经营场所";
    private static final String HEADER_CONTACT = "经营者姓名";

    private final LeadMapper leadMapper;
    private final CustomerMapper customerMapper;
    private final ImportBatchMapper batchMapper;
    private final ObjectMapper objectMapper;
    private final MultipartProperties multipartProperties;

    @Transactional
    public PreviewResponse preview(MultipartFile file, Long userId) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择要导入的文件");
        }
        if (file.getSize() > multipartProperties.getMaxFileSize().toBytes()) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE);
        }
        List<RawRow> rawRows = parse(file);
        if (rawRows.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件中没有可解析的数据");
        }
        if (rawRows.size() > MAX_ROWS) {
            throw new BizException(ErrorCode.BAD_REQUEST, "单次最多导入 " + MAX_ROWS + " 条");
        }

        Set<String> existingCodes = existingCreditCodes();
        Set<String> seenCodes = new HashSet<>();
        List<ImportRow> importable = new ArrayList<>();
        List<DuplicateSample> duplicates = new ArrayList<>();
        List<InvalidSample> invalids = new ArrayList<>();

        for (RawRow raw : rawRows) {
            LeadUtils.ParsedName parsedName = LeadUtils.parseName(raw.name());
            String name = parsedName.name();
            String rawAddress = raw.address() == null ? "" : raw.address().trim();
            if (!StringUtils.hasText(name)) {
                invalids.add(new InvalidSample(raw.rowNumber(), raw.name(), "字号名称为空"));
                continue;
            }
            if (!StringUtils.hasText(rawAddress)) {
                invalids.add(new InvalidSample(raw.rowNumber(), name, "经营场所为空"));
                continue;
            }
            String creditCode = LeadUtils.cleanCreditCode(raw.creditCode());
            if (creditCode != null && existingCodes.contains(creditCode)) {
                duplicates.add(new DuplicateSample(name, creditCode, "已存在于线索或客户"));
                continue;
            }
            if (creditCode != null && !seenCodes.add(creditCode)) {
                duplicates.add(new DuplicateSample(name, creditCode, "文件内重复"));
                continue;
            }
            LeadUtils.AddressParts parts = LeadUtils.splitAddress(rawAddress);
            String contact = StringUtils.hasText(raw.contact()) ? raw.contact().trim() : parsedName.contact();
            importable.add(new ImportRow(name, creditCode, contact, rawAddress,
                    parts.province(), parts.city(), parts.district(), parts.address()));
        }

        PreviewPayload payload = new PreviewPayload(rawRows.size(), importable, duplicates, invalids);
        ImportBatch batch = new ImportBatch();
        batch.setFileName(file.getOriginalFilename());
        batch.setTotalCount(rawRows.size());
        batch.setSuccessCount(importable.size());
        batch.setDuplicateCount(duplicates.size());
        batch.setInvalidCount(invalids.size());
        batch.setStatus("PREVIEW");
        batch.setPreviewJson(writeJson(payload));
        batch.setCreatedBy(userId);
        batchMapper.insert(batch);
        return toResponse(batch.getId(), payload);
    }

    @Transactional
    public int confirm(Long batchId) {
        ImportBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "导入批次不存在");
        }
        if (!"PREVIEW".equals(batch.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该批次已导入");
        }
        PreviewPayload payload = readPayload(batch.getPreviewJson());
        if (payload.rows().isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "没有可导入的数据");
        }
        for (ImportRow row : payload.rows()) {
            Lead lead = new Lead();
            lead.setName(row.name());
            lead.setCreditCode(row.creditCode());
            lead.setContact(row.contact());
            lead.setProvince(row.province());
            lead.setCity(row.city());
            lead.setDistrict(row.district());
            lead.setAddress(row.address());
            lead.setRawAddress(row.rawAddress());
            lead.setSource("工商导入");
            lead.setStatus("PENDING");
            lead.setImportBatchId(batchId);
            leadMapper.insert(lead);
        }
        batch.setStatus("IMPORTED");
        batch.setSuccessCount(payload.rows().size());
        batchMapper.updateById(batch);
        return payload.rows().size();
    }

    public void writeTemplate(HttpServletResponse response) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment;filename=lead-import-template.xlsx");
        try (com.alibaba.excel.ExcelWriter writer = EasyExcel.write(response.getOutputStream()).build()) {
            var dataSheet = EasyExcel.writerSheet(0, "线索导入模板")
                    .head(List.of(List.of(HEADER_CREDIT_CODE), List.of(HEADER_NAME),
                            List.of(HEADER_ADDRESS), List.of(HEADER_CONTACT))).build();
            writer.write(List.of(List.of("91370303MA3C123456", "张店区示例便利店（个体工商户）",
                    "山东省淄博市张店区示例路1号", "张三")), dataSheet);
            var instructionSheet = EasyExcel.writerSheet(1, "填写说明")
                    .head(List.of(List.of("字段"), List.of("填写说明"))).build();
            writer.write(List.of(
                    List.of("统一社会信用代码", "选填；提供后用于现有线索、客户及文件内去重"),
                    List.of("字号名称", "必填；可包含个体工商户括注，导入时自动清洗"),
                    List.of("经营场所", "必填；填写完整地址，系统默认山东省淄博市并拆分区县"),
                    List.of("经营者姓名", "选填；缺失时尝试从字号名称括注提取"),
                    List.of("导入限制", "支持 xlsx/xls/csv，单次建议 5000 条以内，多余列忽略")
            ), instructionSheet);
        }
    }

    private List<RawRow> parse(MultipartFile file) {
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        try {
            if (filename.endsWith(".csv")) {
                return parseCsv(file);
            }
            if (filename.endsWith(".xlsx")) {
                requireSignature(file, new byte[]{0x50, 0x4B, 0x03, 0x04});
                return parseExcel(file);
            }
            if (filename.endsWith(".xls")) {
                requireSignature(file, new byte[]{(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0,
                        (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1});
                return parseExcel(file);
            }
        } catch (BizException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件读取或解析失败，请检查文件格式");
        }
        throw new BizException(ErrorCode.BAD_REQUEST, "仅支持 .xlsx、.xls、.csv 文件");
    }

    private void requireSignature(MultipartFile file, byte[] expected) throws IOException {
        try (var input = file.getInputStream()) {
            byte[] actual = input.readNBytes(expected.length);
            if (!java.util.Arrays.equals(expected, actual)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "文件内容与扩展名不匹配");
            }
        }
    }

    private List<RawRow> parseExcel(MultipartFile file) throws IOException {
        List<Map<Integer, String>> dataRows = new ArrayList<>();
        Map<Integer, String>[] headers = new Map[]{new HashMap<>()};
        try (var input = file.getInputStream()) {
            EasyExcel.read(input, new AnalysisEventListener<Map<Integer, String>>() {
                @Override
                public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
                    headers[0] = new HashMap<>(headMap);
                }

                @Override
                public void invoke(Map<Integer, String> data, AnalysisContext context) {
                    dataRows.add(new HashMap<>(data));
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext context) {
                }
            }).headRowNumber(1).sheet().doRead();
        }
        return mapRows(headers[0], dataRows);
    }

    private List<RawRow> parseCsv(MultipartFile file) throws IOException {
        List<Map<Integer, String>> dataRows = new ArrayList<>();
        Map<Integer, String> headers = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                return List.of();
            }
            if (!headerLine.isEmpty() && headerLine.charAt(0) == '\uFEFF') {
                headerLine = headerLine.substring(1);
            }
            List<String> headerCells = splitCsvLine(headerLine);
            for (int i = 0; i < headerCells.size(); i++) {
                headers.put(i, headerCells.get(i).trim());
            }
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                List<String> cells = splitCsvLine(line);
                Map<Integer, String> row = new HashMap<>();
                for (int i = 0; i < cells.size(); i++) {
                    row.put(i, cells.get(i).trim());
                }
                dataRows.add(row);
            }
        }
        return mapRows(headers, dataRows);
    }

    private List<RawRow> mapRows(Map<Integer, String> headers, List<Map<Integer, String>> dataRows) {
        Map<String, Integer> headerIndex = new HashMap<>();
        headers.forEach((index, name) -> {
            if (name != null) {
                headerIndex.put(name.trim(), index);
            }
        });
        Integer nameIndex = headerIndex.get(HEADER_NAME);
        Integer addressIndex = headerIndex.get(HEADER_ADDRESS);
        if (nameIndex == null || addressIndex == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件表头缺少“字号名称”或“经营场所”");
        }
        Integer creditIndex = headerIndex.get(HEADER_CREDIT_CODE);
        Integer contactIndex = headerIndex.get(HEADER_CONTACT);

        List<RawRow> rows = new ArrayList<>();
        int rowNumber = 1;
        for (Map<Integer, String> row : dataRows) {
            rowNumber++;
            String name = value(row, nameIndex);
            String address = value(row, addressIndex);
            String creditCode = value(row, creditIndex);
            String contact = value(row, contactIndex);
            if (!StringUtils.hasText(name) && !StringUtils.hasText(address)
                    && !StringUtils.hasText(creditCode) && !StringUtils.hasText(contact)) {
                continue;
            }
            rows.add(new RawRow(rowNumber, creditCode, name, address, contact));
        }
        return rows;
    }

    private String value(Map<Integer, String> row, Integer index) {
        if (index == null) {
            return null;
        }
        String value = row.get(index);
        return value == null ? null : value.trim();
    }

    private List<String> splitCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                cells.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        cells.add(current.toString());
        return cells;
    }

    private Set<String> existingCreditCodes() {
        Set<String> codes = new HashSet<>();
        leadMapper.selectObjs(Wrappers.<Lead>lambdaQuery()
                        .select(Lead::getCreditCode).isNotNull(Lead::getCreditCode))
                .forEach(value -> codes.add(String.valueOf(value)));
        customerMapper.selectObjs(Wrappers.<Customer>lambdaQuery()
                        .select(Customer::getCreditCode).isNotNull(Customer::getCreditCode))
                .forEach(value -> codes.add(String.valueOf(value)));
        return codes;
    }

    private PreviewResponse toResponse(Long batchId, PreviewPayload payload) {
        Map<String, Long> districtCounts = payload.rows().stream()
                .collect(Collectors.groupingBy(ImportRow::district, LinkedHashMap::new, Collectors.counting()));
        return new PreviewResponse(batchId, payload.total(), payload.rows().size(),
                payload.duplicates().size(), payload.invalids().size(), districtCounts,
                payload.duplicates().stream().limit(10).toList(),
                payload.invalids().stream().limit(10).toList(),
                payload.rows().stream().limit(8).toList());
    }

    private String writeJson(PreviewPayload payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("导入预览序列化失败", ex);
        }
    }

    private PreviewPayload readPayload(String json) {
        try {
            return objectMapper.readValue(json, PreviewPayload.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("导入预览解析失败", ex);
        }
    }

    private record RawRow(int rowNumber, String creditCode, String name, String address, String contact) {
    }
}
