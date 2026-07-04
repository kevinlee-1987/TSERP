package com.tserp.inbound.service;

import cn.hutool.core.text.CharSequenceUtil;
import com.tserp.api.enums.ConditionGrade;

import java.math.BigDecimal;

/**
 * CPCL 打印指令生成（汉印 A300 系列，40×30mm 标签）。
 * 内容：书名(截断) + 品相/参考价 + Code128 条码 + 码值明文。
 *
 * @author tserp
 */
public final class CpclBuilder {

    private CpclBuilder() {
    }

    /** 40mm 宽标签 203dpi ≈ 320 点；高 30mm ≈ 240 点 */
    public static String bookLabel(String itemCode, String title, String grade, BigDecimal refPrice) {
        String shortTitle = CharSequenceUtil.isBlank(title)
                ? "-" : CharSequenceUtil.maxLength(title, 12);
        String gradeLabel;
        try {
            gradeLabel = ConditionGrade.valueOf(grade).getLabel();
        } catch (IllegalArgumentException e) {
            gradeLabel = grade;
        }
        String priceText = refPrice == null ? "" : " ¥" + refPrice.stripTrailingZeros().toPlainString();

        return "! 0 200 200 240 1\r\n"
                + "PAGE-WIDTH 320\r\n"
                + "SETMAG 1 1\r\n"
                + "TEXT 4 0 8 8 " + shortTitle + "\r\n"
                + "TEXT 4 0 8 44 " + gradeLabel + priceText + "\r\n"
                + "BARCODE 128 1 1 80 8 84 " + itemCode + "\r\n"
                + "TEXT 7 0 8 176 " + itemCode + "\r\n"
                + "FORM\r\n"
                + "PRINT\r\n";
    }
}
