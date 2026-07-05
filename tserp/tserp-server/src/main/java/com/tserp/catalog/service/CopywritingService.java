package com.tserp.catalog.service;

/**
 * AI 文案（PRD F2.1）：简介补全草稿 + 平台差异化标题。
 * 生成结果为草稿，人工确认后落库（source=ai）。
 *
 * @author tserp
 */
public interface CopywritingService {

    /** 生成简介草稿（不落库） */
    String summaryDraft(Long catalogId);

    /** 生成平台差异化标题草稿：孔网重版本品相、拼多多/抖音重卖点 */
    String channelTitleDraft(Long catalogId, String channel);
}
