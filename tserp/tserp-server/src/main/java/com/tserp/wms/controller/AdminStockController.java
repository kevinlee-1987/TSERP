package com.tserp.wms.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.wms.ItemDetailVO;
import com.tserp.api.dto.wms.LocationDTO;
import com.tserp.api.dto.wms.StockAggVO;
import com.tserp.api.dto.wms.StorageAreaDTO;
import com.tserp.common.result.Result;
import com.tserp.wms.service.LocationService;
import com.tserp.wms.service.StockViewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 库区库位管理（03 文档 5.2 库存）
 *
 * @author tserp
 */
@Tag(name = "Admin-库区库位")
@RestController
@RequestMapping("/api/admin/stock")
@RequiredArgsConstructor
public class AdminStockController {

    private final LocationService locationService;
    private final StockViewService stockViewService;

    @Operation(summary = "库存聚合视图", description = "ISBN+品相 维度：在库/锁定数+库位分布（04 文档 A3）")
    @GetMapping("/page")
    public Result<PageVO<StockAggVO>> stockPage(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword) {
        return Result.ok(stockViewService.aggregatePage(current, size, keyword));
    }

    @Operation(summary = "聚合行展开单册列表")
    @GetMapping("/items")
    public Result<List<ItemDetailVO>> items(@RequestParam String isbn13, @RequestParam String grade) {
        return Result.ok(stockViewService.listItems(isbn13, grade));
    }

    @Operation(summary = "单册详情含流水时间线")
    @GetMapping("/item/{itemCode}")
    public Result<ItemDetailVO> itemDetail(@PathVariable String itemCode) {
        return Result.ok(stockViewService.itemDetail(itemCode));
    }

    @Operation(summary = "库区列表")
    @GetMapping("/area/list")
    public Result<List<StorageAreaDTO>> areaList() {
        return Result.ok(locationService.areaList());
    }

    @Operation(summary = "保存库区")
    @PostMapping("/area/save")
    public Result<Long> areaSave(@Valid @RequestBody StorageAreaDTO dto) {
        return Result.ok(locationService.areaSave(dto));
    }

    @Operation(summary = "删除库区（下无库位才可删）")
    @DeleteMapping("/area/{id}")
    public Result<Void> areaDelete(@PathVariable Long id) {
        locationService.areaDelete(id);
        return Result.ok();
    }

    @Operation(summary = "库位分页（含在位册数）")
    @GetMapping("/location/page")
    public Result<PageVO<LocationDTO>> locationPage(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "50") long size,
            @RequestParam(required = false) Long areaId,
            @RequestParam(required = false) String keyword) {
        return Result.ok(locationService.locationPage(current, size, areaId, keyword));
    }

    @Operation(summary = "保存库位")
    @PostMapping("/location/save")
    public Result<Long> locationSave(@Valid @RequestBody LocationDTO dto) {
        return Result.ok(locationService.locationSave(dto));
    }

    @Operation(summary = "删除库位（位上无书才可删）")
    @DeleteMapping("/location/{id}")
    public Result<Void> locationDelete(@PathVariable Long id) {
        locationService.locationDelete(id);
        return Result.ok();
    }
}
