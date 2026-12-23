package com.ecust.rights.dao;

import com.ecust.rights.model.User;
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
 * 用户数据访问对象。
 */
public class UserDAO extends BaseDAO<User, Integer> {

    private static final String SELECT_COLS =
            "SELECT id, username, password, email, phone, status, remark, create_time FROM sys_user";

    private static final RowMapper<User> USER_MAPPER = new RowMapper<User>() {
        @Override
        public User map(ResultSet rs) throws SQLException {
            User u = new User();
            u.setId(Integer.valueOf(rs.getInt("id")));
            u.setUsername(rs.getString("username"));
            u.setPassword(rs.getString("password"));
            u.setEmail(rs.getString("email"));
            u.setPhone(rs.getString("phone"));
            u.setStatus(Integer.valueOf(rs.getInt("status")));
            u.setRemark(rs.getString("remark"));
            u.setCreateTime(rs.getString("create_time"));
            u.setRoleIds(new ArrayList<Integer>());
            u.setRoleNames("");
            return u;
        }
    };

    private void fillUserRoles(Connection conn, List<User> users) throws SQLException {
        if (users == null || users.isEmpty()) {
            return;
        }
        String sql = "SELECT ur.user_id, r.id AS role_id, r.name AS role_name "
                + "FROM sys_user_role ur "
                + "INNER JOIN sys_role r ON ur.role_id = r.id "
                + "ORDER BY ur.user_id, r.id";
        Map<Integer, List<Integer>> roleIdMap = new HashMap<Integer, List<Integer>>();
        Map<Integer, List<String>> roleNameMap = new HashMap<Integer, List<String>>();
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            while (rs.next()) {
                Integer uid = Integer.valueOf(rs.getInt("user_id"));
                List<Integer> ids = roleIdMap.get(uid);
                if (ids == null) {
                    ids = new ArrayList<Integer>();
                    roleIdMap.put(uid, ids);
                }
                ids.add(Integer.valueOf(rs.getInt("role_id")));

                List<String> names = roleNameMap.get(uid);
                if (names == null) {
                    names = new ArrayList<String>();
                    roleNameMap.put(uid, names);
                }
                String rname = rs.getString("role_name");
                if (rname != null && !rname.isEmpty()) {
                    names.add(rname);
                }
            }
        } finally {
            closeQuietly(rs, ps);
        }

