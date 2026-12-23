package com.ecust.rights.dao;

import com.ecust.rights.model.RolePermission;
import com.ecust.rights.utility.PageResult;
import com.ecust.rights.utility.Result;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 角色-权限关联数据访问对象。
 */
public class RolePermissionDAO extends BaseDAO<RolePermission, Integer> {

    private static final String SELECT_COLS = "SELECT id, role_id, menu_operation_id FROM sys_role_permission";

    private static final RowMapper<RolePermission> RP_MAPPER = new RowMapper<RolePermission>() {
        @Override
        public RolePermission map(ResultSet rs) throws SQLException {
            RolePermission rp = new RolePermission();
            rp.setId(Integer.valueOf(rs.getInt("id")));
            rp.setRoleId(Integer.valueOf(rs.getInt("role_id")));
            rp.setMenuOperationId(Integer.valueOf(rs.getInt("menu_operation_id")));
            return rp;
        }
    };

    @Override
    public Result<RolePermission> save(RolePermission entity) {
        if (entity == null || entity.getRoleId() == null || entity.getMenuOperationId() == null) {
            return Result.fail(400, "角色ID和菜单操作ID不能为空");
        }
        String sql = "INSERT INTO sys_role_permission (role_id, menu_operation_id) VALUES (?, ?)";
        Result<Integer> idRes = executeInsertReturnId(sql, entity.getRoleId(), entity.getMenuOperationId());
        if (!idRes.success) {
            Result<RolePermission> err = Result.fail(idRes.code, idRes.message);
            err.exception = idRes.exception;
            return err;
        }
        entity.setId(idRes.value);
        return Result.ok(entity, "新增角色权限成功");
    }

