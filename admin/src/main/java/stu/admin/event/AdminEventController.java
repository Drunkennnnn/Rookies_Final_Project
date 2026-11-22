package stu.admin.event;

import stu.admin.csrf.AdminCsrfProtected;

import stu.common.login.LoginRequired;

import java.io.PrintWriter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;

import stu.admin.coupon.AdminCouponService;
import static stu.admin.form.AdminFormValues.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import stu.common.common.CommandMap;

@LoginRequired(LoginRequired.Identity.ADMIN)
@Controller
public class AdminEventController {
	
	Logger log = Logger.getLogger(this.getClass());

	// AdminEventService => Resource
    @Resource(name="adminEventOperations")
    private AdminEventOperations eventOperations;

    @Resource(name="eventFileService")
    private EventFileService eventFileService;

	@Resource(name = "adminEventService")
	private AdminEventService adminEventService;
	
	// AdminCouponService => Resource
	@Resource(name = "adminCouponService")
	private AdminCouponService adminCouponService;
	
	// start    Event List View  => http://localhost:8080/adminEventList.do
    @RequestMapping(value="/adminEventList.do",method=RequestMethod.GET)
    public ModelAndView eventList(CommandMap parameters) throws Exception {
        Map<String,Object> query=parameters.getMap();
        String page=value(query,"PAGE_INDEX");
        if (!id(page) || page.length()>6) query.put("PAGE_INDEX","1");
        query.put("PAGE_ROW","20");
        List<Map<String,Object>> rows=adminEventService.formList(query);
        if (rows.isEmpty() && !"1".equals(value(query,"PAGE_INDEX"))) {
            query.put("PAGE_INDEX","1");
            rows=adminEventService.formList(query);
            if (!rows.isEmpty() && rows.get(0).get("TOTAL_COUNT") instanceof Number) {
                long total=((Number)rows.get(0).get("TOTAL_COUNT")).longValue();
                query.put("PAGE_INDEX",Long.toString(Math.max(1,(total+19)/20)));
                rows=adminEventService.formList(query);
            }
        }
        ModelAndView view=new ModelAndView("admin/event_list");
        view.addObject("events",rows); view.addObject("page",Integer.parseInt(value(query,"PAGE_INDEX")));
        view.addObject("hasNext",!rows.isEmpty() && rows.get(0).get("TOTAL_COUNT") instanceof Number &&
            ((Number)rows.get(0).get("TOTAL_COUNT")).longValue()>Integer.parseInt(value(query,"PAGE_INDEX"))*20L);
        view.addObject("query",query); view.addObject("formTitle","이벤트 관리"); return view;
    }
	@RequestMapping(value = "/adminEventList.do", method = RequestMethod.POST)
	public ModelAndView searchEventList(CommandMap commandMap) throws Exception {
		
		ModelAndView mv = new ModelAndView("jsonView");
		List<Map<String, Object>> list = adminEventService.eventList(commandMap.getMap());
		
		mv.addObject("list", list);
		
		if(list.size() > 0) {
			mv.addObject("TOTAL", list.get(0).get("TOTAL_COUNT"));
		}
		else{
			mv.addObject("TOTAL", 0);
		}
		return mv;
	}
	// end
	////////////////////////////////////////////
	
	
	
	// start Event new InsertForm
    @RequestMapping(value="/adminEventWriteForm.do",method=RequestMethod.GET)
    public ModelAndView eventInsertForm() throws Exception {
        List<Map<String,Object>> next=adminEventService.eventNextVal();
        if (next.isEmpty()) throw new IllegalStateException("이벤트 등록 정보를 불러오지 못했습니다.");
        Map<String,Object> form=new HashMap<String,Object>();
        form.put("EVENT_NO",next.get(0).get("EVENT_NO")); form.put("EVENT_DATE",next.get(0).get("TODAY"));
        form.put("EVENT_GUBUN","1"); form.put("TYPE","insert");
        return eventForm(form,null);
    }
	@RequestMapping(value = "/adminEventWrite.do")
	@ResponseBody
	public ModelAndView eventWrite() throws Exception {
		ModelAndView mv = new ModelAndView("jsonView");
		List<Map<String, Object>> list = adminEventService.eventNextVal();
		mv.addObject("list", list);
		return mv;
	}
	// end
	////////////////////////////////////////////
	
	
	
