package com.tserp.wms.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.wms.LocationDTO;
import com.tserp.api.dto.wms.StorageAreaDTO;
import com.tserp.wms.entity.Location;

import java.util.List;
import java.util.Optional;

/**
 * 库区库位管理
 *
 * @author tserp
 */
public interface LocationService {

    List<StorageAreaDTO> areaList();

    Long areaSave(StorageAreaDTO dto);

    void areaDelete(Long id);

    PageVO<LocationDTO> locationPage(long current, long size, Long areaId, String keyword);

    Long locationSave(LocationDTO dto);

    void locationDelete(Long id);

    /** 按库位条码查找（PDA 绑位/移库用） */
    Optional<Location> findByCode(String code);

    /** 库位ID → 编码（展示/拣货路径用） */
    Optional<String> codeOf(Long locationId);
}
