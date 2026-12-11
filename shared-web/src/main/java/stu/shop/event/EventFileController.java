package stu.shop.event;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import stu.admin.event.EventFileService;
import stu.common.common.CommandMap;

@Controller
public class EventFileController {
    @Resource(name="eventFileService") private EventFileService eventFileService;

    @RequestMapping(value="/event/downloadFile.do", method=RequestMethod.GET)
    public void download(CommandMap parameters, HttpServletResponse response) throws Exception {
        // [FD 조치] 사용자가 보낸 파일 경로(file)는 받지 않음 -> EVENT_NO/FILE_NO로 DB에 저장된 경로로만 다운로드
        java.util.Map<String,Object> input = parameters.getMap();
        input.remove("file");
        eventFileService.download(input, false, response);
    }
}