        for (User u : users) {
            Integer uid = u.getId();
            List<Integer> ids = roleIdMap.get(uid);
            u.setRoleIds(ids != null ? ids : new ArrayList<Integer>());
            List<String> names = roleNameMap.get(uid);
            if (names != null && !names.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < names.size(); i++) {
                    if (i > 0) {
                        sb.append(", ");
                    }
                    sb.append(names.get(i));
                }
                u.setRoleNames(sb.toString());
            } else {
                u.setRoleNames("");
            }
        }
    }

    private void maskPasswords(List<User> users) {
        if (users == null) {
            return;
        }
        for (User u : users) {
            u.setPassword(null);
        }
    }

    @Override
    public Result<User> save(User entity) {
        if (entity == null) {
            return Result.fail(400, "用户数据不能为空");
        }
        String sql = "INSERT INTO sys_user (username, password, email, phone, status, remark) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        int status = entity.getStatus() == null ? 1 : entity.getStatus().intValue();
        Result<Integer> idRes = executeInsertReturnId(sql,
                safeStr(entity.getUsername()).trim(),
                safeStr(entity.getPassword()),
                safeStr(entity.getEmail()),
                safeStr(entity.getPhone()),
                Integer.valueOf(status),
                safeStr(entity.getRemark()));
        if (!idRes.success) {
            Result<User> err = Result.fail(idRes.code, idRes.message);
            err.exception = idRes.exception;
            return err;
        }
        entity.setId(idRes.value);
        entity.setStatus(Integer.valueOf(status));
        return Result.ok(entity, "新增用户成功");
    }

    @Override
    public Result<Boolean> update(User entity) {
        if (entity == null || entity.getId() == null) {
            return Result.fail(400, "用户ID不能为空");
        }
        Connection conn = null;
        try {
            conn = getConnection();
            int status = entity.getStatus() == null ? 1 : entity.getStatus().intValue();
            int affected;
            if (isNotBlank(entity.getPassword())) {
                String sql = "UPDATE sys_user SET username = ?, password = ?, email = ?, phone = ?, status = ?, remark = ? "
                        + "WHERE id = ?";
                affected = executeUpdateRaw(conn, sql,
                        safeStr(entity.getUsername()).trim(),
                        entity.getPassword(),
                        safeStr(entity.getEmail()),
                        safeStr(entity.getPhone()),
                        Integer.valueOf(status),
                        safeStr(entity.getRemark()),
                        entity.getId());
            } else {
                String sql = "UPDATE sys_user SET username = ?, email = ?, phone = ?, status = ?, remark = ? "
                        + "WHERE id = ?";
                affected = executeUpdateRaw(conn, sql,
                        safeStr(entity.getUsername()).trim(),
                        safeStr(entity.getEmail()),
                        safeStr(entity.getPhone()),
                        Integer.valueOf(status),
                        safeStr(entity.getRemark()),
                        entity.getId());
            }
            return Result.ok(Boolean.valueOf(affected > 0), affected > 0 ? "更新用户成功" : "用户不存在");
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<Boolean> deleteById(Integer id) {
        if (id == null) {
            return Result.fail(400, "用户ID不能为空");
        }
        return executeDelete("DELETE FROM sys_user WHERE id = ?", id);
    }

    @Override
    public Result<User> findById(Integer id) {
        if (id == null) {
            return Result.ok(null);
        }
        Connection conn = null;
        try {
            conn = getConnection();
            User u = queryOneRaw(conn, SELECT_COLS + " WHERE id = ?", USER_MAPPER, id);
            if (u != null) {
                List<User> one = new ArrayList<User>();
                one.add(u);
                fillUserRoles(conn, one);
            }
            return Result.ok(u);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    public Result<User> findByUsername(String username) {
        if (!isNotBlank(username)) {
            return Result.ok(null);
        }
        Connection conn = null;
        try {
            conn = getConnection();
            User u = queryOneRaw(conn, SELECT_COLS + " WHERE username = ?", USER_MAPPER, username.trim());
            if (u != null) {
                List<User> one = new ArrayList<User>();
                one.add(u);
                fillUserRoles(conn, one);
            }
            return Result.ok(u);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    public Result<User> findByUsernameAndPassword(String username, String password) {
        if (!isNotBlank(username) || password == null) {
            return Result.ok(null);
        }
        Connection conn = null;
        try {
            conn = getConnection();
            User u = queryOneRaw(conn,
                    SELECT_COLS + " WHERE username = ? AND password = ?",
                    USER_MAPPER,
                    username.trim(),
                    password);
            if (u != null) {
                List<User> one = new ArrayList<User>();
                one.add(u);
                fillUserRoles(conn, one);
            }
            return Result.ok(u);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<List<User>> findAll() {
        Connection conn = null;
        try {
            conn = getConnection();
            List<User> list = queryListRaw(conn, SELECT_COLS + " ORDER BY id ASC", USER_MAPPER);
            fillUserRoles(conn, list);
            maskPasswords(list);
            return Result.ok(list);
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<PageResult<User>> findByPage(String keyword, int pageNum, int pageSize) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        int offset = (pn - 1) * ps;
        String kw = trimKeyword(keyword);

        Connection conn = null;
        try {
            conn = getConnection();
            int total;
            List<User> list;
            if (!kw.isEmpty()) {
                String pattern = "%" + kw + "%";
                String where = " WHERE username LIKE ? OR email LIKE ? OR phone LIKE ? OR remark LIKE ?";
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_user" + where,
                        pattern, pattern, pattern, pattern);
                list = queryListRaw(conn,
                        SELECT_COLS + where + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        USER_MAPPER,
                        pattern, pattern, pattern, pattern, Integer.valueOf(ps), Integer.valueOf(offset));
            } else {
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_user");
                list = queryListRaw(conn,
                        SELECT_COLS + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        USER_MAPPER,
                        Integer.valueOf(ps), Integer.valueOf(offset));
            }
            fillUserRoles(conn, list);
            maskPasswords(list);
            return Result.ok(new PageResult<User>(list, total, pn, ps));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }
}
