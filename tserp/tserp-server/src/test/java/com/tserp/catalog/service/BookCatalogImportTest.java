package com.tserp.catalog.service;

import com.tserp.api.enums.CatalogSource;
import com.tserp.api.enums.CatalogStatus;
import com.tserp.catalog.dto.IsbnImportReq;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.external.JuheClient;
import com.tserp.catalog.mapper.BookCatalogMapper;
import com.tserp.catalog.service.impl.BookCatalogServiceImpl;
import com.tserp.catalog.vo.ImportResultVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ISBN 批量导入：归一化/去重(库中+批内)/非法跳过/占位建档
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BookCatalogImportTest {

    @Mock
    private BookCatalogMapper catalogMapper;

    @Mock
    private JuheClient juheClient;

    private BookCatalogServiceImpl service() {
        return new BookCatalogServiceImpl(catalogMapper, juheClient);
    }

    private IsbnImportReq.Item item(String isbn, String title) {
        IsbnImportReq.Item i = new IsbnImportReq.Item();
        i.setIsbn13(isbn);
        i.setTitle(title);
        return i;
    }

    private BookCatalog existing(String isbn) {
        BookCatalog c = new BookCatalog();
        c.setIsbn13(isbn);
        return c;
    }

    @Test
    @DisplayName("导入: 新建/库中重复/非法 分别计数; 缺书名占位, source=import status=normal")
    void importCountsAndDefaults() {
        // 库中已有 9787020002207
        when(catalogMapper.selectList(any())).thenReturn(List.of(existing("9787020002207")));

        ImportResultVO r = service().importIsbns(List.of(
                item("9787020002207", "红楼梦"),   // 库中重复
                item("9787536692930", null),       // 新建, 无书名 → 待补全
                item("12345", null)));             // 非法 ISBN

        assertEquals(1, r.getCreated());
        assertEquals(1, r.getDuplicated());
        assertEquals(1, r.getInvalid());

        ArgumentCaptor<BookCatalog> captor = ArgumentCaptor.forClass(BookCatalog.class);
        verify(catalogMapper, times(1)).insert(captor.capture());
        BookCatalog saved = captor.getValue();
        assertEquals("9787536692930", saved.getIsbn13());
        assertEquals("待补全", saved.getTitle());
        assertEquals(CatalogSource.IMPORT.getCode(), saved.getSource());
        assertEquals(CatalogStatus.NORMAL.getCode(), saved.getStatus());
    }

    @Test
    @DisplayName("批内重复: 同 ISBN 两次 → 一次新建一次重复, 只 insert 一次")
    void importDedupWithinBatch() {
        when(catalogMapper.selectList(any())).thenReturn(List.of());

        ImportResultVO r = service().importIsbns(List.of(
                item("9787536692930", "三体"),
                item("978-7-5366-9293-0", "三体重复")));  // 归一化后同一 ISBN

        assertEquals(1, r.getCreated());
        assertEquals(1, r.getDuplicated());
        assertEquals(0, r.getInvalid());
        verify(catalogMapper, times(1)).insert(any(BookCatalog.class));
    }
}
