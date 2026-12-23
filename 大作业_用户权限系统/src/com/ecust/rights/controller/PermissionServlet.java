package com.ecust.rights.controller;

import com.ecust.rights.service.PermissionService;
import com.ecust.rights.utility.JsonUtil;
import com.ecust.rights.utility.Result;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 权限校验、权限矩阵与业务演示执行接口
 * 映射：/api/permission/*
 */
public class PermissionServlet extends HttpServlet {

    private final PermissionService permissionService = new PermissionService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int currentUserId = getCurrentUserId(req);
        if (currentUserId <= 0) {
            writeFail(resp, 401, "请先登录");
            return;
        }

        String sub = getSubPath(req, "/api/permission");
        if ("/matrix".equals(sub)) {
            Result<List<Map<String, Object>>> res = permissionService.getMatrix();
            writeResult(resp, res);
            return;
        }

        if ("/my".equals(sub)) {
            Result<Map<String, Object>> res = permissionService.getMyPermissions(currentUserId);
            writeResult(resp, res);
            return;
        }

        writeFail(resp, 400, "不支持的请求操作：" + sub);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int currentUserId = getCurrentUserId(req);
        if (currentUserId <= 0) {
            writeFail(resp, 401, "请先登录");
            return;
        }

        String sub = getSubPath(req, "/api/permission");
        if ("/check".equals(sub)) {
            Map<String, Object> body = safeReadMap(req);
            if (body == null) {
                writeFail(resp, 400, "请求体 JSON 格式错误");
                return;
            }
            String menuCode = getString(body, "menuCode");
            String opCode = getString(body, "opCode");
            if (menuCode.isEmpty() || opCode.isEmpty()) {
                writeFail(resp, 400, "menuCode 与 opCode 不能为空");
                return;
            }
            boolean allowed = permissionService.checkPermission(currentUserId, menuCode, opCode);
            if (allowed) {
                resp.setStatus(HttpServletResponse.SC_OK);
                JsonUtil.writeJson(resp, Result.ok(Boolean.TRUE, "权限校验通过"));
            } else {
                resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
                JsonUtil.writeJson(resp, Result.fail(403, "无此权限", Boolean.FALSE));
            }
            return;
        }

        if ("/demo-exec".equals(sub)) {
            Map<String, Object> body = safeReadMap(req);
            if (body == null) {
                writeFail(resp, 400, "请求体 JSON 格式错误");
                return;
            }
            String menuCode = getString(body, "menuCode");
            String opCode = getString(body, "opCode");
            String targetName = getString(body, "targetName");
            String operator = getCurrentUsername(req);
            Result<Map<String, Object>> res = permissionService.demoExec(currentUserId, operator, menuCode, opCode, targetName);
            writeResult(resp, res);
            return;
        }

        writeFail(resp, 400, "不支持的请求操作：" + sub);
    }

    private int getCurrentUserId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return 0;
        }
        Object uid = session.getAttribute("currentUserId");
        return (uid instanceof Integer) ? ((Integer) uid).intValue() : 0;
    }

    private String getCurrentUsername(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return "";
        }
        Object name = session.getAttribute("currentUsername");
        return name == null ? "" : String.valueOf(name);
    }

    private Map<String, Object> safeReadMap(HttpServletRequest req) {
        try {
            return JsonUtil.readJsonMap(req);
        } catch (Exception e) {
            return null;
        }
    }

    private String getString(Map<String, Object> map, String key) {
        Object val = map.get(key);
        return val == null ? "" : String.valueOf(val).trim();
    }

    private String getSubPath(HttpServletRequest req, String prefix) {
        String uri = req.getRequestURI();
        String ctx = req.getContextPath();
        if (uri == null) {
            return "";
        }
        String path = (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) ? uri.substring(ctx.length()) : uri;
        if (path.startsWith(prefix)) {
            return path.substring(prefix.length());
        }
        return path;
    }

    private void writeFail(HttpServletResponse resp, int status, String message) throws IOException {
        resp.setStatus(status);
        JsonUtil.writeJson(resp, Result.fail(status, message));
    }

    private void writeResult(HttpServletResponse resp, Result<?> result) throws IOException {
        if (result.isSuccess()) {
            resp.setStatus(HttpServletResponse.SC_OK);
        } else {
            int code = result.getCode();
            resp.setStatus((code >= 400 && code < 600) ? code : HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
        JsonUtil.writeJson(resp, result);
    }
}
