package com.ecust.rights.filter;

import com.ecust.rights.utility.JsonUtil;
import com.ecust.rights.utility.Result;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * 登录会话校验过滤器（映射 /api/*）
 */
public class AuthSessionFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            resp.setStatus(HttpServletResponse.SC_OK);
            return;
        }

        String path = getRequestPath(req);
        if (isPublicPath(path)) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = req.getSession(false);
        Object currentUserId = session == null ? null : session.getAttribute("currentUserId");
        if (!(currentUserId instanceof Integer) || ((Integer) currentUserId).intValue() <= 0) {
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            JsonUtil.writeJson(resp, Result.fail(401, "请先登录"));
            return;
        }

        chain.doFilter(request, response);
    }

    private boolean isPublicPath(String path) {
        if ("/api/login".equals(path) || "/api/logout".equals(path) || "/api/health".equals(path)) {
            return true;
        }
        return "/api/ai".equals(path) || path.startsWith("/api/ai/");
    }

    private String getRequestPath(HttpServletRequest req) {
        String uri = req.getRequestURI();
        String ctx = req.getContextPath();
        if (uri == null) {
            return "";
        }
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            return uri.substring(ctx.length());
        }
        return uri;
    }

    @Override
    public void destroy() {
    }
}
