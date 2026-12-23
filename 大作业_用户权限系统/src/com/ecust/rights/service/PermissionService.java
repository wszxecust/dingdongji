package com.ecust.rights.service;

import com.ecust.rights.dao.MenuOperationDAO;
import com.ecust.rights.dao.RolePermissionDAO;
import com.ecust.rights.utility.Result;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 权限校验、权限矩阵与业务演示执行服务
 */
public class PermissionService {

    private final RolePermissionDAO rolePermissionDAO = new RolePermissionDAO();
    private final MenuOperationDAO menuOperationDAO = new MenuOperationDAO();
    private final LoginService loginService = new LoginService();

    public boolean checkPermission(int userId, String menuCode, String opCode) {
        if (userId <= 0 || menuCode == null || opCode == null) {
            return false;
        }
        String safeMenu = menuCode.trim();
        String safeOp = opCode.trim();
        if (safeMenu.isEmpty() || safeOp.isEmpty()) {
            return false;
        }
        Result<Boolean> res = rolePermissionDAO.hasPermission(userId, safeMenu, safeOp);
        return res.isSuccess() && Boolean.TRUE.equals(res.getValue());
    }

    public Result<List<Map<String, Object>>> getMatrix() {
        return menuOperationDAO.findAllMatrix();
    }

    public Result<Map<String, Object>> getMyPermissions(int userId) {
        return loginService.getCurrentUserProfile(userId);
    }

    public Result<Map<String, Object>> demoExec(int userId, String operator, String menuCode, String opCode, String targetName) {
        String safeMenu = menuCode == null ? "" : menuCode.trim();
        String safeOp = opCode == null ? "" : opCode.trim();
        String safeTarget = (targetName == null || targetName.trim().isEmpty()) ? "未指定目标" : targetName.trim();
        String safeOperator = (operator == null || operator.trim().isEmpty()) ? ("user#" + userId) : operator.trim();

        if (safeMenu.isEmpty() || safeOp.isEmpty()) {
            return Result.fail(400, "menuCode 与 opCode 不能为空");
        }

        if (!checkPermission(userId, safeMenu, safeOp)) {
            return Result.fail(403, "无此权限");
        }

        String executedAt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("menuCode", safeMenu);
        data.put("opCode", safeOp);
        data.put("targetName", safeTarget);
        data.put("executedAt", executedAt);
        data.put("operator", safeOperator);

        String message = "执行成功：已允许执行 [" + safeMenu + ":" + safeOp + "] 操作（目标：" + safeTarget + "）";
        return Result.ok(data, message);
    }
}
