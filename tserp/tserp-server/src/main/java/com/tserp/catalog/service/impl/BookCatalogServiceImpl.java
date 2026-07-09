package com.tserp.catalog.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.http.HttpUtil;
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
    private final com.tserp.infra.storage.FileStorage fileStorage;
    private final org.apache.ibatis.session.SqlSessionFactory sqlSessionFactory;
    private final com.tserp.pricing.mapper.PriceSnapshotMapper priceSnapshotMapper;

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
    @Transactional(rollbackFor = Exception.class)
    public void enrichFromKongfz(String isbn13, com.tserp.catalog.dto.KongfzMeta meta) {
        if (meta == null) {
            return;
        }
        boolean hasAny = CharSequenceUtil.isNotBlank(meta.title())
                || CharSequenceUtil.isNotBlank(meta.author())
                || CharSequenceUtil.isNotBlank(meta.publisher())
                || CharSequenceUtil.isNotBlank(meta.coverUrl());
        if (!hasAny) {
            return;
        }

        BookCatalog local = catalogMapper.selectOne(
                Wrappers.<BookCatalog>lambdaQuery().eq(BookCatalog::getIsbn13, isbn13));
        boolean isNew = local == null;
        BookCatalog c = isNew ? new BookCatalog() : local;
        if (isNew) {
            c.setIsbn13(isbn13);
        }

        // 书名占位符（(待建档)/待补全/全问号???/空）可被孔网真实书名覆盖；其余字段 fill-if-blank，尊重 Juhe/人工已有值
        // 防护：孔网搜索页 DOM 抓取易误抓 UI 标签（分类筛选/搜索结果…），命中黑名单的标题一律不写
        boolean titlePlaceholder = isPlaceholderTitle(c.getTitle());
        if (titlePlaceholder && CharSequenceUtil.isNotBlank(meta.title()) && !isJunkTitle(meta.title())) {
            c.setTitle(meta.title());
        }
        if (CharSequenceUtil.isBlank(c.getAuthor()) && CharSequenceUtil.isNotBlank(meta.author())) {
            c.setAuthor(meta.author());
        }
        if (CharSequenceUtil.isBlank(c.getPublisher()) && CharSequenceUtil.isNotBlank(meta.publisher())) {
            c.setPublisher(meta.publisher());
        }
        if (CharSequenceUtil.isBlank(c.getBinding()) && CharSequenceUtil.isNotBlank(meta.binding())) {
            c.setBinding(meta.binding());
        }
        if (CharSequenceUtil.isBlank(c.getFormat()) && CharSequenceUtil.isNotBlank(meta.format())) {
            c.setFormat(meta.format());
        }
        if (c.getPubYear() == null && meta.pubYear() != null) {
            c.setPubYear(meta.pubYear());
        }
        if (c.getPages() == null && meta.pages() != null) {
            c.setPages(meta.pages());
        }
        if (c.getOrigPrice() == null && meta.origPrice() != null) {
            c.setOrigPrice(meta.origPrice());
        }
        if (CharSequenceUtil.isBlank(c.getCoverUrl()) && CharSequenceUtil.isNotBlank(meta.coverUrl())) {
            c.setCoverUrl(resolveCover(meta.coverUrl(), isbn13));
        }

        boolean hasRealTitle = !isPlaceholderTitle(c.getTitle());
        if (isNew) {
            c.setSource(CatalogSource.KONGFZ.getCode());
            c.setStatus(hasRealTitle ? CatalogStatus.NORMAL.getCode() : CatalogStatus.PENDING.getCode());
            catalogMapper.insert(c);
        } else {
            // 待建档补到真实书名 → 转正，来源标孔网（原为占位/人工时）
            if (CatalogStatus.PENDING.getCode().equals(c.getStatus()) && hasRealTitle) {
                c.setStatus(CatalogStatus.NORMAL.getCode());
                if (CharSequenceUtil.isBlank(c.getSource())
                        || CatalogSource.MANUAL.getCode().equals(c.getSource())
                        || CatalogSource.IMPORT.getCode().equals(c.getSource())) {
                    c.setSource(CatalogSource.KONGFZ.getCode());
                }
            }
            catalogMapper.updateById(c);
        }
        log.info("孔网补全 isbn={} title={} cover={}", isbn13, c.getTitle(), CharSequenceUtil.isNotBlank(c.getCoverUrl()));
    }

    @Override
    public int enrichFromOpenLibrary(InputStream in) {
        int processed = 0;
        try (org.apache.ibatis.session.SqlSession batch =
                     sqlSessionFactory.openSession(org.apache.ibatis.session.ExecutorType.BATCH);
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            BookCatalogMapper mapper = batch.getMapper(BookCatalogMapper.class);
            String line = r.readLine(); // 跳表头
            while ((line = r.readLine()) != null) {
                String[] p = line.split("\t", -1);
                if (p.length < 7 || p[0].length() != 13) {
                    continue;
                }
                // OL 中文书 87% 是拼音罗马化 → 书名/作者/出版社只收含中文(CJK)的，拼音丢弃；封面/年/页数照收
                String title = hasCjk(p[1]) ? p[1] : null;
                String author = hasCjk(p[2]) ? blankToNull(p[2]) : null;
                String publisher = hasCjk(p[3]) ? blankToNull(p[3]) : null;
                Integer year = parseIntOrNull(p[4]);
                Integer pages = parseIntOrNull(p[5]);
                String cover = blankToNull(p[6]);
                if (title == null && cover == null && year == null && pages == null) {
                    continue; // 无可用信息
                }
                mapper.enrichBlankFromOl(new com.tserp.catalog.dto.OlBookRow(
                        p[0], title, author, publisher, year, pages, cover));
                if (++processed % 2000 == 0) {
                    batch.flushStatements();
                }
            }
            batch.flushStatements();
            batch.commit();
        } catch (IOException e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "读取 OL 书目文件失败: " + e.getMessage());
        }
        log.info("OL 书目回填完成: 处理 {} 行", processed);
        return processed;
    }

    private static String blankToNull(String s) {
        return CharSequenceUtil.isBlank(s) ? null : s.trim();
    }

    /** 是否含中文(CJK 统一表意文字)——过滤 OL 的拼音罗马化书名/作者/出版社。 */
    private static boolean hasCjk(String s) {
        if (s == null) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 0x4E00 && s.charAt(i) <= 0x9FFF) {
                return true;
            }
        }
        return false;
    }

    private static Integer parseIntOrNull(String s) {
        if (CharSequenceUtil.isBlank(s)) {
            return null;
        }
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 孔网搜索页 DOM 易误抓的 UI 标签黑名单——命中即视为垃圾标题，不写库。 */
    private static final String[] JUNK_TITLE = {
            "分类筛选", "孔网搜索", "搜索结果", "筛选", "排序", "共找到", "相关商品",
            "全部分类", "价格区间", "综合排序", "孔夫子旧书网"
    };

    private static boolean isJunkTitle(String title) {
        for (String j : JUNK_TITLE) {
            if (title.contains(j)) {
                return true;
            }
        }
        return false;
    }

    /** 书名是否占位符：空 / (待建档) / 待补全 / 全问号(???，流式导入占位)。 */
    private static boolean isPlaceholderTitle(String title) {
        if (CharSequenceUtil.isBlank(title)) {
            return true;
        }
        if (title.contains("待建档") || title.contains("待补全")) {
            return true;
        }
        return title.replace("?", "").replace("？", "").trim().isEmpty();
    }

    /**
     * 封面下载重托管：孔网图有热链保护(Referer 校验)，直接存孔网 URL 后续平台建品取图会失败，
     * 故服务端带 Referer 拉取后转存本地 FileStorage。拉取失败兜底存原 URL（留待优化）。
     */
    private String resolveCover(String url, String isbn13) {
        try {
            byte[] bytes = HttpUtil.createGet(url)
                    .header("Referer", "https://www.kongfz.com")
                    .header("User-Agent", "Mozilla/5.0")
                    .timeout(8000)
                    .execute().bodyBytes();
            if (bytes != null && bytes.length > 100) {
                return fileStorage.store("images/cover/" + isbn13 + ".jpg", bytes, "image/jpeg");
            }
        } catch (Exception e) {
            log.warn("孔网封面下载失败 isbn={} url={}: {}", isbn13, url, e.getMessage());
        }
        return url;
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

    private static final List<String> TITLE_PLACEHOLDERS = List.of("???", "待补全", "(待建档)");

    @Override
    public PageVO<CatalogVO> page(long current, long size, String keyword, String status, Boolean filled) {
        LambdaQueryWrapper<BookCatalog> wrapper = Wrappers.<BookCatalog>lambdaQuery()
                .eq(CharSequenceUtil.isNotBlank(status), BookCatalog::getStatus, status)
                .and(CharSequenceUtil.isNotBlank(keyword), w -> w
                        .eq(BookCatalog::getIsbn13, keyword)
                        .or().like(BookCatalog::getTitle, keyword)
                        .or().like(BookCatalog::getAuthor, keyword));
        // 补全状态：书名是否占位
        if (Boolean.TRUE.equals(filled)) {
            wrapper.isNotNull(BookCatalog::getTitle)
                    .ne(BookCatalog::getTitle, "")
                    .notIn(BookCatalog::getTitle, TITLE_PLACEHOLDERS);
        } else if (Boolean.FALSE.equals(filled)) {
            wrapper.and(w -> w.in(BookCatalog::getTitle, TITLE_PLACEHOLDERS)
                    .or().isNull(BookCatalog::getTitle)
                    .or().eq(BookCatalog::getTitle, ""));
        }
        wrapper.orderByDesc(BookCatalog::getId);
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
        return page(current, size, null, CatalogStatus.PENDING.getCode(), null);
    }

    private PageVO<CatalogVO> toPageVO(Page<BookCatalog> page) {
        List<CatalogVO> vos = page.getRecords().stream().map(this::toVO).toList();
        // 批量补最新孔网价快照
        List<String> isbns = vos.stream().map(CatalogVO::getIsbn13)
                .filter(CharSequenceUtil::isNotBlank).distinct().toList();
        if (!isbns.isEmpty()) {
            Map<String, com.tserp.pricing.entity.PriceSnapshot> priceMap = priceSnapshotMapper.latestByIsbns(isbns)
                    .stream().collect(Collectors.toMap(com.tserp.pricing.entity.PriceSnapshot::getIsbn13,
                            p -> p, (a, b) -> a));
            for (CatalogVO vo : vos) {
                com.tserp.pricing.entity.PriceSnapshot p = priceMap.get(vo.getIsbn13());
                if (p != null) {
                    vo.setPriceMin(p.getMinPrice());
                    vo.setPriceMedian(p.getMedianPrice());
                    vo.setPriceMax(p.getMaxPrice());
                    vo.setOnSaleCount(p.getOnSaleCount());
                    vo.setPricedAt(p.getCapturedAt());
                }
            }
        }
        return new PageVO<>(vos, page.getTotal(), page.getCurrent(), page.getSize());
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
