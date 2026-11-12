package stu.admin.event;

import java.io.IOException;
import java.io.InputStream;
import java.io.FilterInputStream;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.DirectoryStream;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.OpenOption;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/** Event-only storage: Windows defaults to local; other platforms default to NFS. Explicit JVM mode wins. */
@Component("eventSharedStorage")
public class EventSharedStorage {
    public static final long MAX_BYTES = 10L * 1024 * 1024;

    @javax.annotation.PostConstruct
    public void reportConfiguration() {
        String configured=System.getProperty("stu.event.storage.mode");
        String mode=configured==null ? defaultStorageMode() : configured.trim();
        String label="local".equals(mode) ? "local" : "nfs".equals(mode) ? "nfs" : "invalid";
        String root=System.getProperty("stu.event.storage.root");
        // Do not log the root, command line, arbitrary property values or credentials.
        org.apache.commons.logging.LogFactory.getLog(EventSharedStorage.class).info(
            "[EventStorage:config-v3] mode=" + label
            + ", modeSource=" + (configured==null ? "OS-default" : "JVM")
            + ", rootConfigured=" + (root!=null && !root.trim().isEmpty()));
    }

    public static class UnavailableException extends IOException {
        private static final long serialVersionUID = 1L;
        public UnavailableException() { super("이벤트 저장소에 접근할 수 없습니다. 경로와 권한을 확인해 주세요."); }
        public UnavailableException(String message) { super(message); }
    }
    public static boolean validId(Object value) {
        return value != null && value.toString().matches("[1-9][0-9]{0,37}");
    }
    public static boolean validName(String name) {
        return name != null && !name.trim().isEmpty()
                && name.codePointCount(0,name.length()) <= 255
                && !".".equals(name) && !"..".equals(name)
                && name.indexOf('/') < 0 && name.indexOf('\\') < 0
                && !name.matches("(?s).*[\\x00-\\x1F\\x7F:*?\"<>|].*");
    }
    public String originalName(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_BYTES)
            throw new IllegalArgumentException("첨부파일은 비어 있지 않은 10MiB 이하 파일로 선택해 주세요.");
        String name = file.getOriginalFilename();
        if (name == null) name = "";
        name = name.replace('\\','/');
        name = name.substring(name.lastIndexOf('/') + 1);
        if (!validName(name)) throw new IllegalArgumentException("원본 파일명은 경로·제어문자 없이 255자 이내로 지정해 주세요.");
        return name;
    }
    private String defaultStorageMode() {
        String os=System.getProperty("os.name","").toLowerCase(java.util.Locale.ROOT);
        return os.startsWith("windows") ? "local" : "nfs";
    }
    private boolean localMode() throws UnavailableException {
        String mode=System.getProperty("stu.event.storage.mode",defaultStorageMode()).trim();
        if ("local".equals(mode)) return true;
        if ("nfs".equals(mode)) return false;
        throw new UnavailableException("이벤트 저장 모드는 nfs 또는 local로 설정해 주세요.");
    }
    public Path root() throws UnavailableException {
        boolean local=localMode();
        String configured = System.getProperty("stu.event.storage.root");
        if (configured == null || configured.trim().isEmpty())
            throw new UnavailableException("Tomcat VM 옵션에 stu.event.storage.root를 설정해 주세요.");
        try {
            Path path = Paths.get(configured);
            if (!path.isAbsolute()) throw new UnavailableException("이벤트 저장 경로는 절대 경로로 설정해 주세요.");
            Path real = path.toRealPath();
            if (!Files.isDirectory(real)) throw new UnavailableException();
            // NFS mode remains fail-closed on an unmounted mountpoint; it never falls back to local.
            if (!local) {
                String type = Files.getFileStore(real).type();
                if (!("nfs".equalsIgnoreCase(type) || "nfs4".equalsIgnoreCase(type)))
                    throw new UnavailableException("현재 적용 모드는 nfs입니다. 저장 모드 JVM 옵션은 "
                        + (System.getProperty("stu.event.storage.mode")==null ? "없습니다" : "지정되어 있습니다")
                        + ". PC 개발은 실제 실행 Tomcat에 stu.event.storage.mode=local을 적용해 주세요.");
            }
            return real;
        } catch (UnavailableException error) { throw error; }
        catch (NoSuchFileException error) {
            throw new UnavailableException("이벤트 저장 폴더가 없습니다. 설정한 폴더를 먼저 만들어 주세요.");
        } catch (java.nio.file.AccessDeniedException | SecurityException error) {
            throw new UnavailableException("이벤트 저장 폴더에 접근할 권한이 없습니다. Tomcat 실행 계정의 권한을 확인해 주세요.");
        } catch (IOException | RuntimeException error) { throw new UnavailableException(); }
    }
    private Path parent(Path root, String eventNo, String fileNo) throws IOException {
        Path current = root;
        for (String part : new String[]{"uploads","events",eventNo,fileNo}) {
            current = current.resolve(part);
            try { Files.createDirectory(current); }
            catch (FileAlreadyExistsException existing) {
                if (!Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Invalid event folder.");
            }
            if (Files.isSymbolicLink(current) || !current.toRealPath().startsWith(root))
                throw new IOException("Invalid event folder.");
        }
        return current;
    }

    public final class StoredFile {
        private final Path target;
        private final Object key;
        private StoredFile(Path target, Object key) { this.target = target; this.key = key; }
        public void discard() throws IOException {
            Path sharedRoot = root();
            if (!target.normalize().startsWith(sharedRoot)) throw new IOException("Invalid cleanup scope.");
            Path cursor=sharedRoot;
            for (Path part:sharedRoot.relativize(target)) {
                cursor=cursor.resolve(part);
                if (Files.isSymbolicLink(cursor)) throw new IOException("Invalid cleanup scope.");
            }
            try { Files.readAttributes(target,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS); }
            catch (NoSuchFileException absent) { return; }
            if (!target.toRealPath().startsWith(sharedRoot)) throw new IOException("Invalid cleanup scope.");
            Object current = Files.readAttributes(target, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).fileKey();
            if (key == null || !key.equals(current)) throw new IOException("Attachment identity requires reconciliation.");
            Files.delete(target); // One owned file only; never recursively delete a directory.
        }
    }
    public StoredFile save(Map<String,Object> row, MultipartFile file) throws IOException {
        String original = originalName(file);
        String event = row.get("EVENT_NO").toString();
        String number = row.get("FILE_NO").toString();
        if (!validId(event) || !validId(number)) throw new IllegalArgumentException("Invalid attachment identity.");
        Path sharedRoot = root();
        Path folder = parent(sharedRoot,event,number);
        Path target = folder.resolve(original);
        boolean created = false;
        StoredFile owned = null;
        try {
            try (OutputStream output = Files.newOutputStream(target,
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                created = true;
                owned = new StoredFile(target,
                        Files.readAttributes(target, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).fileKey());
                try (InputStream input = file.getInputStream()) {
                    byte[] buffer = new byte[8192];
                    long total = 0;
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > MAX_BYTES) throw new IOException("Attachment exceeds size limit.");
                        output.write(buffer,0,count);
                    }
                    if (total != file.getSize()) throw new IOException("Attachment length changed.");
                }
            }
            row.put("ORIGINAL_NAME",original);
            row.put("STORED_NAME","uploads/events/" + event + "/" + number + "/" + original);
            row.put("FILE_SIZE",file.getSize());
            return owned;
        } catch (IOException | RuntimeException error) {
            if (created) {
                try {
                    if (owned != null) owned.discard();
                    else throw new IOException("Attachment identity requires reconciliation.");
                } catch (IOException | RuntimeException cleanup) {
                    org.apache.commons.logging.LogFactory.getLog(EventSharedStorage.class).warn(
                        "Event attachment write cleanup pending: EVENT_NO=" + event + ", FILE_NO=" + number);
                    error.addSuppressed(new IOException("Attachment cleanup required."));
                }
            }
            throw error;
        }
    }

    public Path downloadTarget(String stored, String requested) throws IOException {
        Path sharedRoot = root();
        final Path target;
        if (requested == null || requested.isEmpty()) {
            target = sharedRoot.resolve(stored).normalize();
        } else {
            if (requested.length() > 4096 || requested.indexOf('\\') >= 0
                    || requested.indexOf(':') >= 0 || requested.startsWith("/")
                    || requested.matches("(?s).*[\\x00-\\x1F\\x7F].*"))
                throw new IllegalArgumentException("Use a relative event path.");
            Path relative = Paths.get(requested);
            if (relative.isAbsolute() || relative.getRoot() != null)
                throw new IllegalArgumentException("Use a relative event path.");
            // TRAINING VULNERABILITY: containment in uploads is intentionally NOT checked.
            target = sharedRoot.resolve("uploads").resolve(relative).normalize();
        }
        if (!target.startsWith(sharedRoot)) throw new SecurityException("Outside event share.");
        Path actual = target.toRealPath();
        if (!actual.startsWith(sharedRoot)) throw new SecurityException("Outside event share.");
        if (!Files.isRegularFile(actual) || !Files.isReadable(actual))
            throw new java.nio.file.NoSuchFileException("Attachment unavailable.");
        return actual;
    }
    public static final class Download {
        private final String name;
        private final long size;
        private final InputStream content;
        private Download(String name,long size,InputStream content) {
            this.name=name; this.size=size; this.content=content;
        }
        public String name() { return name; }
        public long size() { return size; }
        public InputStream content() { return content; }
    }
    public Download openDownload(String stored,String requested) throws IOException {
        Path sharedRoot=root();
        Path actual=downloadTarget(stored,requested);
        if (!actual.startsWith(sharedRoot)) throw new SecurityException("Outside event share.");
        Path relative=sharedRoot.relativize(actual);
        if (relative.getNameCount()<1) throw new NoSuchFileException("Attachment unavailable.");
        if (localMode()) return openLocalDownload(sharedRoot,actual);
        final List<DirectoryStream<Path>> handles=new ArrayList<>();
        SeekableByteChannel opened=null;
        try {
            DirectoryStream<Path> first=Files.newDirectoryStream(sharedRoot);
            handles.add(first);
            // NFS on the supported Linux/JDK must offer openat-style, no-follow handles.
            // Do not fall back to a path-only open if this guarantee is unavailable.
            if (!(first instanceof SecureDirectoryStream)) throw new UnavailableException();
            SecureDirectoryStream<Path> current=(SecureDirectoryStream<Path>)first;
            for (int index=0;index<relative.getNameCount()-1;index++) {
                current=current.newDirectoryStream(relative.getName(index),LinkOption.NOFOLLOW_LINKS);
                handles.add(current);
            }
            Set<OpenOption> options=new HashSet<>();
            options.add(StandardOpenOption.READ); options.add(LinkOption.NOFOLLOW_LINKS);
            opened=current.newByteChannel(relative.getFileName(),options);
            long size=opened.size();
            InputStream content=new FilterInputStream(Channels.newInputStream(opened)) {
                @Override public void close() throws IOException {
                    IOException failure=null;
                    try { super.close(); } catch (IOException error) { failure=error; }
                    for (int index=handles.size()-1;index>=0;index--) {
                        try { handles.get(index).close(); }
                        catch (IOException error) { if (failure==null) failure=error; }
                    }
                    if (failure!=null) throw new IOException("Attachment stream cleanup failed.");
                }
            };
            return new Download(actual.getFileName().toString(),size,content);
        } catch (IOException | RuntimeException error) {
            if (opened!=null) try { opened.close(); } catch (IOException ignored) { }
            for (int index=handles.size()-1;index>=0;index--)
                try { handles.get(index).close(); } catch (IOException ignored) { }
            throw error;
        }
    }
    private void checkLocalPath(Path root,Path target) throws IOException {
        if (!target.startsWith(root)) throw new SecurityException("Outside event storage.");
        Path current=root;
        for (Path part:root.relativize(target)) {
            current=current.resolve(part);
            if (Files.isSymbolicLink(current) || !current.toRealPath().startsWith(root))
                throw new SecurityException("Outside event storage.");
        }
    }
    private Download openLocalDownload(Path root,Path actual) throws IOException {
        // Windows does not supply SecureDirectoryStream. Only explicit local mode
        // uses this path; the development folder must not be writable by untrusted OS users.
        checkLocalPath(root,actual);
        BasicFileAttributes before=Files.readAttributes(actual,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        if (!before.isRegularFile()) throw new NoSuchFileException("Attachment unavailable.");
        SeekableByteChannel channel=null;
        try {
            channel=Files.newByteChannel(actual,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS);
            checkLocalPath(root,actual);
            BasicFileAttributes after=Files.readAttributes(actual,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if (!after.isRegularFile() || !java.util.Objects.equals(before.fileKey(),after.fileKey()))
                throw new IOException("Attachment changed while opening.");
            long size=channel.size();
            return new Download(actual.getFileName().toString(),size,Channels.newInputStream(channel));
        } catch (IOException | RuntimeException error) {
            if (channel!=null) try { channel.close(); } catch (IOException ignored) { }
            throw error;
        }
    }
    public boolean removeOwned(Map<String,Object> row, Object eventNo) {
        if ("BUNDLED".equals(row.get("STORAGE_TYPE"))) return true;
        if (!"DISK".equals(row.get("STORAGE_TYPE")) || !validId(eventNo) || !validId(row.get("FILE_NO"))) return false;
        if (!(row.get("ORIGINAL_NAME") instanceof String)) return false;
        String original = (String) row.get("ORIGINAL_NAME");
        String expected = "uploads/events/" + eventNo + "/" + row.get("FILE_NO") + "/" + original;
        if (!validName(original) || !expected.equals(row.get("STORED_NAME"))) return false;
        try {
            Path sharedRoot = root();
            Path target = sharedRoot.resolve(expected).normalize();
            Path current = sharedRoot;
            for (Path part : sharedRoot.relativize(target)) {
                current = current.resolve(part);
                if (Files.isSymbolicLink(current)) return false;
            }
            try { Files.readAttributes(target,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS); }
            catch (NoSuchFileException absent) { return true; }
            if (!target.toRealPath().startsWith(sharedRoot) || !Files.isRegularFile(target)) return false;
            Files.delete(target);
            return true;
        } catch (IOException | RuntimeException error) { return false; }
    }
}
