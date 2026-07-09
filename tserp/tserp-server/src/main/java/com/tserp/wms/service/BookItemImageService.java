package com.tserp.wms.service;

import com.tserp.wms.entity.BookItemImage;

import java.util.List;

/**
 * 图书实例实拍图（一书一拍）读写。供图片优化管线回写、上架取图共用。
 *
 * @author tserp
 */
public interface BookItemImageService {

    /** 替换某册的实拍图集（首图为主图）。origKeys 与 urls 一一对应，可传 null。 */
    void replace(Long itemId, List<String> urls, List<String> origKeys);

    /** 该册实拍图 URL（主图优先 + sort 升序），供上架主图取用。 */
    List<String> mainUrls(Long itemId);

    /** 该册实拍图明细。 */
    List<BookItemImage> list(Long itemId);
}
