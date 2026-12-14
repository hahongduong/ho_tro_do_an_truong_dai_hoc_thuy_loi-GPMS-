package com.example.tlu_gpms_system.features.advisor.service.helper;

import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.request.SaveAdvisorTitleQuotasRequest;
import com.example.tlu_gpms_system.features.advisor.dto.request.UpdateAdvisorQuotaRequest;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Lớp tiện ích (Helper) hỗ trợ trích xuất và chuẩn hóa payload linh hoạt từ client gửi lên cho module Advisor.
 * Hỗ trợ nhiều định dạng JSON khác nhau (List trực tiếp, Map bọc qua key `quotas`/`data`/`items`, hoặc Map theo key chức danh).
 */
public final class AdvisorPayloadParser {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private AdvisorPayloadParser() {
    }

    /**
     * Trích xuất danh sách {@link AdvisorTitleQuotaDTO} từ payload đa dạng của client.
     * <p>
     * Hỗ trợ các dạng payload:
     * <ul>
     *     <li>{@code List<AdvisorTitleQuotaDTO>} hoặc {@code List<Map>}</li>
     *     <li>{@code Map} chứa key {@code "quotas"}, {@code "data"} hoặc {@code "items"}</li>
     *     <li>{@code Map<String, Object>} trong đó mỗi key là mã/chức danh và value là Map định mức</li>
     *     <li>Object dạng wrapper {@link SaveAdvisorTitleQuotasRequest}</li>
     * </ul>
     *
     * @param payload Dữ liệu nhận từ RequestBody
     * @return Danh sách DTO {@link AdvisorTitleQuotaDTO} đã chuẩn hóa
     */
    public static List<AdvisorTitleQuotaDTO> extractAdvisorTitleQuotaList(Object payload) {
        if (payload == null) {
            return Collections.emptyList();
        }

        List<?> rawList = null;
        if (payload instanceof List<?> l) {
            rawList = l;
        } else if (payload instanceof Map<?, ?> map) {
            if (map.get("quotas") instanceof List<?> l) {
                rawList = l;
            } else if (map.get("data") instanceof List<?> l) {
                rawList = l;
            } else if (map.get("items") instanceof List<?> l) {
                rawList = l;
            } else {
                List<AdvisorTitleQuotaDTO> fromMap = new ArrayList<>();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    String key = String.valueOf(entry.getKey());
                    Object val = entry.getValue();
                    if (val instanceof Map<?, ?> subMap) {
                        fromMap.add(mapToQuotaDTO(key, subMap));
                    }
                }
                if (!fromMap.isEmpty()) {
                    return fromMap;
                }
            }
        }

