package com.tserp.catalog.service;

import com.tserp.api.dto.catalog.CatalogSaveRequest;
import com.tserp.api.enums.CatalogSource;
import com.tserp.api.enums.CatalogStatus;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.external.JuheClient;
import com.tserp.catalog.mapper.BookCatalogMapper;
import com.tserp.catalog.service.impl.BookCatalogServiceImpl;
import com.tserp.catalog.service.impl.CopywritingServiceImpl;
import com.tserp.infra.llm.LlmClient;
import com.tserp.infra.llm.MockLlmClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T3.3 AC：缺简介书目生成草稿；人工确认保存后 source=ai
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CopywritingTest {

    @Mock
    private BookCatalogMapper catalogMapper;

    @Mock
    private LlmClient llmClient;

    @Mock
    private JuheClient juheClient;

    @InjectMocks
    private CopywritingServiceImpl copywritingService;

    @InjectMocks
    private BookCatalogServiceImpl catalogService;

    private BookCatalog catalog() {
        BookCatalog c = new BookCatalog();
        c.setId(1L);
        c.setIsbn13("9787020002207");
        c.setTitle("红楼梦");
        c.setAuthor("曹雪芹");
        c.setPublisher("人民文学出版社");
        c.setStatus(CatalogStatus.NORMAL.getCode());
        return c;
    }

    @Test
    @DisplayName("简介草稿: 提示词携带书目素材, 返回 LLM 生成文本(不落库)")
    void summaryDraftUsesCatalogFields() {
        when(catalogMapper.selectById(1L)).thenReturn(catalog());
        when(llmClient.chat(anyString(), anyString())).thenReturn("AI生成的简介");

        String draft = copywritingService.summaryDraft(1L);

        assertEquals("AI生成的简介", draft);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(llmClient).chat(anyString(), captor.capture());
        assertTrue(captor.getValue().contains("红楼梦"));
        assertTrue(captor.getValue().contains("曹雪芹"));
        verify(catalogMapper, org.mockito.Mockito.never()).updateById(any(BookCatalog.class));
    }

    @Test
    @DisplayName("平台差异化标题: 孔网提示词重版本, PDD 重卖点")
    void channelTitleDiffers() {
        when(catalogMapper.selectById(1L)).thenReturn(catalog());
        when(llmClient.chat(anyString(), anyString())).thenReturn("标题");

        copywritingService.channelTitleDraft(1L, "KONGFZ");
        copywritingService.channelTitleDraft(1L, "PDD");

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(llmClient, org.mockito.Mockito.times(2)).chat(anyString(), captor.capture());
        assertTrue(captor.getAllValues().get(0).contains("版次"));
        assertTrue(captor.getAllValues().get(1).contains("性价比"));
    }

    @Test
    @DisplayName("AC: 人工确认采用 AI 草稿保存 → source=ai")
    void confirmAiSummaryMarksSourceAi() {
        BookCatalog exist = catalog();
        when(catalogMapper.selectById(1L)).thenReturn(exist);

        CatalogSaveRequest req = new CatalogSaveRequest();
        req.setId(1L);
        req.setIsbn13("9787020002207");
        req.setTitle("红楼梦");
        req.setSummary("AI生成并经人工核对的简介");
        req.setSummaryFromAi(true);

        catalogService.save(req);

        ArgumentCaptor<BookCatalog> captor = ArgumentCaptor.forClass(BookCatalog.class);
        verify(catalogMapper).updateById(captor.capture());
        assertEquals(CatalogSource.AI.getCode(), captor.getValue().getSource());
    }

    @Test
    @DisplayName("MockLlmClient: 同输入同输出, 素材出现在文案中")
    void mockLlmDeterministic() {
        MockLlmClient mock = new MockLlmClient();
        String user = "依据以下书目信息生成一段简介：\n书名: 三体\n作者: 刘慈欣\n出版社: 重庆出版社\n";

        String first = mock.chat("sys", user);
        String second = mock.chat("sys", user);

        assertEquals(first, second);
        assertTrue(first.contains("三体"));
        assertTrue(first.contains("刘慈欣"));
    }
}
