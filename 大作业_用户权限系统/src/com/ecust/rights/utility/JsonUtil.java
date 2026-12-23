package com.ecust.rights.utility;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON 序列化、反序列化与请求体解析工具类。
 */
public final class JsonUtil {
    private static final Gson GSON = new GsonBuilder()
            .setDateFormat("yyyy-MM-dd HH:mm:ss")
            .disableHtmlEscaping()
            .create();

    private static final Type MAP_TYPE = new TypeToken<Map<String, Object>>() {
    }.getType();

    private JsonUtil() {
    }

    public static Gson gson() {
        return GSON;
    }

    private static String readRequestString(HttpServletRequest req) throws IOException {
        if (req == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(req.getInputStream(), StandardCharsets.UTF_8));
            char[] buf = new char[1024];
            int len;
            while ((len = reader.read(buf)) != -1) {
                sb.append(buf, 0, len);
            }
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException ignored) {
                }
            }
        }
        return sb.toString();
    }

    public static <T> T readBody(HttpServletRequest req, Class<T> clazz) throws IOException {
        String body = readRequestString(req);
        if (body == null || body.trim().isEmpty()) {
            return null;
        }
        return GSON.fromJson(body, clazz);
    }

    public static Map<String, Object> readJsonMap(HttpServletRequest req) throws IOException {
        String body = readRequestString(req);
        if (body == null || body.trim().isEmpty()) {
            return new HashMap<String, Object>();
        }
        Map<String, Object> map = GSON.fromJson(body, MAP_TYPE);
        return map == null ? new HashMap<String, Object>() : map;
    }

    public static void writeJson(HttpServletResponse resp, Object obj) throws IOException {
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("application/json;charset=UTF-8");
        PrintWriter writer = resp.getWriter();
        writer.write(GSON.toJson(obj));
        writer.flush();
    }

    public static int toInt(Object obj, int def) {
        if (obj == null) {
            return def;
        }
        if (obj instanceof Number) {
            return ((Number) obj).intValue();
        }
        String s = String.valueOf(obj).trim();
        if (s.isEmpty()) {
            return def;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            try {
                return (int) Double.parseDouble(s);
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
    }

    public static List<Integer> toIntList(Object obj) {
        List<Integer> result = new ArrayList<Integer>();
        if (obj == null) {
            return result;
        }
        if (obj instanceof List<?>) {
            List<?> list = (List<?>) obj;
            for (Object item : list) {
                Integer val = parseNullableInt(item);
                if (val != null) {
                    result.add(val);
                }
            }
        } else if (obj instanceof String[]) {
            String[] arr = (String[]) obj;
            for (String item : arr) {
                Integer val = parseNullableInt(item);
                if (val != null) {
                    result.add(val);
                }
            }
        } else if (obj instanceof Object[]) {
            Object[] arr = (Object[]) obj;
            for (Object item : arr) {
                Integer val = parseNullableInt(item);
                if (val != null) {
                    result.add(val);
                }
            }
        }
        return result;
    }

    private static Integer parseNullableInt(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof Number) {
            return Integer.valueOf(((Number) obj).intValue());
        }
        String s = String.valueOf(obj).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(Integer.parseInt(s));
        } catch (NumberFormatException e) {
            try {
                return Integer.valueOf((int) Double.parseDouble(s));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
    }
}
