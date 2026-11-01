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
        eventFileService.download(parameters.getMap(), false, response);
    }
}
