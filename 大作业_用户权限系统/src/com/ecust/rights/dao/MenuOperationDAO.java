package com.ecust.rights.dao;

import com.ecust.rights.model.MenuOperation;
import com.ecust.rights.utility.PageResult;
import com.ecust.rights.utility.Result;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 菜单-操作关联数据访问对象。
 */
public class MenuOperationDAO extends BaseDAO<MenuOperation, Integer> {

    private static final String SELECT_COLS = "SELECT id, menu_id, operation_id FROM sys_menu_operation";

    private static final RowMapper<MenuOperation> MO_MAPPER = new RowMapper<MenuOperation>() {
        @Override
        public MenuOperation map(ResultSet rs) throws SQLException {
            MenuOperation mo = new MenuOperation();
            mo.setId(Integer.valueOf(rs.getInt("id")));
            mo.setMenuId(Integer.valueOf(rs.getInt("menu_id")));
            mo.setOperationId(Integer.valueOf(rs.getInt("operation_id")));
            return mo;
        }
    };

    @Override
    public Result<MenuOperation> save(MenuOperation entity) {
        if (entity == null || entity.getMenuId() == null || entity.getOperationId() == null) {
            return Result.fail(400, "菜单ID和操作ID不能为空");
        }
        String sql = "INSERT INTO sys_menu_operation (menu_id, operation_id) VALUES (?, ?)";
        Result<Integer> idRes = executeInsertReturnId(sql, entity.getMenuId(), entity.getOperationId());
        if (!idRes.success) {
            Result<MenuOperation> err = Result.fail(idRes.code, idRes.message);
            err.exception = idRes.exception;
            return err;
        }
        entity.setId(idRes.value);
        return Result.ok(entity, "新增菜单操作关联成功");
    }

