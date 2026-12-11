package stu.admin.board;

/** Separate administrator queries; customer routes and mapper statements stay intact. */
public enum AdminPostKind {
    REVIEW("상품 리뷰"), GOODS_QNA("상품 문의"), QNA("일반 QNA"),
    FAQ("FAQ"), NOTICE("공지사항"), EVENT("이벤트");

    private final String label;
    AdminPostKind(String label) { this.label = label; }
    public String getLabel() { return label; }
    public String getCode() { return name(); }
}
