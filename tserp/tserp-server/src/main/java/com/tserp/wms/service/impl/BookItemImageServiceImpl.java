package com.tserp.wms.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.wms.entity.BookItemImage;
import com.tserp.wms.mapper.BookItemImageMapper;
import com.tserp.wms.service.BookItemImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class BookItemImageServiceImpl implements BookItemImageService {

    private final BookItemImageMapper imageMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void replace(Long itemId, List<String> urls, List<String> origKeys) {
        // 一次上传/处理 = 重设该册实拍图集
        imageMapper.delete(Wrappers.<BookItemImage>lambdaQuery().eq(BookItemImage::getItemId, itemId));
        if (urls == null) {
            return;
        }
        for (int i = 0; i < urls.size(); i++) {
            BookItemImage img = new BookItemImage();
            img.setItemId(itemId);
            img.setUrl(urls.get(i));
            img.setOrigKey(origKeys != null && i < origKeys.size() ? origKeys.get(i) : null);
            img.setSort(i);
            img.setIsMain(i == 0 ? 1 : 0);
            imageMapper.insert(img);
        }
    }

    @Override
    public List<String> mainUrls(Long itemId) {
        return list(itemId).stream().map(BookItemImage::getUrl).toList();
    }

    @Override
    public List<BookItemImage> list(Long itemId) {
        return imageMapper.selectList(Wrappers.<BookItemImage>lambdaQuery()
                .eq(BookItemImage::getItemId, itemId)
                .orderByDesc(BookItemImage::getIsMain)
                .orderByAsc(BookItemImage::getSort));
    }
}
