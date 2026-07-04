package com.tserp.wms.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.text.CharSequenceUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.wms.LocationDTO;
import com.tserp.api.dto.wms.StorageAreaDTO;
import com.tserp.api.enums.BookItemStatus;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.entity.Location;
import com.tserp.wms.entity.StorageArea;
import com.tserp.wms.mapper.BookItemMapper;
import com.tserp.wms.mapper.LocationMapper;
import com.tserp.wms.mapper.StorageAreaMapper;
import com.tserp.wms.service.LocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class LocationServiceImpl implements LocationService {

    private final StorageAreaMapper areaMapper;
    private final LocationMapper locationMapper;
    private final BookItemMapper bookItemMapper;

    @Override
    public List<StorageAreaDTO> areaList() {
        return areaMapper.selectList(Wrappers.<StorageArea>lambdaQuery().orderByAsc(StorageArea::getCode))
                .stream().map(a -> BeanUtil.copyProperties(a, StorageAreaDTO.class)).toList();
    }

    @Override
    public Long areaSave(StorageAreaDTO dto) {
        StorageArea exist = areaMapper.selectOne(
                Wrappers.<StorageArea>lambdaQuery().eq(StorageArea::getCode, dto.getCode()));
        if (exist != null && !exist.getId().equals(dto.getId())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "库区编码已存在: " + dto.getCode());
        }
        StorageArea entity = BeanUtil.copyProperties(dto, StorageArea.class);
        if (dto.getId() == null) {
            areaMapper.insert(entity);
        } else {
            areaMapper.updateById(entity);
        }
        return entity.getId();
    }

    @Override
    public void areaDelete(Long id) {
        Long locations = locationMapper.selectCount(
                Wrappers.<Location>lambdaQuery().eq(Location::getAreaId, id));
        if (locations > 0) {
            throw new BizException(ErrorCode.PARAM_ERROR, "库区下还有 " + locations + " 个库位，不能删除");
        }
        areaMapper.deleteById(id);
    }

    @Override
    public PageVO<LocationDTO> locationPage(long current, long size, Long areaId, String keyword) {
        Page<Location> page = locationMapper.selectPage(new Page<>(current, size),
                Wrappers.<Location>lambdaQuery()
                        .eq(areaId != null, Location::getAreaId, areaId)
                        .like(CharSequenceUtil.isNotBlank(keyword), Location::getCode, keyword)
                        .orderByAsc(Location::getCode));

        // 各库位在位册数（在库+锁定都占位）
        List<Long> ids = page.getRecords().stream().map(Location::getId).toList();
        Map<Long, Long> counts = ids.isEmpty() ? Map.of() : bookItemMapper.selectList(
                        Wrappers.<BookItem>lambdaQuery()
                                .in(BookItem::getLocationId, ids)
                                .in(BookItem::getStatus,
                                        BookItemStatus.IN_STOCK.name(), BookItemStatus.LOCKED.name()))
                .stream().collect(Collectors.groupingBy(BookItem::getLocationId, Collectors.counting()));

        return new PageVO<>(page.getRecords().stream().map(loc -> {
            LocationDTO dto = BeanUtil.copyProperties(loc, LocationDTO.class);
            dto.setItemCount(counts.getOrDefault(loc.getId(), 0L));
            return dto;
        }).toList(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public Long locationSave(LocationDTO dto) {
        if (areaMapper.selectById(dto.getAreaId()) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "库区不存在");
        }
        Location exist = locationMapper.selectOne(
                Wrappers.<Location>lambdaQuery().eq(Location::getCode, dto.getCode()));
        if (exist != null && !exist.getId().equals(dto.getId())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "库位编码已存在: " + dto.getCode());
        }
        Location entity = BeanUtil.copyProperties(dto, Location.class);
        if (dto.getId() == null) {
            locationMapper.insert(entity);
        } else {
            locationMapper.updateById(entity);
        }
        return entity.getId();
    }

    @Override
    public void locationDelete(Long id) {
        Long occupied = bookItemMapper.selectCount(Wrappers.<BookItem>lambdaQuery()
                .eq(BookItem::getLocationId, id)
                .in(BookItem::getStatus, BookItemStatus.IN_STOCK.name(), BookItemStatus.LOCKED.name()));
        if (occupied > 0) {
            throw new BizException(ErrorCode.PARAM_ERROR, "库位上还有 " + occupied + " 册书，不能删除");
        }
        locationMapper.deleteById(id);
    }

    @Override
    public Optional<Location> findByCode(String code) {
        return Optional.ofNullable(locationMapper.selectOne(
                Wrappers.<Location>lambdaQuery().eq(Location::getCode, code)));
    }

    @Override
    public Optional<String> codeOf(Long locationId) {
        if (locationId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(locationMapper.selectById(locationId)).map(Location::getCode);
    }
}
