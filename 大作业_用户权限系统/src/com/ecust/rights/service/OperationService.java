package com.ecust.rights.service;

import com.ecust.rights.dao.OperationDAO;
import com.ecust.rights.model.Operation;
import com.ecust.rights.utility.PageResult;
import com.ecust.rights.utility.Result;

/**
 * 操作（按钮）管理业务服务
 */
public class OperationService {

    private final OperationDAO operationDAO = new OperationDAO();

    public Result<PageResult<Operation>> findByPage(String keyword, int pageNum, int pageSize) {
        int safePageNum = pageNum <= 0 ? 1 : pageNum;
        int safePageSize = pageSize <= 0 ? 20 : Math.min(pageSize, 100);
        return operationDAO.findByPage(keyword == null ? "" : keyword.trim(), safePageNum, safePageSize);
    }

    public Result<Operation> addOperation(Operation op) {
        if (op == null) {
            return Result.fail(400, "操作信息不能为空");
        }
        String name = trimToEmpty(op.getName());
        String code = trimToEmpty(op.getCode());
        if (name.isEmpty()) {
            return Result.fail(400, "操作名称不能为空");
        }
        if (code.isEmpty()) {
            return Result.fail(400, "操作编码不能为空");
        }
        op.setName(name);
        op.setCode(code);
        op.setDescription(trimToEmpty(op.getDescription()));

        Result<Operation> byCode = operationDAO.findByCode(code);
        if (!byCode.isSuccess()) {
            return Result.fail(byCode.getCode() >= 400 ? byCode.getCode() : 500, byCode.getMessage());
        }
        if (byCode.getValue() != null) {
            return Result.fail(400, "操作编码已存在：" + code);
        }

        Result<Operation> saveRes = operationDAO.save(op);
        if (saveRes.isSuccess() && saveRes.getValue() != null) {
            return Result.ok(saveRes.getValue(), "新增操作成功");
        }
        return saveRes;
    }

    public Result<Boolean> updateOperation(Operation op) {
        if (op == null || op.getId() == null || op.getId().intValue() <= 0) {
            return Result.fail(400, "操作 ID 无效");
        }
        int opId = op.getId().intValue();

        Result<Operation> existingRes = operationDAO.findById(opId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        Operation existing = existingRes.getValue();
        if (existing == null) {
            return Result.fail(400, "操作不存在");
        }

        String name = trimToEmpty(op.getName());
        String code = trimToEmpty(op.getCode());
        if (name.isEmpty()) {
            return Result.fail(400, "操作名称不能为空");
        }
        if (code.isEmpty()) {
            code = trimToEmpty(existing.getCode());
        }
        op.setName(name);
        op.setCode(code);
        op.setDescription(op.getDescription() == null ? existing.getDescription() : trimToEmpty(op.getDescription()));

        if (!code.equals(existing.getCode())) {
            Result<Operation> byCode = operationDAO.findByCode(code);
            if (!byCode.isSuccess()) {
                return Result.fail(byCode.getCode() >= 400 ? byCode.getCode() : 500, byCode.getMessage());
            }
            if (byCode.getValue() != null && byCode.getValue().getId() != null
                    && byCode.getValue().getId().intValue() != opId) {
                return Result.fail(400, "操作编码已存在：" + code);
            }
        }

        Result<Boolean> updateRes = operationDAO.update(op);
        if (updateRes.isSuccess()) {
            return Result.ok(Boolean.TRUE, "修改操作成功");
        }
        return updateRes;
    }

    public Result<Boolean> deleteOperation(int opId) {
        if (opId <= 0) {
            return Result.fail(400, "操作 ID 无效");
        }
        Result<Operation> existingRes = operationDAO.findById(opId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        if (existingRes.getValue() == null) {
            return Result.fail(400, "操作不存在");
        }
        return operationDAO.deleteById(opId);
    }

    private String trimToEmpty(String s) {
        return s == null ? "" : s.trim();
    }
}
