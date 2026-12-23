package com.ecust.rights.service;

import com.ecust.rights.dao.MenuOperationDAO;
import com.ecust.rights.dao.RoleDAO;
import com.ecust.rights.dao.RolePermissionDAO;
import com.ecust.rights.model.Role;
import com.ecust.rights.utility.PageResult;
import com.ecust.rights.utility.Result;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 角色管理业务服务
 */
public class RoleService {

    private final RoleDAO roleDAO = new RoleDAO();
    private final MenuOperationDAO menuOperationDAO = new MenuOperationDAO();
    private final RolePermissionDAO rolePermissionDAO = new RolePermissionDAO();

    public Result<PageResult<Role>> findByPage(String keyword, int pageNum, int pageSize) {
        int safePageNum = pageNum <= 0 ? 1 : pageNum;
        int safePageSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        return roleDAO.findByPage(keyword == null ? "" : keyword.trim(), safePageNum, safePageSize);
    }

    public Result<Role> addRole(Role role, List<Integer> menuOperationIds) {
        if (role == null) {
            return Result.fail(400, "角色信息不能为空");
        }
        String name = trimToEmpty(role.getName());
        if (name.isEmpty()) {
            return Result.fail(400, "角色名称不能为空");
        }
        role.setName(name);

        String code = trimToEmpty(role.getCode());
        if (code.isEmpty()) {
            code = "ROLE_" + (System.currentTimeMillis() % 100000);
        }
        role.setCode(code);
        role.setDescription(trimToEmpty(role.getDescription()));

        Result<Role> byName = roleDAO.findByName(name);
        if (!byName.isSuccess()) {
            return Result.fail(byName.getCode() >= 400 ? byName.getCode() : 500, byName.getMessage());
        }
        if (byName.getValue() != null) {
            return Result.fail(400, "角色名称已存在：" + name);
        }

        Result<Role> byCode = roleDAO.findByCode(code);
        if (!byCode.isSuccess()) {
            return Result.fail(byCode.getCode() >= 400 ? byCode.getCode() : 500, byCode.getMessage());
        }
        if (byCode.getValue() != null) {
            return Result.fail(400, "角色编码已存在：" + code);
        }

        Result<Role> saveRes = roleDAO.save(role);
        if (!saveRes.isSuccess() || saveRes.getValue() == null) {
            return saveRes;
        }

        Role saved = saveRes.getValue();
        Integer savedId = saved.getId();
        if (savedId != null && savedId.intValue() > 0 && menuOperationIds != null && !menuOperationIds.isEmpty()) {
            Result<Boolean> permRes = rolePermissionDAO.replaceRolePermissions(savedId.intValue(), menuOperationIds);
            if (!permRes.isSuccess()) {
                return Result.fail(permRes.getCode() >= 400 ? permRes.getCode() : 500,
                        "角色已创建，但写入权限失败：" + permRes.getMessage(), saved);
            }
            saved.setMenuOperationIds(menuOperationIds);
        }

        return Result.ok(saved, "新增角色成功");
    }

    public Result<Boolean> updateRole(Role role) {
        if (role == null || role.getId() == null || role.getId().intValue() <= 0) {
            return Result.fail(400, "角色 ID 无效");
        }
        int roleId = role.getId().intValue();

        Result<Role> existingRes = roleDAO.findById(roleId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        Role existing = existingRes.getValue();
        if (existing == null) {
            return Result.fail(400, "角色不存在");
        }

        String name = trimToEmpty(role.getName());
        if (name.isEmpty()) {
            return Result.fail(400, "角色名称不能为空");
        }
        role.setName(name);

        String code = trimToEmpty(role.getCode());
        if (code.isEmpty()) {
            code = trimToEmpty(existing.getCode());
        }
        role.setCode(code);
        role.setDescription(role.getDescription() == null ? existing.getDescription() : trimToEmpty(role.getDescription()));

        if (!name.equals(existing.getName())) {
            Result<Role> byName = roleDAO.findByName(name);
            if (!byName.isSuccess()) {
                return Result.fail(byName.getCode() >= 400 ? byName.getCode() : 500, byName.getMessage());
            }
            if (byName.getValue() != null && byName.getValue().getId() != null
                    && byName.getValue().getId().intValue() != roleId) {
                return Result.fail(400, "角色名称已存在：" + name);
            }
        }

        if (!code.equals(existing.getCode())) {
            Result<Role> byCode = roleDAO.findByCode(code);
            if (!byCode.isSuccess()) {
                return Result.fail(byCode.getCode() >= 400 ? byCode.getCode() : 500, byCode.getMessage());
            }
            if (byCode.getValue() != null && byCode.getValue().getId() != null
                    && byCode.getValue().getId().intValue() != roleId) {
                return Result.fail(400, "角色编码已存在：" + code);
            }
        }

        Result<Boolean> updateRes = roleDAO.update(role);
        if (updateRes.isSuccess()) {
            return Result.ok(Boolean.TRUE, "修改角色成功");
        }
        return updateRes;
    }

    public Result<Boolean> deleteRole(int roleId) {
        if (roleId <= 0) {
            return Result.fail(400, "角色 ID 无效");
        }
        Result<Role> existingRes = roleDAO.findById(roleId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        if (existingRes.getValue() == null) {
            return Result.fail(400, "角色不存在");
        }
        return roleDAO.deleteById(roleId);
    }

    public Result<Map<String, Object>> getRolePermissionView(int roleId) {
        if (roleId <= 0) {
            return Result.fail(400, "角色 ID 无效");
        }
        Result<Role> existingRes = roleDAO.findById(roleId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        if (existingRes.getValue() == null) {
            return Result.fail(400, "角色不存在");
        }

        Result<List<Map<String, Object>>> matrixRes = menuOperationDAO.findAllMatrix();
        if (!matrixRes.isSuccess()) {
            return Result.fail(matrixRes.getCode() >= 400 ? matrixRes.getCode() : 500, matrixRes.getMessage());
        }
        Result<List<Integer>> permIdsRes = rolePermissionDAO.findMenuOperationIdsByRoleId(roleId);
        if (!permIdsRes.isSuccess()) {
            return Result.fail(permIdsRes.getCode() >= 400 ? permIdsRes.getCode() : 500, permIdsRes.getMessage());
        }

        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("matrix", matrixRes.getValue() == null ? Collections.emptyList() : matrixRes.getValue());
        data.put("roleMenuOperationIds", permIdsRes.getValue() == null ? Collections.emptyList() : permIdsRes.getValue());
        return Result.ok(data, "获取角色权限成功");
    }

    public Result<Boolean> assignPermissions(int roleId, List<Integer> menuOperationIds) {
        if (roleId <= 0) {
            return Result.fail(400, "角色 ID 无效");
        }
        Result<Role> existingRes = roleDAO.findById(roleId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        if (existingRes.getValue() == null) {
            return Result.fail(400, "角色不存在");
        }

        List<Integer> safeIds = menuOperationIds == null ? Collections.<Integer>emptyList() : menuOperationIds;
        Result<Boolean> res = rolePermissionDAO.replaceRolePermissions(roleId, safeIds);
        if (res.isSuccess()) {
            return Result.ok(Boolean.TRUE, "分配权限成功");
        }
        return res;
    }

    private String trimToEmpty(String s) {
        return s == null ? "" : s.trim();
    }
}
