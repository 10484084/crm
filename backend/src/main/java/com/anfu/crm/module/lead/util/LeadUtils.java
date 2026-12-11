package com.anfu.crm.module.lead.util;

import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LeadUtils {

    private static final Map<String, String> DISTRICTS = new LinkedHashMap<>();

    static {
        DISTRICTS.put("张店", "区");
        DISTRICTS.put("淄川", "区");
        DISTRICTS.put("博山", "区");
        DISTRICTS.put("临淄", "区");
        DISTRICTS.put("周村", "区");
        DISTRICTS.put("桓台", "县");
        DISTRICTS.put("高青", "县");
        DISTRICTS.put("沂源", "县");
        DISTRICTS.put("高新", "区");
    }

    private static final Pattern TRAILING_PARENTHESES = Pattern.compile("[（(]([^（）()]{1,20})[）)]\\s*$");

    private LeadUtils() {
    }

    public record ParsedName(String name, String contact) {
    }

    public record AddressParts(String province, String city, String district, String address) {
    }

    /**
     * 去除“（个体工商户）”与末尾括注，括号内容可作为经营者姓名兜底。
     */
    public static ParsedName parseName(String raw) {
        if (!StringUtils.hasText(raw)) {
            return new ParsedName("", null);
        }
        String name = raw.trim()
                .replace("（个体工商户）", "")
                .replace("(个体工商户)", "")
                .trim();
        String contact = null;
        Matcher matcher = TRAILING_PARENTHESES.matcher(name);
        if (matcher.find()) {
            contact = matcher.group(1).trim();
            name = name.substring(0, matcher.start()).trim();
        }
        return new ParsedName(name, contact);
    }

    /**
     * 地址拆分，默认山东省淄博市；无法识别区县时归入“其他”。
     */
    public static AddressParts splitAddress(String raw) {
        String province = "山东省";
        String city = "淄博市";
        String remaining = raw == null ? "" : raw.trim().replaceAll("\\s+", "");
        if (remaining.startsWith(province)) {
            remaining = remaining.substring(province.length());
        }
        if (remaining.startsWith(city)) {
            remaining = remaining.substring(city.length());
        }

        int bestIndex = Integer.MAX_VALUE;
        String bestKeyword = null;
        String bestType = null;
        for (Map.Entry<String, String> entry : DISTRICTS.entrySet()) {
            int index = remaining.indexOf(entry.getKey());
            if (index >= 0 && index < bestIndex) {
                bestIndex = index;
                bestKeyword = entry.getKey();
                bestType = entry.getValue();
            }
        }

        if (bestKeyword == null) {
            return new AddressParts(province, city, "其他", remaining);
        }

        int suffixIndex = bestIndex + bestKeyword.length();
        String district;
        if (suffixIndex < remaining.length() && remaining.charAt(suffixIndex) == bestType.charAt(0)) {
            district = remaining.substring(bestIndex, suffixIndex + 1);
            suffixIndex++;
        } else {
            district = bestKeyword + bestType;
        }
        String address = remaining.substring(suffixIndex);
        return new AddressParts(province, city, district, address);
    }

    public static String cleanCreditCode(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String value = raw.trim().toUpperCase().replace(" ", "");
        return value.isEmpty() ? null : value;
    }
}
