package com.ecust.rights.dao;

import com.ecust.rights.model.Role;
import com.ecust.rights.model.UserRole;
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

/**
 * 用户-角色关联数据访问对象。
 */
public class UserRoleDAO extends BaseDAO<UserRole, Integer> {

    private static final String SELECT_COLS = "SELECT id, user_id, role_id FROM sys_user_role";

    private static final RowMapper<UserRole> USER_ROLE_MAPPER = new RowMapper<UserRole>() {
        @Override
        public UserRole map(ResultSet rs) throws SQLException {
            UserRole ur = new UserRole();
            ur.setId(Integer.valueOf(rs.getInt("id")));
            ur.setUserId(Integer.valueOf(rs.getInt("user_id")));
            ur.setRoleId(Integer.valueOf(rs.getInt("role_id")));
            return ur;
        }
    };

    private static final RowMapper<Role> ROLE_MAPPER = new RowMapper<Role>() {
        @Override
        public Role map(ResultSet rs) throws SQLException {
            Role r = new Role();
            r.setId(Integer.valueOf(rs.getInt("id")));
            r.setName(rs.getString("name"));
            r.setCode(rs.getString("code"));
            r.setDescription(rs.getString("description"));
            r.setCreateTime(rs.getString("create_time"));
            return r;
        }
    };

    @Override
    public Result<UserRole> save(UserRole entity) {
        if (entity == null || entity.getUserId() == null || entity.getRoleId() == null) {
            return Result.fail(400, "用户ID和角色ID不能为空");
        }
        String sql = "INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)";
        Result<Integer> idRes = executeInsertReturnId(sql, entity.getUserId(), entity.getRoleId());
        if (!idRes.success) {
            Result<UserRole> err = Result.fail(idRes.code, idRes.message);
            err.exception = idRes.exception;
            return err;
        }
        entity.setId(idRes.value);
        return Result.ok(entity, "新增用户角色关联成功");
    }

    @Override
    public Result<Boolean> update(UserRole entity) {
        if (entity == null || entity.getId() == null || entity.getUserId() == null || entity.getRoleId() == null) {
            return Result.fail(400, "关联ID、用户ID和角色ID不能为空");
        }
        Connection conn = null;
        try {
            conn = getConnection();
            int affected = executeUpdateRaw(conn,
                    "UPDATE sys_user_role SET user_id = ?, role_id = ? WHERE id = ?",
                    entity.getUserId(), entity.getRoleId(), entity.getId());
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
        return executeDelete("DELETE FROM sys_user_role WHERE id = ?", id);
    }

    @Override
    public Result<UserRole> findById(Integer id) {
        if (id == null) {
            return Result.ok(null);
        }
        return queryOne(SELECT_COLS + " WHERE id = ?", USER_ROLE_MAPPER, id);
    }

    @Override
    public Result<List<UserRole>> findAll() {
        return queryList(SELECT_COLS + " ORDER BY id ASC", USER_ROLE_MAPPER);
    }

    @Override
    public Result<PageResult<UserRole>> findByPage(String keyword, int pageNum, int pageSize) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        int offset = (pn - 1) * ps;
        String kw = trimKeyword(keyword);

        Connection conn = null;
        try {
            conn = getConnection();
            int total;
            List<UserRole> list;
            if (!kw.isEmpty()) {
                Integer targetId;
                try {
                    targetId = Integer.valueOf(Integer.parseInt(kw));
                } catch (NumberFormatException ignored) {
                    return Result.ok(new PageResult<UserRole>(new ArrayList<UserRole>(), 0, pn, ps));
                }
                String where = " WHERE user_id = ? OR role_id = ?";
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_user_role" + where, targetId, targetId);
                list = queryListRaw(conn,
                        SELECT_COLS + where + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        USER_ROLE_MAPPER,
                        targetId, targetId, Integer.valueOf(ps), Integer.valueOf(offset));
            } else {
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_user_role");
                list = queryListRaw(conn,
                        SELECT_COLS + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        USER_ROLE_MAPPER,
                        Integer.valueOf(ps), Integer.valueOf(offset));
            }
            return Result.ok(new PageResult<UserRole>(list, total, pn, ps));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    public Result<List<Integer>> findRoleIdsByUserId(int userId) {
        return queryList(
                "SELECT role_id FROM sys_user_role WHERE user_id = ? ORDER BY role_id ASC",
                new RowMapper<Integer>() {
                    @Override
                    public Integer map(ResultSet rs) throws SQLException {
                        return Integer.valueOf(rs.getInt("role_id"));
                    }
                },
                Integer.valueOf(userId));
    }

    public Result<List<Role>> findRolesByUserId(int userId) {
        String sql = "SELECT r.id, r.name, r.code, r.description, r.create_time "
                + "FROM sys_user_role ur "
                + "INNER JOIN sys_role r ON ur.role_id = r.id "
                + "WHERE ur.user_id = ? "
                + "ORDER BY r.id ASC";
        return queryList(sql, ROLE_MAPPER, Integer.valueOf(userId));
    }

    public Result<Boolean> replaceUserRoles(int userId, List<Integer> roleIds) {
        Set<Integer> uniqueIds = new LinkedHashSet<Integer>();
        if (roleIds != null) {
            for (Integer rid : roleIds) {
                if (rid != null) {
                    uniqueIds.add(rid);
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

            delPs = conn.prepareStatement("DELETE FROM sys_user_role WHERE user_id = ?");
            delPs.setInt(1, userId);
            delPs.executeUpdate();

            if (!uniqueIds.isEmpty()) {
                insPs = conn.prepareStatement("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)");
                for (Integer rid : uniqueIds) {
                    insPs.setInt(1, userId);
                    insPs.setInt(2, rid.intValue());
                    insPs.addBatch();
                }
                insPs.executeBatch();
            }

            conn.commit();
            return Result.ok(Boolean.TRUE, "分配角色成功");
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
}
