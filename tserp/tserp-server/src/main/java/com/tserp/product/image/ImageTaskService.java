package com.tserp.product.image;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 图片流水线（03 文档 6.6）：上传原图 → MQ 异步处理 → 回写 listing.images
 *
 * @author tserp
 */
public interface ImageTaskService {

    /** 上传原图，返回 [{key, url}] */
    List<Map<String, String>> upload(Long listingId, List<MultipartFile> files);

    /**
     * 提交异步处理任务（Redis Stream），完成后 listing.images 回写渠道规格图 URL
     *
     * @return taskId
     */
    String submitProcess(Long listingId, List<String> imageKeys);

    /** 任务状态：{status: PROCESSING/DONE/FAILED, processedUrls: [...], error} */
    Map<String, Object> taskStatus(String taskId);

    /** Stream 消费端实际处理逻辑（消费者调用） */
    void handleTask(String taskId, Long listingId, List<String> imageKeys);
}
