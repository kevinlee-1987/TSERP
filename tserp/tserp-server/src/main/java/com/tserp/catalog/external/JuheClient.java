package com.tserp.catalog.external;

import java.util.Optional;

/**
 * ISBN 书目补全客户端（聚合数据等第三方按次计费 API）。
 * T1.1 先接口+Mock；真实 key 由用户提供后实现 HttpJuheClient 并按
 * tserp.juhe.mock=false 切换（05 文档执行提示 3）。
 *
 * @author tserp
 */
public interface JuheClient {

    /**
     * 按 ISBN-13 查询书目字段
     *
     * @return 未命中返回 empty；调用失败（超额/网络）抛异常由调用方降级
     */
    Optional<JuheBook> fetchByIsbn(String isbn13);
}
