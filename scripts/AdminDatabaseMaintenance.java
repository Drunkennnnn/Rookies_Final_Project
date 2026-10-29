import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import com.google.gson.*;

/** Local maintenance only. Backups contain private values and must stay under .local.
 * snapshot|cleanup|expand|verify <datasource.xml> <backup-dir> <001-expand.sql>
 * Writes require explicit flags. Cleanup targets four user-confirmed rows only. */
public class AdminDatabaseMaintenance {
    static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    static Connection db;
    static String identity;
    static Path folder;
    static String hash(byte[] bytes) throws Exception {
        StringBuilder text=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes)) text.append(String.format("%02x",b&255));
        return text.toString();
    }
    static String identifier(String value) {
        if(!value.matches("[A-Z][A-Z0-9_$#]*")) throw new IllegalArgumentException("Unsupported identifier");
        return "\""+value+"\"";
    }
    static void save(String name,JsonObject data) throws Exception {
        Files.write(folder.resolve(name),JSON.toJson(data).getBytes(StandardCharsets.UTF_8));
    }
    static int scalar(String sql) throws Exception {
        try(Statement s=db.createStatement()) { s.setQueryTimeout(10);
            try(ResultSet r=s.executeQuery(sql)) { r.next();return r.getInt(1); }
        }
    }
    static void readOnly() throws Exception {
        db.setAutoCommit(false);
        try(Statement s=db.createStatement()) { s.execute("SET TRANSACTION READ ONLY"); }
    }
    static JsonObject table(String name,JsonArray originalColumns) throws Exception {
        String projection="*";
        if(originalColumns!=null) {
            StringJoiner columns=new StringJoiner(",");
            for(JsonElement c:originalColumns) columns.add(identifier(c.getAsJsonObject().get("name").getAsString()));
            projection=columns.toString();
        }
        JsonObject table=new JsonObject(); JsonArray columns=new JsonArray(), rows=new JsonArray();
        List<String> fingerprints=new ArrayList<String>();
        try(Statement s=db.createStatement()) { s.setQueryTimeout(15);
            try(ResultSet result=s.executeQuery("SELECT "+projection+" FROM "+identifier(name))) {
                ResultSetMetaData meta=result.getMetaData();
                for(int i=1;i<=meta.getColumnCount();i++) {
                    JsonObject column=new JsonObject();column.addProperty("name",meta.getColumnName(i));
                    column.addProperty("type",meta.getColumnTypeName(i));columns.add(column);
                }
                while(result.next()) {
                    JsonArray row=new JsonArray();
                    for(int i=1;i<=meta.getColumnCount();i++) {
                        int kind=meta.getColumnType(i);
                        if(kind==Types.BLOB || kind==Types.BINARY || kind==Types.VARBINARY || kind==Types.LONGVARBINARY) {
                            byte[] value=result.getBytes(i);row.add(value==null?JsonNull.INSTANCE:new JsonPrimitive(Base64.getEncoder().encodeToString(value)));
                        } else {
                            String value=result.getString(i);row.add(value==null?JsonNull.INSTANCE:new JsonPrimitive(value));
                        }
                    }
                    rows.add(row);fingerprints.add(hash(row.toString().getBytes(StandardCharsets.UTF_8)));
                }
            }
        }
        Collections.sort(fingerprints);table.add("columns",columns);table.add("rows",rows);
        table.addProperty("count",rows.size());table.addProperty("fingerprint",hash(fingerprints.toString().getBytes(StandardCharsets.UTF_8)));
        return table;
    }
    static JsonObject snapshot(Path sql) throws Exception {
        JsonObject all=new JsonObject(), tables=new JsonObject();all.addProperty("databaseIdentity",identity);
        all.addProperty("expansionSha256",hash(Files.readAllBytes(sql)));
        List<String> names=new ArrayList<String>();
        try(Statement s=db.createStatement(); ResultSet r=s.executeQuery("SELECT TABLE_NAME FROM USER_TABLES ORDER BY TABLE_NAME")) {
            while(r.next()) names.add(r.getString(1));
        }
        int count=0;
        for(String name:names) { JsonObject item=table(name,null);count+=item.get("count").getAsInt();tables.add(name,item); }
        all.add("tables",tables);all.addProperty("rowCount",count);
        return all;
    }
    static void compare(JsonObject before) throws Exception {
        if(!identity.equals(before.get("databaseIdentity").getAsString())) throw new IllegalStateException("Database identity differs from backup");
        for(Map.Entry<String,JsonElement> entry:before.getAsJsonObject("tables").entrySet()) {
            JsonObject original=entry.getValue().getAsJsonObject();
            JsonObject current=table(entry.getKey(),original.getAsJsonArray("columns"));
            if(!original.get("fingerprint").equals(current.get("fingerprint"))) throw new IllegalStateException("Original data differs: "+entry.getKey());
        }
    }
    static void nativeBackup() throws Exception {
        JsonObject receipt=JSON.fromJson(new String(Files.readAllBytes(folder.resolve("native-export.json")),StandardCharsets.UTF_8),JsonObject.class);
        if(!receipt.get("export_success").getAsBoolean() || !receipt.get("consistent").getAsBoolean() || !receipt.get("rows").getAsBoolean())
            throw new IllegalStateException("Verified consistent export required");
        Path dump=folder.resolve(receipt.get("file").getAsString()).normalize();
        if(!dump.getParent().equals(folder) || !hash(Files.readAllBytes(dump)).equals(receipt.get("sha256").getAsString()))
            throw new IllegalStateException("Native backup digest differs");
    }
    static JsonObject baseline(JsonObject original) throws Exception {
        Path receiptFile=folder.resolve("cleanup-result.json");
        if(!Files.exists(receiptFile)) return original;
        JsonObject receipt=JSON.fromJson(new String(Files.readAllBytes(receiptFile),StandardCharsets.UTF_8),JsonObject.class);
        byte[] expected=Files.readAllBytes(folder.resolve("expected-after-cleanup.json"));
        if(!receipt.get("verified").getAsBoolean() || receipt.get("deletedRows").getAsInt()!=4
            || !hash(expected).equals(receipt.get("expectedSha256").getAsString())
            || !hash(Files.readAllBytes(folder.resolve("snapshot.json"))).equals(receipt.get("backupSnapshotSha256").getAsString()))
            throw new IllegalStateException("Cleanup verification receipt differs");
        return JSON.fromJson(new String(expected,StandardCharsets.UTF_8),JsonObject.class);
    }
    static void cleanup(JsonObject original) throws Exception {
        nativeBackup();
        if(Files.exists(folder.resolve("cleanup-result.json"))) throw new IllegalStateException("Cleanup already recorded; refusing repeat");
        db.setAutoCommit(false);
        try {
            for(String name:Arrays.asList("BASKET","QNA","REVIEW")) {
                try(Statement s=db.createStatement()) { s.execute("LOCK TABLE "+identifier(name)+" IN SHARE ROW EXCLUSIVE MODE NOWAIT"); }
            }
            compare(original);
            if(scalar("SELECT COUNT(*) FROM USER_TRIGGERS WHERE TABLE_NAME IN ('BASKET','QNA','REVIEW') AND STATUS='ENABLED'")!=0)
                throw new IllegalStateException("Enabled cleanup-table trigger needs review");
            if(scalar("SELECT COUNT(*) FROM USER_CONSTRAINTS WHERE CONSTRAINT_TYPE='R' AND R_CONSTRAINT_NAME IN (SELECT CONSTRAINT_NAME FROM USER_CONSTRAINTS WHERE TABLE_NAME IN ('BASKET','QNA','REVIEW'))")!=0)
                throw new IllegalStateException("Referencing foreign keys need review before cleanup");
            JsonObject expected=JSON.fromJson(original.toString(),JsonObject.class);
            String[][] targets={{"QNA","QNA_NO","1"},{"QNA","QNA_NO","2"},{"REVIEW","REVIEW_NO","36"},{"BASKET","BASKET_NO","388"}};
            for(String[] target:targets) {
                JsonObject table=expected.getAsJsonObject("tables").getAsJsonObject(target[0]);JsonArray columns=table.getAsJsonArray("columns");
                int key=-1,member=-1;
                for(int i=0;i<columns.size();i++) {
                    String name=columns.get(i).getAsJsonObject().get("name").getAsString();
                    if(name.equals(target[1])) key=i;if(name.equals("MEMBER_NO")) member=i;
                }
                JsonArray rows=new JsonArray();int removed=0;
                for(JsonElement row:table.getAsJsonArray("rows")) {
                    JsonArray values=row.getAsJsonArray();
                    if(values.get(key).getAsString().equals(target[2]) && values.get(member).getAsString().equals("14")) removed++;
                    else rows.add(row);
                }
                if(removed!=1) throw new IllegalStateException("Confirmed cleanup row differs: "+target[0]);
                table.add("rows",rows);table.addProperty("count",rows.size());
                List<String> fingerprints=new ArrayList<String>();
                for(JsonElement row:rows) fingerprints.add(hash(row.toString().getBytes(StandardCharsets.UTF_8)));
                Collections.sort(fingerprints);table.addProperty("fingerprint",hash(fingerprints.toString().getBytes(StandardCharsets.UTF_8)));
                try(PreparedStatement s=db.prepareStatement("DELETE FROM "+identifier(target[0])+" WHERE "+identifier(target[1])+"=? AND MEMBER_NO=14")) {
                    s.setLong(1,Long.parseLong(target[2]));if(s.executeUpdate()!=1) throw new IllegalStateException("Cleanup row count differs");
                }
            }
            expected.addProperty("rowCount",original.get("rowCount").getAsInt()-4);compare(expected);
            save("expected-after-cleanup.json",expected);
            JsonObject receipt=new JsonObject();receipt.addProperty("verified",true);receipt.addProperty("deletedRows",4);
            receipt.addProperty("backupSnapshotSha256",hash(Files.readAllBytes(folder.resolve("snapshot.json"))));
            receipt.addProperty("expectedSha256",hash(Files.readAllBytes(folder.resolve("expected-after-cleanup.json"))));
            db.commit();save("cleanup-result.json",receipt);
            System.out.println("CLEANED: confirmed QNA 1/2, REVIEW 36, BASKET 388; all other data unchanged");
        } catch(Exception error) { db.rollback();throw error; }
    }
    static void expand(JsonObject before,Path sql) throws Exception {
        nativeBackup();
        if(!hash(Files.readAllBytes(sql)).equals(before.get("expansionSha256").getAsString())) throw new IllegalStateException("Expansion SQL differs from backup plan");
        readOnly();compare(before);
        int columns=scalar("SELECT COUNT(*) FROM USER_TAB_COLUMNS WHERE (TABLE_NAME='AS_LIST' AND COLUMN_NAME IN ('AS_REQUEST_QTY','AS_PROCESSED_QTY','AS_CLOSE_KIND')) OR (TABLE_NAME='ORDER_DETAIL' AND COLUMN_NAME='CLAIM_PARENT_DETAIL') OR (TABLE_NAME='ORDER_LIST' AND COLUMN_NAME='CLAIM_AWARD_STATE')");
        int objects=scalar("SELECT COUNT(*) FROM USER_OBJECTS WHERE OBJECT_NAME IN ('CLAIM_LINE_SNAPSHOT','CLAIM_HISTORY','CLAIM_HISTORY_SEQ','IX_CLAIM_DETAIL','IX_CLAIM_HISTORY_DETAIL','IX_CLAIM_SNAPSHOT_ORDER')");
        int constraints=scalar("SELECT COUNT(*) FROM USER_CONSTRAINTS WHERE CONSTRAINT_NAME IN ('CK_AS_CLAIM_QTY','CK_CLAIM_AWARD','CK_CLAIM_SNAPSHOT','UQ_CLAIM_PROCESS','CK_CLAIM_HISTORY')");
        if(columns!=0 || objects!=0 || constraints!=0) throw new IllegalStateException("Partial/existing expansion must be reviewed; no DDL executed");
        db.rollback();db.setAutoCommit(true);
        String text=new String(Files.readAllBytes(sql),StandardCharsets.UTF_8)
            .replaceAll("(?m)--[^\\r\\n]*","").replaceAll("(?m)^WHENEVER[^\\r\\n]*","");
        List<String> commands=new ArrayList<String>();
        for(String part:text.split(";")) {
            String command=part.trim();if(command.isEmpty()) continue;
            if(!command.matches("(?s)(ALTER TABLE (AS_LIST|ORDER_DETAIL|ORDER_LIST) ADD .*|CREATE TABLE CLAIM_(LINE_SNAPSHOT|HISTORY) .*|CREATE SEQUENCE CLAIM_HISTORY_SEQ|CREATE INDEX IX_CLAIM_[A-Z_]+ ON .*)"))
                throw new IllegalStateException("Unexpected expansion command; no further DDL executed");
            commands.add(command);
        }
        if(commands.size()!=11) throw new IllegalStateException("Expected eleven reviewed DDL statements");
        JsonObject progress=new JsonObject();progress.addProperty("expansionSha256",hash(Files.readAllBytes(sql)));
        for(int i=0;i<commands.size();i++) {
            try(Statement statement=db.createStatement()) { statement.setQueryTimeout(20);statement.execute(commands.get(i)); }
            progress.addProperty("completedStatements",i+1);save("expansion-progress.json",progress);
            System.out.println("APPLIED: DDL "+(i+1)+"/"+commands.size());
        }
    }
    static void verify(JsonObject before) throws Exception {
        readOnly();compare(before);
        int cols=scalar("SELECT COUNT(*) FROM USER_TAB_COLUMNS WHERE (TABLE_NAME='AS_LIST' AND COLUMN_NAME IN ('AS_REQUEST_QTY','AS_PROCESSED_QTY','AS_CLOSE_KIND')) OR (TABLE_NAME='ORDER_DETAIL' AND COLUMN_NAME='CLAIM_PARENT_DETAIL') OR (TABLE_NAME='ORDER_LIST' AND COLUMN_NAME='CLAIM_AWARD_STATE')");
        int objects=scalar("SELECT COUNT(*) FROM USER_OBJECTS WHERE OBJECT_NAME IN ('CLAIM_LINE_SNAPSHOT','CLAIM_HISTORY','CLAIM_HISTORY_SEQ','IX_CLAIM_DETAIL','IX_CLAIM_HISTORY_DETAIL','IX_CLAIM_SNAPSHOT_ORDER') AND STATUS='VALID'");
        int constraints=scalar("SELECT COUNT(*) FROM USER_CONSTRAINTS WHERE CONSTRAINT_NAME IN ('CK_AS_CLAIM_QTY','CK_CLAIM_AWARD','CK_CLAIM_SNAPSHOT','UQ_CLAIM_PROCESS','CK_CLAIM_HISTORY') AND STATUS='ENABLED' AND VALIDATED='VALIDATED'");
        if(cols!=5 || objects!=6 || constraints!=5) throw new IllegalStateException("Expansion verification failed");
        JsonObject result=new JsonObject();result.addProperty("originalDataUnchanged",true);result.addProperty("addedColumns",cols);
        result.addProperty("validObjects",objects);result.addProperty("validatedConstraints",constraints);
        result.addProperty("snapshotRows",scalar("SELECT COUNT(*) FROM CLAIM_LINE_SNAPSHOT"));result.addProperty("historyRows",scalar("SELECT COUNT(*) FROM CLAIM_HISTORY"));
        save("expansion-verification.json",result);db.rollback();System.out.println("PASS: expanded schema verified; original data unchanged");
    }
    public static void main(String[] args) throws Exception {
        folder=Paths.get(args[2]).toAbsolutePath().normalize();Files.createDirectories(folder);
        Properties properties=new Properties();String url=null;
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        NodeList nodes=f.newDocumentBuilder().parse(new File(args[1])).getElementsByTagName("property");
        for(int i=0;i<nodes.getLength();i++) {
            Element n=(Element)nodes.item(i);String key=n.getAttribute("name"),value=n.getAttribute("value");
            if(key.equals("url")) url=value;if(key.equals("username")) properties.setProperty("user",value);if(key.equals("password")) properties.setProperty("password",value);
        }
        properties.setProperty("oracle.net.CONNECT_TIMEOUT","5000");properties.setProperty("oracle.jdbc.ReadTimeout","30000");
        try(Connection connection=DriverManager.getConnection(url,properties)) {
            db=connection;
            try(Statement s=db.createStatement();ResultSet r=s.executeQuery("SELECT SYS_CONTEXT('USERENV','DB_UNIQUE_NAME')||':'||SYS_CONTEXT('USERENV','SESSION_USER')||':'||SYS_CONTEXT('USERENV','CURRENT_SCHEMA') FROM DUAL")) {
                r.next();identity=hash((url+":"+r.getString(1)).getBytes(StandardCharsets.UTF_8));
            }
            Path sql=Paths.get(args[3]);
            if(args[0].equals("snapshot")) {
                if(Files.exists(folder.resolve("snapshot.json"))) throw new IllegalStateException("Refusing to overwrite snapshot");
                readOnly();JsonObject data=snapshot(sql);save("snapshot.json",data);db.rollback();
                System.out.println("SNAPSHOT: tables="+data.getAsJsonObject("tables").entrySet().size()+"; rows="+data.get("rowCount"));
            } else {
                JsonObject before=JSON.fromJson(new String(Files.readAllBytes(folder.resolve("snapshot.json")),StandardCharsets.UTF_8),JsonObject.class);
                if(args[0].equals("cleanup") && args.length==5 && args[4].equals("--delete-confirmed-diagnostic-rows")) cleanup(before);
                else if(args[0].equals("expand") && args.length==5 && args[4].equals("--apply-approved-expansion")) expand(baseline(before),sql);
                else if(args[0].equals("verify")) verify(baseline(before));
                else throw new IllegalArgumentException("Invalid mode or missing explicit apply flag");
            }
        } catch(SQLException error) {
            System.err.println("DB maintenance stopped; Oracle code="+error.getErrorCode()+". Review private progress before retrying.");System.exit(2);
        }
    }
}
