package com.anfu.crm.common.util;

/**
 * 18 位身份证号格式与校验码校验。
 */
public final class IdCardUtils {

    private static final int[] WEIGHTS = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
    private static final char[] CHECK_CODES = {'1', '0', 'X', '9', '8', '7', '6', '5', '4', '3', '2'};

    private IdCardUtils() {
    }

    public static boolean isValid(String idCard) {
        if (idCard == null || !idCard.matches("^\\d{17}[\\dXx]$")) {
            return false;
        }
        String normalized = idCard.toUpperCase();
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            sum += (normalized.charAt(i) - '0') * WEIGHTS[i];
        }
        return CHECK_CODES[sum % 11] == normalized.charAt(17);
    }

    public static String mask(String idCard) {
        if (idCard == null || idCard.length() < 8) {
            return idCard;
        }
        return idCard.substring(0, 4) + "**********" + idCard.substring(idCard.length() - 4);
    }
}
