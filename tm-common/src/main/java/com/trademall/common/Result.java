package com.trademall.common;

import lombok.Data;
import org.slf4j.MDC;

/**
 * 统一响应体：所有接口返回 {code, message, data, traceId}
 * traceId 贯穿全链路日志，用于线上问题定位（配合 SkyWalking 类全链路追踪）
 */
@Data
public class Result<T> {

    private int code;
    private String message;
    private T data;
    private String traceId;
    private long timestamp = System.currentTimeMillis();

    public static <T> Result<T> ok() {
        return build(ResultCode.SUCCESS, null);
    }

    public static <T> Result<T> ok(T data) {
        return build(ResultCode.SUCCESS, data);
    }

    public static <T> Result<T> fail(ResultCode resultCode) {
        return build(resultCode, null);
    }

    public static <T> Result<T> fail(ResultCode resultCode, String message) {
        Result<T> r = build(resultCode, null);
        r.setMessage(message);
        return r;
    }

    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.setCode(code);
        r.setMessage(message);
        r.setTraceId(MDC.get("traceId"));
        return r;
    }

    private static <T> Result<T> build(ResultCode resultCode, T data) {
        Result<T> r = new Result<>();
        r.setCode(resultCode.getCode());
        r.setMessage(resultCode.getMessage());
        r.setData(data);
        r.setTraceId(MDC.get("traceId"));
        return r;
    }
}
