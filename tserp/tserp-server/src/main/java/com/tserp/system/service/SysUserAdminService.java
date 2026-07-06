package com.tserp.system.service;

import com.tserp.api.dto.PageVO;
import com.tserp.system.dto.UserSaveReq;
import com.tserp.system.dto.UserUpdateReq;
import com.tserp.system.vo.RoleVO;
import com.tserp.system.vo.SysUserVO;

import java.util.List;

/**
 * 用户/角色管理（Admin 后台，仅 ADMIN 可用）。
 *
 * @author tserp
 */
public interface SysUserAdminService {

    /** 用户分页；keyword 匹配用户名/姓名 */
    PageVO<SysUserVO> page(long current, long size, String keyword);

    /** 角色清单（含各角色按钮级权限码） */
    List<RoleVO> roles();

    /** 新建用户，返回新 id */
    Long create(UserSaveReq req);

    /** 更新用户资料/角色/启用状态；operatorId 用于禁止操作自身、保护末位管理员 */
    void update(Long id, UserUpdateReq req, Long operatorId);

    /** 重置密码 */
    void resetPassword(Long id, String newPassword);

    /** 删除用户；operatorId 用于禁止删除自身、保护末位管理员 */
    void delete(Long id, Long operatorId);
}
