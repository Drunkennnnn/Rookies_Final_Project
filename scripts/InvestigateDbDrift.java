import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import com.google.gson.*;

/** SELECT-only investigation. No original values, identity names or SQL texts are exported. */
public class InvestigateDbDrift {
    static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    static final Calendar UTC = Calendar.getInstance(TimeZone.getTimeZone("UTC"));

    static String hash(byte[] bytes) throws Exception {
        StringBuilder result = new StringBuilder();
        for (byte value : MessageDigest.getInstance("SHA-256").digest(bytes))
            result.append(String.format(Locale.ROOT, "%02x", value & 255));
        return result.toString();
    }
    static String legacyRow(List<String> values) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (String value : values) {
            digest.update((value == null ? "NULL" : value.length() + ":" + value).getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) result.append(String.format(Locale.ROOT, "%02x", value & 255));
        return result.toString();
    }
    static String tableHash(List<String> rows) throws Exception {
        Collections.sort(rows);
        return hash(rows.toString().getBytes(StandardCharsets.UTF_8));
    }
    static String typed(ResultSet rows, int index, int type) throws SQLException {
        Object object = rows.getObject(index);
        if (object == null) return "NULL";
        switch (type) {
        case Types.NUMERIC: case Types.DECIMAL: case Types.INTEGER: case Types.SMALLINT:
        case Types.BIGINT: case Types.FLOAT: case Types.DOUBLE: case Types.REAL:
            BigDecimal number = rows.getBigDecimal(index);
            return "NUMBER:" + number.stripTrailingZeros().toPlainString();
        case Types.DATE: case Types.TIMESTAMP:
            return "TIME:" + rows.getTimestamp(index, UTC).toInstant().toString();
        default:
            String value = rows.getString(index);
            return "TEXT:" + value.length() + ":" + value; // Preserve CHAR padding, case and Unicode.
        }
    }
    static JsonObject fingerprint(Connection db, String table) throws Exception {
        return fingerprint(db, table, "*");
    }
    static JsonObject fingerprint(Connection db, String table, String selectList) throws Exception {
        if (!table.matches("[A-Z][A-Z0-9_]*")) throw new AssertionError("Unexpected schema identifier");
        List<String> legacy = new ArrayList<String>();
        List<String> canonical = new ArrayList<String>();
        List<String> schema = new ArrayList<String>();
        JsonArray columns = new JsonArray();
        try (Statement statement = db.createStatement()) {
            statement.setQueryTimeout(10);
            try (ResultSet rows = statement.executeQuery("SELECT " + selectList + " FROM \"" + table + "\"")) {
                ResultSetMetaData metadata = rows.getMetaData();
                Map<String, Integer> ordered = new TreeMap<String, Integer>();
                for (int i = 1; i <= metadata.getColumnCount(); i++) {
                    String column = metadata.getColumnName(i);
                    ordered.put(column, i);
                    schema.add(column + ":" + metadata.getColumnTypeName(i) + ":"
                        + metadata.getPrecision(i) + ":" + metadata.getScale(i));
                    JsonObject info = new JsonObject(); info.addProperty("name", column);
                    info.addProperty("type", metadata.getColumnTypeName(i)); columns.add(info);
                }
                while (rows.next()) {
                    List<String> values = new ArrayList<String>();
                    for (int i = 1; i <= metadata.getColumnCount(); i++) values.add(rows.getString(i));
                    legacy.add(legacyRow(values));
                    List<String> normalized = new ArrayList<String>();
                    for (Map.Entry<String, Integer> column : ordered.entrySet()) {
                        int index = column.getValue();
                        normalized.add(column.getKey() + ":" + metadata.getColumnTypeName(index)
                            + ":" + typed(rows, index, metadata.getColumnType(index)));
                    }
                    canonical.add(hash(JSON.toJson(normalized).getBytes(StandardCharsets.UTF_8)));
                }
            }
        }
        JsonObject result = new JsonObject(); result.addProperty("count", legacy.size());
        result.addProperty("legacySha256", tableHash(legacy));
        result.addProperty("canonicalSha256", tableHash(canonical));
        result.addProperty("columnOrderSha256", hash(schema.toString().getBytes(StandardCharsets.UTF_8)));
        result.add("columns", columns);
        return result;
    }
    static JsonObject optionalCount(Connection db, String sql) {
        JsonObject result = new JsonObject();
        try (Statement statement = db.createStatement()) {
            statement.setQueryTimeout(10);
            try (ResultSet rows = statement.executeQuery(sql)) {
                rows.next(); result.addProperty("available", true); result.addProperty("count", rows.getLong(1));
            }
        } catch (SQLException error) {
            result.addProperty("available", false); result.addProperty("vendorCode", error.getErrorCode());
        }
        return result;
    }
    static Properties settings(Path path) throws Exception {
        Properties result = new Properties();
        NodeList nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path.toFile()).getElementsByTagName("property");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element node = (Element) nodes.item(i); String name = node.getAttribute("name");
            if (Arrays.asList("url", "username", "password").contains(name)) result.setProperty(name, node.getAttribute("value"));
        }
        return result;
    }
    static Connection connect(Properties settings) throws SQLException {
        Properties credentials = new Properties();
        credentials.setProperty("user", settings.getProperty("username"));
        credentials.setProperty("password", settings.getProperty("password"));
        credentials.setProperty("oracle.net.CONNECT_TIMEOUT", "4000");
        credentials.setProperty("oracle.jdbc.ReadTimeout", "15000");
        Connection db = DriverManager.getConnection(settings.getProperty("url"), credentials);
        db.setAutoCommit(false);
        try (Statement statement = db.createStatement()) { statement.execute("SET TRANSACTION READ ONLY"); }
        return db;
    }
    static String identity(Connection db, JsonObject profile) throws SQLException {
        try (Statement statement = db.createStatement(); ResultSet row = statement.executeQuery(
            "SELECT SYS_CONTEXT('USERENV','DB_UNIQUE_NAME'),SYS_CONTEXT('USERENV','CURRENT_SCHEMA'),"
            + "SYS_CONTEXT('USERENV','SERVICE_NAME'),DBTIMEZONE,SESSIONTIMEZONE FROM DUAL")) {
            row.next(); String identity = row.getString(1) + "|" + row.getString(2) + "|" + row.getString(3);
            profile.addProperty("databaseTimeZone", row.getString(4)); profile.addProperty("sessionTimeZone", row.getString(5));
            return identity; // Kept in memory only; no DB/schema/service names exported.
        }
    }
    static JsonObject selfTest() throws Exception {
        String a = legacyRow(Arrays.asList(null, "", "NULL", "한글", " A "));
        List<String> forward = new ArrayList<String>(Arrays.asList(a, legacyRow(Arrays.asList("0"))));
        List<String> reverse = new ArrayList<String>(forward); Collections.reverse(reverse);
        JsonObject tests = new JsonObject();
        tests.addProperty("rowOrderIgnored", tableHash(forward).equals(tableHash(reverse)));
        tests.addProperty("nullAndLiteralDistinct", !legacyRow(Arrays.asList((String)null)).equals(legacyRow(Arrays.asList("NULL"))));
        tests.addProperty("whitespaceNotTrimmed", !legacyRow(Arrays.asList(" A ")).equals(legacyRow(Arrays.asList("A"))));
        tests.addProperty("columnOrderSensitive", !legacyRow(Arrays.asList("A","B")).equals(legacyRow(Arrays.asList("B","A"))));
        tests.addProperty("numberTextScaleSensitive", !legacyRow(Arrays.asList("1")).equals(legacyRow(Arrays.asList("1.0"))));
        tests.addProperty("canonicalNumberScaleEquivalent", new BigDecimal("1.0").stripTrailingZeros().toPlainString().equals(new BigDecimal("1").stripTrailingZeros().toPlainString()));
        tests.addProperty("syntheticUtf8Signature", a);
        return tests;
    }
    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--self-test")) { System.out.println(JSON.toJson(selfTest())); return; }
        Path evidence = Paths.get(args[2]); // Caller creates a fresh, empty directory.
        Path output = evidence.resolve("database-investigation.json");
        if (Files.exists(output)) throw new AssertionError("Refusing to overwrite evidence");
        Gson gson = new Gson(); Path original = Paths.get(args[1]);
        JsonObject before = gson.fromJson(new String(Files.readAllBytes(original.resolve("before.json")), StandardCharsets.UTF_8), JsonObject.class);
        JsonObject after = gson.fromJson(new String(Files.readAllBytes(original.resolve("after.json")), StandardCharsets.UTF_8), JsonObject.class);
        Properties config = settings(Paths.get(args[0])); JsonObject report = new JsonObject();
        report.addProperty("readOnlyTransaction", true); report.add("selfTest", selfTest());
        JsonObject profile = new JsonObject(); profile.addProperty("javaVersion", System.getProperty("java.version"));
        profile.addProperty("javaLocale", Locale.getDefault().toLanguageTag()); profile.addProperty("javaTimeZone", TimeZone.getDefault().getID());
        profile.addProperty("defaultEncoding", System.getProperty("file.encoding")); report.add("profile", profile);
        String currentIdentity;
        try (Connection db = connect(config)) {
            profile.addProperty("driverVersion", db.getMetaData().getDriverVersion());
            currentIdentity = identity(db, profile);
            JsonObject nls = new JsonObject();
            try (Statement statement = db.createStatement(); ResultSet rows = statement.executeQuery(
                "SELECT PARAMETER,VALUE FROM NLS_SESSION_PARAMETERS WHERE PARAMETER IN ('NLS_DATE_FORMAT','NLS_TIMESTAMP_FORMAT','NLS_NUMERIC_CHARACTERS')")) {
                while (rows.next()) nls.addProperty(rows.getString(1), rows.getString(2));
            }
            report.add("nls", nls); JsonObject tables = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : before.entrySet()) {
                String table = entry.getKey(); JsonObject first = fingerprint(db, table);
                JsonObject second = fingerprint(db, table); JsonObject third = fingerprint(db, table);
                first.addProperty("sameReadOnlySnapshotStable", first.equals(second) && second.equals(third));
                first.addProperty("matchesStoredBefore", first.get("legacySha256").equals(entry.getValue().getAsJsonObject().get("sha256")));
                first.addProperty("matchesStoredAfter", first.get("legacySha256").equals(after.getAsJsonObject(table).get("sha256")));
                if (table.equals("GOODS") || table.equals("MEMBER")) {
                    List<String> selected = new ArrayList<String>();
                    for (JsonElement item : first.getAsJsonArray("columns")) {
                        String name = item.getAsJsonObject().get("name").getAsString();
                        if (!name.matches("[A-Z][A-Z0-9_]*")) throw new AssertionError("Unexpected column identifier");
                        selected.add("\"" + name + "\"");
                    }
                    Collections.reverse(selected);
                    JsonObject reversed = fingerprint(db, table, String.join(",", selected));
                    first.addProperty("canonicalIndependentOfSelectColumnOrder", first.get("canonicalSha256").equals(reversed.get("canonicalSha256")));
                    first.addProperty("legacySensitiveToSelectColumnOrder", !first.get("legacySha256").equals(reversed.get("legacySha256")));
                }
                tables.add(table, first);
            }
            report.add("tables", tables); JsonObject access = new JsonObject();
            access.add("enabledTriggers", optionalCount(db, "SELECT COUNT(*) FROM USER_TRIGGERS WHERE STATUS='ENABLED'"));
            access.add("userAuditRecordsForSuspectTables", optionalCount(db, "SELECT COUNT(*) FROM USER_AUDIT_TRAIL WHERE OBJ_NAME IN ('GOODS','MEMBER')"));
            access.add("userAuditObjectOptions", optionalCount(db, "SELECT COUNT(*) FROM USER_OBJ_AUDIT_OPTS WHERE OBJECT_NAME IN ('GOODS','MEMBER')"));
            access.add("flashbackArchiveEntries", optionalCount(db, "SELECT COUNT(*) FROM USER_FLASHBACK_ARCHIVE_TABLES WHERE TABLE_NAME IN ('GOODS','MEMBER')"));
            access.add("otherCurrentSchemaSessions", optionalCount(db, "SELECT COUNT(*) FROM V$SESSION WHERE USERNAME=USER AND TYPE='USER' AND AUDSID<>TO_NUMBER(SYS_CONTEXT('USERENV','SESSIONID'))"));
            report.add("availableHistory", access); db.rollback();
        } catch (SQLException error) { System.out.println("READ_ONLY_PROBE_ERROR_CODE=" + error.getErrorCode()); throw new IllegalStateException("Read-only probe failed without exporting connection details"); }
        try (Connection db = connect(config)) {
            report.addProperty("currentIdentityStableAcrossConnections", currentIdentity.equals(identity(db, new JsonObject())));
            JsonObject reconnect = new JsonObject();
            for (String table : Arrays.asList("GOODS", "MEMBER")) {
                JsonObject repeated = fingerprint(db, table);
                reconnect.addProperty(table, repeated.get("legacySha256").equals(report.getAsJsonObject("tables").getAsJsonObject(table).get("legacySha256")));
            }
            report.add("reconnectLegacyStable", reconnect); db.rollback();
        }
        Files.write(output, JSON.toJson(report).getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW);
        System.out.println("Completed SELECT-only investigation of 19 tables; private values were not exported");
    }
}
