package com.oy.oyaicodemother.exception;

//为了更加方便根据情况抛出异常，封装一个ThrowUtils，类似断言类，简化抛异常的代码
public class ThrowUtils {

    //条件成立则抛异常（条件，异常）
    public static void throwIf(boolean condition, RuntimeException runtimeException) {
        if (condition) {
            throw runtimeException;
        }
    }

    //条件成立则抛异常（条件，错误码）
    public static void throwIf(boolean condition, ErrorCode errorCode) {
        throwIf(condition, new BusinessException(errorCode));
    }

    //条件成立则抛异常（条件，错误码，错误信息）
    public static void throwIf(boolean condition, ErrorCode errorCode, String message) {
        throwIf(condition, new BusinessException(errorCode, message));
    }

}