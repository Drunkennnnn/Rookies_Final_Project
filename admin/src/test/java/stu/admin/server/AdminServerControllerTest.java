package stu.admin.server;

import static org.junit.Assert.*;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.junit.Test;
import org.springframework.web.servlet.ModelAndView;

public class AdminServerControllerTest {
    private static class Controller extends AdminServerController {
        int calls;
        boolean denied;
        @Override protected String readStatus() {
            calls++;
            if (denied) throw new SecurityException("internal JVM details");
            return super.readStatus();
        }
    }

    private ModelAndView request(Controller controller, final int[] status, final String... checks) {
        HttpServletRequest req = (HttpServletRequest) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> "getParameterValues".equals(method.getName()) ? checks : null);
        HttpServletResponse resp = (HttpServletResponse) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{HttpServletResponse.class},
                (proxy, method, args) -> {
                    if ("setStatus".equals(method.getName())) status[0] = (Integer) args[0];
                    return null;
                });
        return controller.command(new ModelAndView(), req, resp);
    }

    @Test public void initialPageDoesNotReadStatus() {
        Controller controller = new Controller();
        ModelAndView mv = request(controller, new int[]{200}, (String[]) null);
        assertEquals("admin/server", mv.getViewName());
        assertEquals("", mv.getModel().get("out"));
        assertEquals(0, controller.calls);
    }

    @Test public void rejectsCommandsAndDuplicateParametersBeforeReadingStatus() {
        for (String[] input : new String[][]{
                {""}, {"echo lab"}, {"status; echo lab"}, {"status & echo lab"},
                {"/bin/bash -c whoami"}, {"cmd.exe /c whoami"}, {"STATUS"}, {" status"},
                {"status", "echo lab"}, {"status", "status"}}) {
            Controller controller = new Controller();
            int[] status = {200};
            request(controller, status, input);
            assertEquals(Arrays.toString(input), 400, status[0]);
            assertEquals(0, controller.calls);
        }
    }

    @Test public void statusActionReturnsActualLocalJvmMetrics() {
        Controller controller = new Controller();
        int[] status = {200};
        ModelAndView mv = request(controller, status, "status");
        String text = mv.getModel().get("out").toString();
        assertEquals("admin/server", mv.getViewName());
        assertEquals(200, status[0]);
        assertEquals(1, controller.calls);
        assertTrue(text.contains("관리자 애플리케이션: 응답 중"));
        assertTrue(text.contains("현재 요청을 처리하는 관리자 Tomcat JVM"));
        assertTrue(text.matches("(?s).*JVM 가동 시간: [0-9]+일 [0-9]{2}시간 [0-9]{2}분 [0-9]{2}초.*"));
        assertTrue(text.matches("(?s).*JVM 힙 메모리 사용량: [0-9]+\\.[0-9] MiB.*"));
        assertTrue(text.contains("JVM 힙 메모리 할당량: "));
        assertTrue(text.contains("JVM 힙 메모리 최대값: "));
        assertFalse(text.contains("kubectl"));
    }

    @Test public void deniedJvmAccessReturns503WithoutInternalDetails() {
        Controller controller = new Controller();
        controller.denied = true;
        int[] status = {200};
        String text = request(controller, status, "status").getModel().get("out").toString();
        assertEquals(503, status[0]);
        assertFalse(text.contains("internal JVM details"));
        assertTrue(text.contains("JVM 상태 조회 권한"));
    }
}