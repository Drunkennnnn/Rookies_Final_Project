package stu.admin.event;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Service;

import stu.admin.coupon.AdminCouponDao;

@Service("adminEventService")
public class AdminEventServiceImpl implements AdminEventService{
	
	// AdminEventDao => Resource
	@Resource(name="adminEventDao")
	private AdminEventDao adminEventDao;

	// 관리자 이벤트 리스트
	@Override
	public List<Map<String, Object>> eventList(Map<String, Object> map)
	throws Exception {
		return adminEventDao.eventList(map);
	}
	
	// 관리자 이벤트 상세
	@Override
	public List<Map<String, Object>> eventDetail(Map<String, Object> map)
	throws Exception {
		return adminEventDao.eventDetail(map);
	}
	
	// 관리자 이벤트 신규 등록시 오늘날짜, nextval 키 값
	@Override
	public List<Map<String, Object>> eventNextVal() throws Exception {
		return adminEventDao.eventNextVal();
	}
	
	// 이벤트 등록/수정처리
	public void adminEventInU(Map<String, Object> map, HttpServletRequest request) throws Exception {
	
        String content = (String) map.get("EVENT_CONTENT");
        String type = (String) map.get("TYPE");
        map.put("EVENT_THUMBNAIL", eventThumbnail(content));
		
		if ("insert".equals(type)) {
			adminEventDao.eventInsert(map);
		} else {
			if (adminEventDao.eventUpdate(map) != 1) throw new IllegalArgumentException("이벤트가 없거나 삭제되었습니다.");
		}
	}

	// 메인 이벤트 리스트
	@Override
	public List<Map<String, Object>> common_eventList(Map<String, Object> map) throws Exception {
		//종료된 쿠폰이 등록된 경우 자동으로 비공개 처리하는 기능..
		adminEventDao.auto_update();
		return adminEventDao.common_eventList(map);
	}
	
	// 메인 이벤트 상세
	public List<Map<String, Object>> common_eventDetail(Map<String, Object> map) throws Exception {
		return adminEventDao.common_eventDetail(map);
	}
	
	

    private String eventThumbnail(String content) {
        if (content == null) return "";
        java.util.regex.Matcher images = java.util.regex.Pattern.compile(
                "<img\\b[^>]*\\bsrc\\s*=\\s*([\"'])(.*?)\\1",
                java.util.regex.Pattern.CASE_INSENSITIVE).matcher(content);
        while (images.find()) {
            String source = images.group(2).replace("&amp;", "&");
            try {
                String path = java.net.URI.create(source).getPath();
                if (path == null) continue;
                int marker = path.indexOf("/file/");
                if (marker >= 0 && marker + 6 < path.length()) {
                    return path.substring(marker + 6);
                }
            } catch (IllegalArgumentException ignored) {
                // Ignore an invalid image URL and examine the next image.
            }
        }
        return "";
    }
    @Override
    public Map<String,Object> formDetail(Map<String,Object> parameters) { return adminEventDao.formDetail(parameters); }
    @Override
    public List<Map<String,Object>> formList(Map<String,Object> parameters) { return adminEventDao.formList(parameters); }
}
