package com.ecust.rights.dao;

import com.ecust.rights.model.Role;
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
 * 角色数据访问对象。
 */
public class RoleDAO extends BaseDAO<Role, Integer> {

    private static final String SELECT_COLS =
            "SELECT id, name, code, description, create_time FROM sys_role";

    private static final RowMapper<Role> ROLE_MAPPER = new RowMapper<Role>() {
        @Override
        public Role map(ResultSet rs) throws SQLException {
            Role r = new Role();
            r.setId(Integer.valueOf(rs.getInt("id")));
            r.setName(rs.getString("name"));
            r.setCode(rs.getString("code"));
            r.setDescription(rs.getString("description"));
            r.setCreateTime(rs.getString("create_time"));
            r.setMenuOperationIds(new ArrayList<Integer>());
            return r;
        }
    };

    private void fillMenuOperationIds(Connection conn, List<Role> roles) throws SQLException {
        if (roles == null || roles.isEmpty()) {
            return;
        }
        String sql = "SELECT role_id, menu_operation_id FROM sys_role_permission ORDER BY role_id, menu_operation_id";
        Map<Integer, List<Integer>> map = new HashMap<Integer, List<Integer>>();
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            while (rs.next()) {
                Integer rid = Integer.valueOf(rs.getInt("role_id"));
                List<Integer> ids = map.get(rid);
                if (ids == null) {
                    ids = new ArrayList<Integer>();
                    map.put(rid, ids);
                }
                ids.add(Integer.valueOf(rs.getInt("menu_operation_id")));
            }
        } finally {
            closeQuietly(rs, ps);
        }

        for (Role r : roles) {
            List<Integer> ids = map.get(r.getId());
            r.setMenuOperationIds(ids != null ? ids : new ArrayList<Integer>());
        }
    }

    @Override
    public Result<Role> save(Role entity) {
        if (entity == null) {
            return Result.fail(400, "角色数据不能为空");
        }
        String sql = "INSERT INTO sys_role (name, code, description) VALUES (?, ?, ?)";
        Result<Integer> idRes = executeInsertReturnId(sql,
                safeStr(entity.getName()).trim(),
                safeStr(entity.getCode()).trim(),
                safeStr(entity.getDescription()));
        if (!idRes.success) {
            Result<Role> err = Result.fail(idRes.code, idRes.message);
            err.exception = idRes.exception;
            return err;
        }
        entity.setId(idRes.value);
        return Result.ok(entity, "新增角色成功");
    }

    @Override
    public Result<Boolean> update(Role entity) {
        if (entity == null || entity.getId() == null) {
            return Result.fail(400, "角色ID不能为空");
        }
        Connection conn = null;
        try {
            conn = getConnection();
            String sql = "UPDATE sys_role SET name = ?, code = ?, description = ? WHERE id = ?";
            int affected = executeUpdateRaw(conn, sql,
                    safeStr(entity.getName()).trim(),
                    safeStr(entity.getCode()).trim(),
                    safeStr(entity.getDescription()),
                    entity.getId());
            return Result.ok(Boolean.valueOf(affected > 0), affected > 0 ? "更新角色成功" : "角色不存在");
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<Boolean> deleteById(Integer id) {
        if (id == null) {
            return Result.fail(400, "角色ID不能为空");
        }
        return executeDelete("DELETE FROM sys_role WHERE id = ?", id);
    }

    @Override
    public Result<Role> findById(Integer id) {
        if (id == null) {
            return Result.ok(null);
        }
        Connection conn = null;
        try {
            conn = getConnection();
            Role r = queryOneRaw(conn, SELECT_COLS + " WHERE id = ?", ROLE_MAPPER, id);
            if (r != null) {
                List<Role> one = new ArrayList<Role>();
                one.add(r);
                fillMenuOperationIds(conn, one);
            }
            return Result.ok(r);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    public Result<Role> findByName(String name) {
        if (!isNotBlank(name)) {
            return Result.ok(null);
        }
        Connection conn = null;
        try {
            conn = getConnection();
            Role r = queryOneRaw(conn, SELECT_COLS + " WHERE name = ?", ROLE_MAPPER, name.trim());
            if (r != null) {
                List<Role> one = new ArrayList<Role>();
                one.add(r);
                fillMenuOperationIds(conn, one);
            }
            return Result.ok(r);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    public Result<Role> findByCode(String code) {
        if (!isNotBlank(code)) {
            return Result.ok(null);
        }
        Connection conn = null;
        try {
            conn = getConnection();
            Role r = queryOneRaw(conn, SELECT_COLS + " WHERE code = ?", ROLE_MAPPER, code.trim());
            if (r != null) {
                List<Role> one = new ArrayList<Role>();
                one.add(r);
                fillMenuOperationIds(conn, one);
            }
            return Result.ok(r);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<List<Role>> findAll() {
        Connection conn = null;
        try {
            conn = getConnection();
            List<Role> list = queryListRaw(conn, SELECT_COLS + " ORDER BY id ASC", ROLE_MAPPER);
            fillMenuOperationIds(conn, list);
            return Result.ok(list);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<PageResult<Role>> findByPage(String keyword, int pageNum, int pageSize) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        int offset = (pn - 1) * ps;
        String kw = trimKeyword(keyword);

        Connection conn = null;
        try {
            conn = getConnection();
            int total;
            List<Role> list;
            if (!kw.isEmpty()) {
                String pattern = "%" + kw + "%";
                String where = " WHERE name LIKE ? OR code LIKE ? OR description LIKE ?";
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_role" + where,
                        pattern, pattern, pattern);
                list = queryListRaw(conn,
                        SELECT_COLS + where + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        ROLE_MAPPER,
                        pattern, pattern, pattern, Integer.valueOf(ps), Integer.valueOf(offset));
            } else {
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_role");
                list = queryListRaw(conn,
                        SELECT_COLS + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        ROLE_MAPPER,
                        Integer.valueOf(ps), Integer.valueOf(offset));
            }
            fillMenuOperationIds(conn, list);
            return Result.ok(new PageResult<Role>(list, total, pn, ps));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }
}
