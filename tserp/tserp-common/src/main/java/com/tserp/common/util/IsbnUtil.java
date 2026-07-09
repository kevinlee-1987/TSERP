package com.tserp.common.util;

import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;

/**
 * ISBN 工具：清洗、ISBN-10 → ISBN-13 转换、校验位验证
 *
 * @author tserp
 */
public final class IsbnUtil {

    private IsbnUtil() {
    }

    /**
     * 归一化为合法 ISBN-13（去连字符/空格；ISBN-10 自动转 13；校验失败抛参数错误）
     */
    public static String normalize(String raw) {
        if (raw == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "ISBN 不能为空");
        }
        String s = raw.replaceAll("[-\\s]", "").toUpperCase();
        if (s.length() == 10) {
            s = toIsbn13(s);
        }
        if (s.length() != 13 || !s.chars().allMatch(Character::isDigit)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "非法 ISBN: " + raw);
        }
        if (!validIsbn13(s)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "ISBN 校验位错误: " + raw);
        }
        return s;
    }

    /** 校验 13 位纯数字 ISBN 的校验位（不抛异常，供大批量导入过滤用） */
    public static boolean isValidIsbn13(String isbn13) {
        return isbn13 != null && isbn13.length() == 13
                && isbn13.chars().allMatch(Character::isDigit)
                && validIsbn13(isbn13);
    }

    private static String toIsbn13(String isbn10) {
        String base = "978" + isbn10.substring(0, 9);
        return base + checksum13(base);
    }

    private static boolean validIsbn13(String isbn13) {
        return isbn13.charAt(12) - '0' == checksum13(isbn13.substring(0, 12));
    }

    private static int checksum13(String first12) {
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            int digit = first12.charAt(i) - '0';
            sum += (i % 2 == 0) ? digit : digit * 3;
        }
        return (10 - sum % 10) % 10;
    }
}
