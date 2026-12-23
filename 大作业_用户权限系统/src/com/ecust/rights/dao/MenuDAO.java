package com.ecust.rights.dao;

import com.ecust.rights.model.Menu;
import com.ecust.rights.model.Operation;
import com.ecust.rights.utility.PageResult;
import com.ecust.rights.utility.Result;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 功能菜单数据访问对象。
 */
public class MenuDAO extends BaseDAO<Menu, Integer> {

    private static final String SELECT_COLS =
            "SELECT id, name, code, parent_id, path, icon, sort_order, remark FROM sys_menu";

    private static final RowMapper<Menu> MENU_MAPPER = new RowMapper<Menu>() {
        @Override
        public Menu map(ResultSet rs) throws SQLException {
            Menu m = new Menu();
            m.setId(Integer.valueOf(rs.getInt("id")));
            m.setName(rs.getString("name"));
            m.setCode(rs.getString("code"));
            m.setParentId(Integer.valueOf(rs.getInt("parent_id")));
            m.setPath(rs.getString("path"));
            m.setIcon(rs.getString("icon"));
            m.setSortOrder(Integer.valueOf(rs.getInt("sort_order")));
            m.setRemark(rs.getString("remark"));
            m.setOperations(new ArrayList<Operation>());
            m.setOperationIds(new ArrayList<Integer>());
            return m;
        }
    };

    private void fillMenuOperations(Connection conn, List<Menu> menus) throws SQLException {
        if (menus == null || menus.isEmpty()) {
            return;
        }
        String sql = "SELECT mo.menu_id, o.id, o.name, o.code, o.description "
                + "FROM sys_menu_operation mo "
                + "INNER JOIN sys_operation o ON mo.operation_id = o.id "
                + "ORDER BY mo.menu_id, o.id";
        Map<Integer, List<Operation>> opMap = new HashMap<Integer, List<Operation>>();
        Map<Integer, List<Integer>> opIdMap = new HashMap<Integer, List<Integer>>();
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            while (rs.next()) {
                Integer menuId = Integer.valueOf(rs.getInt("menu_id"));
                Operation op = new Operation();
                op.setId(Integer.valueOf(rs.getInt("id")));
                op.setName(rs.getString("name"));
                op.setCode(rs.getString("code"));
                op.setDescription(rs.getString("description"));

                List<Operation> ops = opMap.get(menuId);
                if (ops == null) {
                    ops = new ArrayList<Operation>();
                    opMap.put(menuId, ops);
                }
                ops.add(op);

                List<Integer> opIds = opIdMap.get(menuId);
                if (opIds == null) {
                    opIds = new ArrayList<Integer>();
                    opIdMap.put(menuId, opIds);
                }
                opIds.add(op.getId());
            }
        } finally {
            closeQuietly(rs, ps);
        }

