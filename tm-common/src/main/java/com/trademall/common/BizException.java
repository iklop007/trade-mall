package com.trademall.common;

import lombok.Getter;

/**
 * 业务异常：由 GlobalExceptionHandler 统一转换为 Result 返回。
 *
 * 微服务约束：Dubbo 异常透传只对「接口方法 throws 中声明的精确异常类」生效，
 * 因此本类必须 final（禁止子类化），跨服务契约方法显式声明 throws BizException。
 */
@Getter
public final class BizException extends RuntimeException {

    private final int code;

    public BizException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    public BizException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
    }
}
