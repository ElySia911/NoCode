package com.oy.oyaicodemother.common;

import com.oy.oyaicodemother.exception.ErrorCode;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

//每个后端接口都要返回调用码，数据，调用信息等，前端可以根据这些信息进行响应处理，封装一个统一的响应结果类，便于前端对接
@Data
@NoArgsConstructor
public class BaseResponse<T> implements Serializable {
    private int code;

    private T data;

    private String message;

    //传递完整的返回信息用这个
    public BaseResponse(int code, T data, String message) {
        this.code = code;
        this.data = data;
        this.message = message;
    }

    //只需要传递错误码和数据，不需要消息时用这个
    public BaseResponse(int code, T data) {
        this(code, data, null);
    }

    public BaseResponse(ErrorCode errorCode) {
        this(errorCode.getCode(), null, errorCode.getMessage());
    }

}