	// startEvent old DetailForm
    @RequestMapping(value="/adminEventDetailForm.do",method={RequestMethod.GET,RequestMethod.POST})
    public ModelAndView eventDetailForm(CommandMap parameters,RedirectAttributes redirect) throws Exception {
        if (!id(parameters.get("EVENT_NO"))) return eventListRedirect(redirect,"이벤트 번호를 확인해 주세요.");
        Map<String,Object> form=adminEventService.formDetail(parameters.getMap());
        if (form==null) return eventListRedirect(redirect,"이벤트가 없거나 삭제되었습니다.");
        form.put("TYPE","modify"); return eventForm(form,null);
    }

	//Event Detail View (이벤트 수정)
	@RequestMapping(value = "/adminEventDetail.do")
	@ResponseBody
	public ModelAndView eventDetail(CommandMap commandMap, HttpServletRequest request) throws Exception {
		
        ModelAndView view=new ModelAndView("jsonView");
        if (!id(commandMap.get("EVENT_NO"))) {
            view.addObject("list",java.util.Collections.emptyList());
            view.addObject("message","이벤트 번호를 확인해 주세요."); return view;
        }
        view.addObject("list",adminEventService.eventDetail(commandMap.getMap())); return view;
    }

	// end
	////////////////////////////////////////////
	
	
    @AdminCsrfProtected
    @RequestMapping(value="/adminEventInU.do",method=RequestMethod.POST)
    public ModelAndView adminEventInU(CommandMap parameters,HttpServletRequest request,HttpServletResponse response,RedirectAttributes redirect) throws Exception {
        Map<String,Object> input=parameters.getMap(); Map<String,String> errors=errors();
        org.springframework.web.multipart.MultipartHttpServletRequest multipart =
            org.springframework.web.util.WebUtils.getNativeRequest(request,org.springframework.web.multipart.MultipartHttpServletRequest.class);
        org.springframework.web.multipart.MultipartFile file = multipart == null ? null : multipart.getFile("eventFile");
        if (eventFileService.hasUpload(file)) {
            try { eventFileService.validateUpload(file); }
            catch (IllegalArgumentException ex) { errors.put("eventFile",ex.getMessage()); }
        }
        String type=value(input,"TYPE");
        if (!"insert".equals(type) && !"modify".equals(type)) errors.put("TYPE","작업 유형을 확인해 주세요.");
        if (!id(input.get("EVENT_NO"))) errors.put("EVENT_NO","이벤트 번호를 확인해 주세요.");
        required(errors,input,"EVENT_TITLE","제목");
        if (!html(input.get("EVENT_CONTENT"))) errors.put("EVENT_CONTENT","이벤트 내용을 입력해 주세요.");
        if (!"0".equals(value(input,"EVENT_GUBUN")) && !"1".equals(value(input,"EVENT_GUBUN"))) errors.put("EVENT_GUBUN","공개 여부를 선택해 주세요.");
        String date=value(input,"EVENT_DATE");
        try {
            if (!date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw new DateTimeParseException("format",date,0);
            if (LocalDate.parse(date).getYear()<1) throw new DateTimeParseException("year",date,0);
        } catch (DateTimeParseException ex) { errors.put("EVENT_DATE","유효한 날짜를 YYYY-MM-DD 형식으로 입력해 주세요."); }
        if ("modify".equals(type) && id(input.get("EVENT_NO")) && adminEventService.formDetail(input)==null)
            errors.put("EVENT_NO","이벤트가 없거나 삭제되었습니다.");
        if ("insert".equals(type) && id(input.get("EVENT_NO")) && adminEventService.formDetail(input)!=null)
            errors.put("EVENT_NO","이미 사용 중인 이벤트 번호입니다. 목록에서 새 등록 화면을 열어 주세요.");
        // Preserve the existing rule: at most one root /couponSave.do link.
        Matcher links=Pattern.compile("<a\\b[^>]*?\\bhref\\s*=\\s*([\"'])(/couponSave\\.do\\?COUPON_NO=([^\"']*))\\1",Pattern.CASE_INSENSITIVE).matcher(value(input,"EVENT_CONTENT"));
        int count=0; String coupon="";
        while (links.find()) { count++; coupon=links.group(3).replace("&amp;","&").split("&",2)[0]; }
        if (count>1) errors.put("EVENT_CONTENT","쿠폰 URL 링크는 1개만 설정할 수 있습니다.");
        else if (count==1) {
            if (!id(coupon)) errors.put("EVENT_CONTENT","쿠폰 번호를 확인해 주세요.");
            else {
                Map<String,Object> lookup=new HashMap<String,Object>(); lookup.put("COUPON_NO",coupon);
                String state=adminCouponService.coupon_state(lookup);
                if (state==null) errors.put("EVENT_CONTENT","쿠폰 정보를 찾을 수 없습니다.");
                else if ("end".equals(state) && !"0".equals(value(input,"EVENT_GUBUN")))
                    errors.put("EVENT_CONTENT","공개 이벤트에는 종료된 쿠폰을 연결할 수 없습니다.");
            }
        }
        if (!errors.isEmpty()) return eventForm(input,errors);
        try { eventOperations.save(input,request,file); }
        catch (IllegalArgumentException ex) { errors.put("EVENT_NO",ex.getMessage()); return eventForm(input,errors); }
        catch (java.io.IOException ex) {
            errors.put("eventFile",ex instanceof EventSharedStorage.UnavailableException
                ? ex.getMessage() : "이벤트 파일 저장소 오류로 저장하지 못했습니다. 쓰기 권한을 확인하고 파일을 다시 선택해 주세요.");
            ModelAndView failed=eventForm(input,errors);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return failed;
        }
        redirect.addFlashAttribute("message","이벤트를 저장했습니다.");
        redirect.addAttribute("EVENT_NO",input.get("EVENT_NO"));
        return new ModelAndView("redirect:/adminEventDetailForm.do");
    }
    private ModelAndView eventForm(Map<String,Object> input,Map<String,String> errors) throws Exception {
        ModelAndView view=new ModelAndView("admin/event_form");
        boolean modify="modify".equals(value(input,"TYPE"));
        view.addObject("form",input); view.addObject("modify",modify); view.addObject("errors",errors);
        view.addObject("formTitle",modify?"이벤트 수정":"이벤트 등록");
        if (modify && id(input.get("EVENT_NO"))) view.addObject("eventFiles",eventFileService.list(input,true));
        return view;
    }
    private ModelAndView eventListRedirect(RedirectAttributes redirect,String message) {
        redirect.addFlashAttribute("message",message); return new ModelAndView("redirect:/adminEventList.do");
    }

    @RequestMapping(value="/adminEventAttachmentUpload.do", method=RequestMethod.POST)
    public ModelAndView uploadEventAttachment(CommandMap parameters,
            @RequestParam("eventFile") org.springframework.web.multipart.MultipartFile file,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirect) throws Exception {
        try {
            eventFileService.upload(parameters.get("EVENT_NO"), file);
            redirect.addFlashAttribute("eventFileMessage", "첨부파일을 등록했습니다.");
        } catch (IllegalArgumentException error) {
            return eventListRedirect(redirect,error.getMessage());
        } catch (java.io.IOException error) {
            redirect.addFlashAttribute("eventFileMessage",error instanceof EventSharedStorage.UnavailableException
                ? error.getMessage() : "이벤트 파일 저장소 오류로 첨부파일을 등록하지 못했습니다.");
        }
        ModelAndView view = new ModelAndView("redirect:/adminEventDetailForm.do");
        view.addObject("EVENT_NO", parameters.get("EVENT_NO"));
        view.addObject("TYPE", "modify");
        return view;
    }

    @stu.admin.login.AdminDeletePasswordRequired
    @stu.admin.csrf.AdminCsrfProtected
    @RequestMapping(value="/adminEventDelete.do",method=RequestMethod.POST)
    public ModelAndView deleteEvent(CommandMap parameters,RedirectAttributes redirect) {
        String message;
        try { message=eventOperations.delete(parameters.get("EVENT_NO")).getMessage(); }
        catch (IllegalArgumentException ex) { message="이벤트 번호를 확인해 주세요."; }
        catch (org.springframework.dao.DataIntegrityViolationException ex) {
            message="연결된 기록이 있어 이벤트를 삭제하지 못했습니다. 연결 기록을 먼저 확인해 주세요.";
        } catch (org.springframework.dao.DataAccessException | org.springframework.transaction.TransactionException ex) {
            message="DB 오류로 삭제 결과를 확인하지 못했습니다. 목록과 DB 상태를 확인해 주세요.";
        } catch (IllegalStateException ex) { message="삭제 건수가 일치하지 않아 DB 변경을 취소했습니다."; }
        for (String key:new String[]{"PAGE_INDEX","view_type","searchOption","keyword"})
            if (parameters.get(key)!=null) redirect.addAttribute(key,parameters.get(key));
        return eventListRedirect(redirect,message);
    }

    @RequestMapping(value="/adminEventAttachmentDownload.do", method=RequestMethod.GET)
    public void downloadEventAttachment(CommandMap parameters, HttpServletResponse response) throws Exception {
        eventFileService.download(parameters.getMap(), true, response);
    }
}
