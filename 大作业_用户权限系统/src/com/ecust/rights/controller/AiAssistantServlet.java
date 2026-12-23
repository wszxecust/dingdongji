package com.ecust.rights.controller;

import com.ecust.rights.service.DeepSeekService;
import com.ecust.rights.utility.JsonUtil;
import com.ecust.rights.utility.Result;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

/**
 * DeepSeek 智能助手与作者信息配置接口
 * 映射：/api/ai/*
 */
public class AiAssistantServlet extends HttpServlet {

    private final DeepSeekService deepSeekService = new DeepSeekService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String sub = getSubPath(req, "/api/ai");
        if ("/config".equals(sub)) {
            resp.setStatus(HttpServletResponse.SC_OK);
            JsonUtil.writeJson(resp, Result.ok(deepSeekService.getPublicConfig(), "获取配置成功"));
            return;
        }
        writeFail(resp, 400, "不支持的请求操作：" + sub);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String sub = getSubPath(req, "/api/ai");
        if ("/chat".equals(sub)) {
            Map<String, Object> body = safeReadMap(req);
            if (body == null) {
                writeFail(resp, 400, "请求体 JSON 格式错误");
                return;
            }
            Object qObj = body.get("question");
            String question = qObj == null ? "" : String.valueOf(qObj);
            Map<String, Object> answer = deepSeekService.ask(question);
            resp.setStatus(HttpServletResponse.SC_OK);
            JsonUtil.writeJson(resp, Result.ok(answer, "ok"));
            return;
        }

        if ("/config".equals(sub)) {
            Map<String, Object> body = safeReadMap(req);
            if (body == null) {
                writeFail(resp, 400, "请求体 JSON 格式错误");
                return;
            }
            try {
                Map<String, Object> saved = deepSeekService.saveConfig(body);
                resp.setStatus(HttpServletResponse.SC_OK);
                JsonUtil.writeJson(resp, Result.ok(saved, "配置已保存并即时生效"));
            } catch (Exception e) {
                resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                JsonUtil.writeJson(resp, Result.error(e));
            }
            return;
        }

        writeFail(resp, 400, "不支持的请求操作：" + sub);
    }

    private Map<String, Object> safeReadMap(HttpServletRequest req) {
        try {
            return JsonUtil.readJsonMap(req);
        } catch (Exception e) {
            return null;
        }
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
}
