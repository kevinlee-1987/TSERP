package com.tserp.catalog.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.catalog.CatalogSaveRequest;
import com.tserp.api.dto.scan.CatalogVO;
import com.tserp.catalog.dto.IsbnImportReq;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.vo.ImportResultVO;

import java.util.List;
import java.util.Optional;

/**
 * 书目中心服务
 *
 * @author tserp
 */
public interface BookCatalogService {

    /**
     * 三级匹配（03 文档 5.1）：本地库 → JuheClient 补全建档(source=juhe) → 未命中写待建档队列。
     *
     * @return 命中的正常/黑名单书目；全未命中返回 empty（已入待建档队列）
     */
    Optional<BookCatalog> matchByIsbn(String isbn13);

    /** 只查本地书名（库存视图等展示用），不触发第三方补全与待建档 */
    Optional<String> matchTitleOnly(String isbn13);

    /** 分页查询（可按 ISBN/书名模糊、状态过滤） */
    PageVO<CatalogVO> page(long current, long size, String keyword, String status);

    /** 新增/编辑；待建档记录人工补全后自动转 normal */
    Long save(CatalogSaveRequest req);

    /** 拉黑/取消拉黑 */
    void blacklist(Long id, boolean black);

    /** 待建档队列 */
    PageVO<CatalogVO> pendingPage(long current, long size);

    /** 全部已建档 ISBN（排除黑名单）——供每日价格预抓覆盖全书目 */
    List<String> listAllIsbn();

    /**
     * ISBN 批量导入建档（灌书目主表供每日爬价）：归一化+校验，库中/批内已存在跳过，
     * 缺书名占位「待补全」，source=import；元数据后续经 Juhe/AI/扫码补全。
     */
    ImportResultVO importIsbns(List<IsbnImportReq.Item> items);

    /**
     * 服务端大文件流式导入：逐行正则抽 ISBN-13(校验位)，分批去重批量插入，不撑内存。
     * 适配几百万级清单/原始 dump。占位「待补全」，source=import。
     */
    ImportResultVO importIsbnStream(java.io.InputStream in);
}
