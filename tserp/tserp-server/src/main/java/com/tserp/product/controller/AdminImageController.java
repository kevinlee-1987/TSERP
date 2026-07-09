package com.tserp.product.controller;

import com.tserp.common.result.Result;
import com.tserp.product.image.ImageTaskService;
import com.tserp.wms.entity.BookItemImage;
import com.tserp.wms.service.BookItemImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 图片流水线（03 文档 5.2 / 6.6）
 *
 * @author tserp
 */
@Tag(name = "Admin-图片处理")
@RestController
@RequestMapping("/api/admin/image")
@RequiredArgsConstructor
public class AdminImageController {

    private final ImageTaskService imageTaskService;
    private final BookItemImageService bookItemImageService;

    @Operation(summary = "上传原图", description = "multipart，1-9张，绑定到 listing")
    @PostMapping("/upload")
    public Result<List<Map<String, String>>> upload(
            @RequestParam Long listingId,
            @RequestParam("files") List<MultipartFile> files) {
        return Result.ok(imageTaskService.upload(listingId, files));
    }

    @Operation(summary = "提交处理任务", description = "MQ 异步；完成后 listing.images 回写渠道规格图")
    @PostMapping("/process")
    public Result<String> process(@RequestBody Map<String, Object> body) {
        Long listingId = Long.valueOf(String.valueOf(body.get("listingId")));
        @SuppressWarnings("unchecked")
        List<String> keys = (List<String>) body.get("imageKeys");
        return Result.ok(imageTaskService.submitProcess(listingId, keys));
    }

    @Operation(summary = "上传实拍原图", description = "multipart，1-9张，绑定到 book_item（一书一拍）")
    @PostMapping("/item/upload")
    public Result<List<Map<String, String>>> uploadItem(
            @RequestParam Long itemId,
            @RequestParam("files") List<MultipartFile> files) {
        return Result.ok(imageTaskService.uploadForItem(itemId, files));
    }

    @Operation(summary = "提交实拍图处理", description = "MQ 异步；完成后回写 book_item_image（首图为主图）")
    @PostMapping("/item/process")
    public Result<String> processItem(@RequestBody Map<String, Object> body) {
        Long itemId = Long.valueOf(String.valueOf(body.get("itemId")));
        @SuppressWarnings("unchecked")
        List<String> keys = (List<String>) body.get("imageKeys");
        return Result.ok(imageTaskService.submitProcessForItem(itemId, keys));
    }

    @Operation(summary = "查册的实拍图", description = "主图优先 + sort")
    @GetMapping("/item/{itemId}")
    public Result<List<BookItemImage>> itemImages(@PathVariable Long itemId) {
        return Result.ok(bookItemImageService.list(itemId));
    }

    @Operation(summary = "任务状态查询", description = "前端轮询：PROCESSING/DONE/FAILED")
    @GetMapping("/task/{taskId}")
    public Result<Map<String, Object>> task(@PathVariable String taskId) {
        return Result.ok(imageTaskService.taskStatus(taskId));
    }
}
