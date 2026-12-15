package org.example.qkl01.common;

/**
 * 统一接口返回结构，与前端页面使用的 code/message/data 保持一致。
 */
public class Result<T> {

    public static final int SUCCESS_CODE = 200;
    public static final int FAIL_CODE = 201;

    private String message;
    private int code;
    private T data;

    public Result() {
    }

    public Result(int code) {
        this.code = code;
    }

    public Result(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public static Result success(String message) {
        return new Result<>(SUCCESS_CODE, message);
    }

    public static <T> Result<T> success(String message, T data) {
        return new Result<>(SUCCESS_CODE, message, data);
    }

    public static Result success() {
        return new Result<>(SUCCESS_CODE);
    }

    public static Result fail(String message) {
        return new Result<>(FAIL_CODE, message);
    }

    public static <T> Result<T> fail(String message, T data) {
        return new Result<>(FAIL_CODE, message, data);
    }

    public static Result fail() {
        return new Result<>(FAIL_CODE);
    }
}