    @Override
    public Result<Boolean> update(RolePermission entity) {
        if (entity == null || entity.getId() == null || entity.getRoleId() == null
                || entity.getMenuOperationId() == null) {
            return Result.fail(400, "关联ID、角色ID和菜单操作ID不能为空");
        }
        Connection conn = null;
        try {
            conn = getConnection();
            int affected = executeUpdateRaw(conn,
                    "UPDATE sys_role_permission SET role_id = ?, menu_operation_id = ? WHERE id = ?",
                    entity.getRoleId(), entity.getMenuOperationId(), entity.getId());
            return Result.ok(Boolean.valueOf(affected > 0));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<Boolean> deleteById(Integer id) {
        if (id == null) {
            return Result.fail(400, "关联ID不能为空");
        }
        return executeDelete("DELETE FROM sys_role_permission WHERE id = ?", id);
    }

    @Override
    public Result<RolePermission> findById(Integer id) {
        if (id == null) {
            return Result.ok(null);
        }
        return queryOne(SELECT_COLS + " WHERE id = ?", RP_MAPPER, id);
    }

    @Override
    public Result<List<RolePermission>> findAll() {
        return queryList(SELECT_COLS + " ORDER BY id ASC", RP_MAPPER);
    }

    @Override
    public Result<PageResult<RolePermission>> findByPage(String keyword, int pageNum, int pageSize) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        int offset = (pn - 1) * ps;
        String kw = trimKeyword(keyword);

        Connection conn = null;
        try {
            conn = getConnection();
            int total;
            List<RolePermission> list;
            if (!kw.isEmpty()) {
                Integer targetId;
                try {
                    targetId = Integer.valueOf(Integer.parseInt(kw));
                } catch (NumberFormatException ignored) {
                    return Result.ok(new PageResult<RolePermission>(new ArrayList<RolePermission>(), 0, pn, ps));
                }
                String where = " WHERE role_id = ? OR menu_operation_id = ?";
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_role_permission" + where, targetId, targetId);
                list = queryListRaw(conn,
                        SELECT_COLS + where + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        RP_MAPPER,
                        targetId, targetId, Integer.valueOf(ps), Integer.valueOf(offset));
            } else {
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_role_permission");
                list = queryListRaw(conn,
                        SELECT_COLS + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        RP_MAPPER,
                        Integer.valueOf(ps), Integer.valueOf(offset));
            }
            return Result.ok(new PageResult<RolePermission>(list, total, pn, ps));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    public Result<List<Integer>> findMenuOperationIdsByRoleId(int roleId) {
        return queryList(
                "SELECT menu_operation_id FROM sys_role_permission WHERE role_id = ? ORDER BY menu_operation_id ASC",
                new RowMapper<Integer>() {
                    @Override
                    public Integer map(ResultSet rs) throws SQLException {
                        return Integer.valueOf(rs.getInt("menu_operation_id"));
                    }
                },
                Integer.valueOf(roleId));
    }

    public Result<Boolean> replaceRolePermissions(int roleId, List<Integer> menuOperationIds) {
        Set<Integer> uniqueIds = new LinkedHashSet<Integer>();
        if (menuOperationIds != null) {
            for (Integer moId : menuOperationIds) {
                if (moId != null) {
                    uniqueIds.add(moId);
                }
            }
        }

        Connection conn = null;
        PreparedStatement delPs = null;
        PreparedStatement insPs = null;
        boolean oldAutoCommit = true;
        try {
            conn = getConnection();
            oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            delPs = conn.prepareStatement("DELETE FROM sys_role_permission WHERE role_id = ?");
            delPs.setInt(1, roleId);
            delPs.executeUpdate();

            if (!uniqueIds.isEmpty()) {
                insPs = conn.prepareStatement(
                        "INSERT INTO sys_role_permission (role_id, menu_operation_id) VALUES (?, ?)");
                for (Integer moId : uniqueIds) {
                    insPs.setInt(1, roleId);
                    insPs.setInt(2, moId.intValue());
                    insPs.addBatch();
                }
                insPs.executeBatch();
            }

            conn.commit();
            return Result.ok(Boolean.TRUE, "分配权限成功");
        } catch (Exception e) {
            rollbackQuietly(conn);
            return Result.error(e);
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(oldAutoCommit);
                } catch (SQLException ignored) {
                }
            }
            closeQuietly(insPs, delPs, conn);
        }
    }

    public Result<Boolean> hasPermission(int userId, String menuCode, String opCode) {
        if (!isNotBlank(menuCode) || !isNotBlank(opCode)) {
            return Result.ok(Boolean.FALSE);
        }
        String sql = "SELECT COUNT(*) "
                + "FROM sys_user_role ur "
                + "INNER JOIN sys_role_permission rp ON ur.role_id = rp.role_id "
                + "INNER JOIN sys_menu_operation mo ON rp.menu_operation_id = mo.id "
                + "INNER JOIN sys_menu m ON mo.menu_id = m.id "
                + "INNER JOIN sys_operation o ON mo.operation_id = o.id "
                + "WHERE ur.user_id = ? AND m.code = ? AND o.code = ?";
        Result<Integer> cntRes = queryInt(sql, Integer.valueOf(userId), menuCode.trim(), opCode.trim());
        if (!cntRes.success) {
            Result<Boolean> err = Result.fail(cntRes.code, cntRes.message);
            err.exception = cntRes.exception;
            return err;
        }
        return Result.ok(Boolean.valueOf(cntRes.value != null && cntRes.value.intValue() > 0));
    }

    public Result<List<String>> findUserPermissionKeys(int userId) {
        String sql = "SELECT DISTINCT m.code AS menu_code, o.code AS op_code "
                + "FROM sys_user_role ur "
                + "INNER JOIN sys_role_permission rp ON ur.role_id = rp.role_id "
                + "INNER JOIN sys_menu_operation mo ON rp.menu_operation_id = mo.id "
                + "INNER JOIN sys_menu m ON mo.menu_id = m.id "
                + "INNER JOIN sys_operation o ON mo.operation_id = o.id "
                + "WHERE ur.user_id = ? "
                + "ORDER BY m.code ASC, o.code ASC";
        Result<List<String>> rawRes = queryList(sql, new RowMapper<String>() {
            @Override
            public String map(ResultSet rs) throws SQLException {
                return rs.getString("menu_code") + ":" + rs.getString("op_code");
            }
        }, Integer.valueOf(userId));
        if (!rawRes.success) {
            return rawRes;
        }
        Set<String> sortedUnique = new TreeSet<String>();
        if (rawRes.value != null) {
            sortedUnique.addAll(rawRes.value);
        }
        return Result.ok(new ArrayList<String>(sortedUnique));
    }
}
