package com.ecust.rights.dao;

import com.ecust.rights.utility.DBUtil;
import com.ecust.rights.utility.Result;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * 通用 DAO 基类，封装 JDBC 连接管理、参数绑定、资源释放及异常处理模板。
 */
public abstract class BaseDAO<T, TID> implements IDAO<T, TID> {

    protected interface RowMapper<R> {
        R map(ResultSet rs) throws SQLException;
    }

    protected Connection getConnection() throws SQLException {
        return DBUtil.getConnection();
    }

    protected void bindParams(PreparedStatement ps, Object... params) throws SQLException {
        if (params == null) {
            return;
        }
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }

    protected void closeQuietly(AutoCloseable... resources) {
        if (resources == null) {
            return;
        }
        for (AutoCloseable res : resources) {
            if (res != null) {
                try {
                    res.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    protected void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
        }
    }

    protected String safeStr(String s) {
        return s == null ? "" : s;
    }

    protected String trimKeyword(String keyword) {
        return keyword == null ? "" : keyword.trim();
    }

    protected boolean isNotBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    protected int normalizePageNum(int pageNum) {
        return pageNum < 1 ? 1 : pageNum;
    }

    protected int normalizePageSize(int pageSize) {
        return pageSize < 1 ? 10 : pageSize;
    }

    protected int getGeneratedId(PreparedStatement ps) throws SQLException {
        ResultSet rs = null;
        try {
            rs = ps.getGeneratedKeys();
            if (rs.next()) {
                return rs.getInt(1);
            }
            return -1;
        } finally {
            closeQuietly(rs);
        }
    }

    protected <R> List<R> queryListRaw(Connection conn, String sql, RowMapper<R> mapper, Object... params)
            throws SQLException {
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<R> list = new ArrayList<R>();
        try {
            ps = conn.prepareStatement(sql);
            bindParams(ps, params);
            rs = ps.executeQuery();
            while (rs.next()) {
                list.add(mapper.map(rs));
            }
            return list;
        } finally {
            closeQuietly(rs, ps);
        }
    }

    protected <R> Result<List<R>> queryList(String sql, RowMapper<R> mapper, Object... params) {
        Connection conn = null;
        try {
            conn = getConnection();
            return Result.ok(queryListRaw(conn, sql, mapper, params));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    protected <R> R queryOneRaw(Connection conn, String sql, RowMapper<R> mapper, Object... params)
            throws SQLException {
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement(sql);
            bindParams(ps, params);
            rs = ps.executeQuery();
            if (rs.next()) {
                return mapper.map(rs);
            }
            return null;
        } finally {
            closeQuietly(rs, ps);
        }
    }

    protected <R> Result<R> queryOne(String sql, RowMapper<R> mapper, Object... params) {
        Connection conn = null;
        try {
            conn = getConnection();
            return Result.ok(queryOneRaw(conn, sql, mapper, params));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    protected int queryIntRaw(Connection conn, String sql, Object... params) throws SQLException {
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement(sql);
            bindParams(ps, params);
            rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
            return 0;
        } finally {
            closeQuietly(rs, ps);
        }
    }

    protected Result<Integer> queryInt(String sql, Object... params) {
        Connection conn = null;
        try {
            conn = getConnection();
            return Result.ok(Integer.valueOf(queryIntRaw(conn, sql, params)));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    protected int executeUpdateRaw(Connection conn, String sql, Object... params) throws SQLException {
        PreparedStatement ps = null;
        try {
            ps = conn.prepareStatement(sql);
            bindParams(ps, params);
            return ps.executeUpdate();
        } finally {
            closeQuietly(ps);
        }
    }

    protected Result<Boolean> executeDelete(String sql, Object... params) {
        Connection conn = null;
        try {
            conn = getConnection();
            int affected = executeUpdateRaw(conn, sql, params);
            return Result.ok(Boolean.valueOf(affected > 0));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    protected Result<Integer> executeInsertReturnId(String sql, Object... params) {
        Connection conn = null;
        PreparedStatement ps = null;
        try {
            conn = getConnection();
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            bindParams(ps, params);
            ps.executeUpdate();
            return Result.ok(Integer.valueOf(getGeneratedId(ps)));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(ps, conn);
        }
    }
}
