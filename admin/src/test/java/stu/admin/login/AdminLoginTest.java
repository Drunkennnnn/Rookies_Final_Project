package stu.admin.login;

import static org.junit.Assert.*;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.util.*;
import javax.servlet.http.*;
import javax.sql.DataSource;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.beans.factory.xml.XmlBeanDefinitionReader;
import org.springframework.beans.factory.annotation.AutowiredAnnotationBeanPostProcessor;
import org.springframework.context.annotation.CommonAnnotationBeanPostProcessor;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.mapping.BoundSql;
import stu.common.dao.AbstractDao;

/** Synthetic credentials and a DAO double; no Oracle or external services. */
public class AdminLoginTest {
    private AdminLoginController controller;
    private AdminLoginServiceImpl service;
    private FakeDAO dao;
    private Map<String, Object> attributes;
    private HttpSession session;
    private String password;
    private int queries;

    @Before public void setup() throws Exception {
        password = UUID.randomUUID().toString();
        dao = new FakeDAO();
        service = new AdminLoginServiceImpl();
        inject(service, "adminAccountDAO", dao);
        controller = new AdminLoginController();
        inject(controller, "adminLoginService", service);
        attributes = new HashMap<String, Object>();
        attributes.put("SESSION_NO", 17);
        attributes.put("SESSION_ID", "synthetic_customer");
        attributes.put("SESSION_NAME", "고객");
        attributes.put("joinCode", "preserved");
        session = (HttpSession) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{HttpSession.class}, new InvocationHandler() {
                public Object invoke(Object proxy, Method method, Object[] args) {
                    String name = method.getName();
                    if (name.equals("setAttribute")) { attributes.put((String)args[0], args[1]); return null; }
                    if (name.equals("removeAttribute")) { attributes.remove(args[0]); return null; }
                    if (name.equals("getAttribute")) return attributes.get(args[0]);
                    if (name.equals("getId")) return "unchanged-session";
                    if (name.equals("invalidate")) throw new AssertionError("Customer session invalidated");
                    throw new AssertionError("Unexpected session operation: " + name);
                }
            });
    }

    private class FakeDAO extends AdminAccountDAO {
        boolean active = true, broken;
        int updates, updateCount = 1;
        @Override public Map<String, Object> findByCredentials(Map<String, Object> input) {
            queries++;
            if (broken) throw new DataAccessResourceFailureException("synthetic database unavailable");
            if (!"test_admin".equals(input.get("loginId")) || !password.equals(input.get("password"))) return null;
            Map<String, Object> row = new HashMap<String, Object>();
            row.put("ADMIN_NO", new BigDecimal("9999999999"));
            row.put("LOGIN_ID", "test_admin"); row.put("ADMIN_NAME", "관리자");
            row.put("ADMIN_ROLE", "ADMIN"); row.put("ACTIVE_YN", active ? "Y" : "N");
            return row;
        }
        @Override public int updateLastLogin(Object no) { updates++; return updateCount; }
    }

    private HttpServletRequest request(final String id, final String secret, final boolean hasSession) {
        return (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{HttpServletRequest.class}, new InvocationHandler() {
                public Object invoke(Object proxy, Method method, Object[] args) {
                    if (method.getName().equals("getSession")) return hasSession ? session : null;
                    if (method.getName().equals("getParameter")) return "loginId".equals(args[0]) ? id : secret;
                    throw new AssertionError("Unexpected request operation: " + method.getName());
                }
            });
    }

    private static void inject(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target, value);
    }

    private void customerPreserved() {
        assertEquals(17, attributes.get("SESSION_NO"));
        assertEquals("synthetic_customer", attributes.get("SESSION_ID"));
        assertEquals("고객", attributes.get("SESSION_NAME"));
        assertEquals("preserved", attributes.get("joinCode"));
        assertEquals("unchanged-session", session.getId());
    }

    private void failure(ModelAndView result) {
        assertEquals("adminLogin", result.getViewName());
        assertEquals(Collections.singleton("loginError"), result.getModel().keySet());
        assertFalse(result.getModel().toString().contains(password));
        assertEquals(4, attributes.size()); customerPreserved();
    }

    @Test public void successAndDuplicateSubmit() {
        for (int i = 0; i < 2; i++) {
            ModelAndView result = controller.loginAction(request("test_admin", password, true));
            assertEquals("redirect:/adminMain.do", result.getViewName()); assertTrue(result.getModel().isEmpty());
            assertEquals(new BigDecimal("9999999999"), attributes.get("ADMIN_SESSION_NO"));
            assertEquals("test_admin", attributes.get("ADMIN_SESSION_ID"));
            assertEquals("관리자", attributes.get("ADMIN_SESSION_NAME"));
            assertEquals("ADMIN", attributes.get("ADMIN_SESSION_ROLE"));
            assertEquals(8, attributes.size()); assertFalse(attributes.containsValue(password)); customerPreserved();
        }
        assertEquals(2, dao.updates);
    }

    @Test public void wrongIdAndPasswordClearPreviousAdmin() {
        controller.loginAction(request("test_admin", password, true));
        failure(controller.loginAction(request("unknown", password, true)));
        failure(controller.loginAction(request("test_admin", password + "x", true)));
        assertEquals(1, dao.updates);
    }

    @Test public void inactiveAndUpdateRaceDoNotAuthenticate() {
        dao.active = false; failure(controller.loginAction(request("test_admin", password, true)));
        assertEquals(0, dao.updates);
        dao.active = true; dao.updateCount = 0;
        failure(controller.loginAction(request("test_admin", password, true)));
    }

    @Test public void missingAndInvalidInputNeverQueries() {
        String[][] inputs = {{null, null}, {"", password}, {"test_admin", null}, {"test_admin", ""},
            {"TEST_ADMIN", password}, {" test_admin", password}, {"test_admin", new String(new char[101])}};
        for (String[] input : inputs) failure(controller.loginAction(request(input[0], input[1], true)));
        assertEquals(0, queries); assertEquals(0, dao.updates);
    }

    @Test public void databaseFailureDoesNotExposeDetailsOrRetainAdmin() {
        controller.loginAction(request("test_admin", password, true)); dao.broken = true;
        ModelAndView result = controller.loginAction(request("test_admin", password, true));
        failure(result); assertFalse(result.getModel().toString().contains("synthetic database"));
    }

    @Test public void logoutRepeatedAndWithoutSession() {
        controller.loginAction(request("test_admin", password, true));
        for (int i = 0; i < 2; i++) {
            assertEquals("redirect:/adminLoginForm.do", controller.logout(request(null, null, true)).getViewName());
            assertEquals(4, attributes.size()); customerPreserved();
        }
        assertEquals("redirect:/adminLoginForm.do", controller.logout(request(null, null, false)).getViewName());
        assertTrue(controller.loginForm().getModel().isEmpty());
    }

    @Test public void mapperFactoriesAndInjectionNeedNoDatabase() throws Exception {
        GenericApplicationContext context = new GenericApplicationContext();
        DataSource noDatabase = (DataSource)Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{DataSource.class}, new InvocationHandler() {
                public Object invoke(Object proxy, Method method, Object[] args) {
                    throw new AssertionError("Database must not be contacted: " + method.getName());
                }
            });
        context.getBeanFactory().registerSingleton("dataSourceSpied", noDatabase);
        context.getBeanFactory().registerSingleton("dataSource", noDatabase);
        context.registerBeanDefinition("annotations", new org.springframework.beans.factory.support.RootBeanDefinition(AutowiredAnnotationBeanPostProcessor.class));
        context.registerBeanDefinition("resources", new org.springframework.beans.factory.support.RootBeanDefinition(CommonAnnotationBeanPostProcessor.class));
        context.registerBeanDefinition("legacyDao", new org.springframework.beans.factory.support.RootBeanDefinition(AbstractDao.class));
        context.registerBeanDefinition("accountDao", new org.springframework.beans.factory.support.RootBeanDefinition(AdminAccountDAO.class));
        XmlBeanDefinitionReader reader = new XmlBeanDefinitionReader(context);
        reader.loadBeanDefinitions("classpath:config/spring/context-mapper.xml", "classpath:config/spring/context-admin-account.xml");
        // The legacy factory probes JDBC vendor metadata by default in mybatis-spring 1.2.
        // Suppress that existing probe in this offline test only; the new factory
        // explicitly disables it in its production configuration.
        context.getBeanFactory().getBeanDefinition("sqlSession").getPropertyValues()
            .add("databaseIdProvider", null);
        try {
            context.refresh();
            SqlSessionFactory factory = context.getBean("adminAccountSqlSessionFactory", SqlSessionFactory.class);
            assertEquals("adminAccountPrivate.", factory.getConfiguration().getLogPrefix());
            assertFalse(factory.getConfiguration().getMappedStatement("adminAccount.findByCredentials").getStatementLog().isDebugEnabled());
            Map<String, Object> input = new HashMap<String, Object>();
            input.put("loginId", "test_admin"); input.put("password", password);
            BoundSql sql = factory.getConfiguration().getMappedStatement("adminAccount.findByCredentials").getBoundSql(input);
            String query = sql.getSql();
            assertFalse(query.contains(password)); assertFalse(query.contains("test_admin"));
            assertFalse(query.substring(0, query.indexOf("FROM")).contains("ADMIN_PASSWD"));
            assertEquals(2, sql.getParameterMappings().size());
            Field legacySession = AbstractDao.class.getDeclaredField("sqlSession"); legacySession.setAccessible(true);
            assertSame(context.getBean("sqlSessionTemplate"), legacySession.get(context.getBean("legacyDao")));
            Field accountSession = AdminAccountDAO.class.getDeclaredField("sqlSession"); accountSession.setAccessible(true);
            assertSame(context.getBean("adminAccountSqlSessionTemplate"), accountSession.get(context.getBean("accountDao")));
        } finally { context.close(); }
    }
}
