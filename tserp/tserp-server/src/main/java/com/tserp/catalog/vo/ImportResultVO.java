package com.tserp.catalog.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 批量导入结果。
 *
 * @author tserp
 */
@Data
@AllArgsConstructor
@Schema(description = "导入结果")
public class ImportResultVO {

    @Schema(description = "新建条数")
    private int created;

    @Schema(description = "重复跳过（库中或本批已存在）")
    private int duplicated;

    @Schema(description = "非法 ISBN 跳过")
    private int invalid;
}