        if (rawList != null) {
            List<AdvisorTitleQuotaDTO> result = new ArrayList<>();
            for (Object item : rawList) {
                if (item instanceof Map<?, ?> itemMap) {
                    result.add(mapToQuotaDTO(null, itemMap));
                } else {
                    try {
                        AdvisorTitleQuotaDTO dto = OBJECT_MAPPER.convertValue(item, AdvisorTitleQuotaDTO.class);
                        if (dto != null) {
                            result.add(dto);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
            return result;
        }

        try {
            SaveAdvisorTitleQuotasRequest req = OBJECT_MAPPER.convertValue(payload, SaveAdvisorTitleQuotasRequest.class);
            if (req != null && req.getQuotas() != null) {
                return req.getQuotas();
            }
        } catch (Exception ignored) {
        }

        return Collections.emptyList();
    }

    /**
     * Trích xuất giá trị số lượng sinh viên tối đa (maxStudents) từ payload cập nhật hạn mức.
     * <p>
     * Hỗ trợ các dạng payload:
     * <ul>
     *     <li>Số nguyên trực tiếp (Integer, Long...)</li>
     *     <li>Map chứa các key phổ biến: {@code maxStudents}, {@code quota}, {@code maxStudentsPerTeacher}, {@code max_students}</li>
     *     <li>Object dạng {@link UpdateAdvisorQuotaRequest}</li>
     * </ul>
     *
     * @param payload Dữ liệu nhận từ RequestBody
     * @return Số lượng SV tối đa (Integer), hoặc null nếu không trích xuất được
     */
    public static Integer extractMaxStudents(Object payload) {
        if (payload == null) {
            return null;
        }
        if (payload instanceof Number number) {
            return number.intValue();
        }
        if (payload instanceof Map<?, ?> map) {
            Object val = map.get("maxStudents");
            if (val == null) val = map.get("quota");
            if (val == null) val = map.get("maxStudentsPerTeacher");
            if (val == null) val = map.get("max_students");
            if (val == null) val = map.get("amount");
            if (val instanceof Number n) return n.intValue();
            if (val instanceof String s && !s.isBlank()) {
                try {
                    return Integer.parseInt(s.trim());
                } catch (Exception ignored) {
                }
            }
        }
        try {
            UpdateAdvisorQuotaRequest req = OBJECT_MAPPER.convertValue(payload, UpdateAdvisorQuotaRequest.class);
            if (req != null) {
                return req.getMaxStudents();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /**
     * Ánh xạ một Map key-value thành đối tượng {@link AdvisorTitleQuotaDTO}.
     *
     * @param key Tên key của mục trong Map cha (nếu có, ví dụ: "MASTER", "TS.")
     * @param map Map thuộc tính của đối tượng định mức
     * @return Đối tượng {@link AdvisorTitleQuotaDTO}
     */
    private static AdvisorTitleQuotaDTO mapToQuotaDTO(String key, Map<?, ?> map) {
        Long id = parseLong(map.get("id"));
        Long academicTitleId = parseLong(map.get("academicTitleId"));
        if (academicTitleId == null) academicTitleId = parseLong(map.get("titleId"));

        String titleCode = parseString(map.get("titleCode"));
        if (titleCode == null) titleCode = parseString(map.get("code"));

        String titleName = parseString(map.get("titleName"));
        if (titleName == null) titleName = parseString(map.get("name"));

        String academicTitle = parseString(map.get("academicTitle"));
        if (academicTitle == null) academicTitle = parseString(map.get("abbreviation"));
        if (academicTitle == null) academicTitle = parseString(map.get("title"));

        if (key != null && !key.isBlank()) {
            if (titleCode == null && (key.equals("MASTER") || key.equals("DOCTOR")
                    || key.equals("ASSOCIATE_PROFESSOR") || key.equals("PROFESSOR"))) {
                titleCode = key;
            } else if (academicTitle == null) {
                academicTitle = key;
            }
        }

        Integer internalQuota = parseInteger(map.get("internalQuota"));
        if (internalQuota == null) internalQuota = parseInteger(map.get("internal"));
        if (internalQuota == null) internalQuota = parseInteger(map.get("inSchoolQuota"));
        if (internalQuota == null) internalQuota = parseInteger(map.get("internalLimit"));

        Integer externalQuota = parseInteger(map.get("externalQuota"));
        if (externalQuota == null) externalQuota = parseInteger(map.get("external"));
        if (externalQuota == null) externalQuota = parseInteger(map.get("outSchoolQuota"));
        if (externalQuota == null) externalQuota = parseInteger(map.get("externalLimit"));

        return AdvisorTitleQuotaDTO.builder()
                .id(id)
                .academicTitleId(academicTitleId)
                .titleCode(titleCode)
                .titleName(titleName)
                .academicTitle(academicTitle)
                .internalQuota(internalQuota)
                .externalQuota(externalQuota)
                .build();
    }

    private static Long parseLong(Object val) {
        if (val == null) return null;
        if (val instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(val).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static Integer parseInteger(Object val) {
        if (val == null) return null;
        if (val instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(val).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static String parseString(Object val) {
        if (val == null) return null;
        String s = String.valueOf(val).trim();
        return s.isBlank() ? null : s;
    }
}
