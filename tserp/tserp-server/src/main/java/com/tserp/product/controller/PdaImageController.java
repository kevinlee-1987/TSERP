package com.tserp.product.controller;

import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.result.Result;
import com.tserp.infra.idempotent.IdempotentHelper;
import com.tserp.product.image.ImageTaskService;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.BookItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * PDA 实拍图上传（一书一码 ↔ 一书一拍）。扫图书码 + 多张实拍 → 异步优化回写 book_item_image。
 *
 * @author tserp
 */
@Tag(name = "PDA-实拍图")
@RestController
@RequestMapping("/api/pda")
@RequiredArgsConstructor
public class PdaImageController {

    private final ImageTaskService imageTaskService;
    private final BookItemService bookItemService;
    private final IdempotentHelper idempotentHelper;

    @Operation(summary = "上传实拍图", description = "一书一拍；幂等(requestId)；扫图书码+多张实拍，首图为主图，异步优化回写")
    @PostMapping("/item/photos")
    public Result<Map<String, Object>> uploadPhotos(
            @RequestParam String itemCode,
            @RequestParam String requestId,
            @RequestParam("files") List<MultipartFile> files) {
        Long itemId = bookItemService.findByCode(itemCode)
                .map(BookItem::getId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "图书实例不存在: " + itemCode));
        String taskId = idempotentHelper.execute(requestId, String.class, () -> {
            List<Map<String, String>> uploaded = imageTaskService.uploadForItem(itemId, files);
            List<String> keys = uploaded.stream().map(m -> m.get("key")).toList();
            return imageTaskService.submitProcessForItem(itemId, keys);
        });
        return Result.ok(Map.of("taskId", taskId));
    }
}
