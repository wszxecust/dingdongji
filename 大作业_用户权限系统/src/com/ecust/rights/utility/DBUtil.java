package com.ecust.rights.utility;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * 数据库连接与初始化工具类（支持 SQLite 开箱即用及配置切换至 MySQL）。
 */
public final class DBUtil {
    private static final String DB_CONFIG_PATH = "config/db.properties";
    private static final String SQLITE_SCHEMA_PATH = "sql/schema_sqlite.sql";

    private static volatile Properties cachedProps;
    private static volatile boolean driverLoaded = false;

    private DBUtil() {
    }

    private static synchronized Properties loadDbProperties() throws SQLException {
        if (cachedProps != null) {
            return cachedProps;
        }
        File file = new File(DB_CONFIG_PATH);
        if (!file.exists()) {
            throw new SQLException("数据库配置文件不存在: " + file.getAbsolutePath());
        }
        Properties props = new Properties();
        InputStreamReader reader = null;
        try {
            reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8);
            props.load(reader);
        } catch (IOException e) {
            throw new SQLException("读取数据库配置文件失败: " + e.getMessage(), e);
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException ignored) {
                }
            }
        }
        cachedProps = props;
        return props;
    }

    private static synchronized void ensureDriverLoaded(String driver) throws SQLException {
        if (driverLoaded) {
            return;
        }
        if (driver == null || driver.trim().isEmpty()) {
            throw new SQLException("未配置 db.driver");
        }
        try {
            Class.forName(driver.trim());
            driverLoaded = true;
        } catch (ClassNotFoundException e) {
            throw new SQLException("加载数据库驱动失败: " + driver, e);
        }
    }

    private static boolean isSqlite(Properties props) {
        String dbType = trimProp(props, "db.type");
        String url = trimProp(props, "db.url");
        if (!dbType.isEmpty()) {
            return "sqlite".equalsIgnoreCase(dbType);
        }
        return url.toLowerCase().startsWith("jdbc:sqlite:");
    }

    private static String trimProp(Properties props, String key) {
        String val = props.getProperty(key);
        return val == null ? "" : val.trim();
    }

    private static void ensureSqliteDataDir(String url) {
        File defaultDir = new File("data");
        if (!defaultDir.exists()) {
            defaultDir.mkdirs();
        }
        String prefix = "jdbc:sqlite:";
        if (url.length() > prefix.length()) {
            String path = url.substring(prefix.length()).trim();
            if (!path.isEmpty() && !":memory:".equalsIgnoreCase(path)) {
                int queryIdx = path.indexOf('?');
                if (queryIdx >= 0) {
                    path = path.substring(0, queryIdx);
                }
                File dbFile = new File(path);
                File parent = dbFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
            }
        }
    }

    public static Connection getConnection() throws SQLException {
        Properties props = loadDbProperties();
        String driver = trimProp(props, "db.driver");
        String url = trimProp(props, "db.url");
        String username = trimProp(props, "db.username");
        String password = trimProp(props, "db.password");

        ensureDriverLoaded(driver);
        boolean sqlite = isSqlite(props);
        if (sqlite) {
            ensureSqliteDataDir(url);
        }

        Connection conn;
        if (username.isEmpty() && password.isEmpty()) {
            conn = DriverManager.getConnection(url);
        } else {
            conn = DriverManager.getConnection(url, username, password);
        }

        if (sqlite) {
            Statement stmt = null;
            try {
                stmt = conn.createStatement();
                stmt.execute("PRAGMA foreign_keys = ON;");
                stmt.execute("PRAGMA busy_timeout = 5000;");
            } catch (SQLException e) {
                try {
                    conn.close();
                } catch (SQLException ignored) {
                }
                throw e;
            } finally {
                if (stmt != null) {
                    try {
                        stmt.close();
                    } catch (SQLException ignored) {
                    }
                }
            }
        }
        return conn;
    }

    public static synchronized void initDatabaseIfNeeded() {
        Connection conn = null;
        try {
            Properties props = loadDbProperties();
            if (!isSqlite(props)) {
                conn = getConnection();
                return;
            }
            List<String> ddlAndPragma = new ArrayList<String>();
            List<String> inserts = new ArrayList<String>();
            parseSqlFile(SQLITE_SCHEMA_PATH, ddlAndPragma, inserts);

            conn = getConnection();
            Statement stmt = null;
            try {
                stmt = conn.createStatement();
                for (String sql : ddlAndPragma) {
                    stmt.execute(sql);
                }

                int userCount = 0;
                ResultSet rs = null;
                try {
                    rs = stmt.executeQuery("SELECT COUNT(*) FROM sys_user");
                    if (rs.next()) {
                        userCount = rs.getInt(1);
                    }
                } finally {
                    if (rs != null) {
                        try {
                            rs.close();
                        } catch (SQLException ignored) {
                        }
                    }
                }

                if (userCount == 0 && !inserts.isEmpty()) {
                    boolean oldAutoCommit = conn.getAutoCommit();
                    conn.setAutoCommit(false);
                    try {
                        for (String sql : inserts) {
                            stmt.execute(sql);
                        }
                        conn.commit();
                    } catch (SQLException e) {
                        try {
                            conn.rollback();
                        } catch (SQLException ignored) {
                        }
                        throw e;
                    } finally {
                        try {
                            conn.setAutoCommit(oldAutoCommit);
                        } catch (SQLException ignored) {
                        }
                    }
                }
            } finally {
                if (stmt != null) {
                    try {
                        stmt.close();
                    } catch (SQLException ignored) {
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("初始化数据库失败: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                try {
                    conn.close();
                } catch (SQLException ignored) {
                }
            }
        }
    }

    private static void parseSqlFile(String path, List<String> ddlAndPragma, List<String> inserts)
            throws IOException {
        File file = new File(path);
        if (!file.exists()) {
            throw new IOException("SQL 初始化脚本不存在: " + file.getAbsolutePath());
        }
        StringBuilder sb = new StringBuilder();
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                sb.append(line).append('\n');
            }
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException ignored) {
                }
            }
        }

        String[] parts = sb.toString().split(";");
        for (String part : parts) {
            String sql = part.trim();
            if (sql.isEmpty()) {
                continue;
            }
            String upper = sql.toUpperCase();
            if (upper.startsWith("INSERT")) {
                inserts.add(sql);
            } else {
                ddlAndPragma.add(sql);
            }
        }
    }
}
