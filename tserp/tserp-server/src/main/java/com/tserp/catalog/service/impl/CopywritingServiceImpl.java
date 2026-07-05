package com.tserp.catalog.service.impl;

import cn.hutool.core.text.CharSequenceUtil;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.mapper.BookCatalogMapper;
import com.tserp.catalog.service.CopywritingService;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.infra.llm.LlmClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class CopywritingServiceImpl implements CopywritingService {

    private static final String SYSTEM_PROMPT =
            "你是二手图书电商的资深文案编辑，输出简体中文，不编造事实，不夸大宣传，符合广告法。";

    private final BookCatalogMapper catalogMapper;
    private final LlmClient llmClient;

    @Override
    public String summaryDraft(Long catalogId) {
        BookCatalog catalog = requireCatalog(catalogId);
        String user = """
                依据以下书目信息生成一段80-150字的图书简介（用于二手书商品详情页）：
                书名: %s
                作者: %s
                出版社: %s
                出版年: %s
                """.formatted(
                nullSafe(catalog.getTitle()), nullSafe(catalog.getAuthor()),
                nullSafe(catalog.getPublisher()),
                catalog.getPubYear() == null ? "" : catalog.getPubYear());
        return llmClient.chat(SYSTEM_PROMPT, user);
    }

    @Override
    public String channelTitleDraft(Long catalogId, String channel) {
        BookCatalog catalog = requireCatalog(catalogId);
        String emphasis = switch (channel == null ? "" : channel) {
            case "KONGFZ" -> "突出版次、出版年与品相可信度（孔网买家重版本）";
            case "PDD", "DOUYIN" -> "突出正版低价卖点与包邮，口语化（大众平台重性价比）";
            default -> "平实准确";
        };
        String user = """
                生成商品标题（30字内），风格要求：%s
                书名: %s
                作者: %s
                出版社: %s
                """.formatted(emphasis,
                nullSafe(catalog.getTitle()), nullSafe(catalog.getAuthor()),
                nullSafe(catalog.getPublisher()));
        return llmClient.chat(SYSTEM_PROMPT, user);
    }

    private BookCatalog requireCatalog(Long catalogId) {
        BookCatalog catalog = catalogMapper.selectById(catalogId);
        if (catalog == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "书目不存在");
        }
        return catalog;
    }

    private String nullSafe(String value) {
        return CharSequenceUtil.isBlank(value) ? "" : value;
    }
}