        for (Menu m : menus) {
            List<Operation> ops = opMap.get(m.getId());
            List<Integer> opIds = opIdMap.get(m.getId());
            m.setOperations(ops != null ? ops : new ArrayList<Operation>());
            m.setOperationIds(opIds != null ? opIds : new ArrayList<Integer>());
        }
    }

    @Override
    public Result<Menu> save(Menu entity) {
        if (entity == null) {
            return Result.fail(400, "菜单数据不能为空");
        }
        String sql = "INSERT INTO sys_menu (name, code, parent_id, path, icon, sort_order, remark) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        int parentId = entity.getParentId() == null ? 0 : entity.getParentId().intValue();
        int sortOrder = entity.getSortOrder() == null ? 0 : entity.getSortOrder().intValue();
        Result<Integer> idRes = executeInsertReturnId(sql,
                safeStr(entity.getName()).trim(),
                safeStr(entity.getCode()).trim(),
                Integer.valueOf(parentId),
                safeStr(entity.getPath()),
                safeStr(entity.getIcon()),
                Integer.valueOf(sortOrder),
                safeStr(entity.getRemark()));
        if (!idRes.success) {
            Result<Menu> err = Result.fail(idRes.code, idRes.message);
            err.exception = idRes.exception;
            return err;
        }
        entity.setId(idRes.value);
        entity.setParentId(Integer.valueOf(parentId));
        entity.setSortOrder(Integer.valueOf(sortOrder));
        return Result.ok(entity, "新增菜单成功");
    }

    @Override
    public Result<Boolean> update(Menu entity) {
        if (entity == null || entity.getId() == null) {
            return Result.fail(400, "菜单ID不能为空");
        }
        Connection conn = null;
        try {
            conn = getConnection();
            int parentId = entity.getParentId() == null ? 0 : entity.getParentId().intValue();
            int sortOrder = entity.getSortOrder() == null ? 0 : entity.getSortOrder().intValue();
            String sql = "UPDATE sys_menu SET name = ?, code = ?, parent_id = ?, path = ?, icon = ?, sort_order = ?, remark = ? "
                    + "WHERE id = ?";
            int affected = executeUpdateRaw(conn, sql,
                    safeStr(entity.getName()).trim(),
                    safeStr(entity.getCode()).trim(),
                    Integer.valueOf(parentId),
                    safeStr(entity.getPath()),
                    safeStr(entity.getIcon()),
                    Integer.valueOf(sortOrder),
                    safeStr(entity.getRemark()),
                    entity.getId());
            return Result.ok(Boolean.valueOf(affected > 0), affected > 0 ? "更新菜单成功" : "菜单不存在");
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<Boolean> deleteById(Integer id) {
        if (id == null) {
            return Result.fail(400, "菜单ID不能为空");
        }
        return executeDelete("DELETE FROM sys_menu WHERE id = ?", id);
    }

    @Override
    public Result<Menu> findById(Integer id) {
        if (id == null) {
            return Result.ok(null);
        }
        Connection conn = null;
        try {
            conn = getConnection();
            Menu m = queryOneRaw(conn, SELECT_COLS + " WHERE id = ?", MENU_MAPPER, id);
            if (m != null) {
                List<Menu> one = new ArrayList<Menu>();
                one.add(m);
                fillMenuOperations(conn, one);
            }
            return Result.ok(m);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    public Result<Menu> findByCode(String code) {
        if (!isNotBlank(code)) {
            return Result.ok(null);
        }
        Connection conn = null;
        try {
            conn = getConnection();
            Menu m = queryOneRaw(conn, SELECT_COLS + " WHERE code = ?", MENU_MAPPER, code.trim());
            if (m != null) {
                List<Menu> one = new ArrayList<Menu>();
                one.add(m);
                fillMenuOperations(conn, one);
            }
            return Result.ok(m);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<List<Menu>> findAll() {
        return findAllWithOperations(null);
    }

    public Result<List<Menu>> findAllWithOperations(String keyword) {
        String kw = trimKeyword(keyword);
        Connection conn = null;
        try {
            conn = getConnection();
            List<Menu> list;
            if (!kw.isEmpty()) {
                String pattern = "%" + kw + "%";
                String sql = SELECT_COLS
                        + " WHERE name LIKE ? OR code LIKE ? OR path LIKE ? OR remark LIKE ?"
                        + " ORDER BY parent_id ASC, sort_order ASC, id ASC";
                list = queryListRaw(conn, sql, MENU_MAPPER, pattern, pattern, pattern, pattern);
            } else {
                list = queryListRaw(conn,
                        SELECT_COLS + " ORDER BY parent_id ASC, sort_order ASC, id ASC",
                        MENU_MAPPER);
            }
            fillMenuOperations(conn, list);
            return Result.ok(list);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<PageResult<Menu>> findByPage(String keyword, int pageNum, int pageSize) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        int offset = (pn - 1) * ps;
        String kw = trimKeyword(keyword);

        Connection conn = null;
        try {
            conn = getConnection();
            int total;
            List<Menu> list;
            if (!kw.isEmpty()) {
                String pattern = "%" + kw + "%";
                String where = " WHERE name LIKE ? OR code LIKE ? OR path LIKE ? OR remark LIKE ?";
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_menu" + where,
                        pattern, pattern, pattern, pattern);
                list = queryListRaw(conn,
                        SELECT_COLS + where + " ORDER BY parent_id ASC, sort_order ASC, id ASC LIMIT ? OFFSET ?",
                        MENU_MAPPER,
                        pattern, pattern, pattern, pattern, Integer.valueOf(ps), Integer.valueOf(offset));
            } else {
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_menu");
                list = queryListRaw(conn,
                        SELECT_COLS + " ORDER BY parent_id ASC, sort_order ASC, id ASC LIMIT ? OFFSET ?",
                        MENU_MAPPER,
                        Integer.valueOf(ps), Integer.valueOf(offset));
            }
            fillMenuOperations(conn, list);
            return Result.ok(new PageResult<Menu>(list, total, pn, ps));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }
}
