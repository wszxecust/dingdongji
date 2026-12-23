package com.ecust.rights.dao;

import com.ecust.rights.model.Operation;
import com.ecust.rights.utility.PageResult;
import com.ecust.rights.utility.Result;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * 操作（按钮）数据访问对象。
 */
public class OperationDAO extends BaseDAO<Operation, Integer> {

    private static final String SELECT_COLS =
            "SELECT id, name, code, description FROM sys_operation";

    private static final RowMapper<Operation> OP_MAPPER = new RowMapper<Operation>() {
        @Override
        public Operation map(ResultSet rs) throws SQLException {
            Operation op = new Operation();
            op.setId(Integer.valueOf(rs.getInt("id")));
            op.setName(rs.getString("name"));
            op.setCode(rs.getString("code"));
            op.setDescription(rs.getString("description"));
            return op;
        }
    };

    @Override
    public Result<Operation> save(Operation entity) {
        if (entity == null) {
            return Result.fail(400, "操作数据不能为空");
        }
        String sql = "INSERT INTO sys_operation (name, code, description) VALUES (?, ?, ?)";
        Result<Integer> idRes = executeInsertReturnId(sql,
                safeStr(entity.getName()).trim(),
                safeStr(entity.getCode()).trim(),
                safeStr(entity.getDescription()));
        if (!idRes.success) {
            Result<Operation> err = Result.fail(idRes.code, idRes.message);
            err.exception = idRes.exception;
            return err;
        }
        entity.setId(idRes.value);
        return Result.ok(entity, "新增操作成功");
    }

    @Override
    public Result<Boolean> update(Operation entity) {
        if (entity == null || entity.getId() == null) {
            return Result.fail(400, "操作ID不能为空");
        }
        Connection conn = null;
        try {
            conn = getConnection();
            String sql = "UPDATE sys_operation SET name = ?, code = ?, description = ? WHERE id = ?";
            int affected = executeUpdateRaw(conn, sql,
                    safeStr(entity.getName()).trim(),
                    safeStr(entity.getCode()).trim(),
                    safeStr(entity.getDescription()),
                    entity.getId());
            return Result.ok(Boolean.valueOf(affected > 0), affected > 0 ? "更新操作成功" : "操作不存在");
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }

    @Override
    public Result<Boolean> deleteById(Integer id) {
        if (id == null) {
            return Result.fail(400, "操作ID不能为空");
        }
        return executeDelete("DELETE FROM sys_operation WHERE id = ?", id);
    }

    @Override
    public Result<Operation> findById(Integer id) {
        if (id == null) {
            return Result.ok(null);
        }
        return queryOne(SELECT_COLS + " WHERE id = ?", OP_MAPPER, id);
    }

    public Result<Operation> findByCode(String code) {
        if (!isNotBlank(code)) {
            return Result.ok(null);
        }
        return queryOne(SELECT_COLS + " WHERE code = ?", OP_MAPPER, code.trim());
    }

    @Override
    public Result<List<Operation>> findAll() {
        return queryList(SELECT_COLS + " ORDER BY id ASC", OP_MAPPER);
    }

    @Override
    public Result<PageResult<Operation>> findByPage(String keyword, int pageNum, int pageSize) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        int offset = (pn - 1) * ps;
        String kw = trimKeyword(keyword);

        Connection conn = null;
        try {
            conn = getConnection();
            int total;
            List<Operation> list;
            if (!kw.isEmpty()) {
                String pattern = "%" + kw + "%";
                String where = " WHERE name LIKE ? OR code LIKE ? OR description LIKE ?";
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_operation" + where,
                        pattern, pattern, pattern);
                list = queryListRaw(conn,
                        SELECT_COLS + where + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        OP_MAPPER,
                        pattern, pattern, pattern, Integer.valueOf(ps), Integer.valueOf(offset));
            } else {
                total = queryIntRaw(conn, "SELECT COUNT(*) FROM sys_operation");
                list = queryListRaw(conn,
                        SELECT_COLS + " ORDER BY id ASC LIMIT ? OFFSET ?",
                        OP_MAPPER,
                        Integer.valueOf(ps), Integer.valueOf(offset));
            }
            return Result.ok(new PageResult<Operation>(list, total, pn, ps));
        } catch (Exception e) {
            return Result.error(e);
        } finally {
            closeQuietly(conn);
        }
    }
}
