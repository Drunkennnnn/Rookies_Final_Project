import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Registers controller types only; does not configure services or execute requests. */
public class VerifyMvcMappings {
    public static void main(String[] controllerNames) throws Exception {
        org.apache.log4j.BasicConfigurator.configure();
        org.apache.log4j.Logger.getRootLogger().setLevel(org.apache.log4j.Level.ERROR);
        GenericWebApplicationContext context = new GenericWebApplicationContext();
        try {
            for (String name : controllerNames) {
                context.registerBeanDefinition(name, new RootBeanDefinition(Class.forName(name)));
            }
            context.refresh();
            RequestMappingHandlerMapping mapping = new RequestMappingHandlerMapping();
            mapping.setApplicationContext(context);
            mapping.afterPropertiesSet();
            Map<RequestMappingInfo, HandlerMethod> methods = mapping.getHandlerMethods();
            if (controllerNames.length != 22 || methods.size() != 137) {
                throw new AssertionError("Unexpected controllers/mappings: "
                    + controllerNames.length + "/" + methods.size());
            }
            Map<String, Integer> moved = new HashMap<String, Integer>();
            for (HandlerMethod handler : methods.values()) {
                String name = handler.getBeanType().getSimpleName();
                moved.put(name, moved.containsKey(name) ? moved.get(name) + 1 : 1);
            }
            String[] names = {"EventController", "CouponController", "AdminServerController",
                "AdminNoticeController", "AdminFaqController", "AdminGoodsController"};
            int[] counts = {4, 1, 1, 5, 5, 4};
            for (int i = 0; i < names.length; i++) {
                if (!Integer.valueOf(counts[i]).equals(moved.get(names[i]))) {
                    throw new AssertionError("Unexpected mapping count for " + names[i]);
                }
            }
            System.out.println("PASS: Spring MVC registered 137 mappings from 22 controllers");
            System.out.println("PASS: all six extracted controllers registered expected handlers");
        } finally {
            context.close();
        }
    }
}
