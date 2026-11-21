package com.examreview.common;

public enum ErrorCode {
    BAD_REQUEST(400, 40000, "请求不正确"),
    UNAUTHORIZED(401, 40100, "请先登录"),
    FORBIDDEN(403, 40300, "没有权限"),
    NOT_FOUND(404, 40400, "内容不存在"),
    CONFLICT(409, 40900, "数据已被更新，请刷新后重试"),
    NEED_ANSWER(422, 42200, "没有已确认的标准答案，不能客观判分"),
    SESSION_EXPIRED(422, 42201, "学习日已结束，请重新进入今日复习"),
    IDEMPOTENCY(409, 40901, "重复提交的内容不一致，或这道题今天已经记过分"),
    AI_UNAVAILABLE(503, 50300, "智能服务不可用"),
    INTERNAL(500, 50000, "服务暂时不可用");

    public final int http;
    public final int code;
    public final String defaultMessage;

    ErrorCode(int http, int code, String defaultMessage) {
        this.http = http;
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
