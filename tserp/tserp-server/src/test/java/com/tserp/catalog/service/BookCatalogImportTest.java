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

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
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

    @Mock
    private com.tserp.infra.storage.FileStorage fileStorage;

    @Mock
    private org.apache.ibatis.session.SqlSessionFactory sqlSessionFactory;

    @Mock
    private com.tserp.pricing.mapper.PriceSnapshotMapper priceSnapshotMapper;

    private BookCatalogServiceImpl service() {
        return new BookCatalogServiceImpl(catalogMapper, juheClient, fileStorage, sqlSessionFactory, priceSnapshotMapper);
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

    @Test
    @DisplayName("大文件流式导入: 正则抽取(含连字符)/校验位过滤/库中+批内去重/批量插入")
    void importStreamExtractsAndBatchInserts() {
        // 库中已有红楼梦
        when(catalogMapper.selectList(any())).thenReturn(List.of(existing("9787020002207")));

        String content = String.join("\n",
                "红楼梦 9787020002207 平装",          // 库中重复
                "978-7-5366-9293-0 三体",             // 连字符 → 9787536692930 新建
                "ISBN: 9787506365437 活着",           // 新建
                "坏校验位 9787020002208",             // 978 开头但校验位错 → 非法
                "重复 9787506365437",                 // 批内重复
                "纯乱码 12345 abc");                  // 非 ISBN → 忽略(不计非法)
        ByteArrayInputStream in = new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));

        ImportResultVO r = service().importIsbnStream(in);

        assertEquals(2, r.getCreated());      // 三体 + 活着
        assertEquals(2, r.getDuplicated());   // 红楼梦(库中) + 活着(批内)
        assertEquals(1, r.getInvalid());      // 9787020002208 校验位错

        ArgumentCaptor<List<BookCatalog>> captor = ArgumentCaptor.forClass(List.class);
        verify(catalogMapper).insertBatch(captor.capture());
        List<BookCatalog> inserted = captor.getValue();
        assertEquals(2, inserted.size());
        assertEquals(CatalogSource.IMPORT.getCode(), inserted.get(0).getSource());
        assertEquals("待补全", inserted.get(0).getTitle());
    }
}
