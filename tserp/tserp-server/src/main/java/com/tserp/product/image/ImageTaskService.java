package com.tserp.product.image;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 图片流水线（03 文档 6.6）：上传原图 → MQ 异步处理 → 回写目标。
 * 两类目标：
 * <ul>
 *   <li>LISTING：回写 listing.images（渠道规格图，AGGR 代表图等）。</li>
 *   <li>ITEM：回写 book_item_image（实拍图，一书一拍；SINGLE 上架主图取此）。</li>
 * </ul>
 *
 * @author tserp
 */
public interface ImageTaskService {

    /** 上传原图到 listing，返回 [{key, url}] */
    List<Map<String, String>> upload(Long listingId, List<MultipartFile> files);

    /** 上传实拍原图到 book_item（一书一拍），返回 [{key, url}] */
    List<Map<String, String>> uploadForItem(Long itemId, List<MultipartFile> files);

    /** 提交 listing 图片处理任务，完成后回写 listing.images。返回 taskId */
    String submitProcess(Long listingId, List<String> imageKeys);

    /** 提交 book_item 实拍图处理任务，完成后回写 book_item_image。返回 taskId */
    String submitProcessForItem(Long itemId, List<String> imageKeys);

    /** 任务状态：{status: PROCESSING/DONE/FAILED, processedUrls: [...], error} */
    Map<String, Object> taskStatus(String taskId);

    /** Stream 消费端实际处理逻辑（消费者调用）。targetType=LISTING/ITEM */
    void handleTask(String taskId, String targetType, Long targetId, List<String> imageKeys);
}
