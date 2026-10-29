import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.Map;

import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/** Registers built WAR controller types only; no services, DB or request execution. */
public class VerifyMvcMappings {
    public static void main(String[] args) throws Exception {
        String role = args[0];
        // Notice writes are admin-only; comments and post management each add
        // two admin mappings and one controller to the notice-flow baseline.
        int expected = "web".equals(role) ? 98 : 145;
        int expectedControllers = "web".equals(role) ? 16 : 25;
        org.apache.log4j.BasicConfigurator.configure();
        org.apache.log4j.Logger.getRootLogger().setLevel(org.apache.log4j.Level.ERROR);
        GenericWebApplicationContext context = new GenericWebApplicationContext();
        try {
            for (int i = 2; i < args.length; i++) {
                context.registerBeanDefinition(args[i], new RootBeanDefinition(Class.forName(args[i])));
            }
            context.refresh();
            RequestMappingHandlerMapping mapping = new RequestMappingHandlerMapping();
            mapping.setApplicationContext(context);
            mapping.afterPropertiesSet();
            Map<RequestMappingInfo, HandlerMethod> methods = mapping.getHandlerMethods();
            if (args.length - 2 != expectedControllers || methods.size() != expected) {
                throw new AssertionError("Unexpected controllers/mappings: "
                    + (args.length - 2) + "/" + methods.size());
            }
            PrintWriter output = new PrintWriter(new OutputStreamWriter(new FileOutputStream(args[1]), "UTF-8"));
            try {
                for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : methods.entrySet()) {
                    String verbs = "";
                    for (RequestMethod verb : entry.getKey().getMethodsCondition().getMethods()) {
                        verbs += (verbs.length() == 0 ? "" : ",") + verb.name();
                    }
                    if (verbs.length() == 0) verbs = "ANY";
                    for (String path : entry.getKey().getPatternsCondition().getPatterns()) {
                        output.println(role + "\t" + path + "\t" + verbs + "\t"
                            + entry.getValue().getBeanType().getSimpleName() + "."
                            + entry.getValue().getMethod().getName());
                    }
                }
            } finally {
                output.close();
            }
            System.out.println("PASS: " + role + " registered " + methods.size()
                + " mappings from " + expectedControllers + " controllers in its WAR");
        } finally {
            context.close();
        }
    }
}
