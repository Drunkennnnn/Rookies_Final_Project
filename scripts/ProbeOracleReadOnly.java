import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Read-only connection/schema probe; JDBC address/account/exception text stay local. */
public class ProbeOracleReadOnly {
    public static void main(String[] args) throws Exception {
        NodeList nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new File(args[0])).getElementsByTagName("property");
        Properties properties = new Properties();
        String url = null;
        for (int i = 0; i < nodes.getLength(); i++) {
            Element node = (Element) nodes.item(i);
            String name = node.getAttribute("name");
            if ("url".equals(name)) url = node.getAttribute("value");
            if ("username".equals(name)) properties.setProperty("user", node.getAttribute("value"));
            if ("password".equals(name)) properties.setProperty("password", node.getAttribute("value"));
        }
        properties.setProperty("oracle.net.CONNECT_TIMEOUT", "4000");
        properties.setProperty("oracle.jdbc.ReadTimeout", "5000");
        DriverManager.setLoginTimeout(5);
        try (Connection connection = DriverManager.getConnection(url, properties)) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.setQueryTimeout(5);
                statement.execute("SET TRANSACTION READ ONLY");
                try (ResultSet result = statement.executeQuery("SELECT 1 FROM DUAL")) {
                    if (!result.next() || result.getInt(1) != 1) throw new AssertionError("DUAL probe failed");
                }
                int count;
                try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM USER_TABLES")) {
                    result.next(); count = result.getInt(1);
                }
                System.out.println("{\"connected\":true,\"readOnlyTransaction\":true,\"tableCount\":" + count + "}");
                connection.rollback();
            }
        } catch (SQLException error) {
            System.out.println("{\"connected\":false,\"sqlState\":\"" + error.getSQLState()
                + "\",\"vendorCode\":" + error.getErrorCode() + "}");
            System.exit(2);
        }
    }
}
