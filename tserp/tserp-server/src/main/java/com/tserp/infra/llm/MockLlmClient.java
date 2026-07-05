package com.tserp.infra.llm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Mock LLM：按提示词素材拼接确定性文本（同输入同输出，便于测试）。
 * 真实 provider（Claude/通义）key 提供后实现并切 tserp.llm.provider。
 *
 * @author tserp
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "tserp.llm.provider", havingValue = "mock", matchIfMissing = true)
public class MockLlmClient implements LlmClient {

    @Override
    public String chat(String system, String user) {
        log.info("[MockLLM] system={}字 user={}字", system.length(), user.length());
        // 从 user 提示词中提取素材行（key: value 格式），拼接为模板文案
        String title = extract(user, "书名");
        String author = extract(user, "作者");
        String publisher = extract(user, "出版社");

        if (user.contains("生成商品标题")) {
            return (title + " " + author + " 正版二手书 " + publisher).trim();
        }
        return String.format("《%s》%s创作，%s出版。本书内容完整、印刷清晰，是值得收藏阅读的版本。"
                        + "（AI生成草稿，请人工核对后采用）",
                title.isEmpty() ? "本书" : title,
                author.isEmpty() ? "由知名作者" : "由" + author,
                publisher.isEmpty() ? "正规出版社" : publisher);
    }

    private String extract(String text, String key) {
        for (String line : text.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith(key + ":") || trimmed.startsWith(key + "：")) {
                return trimmed.substring(key.length() + 1).trim();
            }
        }
        return "";
    }
}
