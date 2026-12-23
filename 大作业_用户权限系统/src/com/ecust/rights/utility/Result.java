package com.ecust.rights.utility;

/**
 * 统一响应结果封装类。
 */
public class Result<T> {
    public boolean success;
    public int code;
    public String message;
    public T value;
    public String exception;

    public Result() {
    }

    public static <T> Result<T> ok(T value) {
        return ok(value, "操作成功");
    }

    public static <T> Result<T> ok(T value, String message) {
        Result<T> r = new Result<T>();
        r.success = true;
        r.code = 200;
        r.message = message;
        r.value = value;
        r.exception = null;
        return r;
    }

    public static <T> Result<T> fail(int code, String message) {
        return fail(code, message, null);
    }

    public static <T> Result<T> fail(int code, String message, T value) {
        Result<T> r = new Result<T>();
        r.success = false;
        r.code = code;
        r.message = message;
        r.value = value;
        r.exception = null;
        return r;
    }

    public static <T> Result<T> error(Exception e) {
        Result<T> r = new Result<T>();
        r.success = false;
        r.code = 500;
        if (e != null) {
            r.message = e.getMessage();
            r.exception = e.getClass().getName() + ": " + e.getMessage();
        } else {
            r.message = "系统内部错误";
            r.exception = "";
        }
        r.value = null;
        return r;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getValue() {
        return value;
    }

    public void setValue(T value) {
        this.value = value;
    }

    public String getException() {
        return exception;
    }

    public void setException(String exception) {
        this.exception = exception;
    }
}
