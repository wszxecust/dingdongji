package com.ecust.rights;

import com.ecust.rights.controller.AiAssistantServlet;
import com.ecust.rights.controller.LoginServlet;
import com.ecust.rights.controller.MenuServlet;
import com.ecust.rights.controller.OperationServlet;
import com.ecust.rights.controller.PermissionServlet;
import com.ecust.rights.controller.RoleServlet;
import com.ecust.rights.controller.UserServlet;
import com.ecust.rights.filter.AuthSessionFilter;
import com.ecust.rights.filter.EncodingAndCorsFilter;
import com.ecust.rights.utility.DBUtil;
import org.apache.catalina.Context;
import org.apache.catalina.Wrapper;
import org.apache.catalina.servlets.DefaultServlet;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;

import java.io.File;

/**
 * 通用用户权限系统（RBAC）内嵌 Tomcat 9 启动入口
 */
public class MainApplication {

    private static final int DEFAULT_PORT = 8088;

    public static void main(String[] args) throws Exception {
        int port = parsePort(args);

        File sqliteTmpDir = new File("data/sqlite-tmp");
        if (!sqliteTmpDir.exists()) {
            sqliteTmpDir.mkdirs();
        }
        File tomcatTmpDir = new File("data/tomcat-tmp");
        if (!tomcatTmpDir.exists()) {
            tomcatTmpDir.mkdirs();
        }
        if (System.getProperty("org.sqlite.tmpdir") == null || System.getProperty("org.sqlite.tmpdir").trim().isEmpty()) {
            System.setProperty("org.sqlite.tmpdir", sqliteTmpDir.getAbsolutePath());
        }

        // 初始化数据库表结构与默认演示数据
        DBUtil.initDatabaseIfNeeded();

        File webDir = new File("web");
        if (!webDir.exists() || !webDir.isDirectory()) {
            System.err.println("[WARN] 未找到静态资源目录: " + webDir.getAbsolutePath());
        }

        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(tomcatTmpDir.getAbsolutePath());
        tomcat.setPort(port);
        // Tomcat 9 必须调用 getConnector() 才会初始化默认 HTTP Connector 并绑定端口
        tomcat.getConnector();

        Context ctx = tomcat.addContext("", webDir.getAbsolutePath());
        ctx.setParentClassLoader(MainApplication.class.getClassLoader());
        ctx.addWelcomeFile("login.html");

        // 静态资源默认 Servlet 与常见 MIME 映射
        registerDefaultServletAndMime(ctx);

        // 过滤器注册：编码与 CORS 必须在会话鉴权之前
        registerFilter(ctx, "encodingAndCorsFilter", EncodingAndCorsFilter.class.getName(), "/*");
        registerFilter(ctx, "authSessionFilter", AuthSessionFilter.class.getName(), "/api/*");

        // 业务 Servlet 注册
        registerServlet(ctx, "loginServlet", new LoginServlet(),
                "/api/login", "/api/logout", "/api/me", "/api/health");
        registerServlet(ctx, "userServlet", new UserServlet(), "/api/users/*");
        registerServlet(ctx, "roleServlet", new RoleServlet(), "/api/roles/*");
        registerServlet(ctx, "menuServlet", new MenuServlet(), "/api/menus/*");
        registerServlet(ctx, "operationServlet", new OperationServlet(), "/api/operations/*");
        registerServlet(ctx, "permissionServlet", new PermissionServlet(), "/api/permission/*");
        registerServlet(ctx, "aiAssistantServlet", new AiAssistantServlet(), "/api/ai/*");

        tomcat.start();

        System.out.println("============================================================");
        System.out.println("  通用用户权限系统（RBAC）已启动");
        System.out.println("  访问地址: http://localhost:" + port + "/");
        System.out.println("  健康检查: http://localhost:" + port + "/api/health");
        System.out.println("  静态目录: " + webDir.getAbsolutePath());
        System.out.println("  默认演示账号:");
        System.out.println("    超级管理员: admin     / 123456");
        System.out.println("    权限管理员: permadmin / 123456");
        System.out.println("    普通用户:   zhangsan  / 123456");
        System.out.println("============================================================");

        tomcat.getServer().await();
    }

    private static int parsePort(String[] args) {
        if (args != null && args.length > 0 && args[0] != null) {
            try {
                int p = Integer.parseInt(args[0].trim());
                if (p > 0 && p <= 65535) {
                    return p;
                }
            } catch (NumberFormatException ignored) {
                System.err.println("[WARN] 无效端口参数 '" + args[0] + "'，使用默认端口 " + DEFAULT_PORT);
            }
        }
        return DEFAULT_PORT;
    }

    private static void registerDefaultServletAndMime(Context ctx) {
        Wrapper defaultServlet = Tomcat.addServlet(ctx, "default", new DefaultServlet());
        defaultServlet.setLoadOnStartup(1);
        defaultServlet.addInitParameter("debug", "0");
        defaultServlet.addInitParameter("listings", "false");
        ctx.addServletMappingDecoded("/", "default");

        ctx.addMimeMapping("html", "text/html;charset=UTF-8");
        ctx.addMimeMapping("htm", "text/html;charset=UTF-8");
        ctx.addMimeMapping("css", "text/css;charset=UTF-8");
        ctx.addMimeMapping("js", "application/javascript;charset=UTF-8");
        ctx.addMimeMapping("json", "application/json;charset=UTF-8");
        ctx.addMimeMapping("png", "image/png");
        ctx.addMimeMapping("jpg", "image/jpeg");
        ctx.addMimeMapping("jpeg", "image/jpeg");
        ctx.addMimeMapping("gif", "image/gif");
        ctx.addMimeMapping("svg", "image/svg+xml");
        ctx.addMimeMapping("ico", "image/x-icon");
        ctx.addMimeMapping("woff", "font/woff");
        ctx.addMimeMapping("woff2", "font/woff2");
        ctx.addMimeMapping("ttf", "font/ttf");
        ctx.addMimeMapping("xml", "application/xml;charset=UTF-8");
        ctx.addMimeMapping("txt", "text/plain;charset=UTF-8");
    }

    private static void registerFilter(Context ctx, String filterName, String filterClass, String urlPattern) {
        FilterDef def = new FilterDef();
        def.setFilterName(filterName);
        def.setFilterClass(filterClass);
        ctx.addFilterDef(def);

        FilterMap map = new FilterMap();
        map.setFilterName(filterName);
        map.addURLPattern(urlPattern);
        ctx.addFilterMap(map);
    }

    private static void registerServlet(Context ctx, String servletName, javax.servlet.Servlet servlet, String... patterns) {
        Tomcat.addServlet(ctx, servletName, servlet);
        for (String pattern : patterns) {
            ctx.addServletMappingDecoded(pattern, servletName);
        }
    }
}
