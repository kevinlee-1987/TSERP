package com.tserp.catalog.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.text.CharSequenceUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.catalog.CatalogSaveRequest;
import com.tserp.api.dto.scan.CatalogVO;
import com.tserp.api.enums.CatalogSource;
import com.tserp.api.enums.CatalogStatus;
import com.tserp.catalog.dto.IsbnImportReq;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.vo.ImportResultVO;
import com.tserp.catalog.external.JuheBook;
import com.tserp.catalog.external.JuheClient;
import com.tserp.catalog.mapper.BookCatalogMapper;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.util.IsbnUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookCatalogServiceImpl implements BookCatalogService {

    private final BookCatalogMapper catalogMapper;
    private final JuheClient juheClient;

    @Override
    public Optional<BookCatalog> matchByIsbn(String isbn13) {
        // L1 本地书目库
        BookCatalog local = catalogMapper.selectOne(
                Wrappers.<BookCatalog>lambdaQuery().eq(BookCatalog::getIsbn13, isbn13));
        if (local != null && !CatalogStatus.PENDING.getCode().equals(local.getStatus())) {
            return Optional.of(local);
        }

        // L2 第三方 ISBN API 补全建档（调用异常按未命中降级，不阻塞扫码）
        Optional<JuheBook> remote;
        try {
            remote = juheClient.fetchByIsbn(isbn13);
        } catch (Exception e) {
            log.warn("JuheClient 调用失败, isbn={}, 降级为未命中: {}", isbn13, e.getMessage());
            remote = Optional.empty();
        }
        if (remote.isPresent()) {
            BookCatalog fetched = BeanUtil.copyProperties(remote.get(), BookCatalog.class);
            fetched.setSource(CatalogSource.JUHE.getCode());
            fetched.setStatus(CatalogStatus.NORMAL.getCode());
            if (local != null) {
                // 曾入待建档队列，回填转正
                fetched.setId(local.getId());
                catalogMapper.updateById(fetched);
            } else {
                catalogMapper.insert(fetched);
            }
            return Optional.of(fetched);
        }

        // L3 全未命中 → 待建档队列（幂等：已有 pending 记录不重复插）
        if (local == null) {
            BookCatalog pending = new BookCatalog();
            pending.setIsbn13(isbn13);
            pending.setTitle("(待建档)");
            pending.setSource(CatalogSource.MANUAL.getCode());
            pending.setStatus(CatalogStatus.PENDING.getCode());
            catalogMapper.insert(pending);
            log.info("ISBN {} 全渠道未命中, 已入待建档队列", isbn13);
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> matchTitleOnly(String isbn13) {
        return Optional.ofNullable(catalogMapper.selectOne(
                        Wrappers.<BookCatalog>lambdaQuery()
                                .select(BookCatalog::getTitle)
                                .eq(BookCatalog::getIsbn13, isbn13)))
                .map(BookCatalog::getTitle);
    }

    @Override
    public List<String> listAllIsbn() {
        return catalogMapper.selectList(Wrappers.<BookCatalog>lambdaQuery()
                        .select(BookCatalog::getIsbn13)
                        .ne(BookCatalog::getStatus, CatalogStatus.BLACKLIST.getCode()))
                .stream().map(BookCatalog::getIsbn13).toList();
    }

    @Override
    @Transactional
    public ImportResultVO importIsbns(List<IsbnImportReq.Item> items) {
        if (items == null || items.isEmpty()) {
            return new ImportResultVO(0, 0, 0);
        }
        int invalid = 0;
        int dupInBatch = 0;
        // 归一化 + 校验 + 批内去重（保序）
        Map<String, IsbnImportReq.Item> valid = new LinkedHashMap<>();
        for (IsbnImportReq.Item item : items) {
            String isbn;
            try {
                isbn = IsbnUtil.normalize(item.getIsbn13());
            } catch (Exception e) {
                invalid++;
                continue;
            }
            if (valid.putIfAbsent(isbn, item) != null) {
                dupInBatch++;
            }
        }
        if (valid.isEmpty()) {
            return new ImportResultVO(0, dupInBatch, invalid);
        }
        // 一次查出库中已存在的，避免逐条 selectCount
        Set<String> existing = catalogMapper.selectList(Wrappers.<BookCatalog>lambdaQuery()
                        .in(BookCatalog::getIsbn13, valid.keySet()))
                .stream().map(BookCatalog::getIsbn13).collect(Collectors.toSet());
        int created = 0;
        for (Map.Entry<String, IsbnImportReq.Item> e : valid.entrySet()) {
            if (existing.contains(e.getKey())) {
                continue;
            }
            IsbnImportReq.Item item = e.getValue();
            BookCatalog c = new BookCatalog();
            c.setIsbn13(e.getKey());
            c.setTitle(CharSequenceUtil.isNotBlank(item.getTitle()) ? item.getTitle() : "待补全");
            c.setAuthor(item.getAuthor());
            c.setPublisher(item.getPublisher());
            c.setPubYear(item.getPubYear());
            c.setSource(CatalogSource.IMPORT.getCode());
            c.setStatus(CatalogStatus.NORMAL.getCode());
            catalogMapper.insert(c);
            created++;
        }
        int duplicated = (valid.size() - created) + dupInBatch;
        log.info("ISBN 批量导入: 提交 {}, 新建 {}, 重复 {}, 非法 {}", items.size(), created, duplicated, invalid);
        return new ImportResultVO(created, duplicated, invalid);
    }

    /** 978/979 后 10 位(允许连字符/空格) */
    private static final Pattern ISBN_CANDIDATE = Pattern.compile("97[89][\\d\\- ]{10,16}");
    private static final int IMPORT_BATCH = 1000;

    @Override
    public ImportResultVO importIsbnStream(InputStream in) {
        int created = 0;
        int duplicated = 0;
        int invalid = 0;
        List<BookCatalog> buffer = new ArrayList<>(IMPORT_BATCH);
        Set<String> bufSet = new HashSet<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                Matcher m = ISBN_CANDIDATE.matcher(line);
                while (m.find()) {
                    String digits = m.group().replaceAll("\\D", "");
                    if (digits.length() < 13) {
                        continue;
                    }
                    String isbn = digits.substring(0, 13);
                    if (!IsbnUtil.isValidIsbn13(isbn)) {
                        invalid++;
                        continue;
                    }
                    if (!bufSet.add(isbn)) {
                        duplicated++;   // 同批内重复
                        continue;
                    }
                    buffer.add(placeholderCatalog(isbn));
                    if (buffer.size() >= IMPORT_BATCH) {
                        int[] r = flushImportBatch(buffer, bufSet);
                        created += r[0];
                        duplicated += r[1];
                        buffer.clear();
                        bufSet.clear();
                    }
                }
            }
            if (!buffer.isEmpty()) {
                int[] r = flushImportBatch(buffer, bufSet);
                created += r[0];
                duplicated += r[1];
            }
        } catch (IOException e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "读取导入文件失败: " + e.getMessage());
        }
        log.info("ISBN 大文件导入: 新建 {}, 重复 {}, 非法 {}", created, duplicated, invalid);
        return new ImportResultVO(created, duplicated, invalid);
    }

    /** 批量落库：查已存在→只插新的。返回 [created, duplicatedInDb] */
    private int[] flushImportBatch(List<BookCatalog> buffer, Set<String> bufSet) {
        Set<String> existing = catalogMapper.selectList(Wrappers.<BookCatalog>lambdaQuery()
                        .in(BookCatalog::getIsbn13, bufSet))
                .stream().map(BookCatalog::getIsbn13).collect(Collectors.toSet());
        List<BookCatalog> toInsert = existing.isEmpty() ? buffer
                : buffer.stream().filter(c -> !existing.contains(c.getIsbn13())).toList();
        if (!toInsert.isEmpty()) {
            catalogMapper.insertBatch(toInsert);
        }
        return new int[]{toInsert.size(), buffer.size() - toInsert.size()};
    }

    private BookCatalog placeholderCatalog(String isbn13) {
        BookCatalog c = new BookCatalog();
        c.setIsbn13(isbn13);
        c.setTitle("待补全");
        c.setSource(CatalogSource.IMPORT.getCode());
        c.setStatus(CatalogStatus.NORMAL.getCode());
        return c;
    }

    @Override
    public PageVO<CatalogVO> page(long current, long size, String keyword, String status) {
        LambdaQueryWrapper<BookCatalog> wrapper = Wrappers.<BookCatalog>lambdaQuery()
                .eq(CharSequenceUtil.isNotBlank(status), BookCatalog::getStatus, status)
                .and(CharSequenceUtil.isNotBlank(keyword), w -> w
                        .eq(BookCatalog::getIsbn13, keyword)
                        .or().like(BookCatalog::getTitle, keyword)
                        .or().like(BookCatalog::getAuthor, keyword))
                .orderByDesc(BookCatalog::getId);
        Page<BookCatalog> page = catalogMapper.selectPage(new Page<>(current, size), wrapper);
        return toPageVO(page);
    }

    @Override
    public Long save(CatalogSaveRequest req) {
        String isbn13 = IsbnUtil.normalize(req.getIsbn13());
        BookCatalog entity = BeanUtil.copyProperties(req, BookCatalog.class);
        entity.setIsbn13(isbn13);

        // AI 简介草稿经人工确认采用 → source=ai（AC: 标 source=ai）
        boolean aiSummary = Boolean.TRUE.equals(req.getSummaryFromAi())
                && entity.getSummary() != null && !entity.getSummary().isBlank();

        if (req.getId() == null) {
            BookCatalog exist = catalogMapper.selectOne(
                    Wrappers.<BookCatalog>lambdaQuery().eq(BookCatalog::getIsbn13, isbn13));
            if (exist != null) {
                throw new BizException(ErrorCode.PARAM_ERROR, "ISBN 已存在: " + isbn13);
            }
            entity.setSource((aiSummary ? CatalogSource.AI : CatalogSource.MANUAL).getCode());
            entity.setStatus(CatalogStatus.NORMAL.getCode());
            catalogMapper.insert(entity);
        } else {
            BookCatalog exist = catalogMapper.selectById(req.getId());
            if (exist == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "书目不存在");
            }
            // 人工补全待建档记录 → 转正常
            if (CatalogStatus.PENDING.getCode().equals(exist.getStatus())) {
                entity.setStatus(CatalogStatus.NORMAL.getCode());
                entity.setSource(CatalogSource.MANUAL.getCode());
            }
            if (aiSummary) {
                entity.setSource(CatalogSource.AI.getCode());
            }
            catalogMapper.updateById(entity);
        }
        return entity.getId();
    }

    @Override
    public void blacklist(Long id, boolean black) {
        BookCatalog exist = catalogMapper.selectById(id);
        if (exist == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "书目不存在");
        }
        exist.setStatus((black ? CatalogStatus.BLACKLIST : CatalogStatus.NORMAL).getCode());
        catalogMapper.updateById(exist);
    }

    @Override
    public PageVO<CatalogVO> pendingPage(long current, long size) {
        return page(current, size, null, CatalogStatus.PENDING.getCode());
    }

    private PageVO<CatalogVO> toPageVO(Page<BookCatalog> page) {
        return new PageVO<>(
                page.getRecords().stream().map(this::toVO).toList(),
                page.getTotal(), page.getCurrent(), page.getSize());
    }

    private CatalogVO toVO(BookCatalog c) {
        return CatalogVO.builder()
                .id(c.getId()).isbn13(c.getIsbn13()).title(c.getTitle()).subtitle(c.getSubtitle())
                .author(c.getAuthor()).translator(c.getTranslator()).publisher(c.getPublisher())
                .edition(c.getEdition()).impression(c.getImpression()).pubYear(c.getPubYear())
                .format(c.getFormat()).binding(c.getBinding()).pages(c.getPages())
                .origPrice(c.getOrigPrice()).coverUrl(c.getCoverUrl()).summary(c.getSummary())
                .source(c.getSource()).status(c.getStatus())
                .build();
    }
}