    @Override
    public Result<Boolean> update(MenuOperation entity) {
        if (entity == null || entity.getId() == null || entity.getMenuId() == null || entity.getOperationId() == null) {
            return Result.fail(400, "关联ID、菜单ID和操作ID不能为空");
        }
        Connection conn = null;
        try {
            conn = getConnection();
            int affected = executeUpdateRaw(conn,
                    "UPDATE sys_menu_operation SET menu_id = ?, operation_id = ? WHERE id = ?",
                    entity.getMenuId(), entity.getOperationId(), entity.getId());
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
        return executeDelete("DELETE FROM sys_menu_operation WHERE id = ?", id);
    }

    @Override
    public Result<MenuOperation> findById(Integer id) {
        if (id == null) {
            return Result.ok(null);
        }
        return queryOne(SELECT_COLS + " WHERE id = ?", MO_MAPPER, id);
    }

    @Override
    public Result<List<MenuOperation>> findAll() {
        return queryList(SELECT_COLS + " ORDER BY id ASC", MO_MAPPER);
    }

    @Override
    public Result<PageResult<MenuOperation>> findByPage(String keyword, int pageNum, int pageSize) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        int offset = (pn - 1) * ps;
        String kw = trimKeyword(keyword);

        Connection conn = null;
        try {
            conn = getConnection();
            int total;
            List<MenuOperation> list;
            if (!kw.isEmpty()) {
                Integer targetId;
                try {
                    targetId = Integer.valueOf(Integer.parseInt(kw));
                } catch (NumberFormatException ignored) {
                    return Result.ok(new PageResult<MenuOperation>(new ArrayList<MenuOperation>(), 0, pn, ps));
                }
                String where = " WHERE menu_id = ? OR operation_id = ?";
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_menu_operation" + where, targetId, targetId);
                list = queryListRaw(conn,
                        SELECT_COLS + where + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        MO_MAPPER,
                        targetId, targetId, Integer.valueOf(ps), Integer.valueOf(offset));
            } else {
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_menu_operation");
                list = queryListRaw(conn,
                        SELECT_COLS + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        MO_MAPPER,
                        Integer.valueOf(ps), Integer.valueOf(offset));
            }
            return Result.ok(new PageResult<MenuOperation>(list, total, pn, ps));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    public Result<List<Integer>> findOperationIdsByMenuId(int menuId) {
        return queryList(
                "SELECT operation_id FROM sys_menu_operation WHERE menu_id = ? ORDER BY operation_id ASC",
                new RowMapper<Integer>() {
                    @Override
                    public Integer map(ResultSet rs) throws SQLException {
                        return Integer.valueOf(rs.getInt("operation_id"));
                    }
                },
                Integer.valueOf(menuId));
    }

    public Result<List<Map<String, Object>>> findAllMatrix() {
        Connection conn = null;
        PreparedStatement menuPs = null;
        ResultSet menuRs = null;
        PreparedStatement bindPs = null;
        ResultSet bindRs = null;
        try {
            conn = getConnection();

            Map<Integer, List<Map<String, Object>>> bindingsByMenu = new HashMap<Integer, List<Map<String, Object>>>();
            String bindSql = "SELECT mo.id AS menu_operation_id, mo.menu_id, "
                    + "o.id AS operation_id, o.name AS operation_name, o.code AS operation_code "
                    + "FROM sys_menu_operation mo "
                    + "INNER JOIN sys_operation o ON mo.operation_id = o.id "
                    + "ORDER BY mo.menu_id ASC, o.id ASC";
            bindPs = conn.prepareStatement(bindSql);
            bindRs = bindPs.executeQuery();
            while (bindRs.next()) {
                Integer menuId = Integer.valueOf(bindRs.getInt("menu_id"));
                List<Map<String, Object>> bindings = bindingsByMenu.get(menuId);
                if (bindings == null) {
                    bindings = new ArrayList<Map<String, Object>>();
                    bindingsByMenu.put(menuId, bindings);
                }
                Map<String, Object> item = new LinkedHashMap<String, Object>();
                item.put("menuOperationId", Integer.valueOf(bindRs.getInt("menu_operation_id")));
                item.put("operationId", Integer.valueOf(bindRs.getInt("operation_id")));
                item.put("operationName", bindRs.getString("operation_name"));
                item.put("operationCode", bindRs.getString("operation_code"));
                bindings.add(item);
            }

            List<Map<String, Object>> matrix = new ArrayList<Map<String, Object>>();
            String menuSql = "SELECT id, name, code, parent_id FROM sys_menu "
                    + "ORDER BY parent_id ASC, sort_order ASC, id ASC";
            menuPs = conn.prepareStatement(menuSql);
            menuRs = menuPs.executeQuery();
            while (menuRs.next()) {
                int menuId = menuRs.getInt("id");
                int parentId = menuRs.getInt("parent_id");
                List<Map<String, Object>> bindings = bindingsByMenu.get(Integer.valueOf(menuId));
                if (parentId != 0 || (bindings != null && !bindings.isEmpty())) {
                    Map<String, Object> row = new LinkedHashMap<String, Object>();
                    row.put("menuId", Integer.valueOf(menuId));
                    row.put("menuName", menuRs.getString("name"));
                    row.put("menuCode", menuRs.getString("code"));
                    row.put("parentId", Integer.valueOf(parentId));
                    row.put("bindings", bindings != null ? bindings : new ArrayList<Map<String, Object>>());
                    matrix.add(row);
                }
            }
            return Result.ok(matrix);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(menuRs, menuPs, bindRs, bindPs, conn);
        }
    }

    /**
     * 增量更新菜单-操作绑定：保留未移除项的 id 不变，避免 ON DELETE CASCADE 误删角色已有权限。
     */
    public Result<Boolean> replaceMenuOperations(int menuId, List<Integer> operationIds) {
        Set<Integer> targetOpIds = new LinkedHashSet<Integer>();
        if (operationIds != null) {
            for (Integer opId : operationIds) {
                if (opId != null) {
                    targetOpIds.add(opId);
                }
            }
        }

        Connection conn = null;
        PreparedStatement selPs = null;
        ResultSet selRs = null;
        PreparedStatement delPs = null;
        PreparedStatement insPs = null;
        boolean oldAutoCommit = true;
        try {
            conn = getConnection();
            oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            Map<Integer, Integer> existingOpToRowId = new LinkedHashMap<Integer, Integer>();
            selPs = conn.prepareStatement("SELECT id, operation_id FROM sys_menu_operation WHERE menu_id = ?");
            selPs.setInt(1, menuId);
            selRs = selPs.executeQuery();
            while (selRs.next()) {
                existingOpToRowId.put(
                        Integer.valueOf(selRs.getInt("operation_id")),
                        Integer.valueOf(selRs.getInt("id")));
            }

            List<Integer> toDeleteRowIds = new ArrayList<Integer>();
            for (Map.Entry<Integer, Integer> entry : existingOpToRowId.entrySet()) {
                if (!targetOpIds.contains(entry.getKey())) {
                    toDeleteRowIds.add(entry.getValue());
                }
            }

            if (!toDeleteRowIds.isEmpty()) {
                delPs = conn.prepareStatement("DELETE FROM sys_menu_operation WHERE id = ?");
                for (Integer rowId : toDeleteRowIds) {
                    delPs.setInt(1, rowId.intValue());
                    delPs.addBatch();
                }
                delPs.executeBatch();
            }

            List<Integer> toInsertOpIds = new ArrayList<Integer>();
            for (Integer opId : targetOpIds) {
                if (!existingOpToRowId.containsKey(opId)) {
                    toInsertOpIds.add(opId);
                }
            }

            if (!toInsertOpIds.isEmpty()) {
                insPs = conn.prepareStatement("INSERT INTO sys_menu_operation (menu_id, operation_id) VALUES (?, ?)");
                for (Integer opId : toInsertOpIds) {
                    insPs.setInt(1, menuId);
                    insPs.setInt(2, opId.intValue());
                    insPs.addBatch();
                }
                insPs.executeBatch();
            }

            conn.commit();
            return Result.ok(Boolean.TRUE, "分配操作成功");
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
            closeQuietly(insPs, delPs, selRs, selPs, conn);
        }
    }
}
