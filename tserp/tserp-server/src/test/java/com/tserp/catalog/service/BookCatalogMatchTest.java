package com.tserp.catalog.service;

import com.tserp.api.enums.CatalogSource;
import com.tserp.api.enums.CatalogStatus;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.external.JuheBook;
import com.tserp.catalog.external.JuheClient;
import com.tserp.catalog.mapper.BookCatalogMapper;
import com.tserp.catalog.service.impl.BookCatalogServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T1.1 AC：scan 书目三级匹配 命中本地 / 聚合Mock / 全miss 三条路径
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
class BookCatalogMatchTest {

    private static final String ISBN = "9787020002207";

    @Mock
    private BookCatalogMapper catalogMapper;

    @Mock
    private JuheClient juheClient;

    @InjectMocks
    private BookCatalogServiceImpl catalogService;

    @Test
    @DisplayName("路径1: 本地书目库命中, 不调第三方")
    void localHit() {
        BookCatalog local = new BookCatalog();
        local.setId(1L);
        local.setIsbn13(ISBN);
        local.setTitle("红楼梦");
        local.setStatus(CatalogStatus.NORMAL.getCode());
        when(catalogMapper.selectOne(any())).thenReturn(local);

        Optional<BookCatalog> result = catalogService.matchByIsbn(ISBN);

        assertTrue(result.isPresent());
        assertEquals("红楼梦", result.get().getTitle());
        verify(juheClient, never()).fetchByIsbn(any());
        verify(catalogMapper, never()).insert(any(BookCatalog.class));
    }

    @Test
    @DisplayName("路径2: 本地未命中, 聚合API命中 → 自动建档 source=juhe")
    void juheHit() {
        when(catalogMapper.selectOne(any())).thenReturn(null);
        when(juheClient.fetchByIsbn(ISBN)).thenReturn(Optional.of(
                JuheBook.builder().isbn13(ISBN).title("红楼梦").publisher("人民文学出版社").build()));

        Optional<BookCatalog> result = catalogService.matchByIsbn(ISBN);

        assertTrue(result.isPresent());
        ArgumentCaptor<BookCatalog> captor = ArgumentCaptor.forClass(BookCatalog.class);
        verify(catalogMapper).insert(captor.capture());
        assertEquals(CatalogSource.JUHE.getCode(), captor.getValue().getSource());
        assertEquals(CatalogStatus.NORMAL.getCode(), captor.getValue().getStatus());
        assertEquals("红楼梦", captor.getValue().getTitle());
    }

    @Test
    @DisplayName("路径3: 全渠道未命中 → 写入待建档队列, 返回 empty")
    void allMiss() {
        when(catalogMapper.selectOne(any())).thenReturn(null);
        when(juheClient.fetchByIsbn(ISBN)).thenReturn(Optional.empty());

        Optional<BookCatalog> result = catalogService.matchByIsbn(ISBN);

        assertTrue(result.isEmpty());
        ArgumentCaptor<BookCatalog> captor = ArgumentCaptor.forClass(BookCatalog.class);
        verify(catalogMapper).insert(captor.capture());
        assertEquals(CatalogStatus.PENDING.getCode(), captor.getValue().getStatus());
        assertEquals(ISBN, captor.getValue().getIsbn13());
    }

    @Test
    @DisplayName("路径3补充: 已在待建档队列的 ISBN 再扫不重复入队")
    void missIdempotent() {
        BookCatalog pending = new BookCatalog();
        pending.setId(9L);
        pending.setIsbn13(ISBN);
        pending.setStatus(CatalogStatus.PENDING.getCode());
        when(catalogMapper.selectOne(any())).thenReturn(pending);
        when(juheClient.fetchByIsbn(ISBN)).thenReturn(Optional.empty());

        Optional<BookCatalog> result = catalogService.matchByIsbn(ISBN);

        assertTrue(result.isEmpty());
        verify(catalogMapper, never()).insert(any(BookCatalog.class));
    }

    @Test
    @DisplayName("第三方异常降级: Juhe抛错按未命中处理, 不阻塞扫码")
    void juheFailureDegradesToMiss() {
        when(catalogMapper.selectOne(any())).thenReturn(null);
        when(juheClient.fetchByIsbn(ISBN)).thenThrow(new RuntimeException("quota exceeded"));

        Optional<BookCatalog> result = catalogService.matchByIsbn(ISBN);

        assertTrue(result.isEmpty());
        ArgumentCaptor<BookCatalog> captor = ArgumentCaptor.forClass(BookCatalog.class);
        verify(catalogMapper).insert(captor.capture());
        assertEquals(CatalogStatus.PENDING.getCode(), captor.getValue().getStatus());
    }
}
