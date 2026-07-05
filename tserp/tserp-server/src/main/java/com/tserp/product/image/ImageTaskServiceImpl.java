package com.tserp.product.image;

import cn.hutool.core.util.IdUtil;
import cn.hutool.json.JSONUtil;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.infra.storage.FileStorage;
import com.tserp.product.entity.Listing;
import com.tserp.product.mapper.ListingMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageTaskServiceImpl implements ImageTaskService {

    public static final String STREAM_KEY = "tserp:stream:image-task";
    private static final String TASK_KEY_PREFIX = "tserp:image:task:";
    private static final Duration TASK_TTL = Duration.ofHours(24);
    private static final int MAX_FILES = 9;

    private final FileStorage fileStorage;
    private final ImageProcessor imageProcessor;
    private final ListingMapper listingMapper;
    private final StringRedisTemplate redis;

    /** 渠道主图规格边长（03 文档 6.6：800/750，V1 统一 800） */
    @Value("${tserp.image.main-size:800}")
    private int mainSize;

    @Override
    public List<Map<String, String>> upload(Long listingId, List<MultipartFile> files) {
        requireListing(listingId);
        if (files == null || files.isEmpty() || files.size() > MAX_FILES) {
            throw new BizException(ErrorCode.PARAM_ERROR, "请上传 1-" + MAX_FILES + " 张图片");
        }
        List<Map<String, String>> result = new ArrayList<>();
        for (MultipartFile file : files) {
            String key = "images/orig/" + listingId + "/" + IdUtil.fastSimpleUUID() + ".jpg";
            try {
                String url = fileStorage.store(key, file.getBytes(),
                        file.getContentType() == null ? "image/jpeg" : file.getContentType());
                result.add(Map.of("key", key, "url", url));
            } catch (IOException e) {
                throw new BizException(ErrorCode.PARAM_ERROR, "读取上传文件失败: " + file.getOriginalFilename());
            }
        }
        return result;
    }

    @Override
    public String submitProcess(Long listingId, List<String> imageKeys) {
        requireListing(listingId);
        if (imageKeys == null || imageKeys.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "请先上传原图");
        }
        String taskId = IdUtil.fastSimpleUUID();
        redis.opsForValue().set(TASK_KEY_PREFIX + taskId,
                JSONUtil.toJsonStr(Map.of("status", "PROCESSING")), TASK_TTL);

        Map<String, String> fields = new HashMap<>();
        fields.put("taskId", taskId);
        fields.put("listingId", listingId.toString());
        fields.put("keys", String.join(",", imageKeys));
        redis.opsForStream().add(STREAM_KEY, fields);
        log.info("图片任务 {} 已入队: listing={} {}张", taskId, listingId, imageKeys.size());
        return taskId;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> taskStatus(String taskId) {
        String json = redis.opsForValue().get(TASK_KEY_PREFIX + taskId);
        if (json == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "任务不存在或已过期");
        }
        return JSONUtil.toBean(json, Map.class);
    }

    @Override
    public void handleTask(String taskId, Long listingId, List<String> imageKeys) {
        try {
            List<String> processedUrls = new ArrayList<>();
            for (String key : imageKeys) {
                byte[] original = fileStorage.load(key);
                byte[] processed = imageProcessor.process(original, mainSize);
                String processedKey = key.replace("/orig/", "/main/");
                processedUrls.add(fileStorage.store(processedKey, processed, "image/jpeg"));
            }

            // 回写 listing.images（渠道规格图）
            Listing listing = listingMapper.selectById(listingId);
            if (listing != null) {
                listing.setImages(JSONUtil.toJsonStr(processedUrls));
                listingMapper.updateById(listing);
            }
            redis.opsForValue().set(TASK_KEY_PREFIX + taskId, JSONUtil.toJsonStr(Map.of(
                    "status", "DONE",
                    "processedUrls", processedUrls)), TASK_TTL);
            log.info("图片任务 {} 完成: {} 张规格图已回写 listing {}", taskId, processedUrls.size(), listingId);
        } catch (Exception e) {
            log.error("图片任务 {} 失败: {}", taskId, e.getMessage());
            redis.opsForValue().set(TASK_KEY_PREFIX + taskId, JSONUtil.toJsonStr(Map.of(
                    "status", "FAILED",
                    "error", String.valueOf(e.getMessage()))), TASK_TTL);
        }
    }

    private void requireListing(Long listingId) {
        if (listingId == null || listingMapper.selectById(listingId) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "链接不存在");
        }
    }
}
