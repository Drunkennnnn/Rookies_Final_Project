package stu.admin.main;

public enum OrderProcessingResult {
    UPDATED("주문 상태가 변경되었습니다."),
    ALREADY_PROCESSED("이미 처리된 요청입니다."),
    CONFLICT("주문 상태가 변경되었습니다. 최신 상태를 확인해 주세요."),
    INVALID_INPUT("주문번호·상태와 송장번호(1~20바이트)를 확인해 주세요."),
    NOT_FOUND("주문을 찾을 수 없습니다."),
    FAILED("처리 중 오류가 발생했습니다. 상태를 다시 조회해 주세요.");

    private final String message;
    OrderProcessingResult(String message) { this.message = message; }
    public String getMessage() { return message; }
}
