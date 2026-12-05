package stu.admin.upload;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.web.multipart.MultipartFile;
import stu.common.image.ProductImageFormat;

/** New administrator uploads only; filenames are rejected rather than repaired. */
public final class AdminUploadPolicy {
    public static final long EVENT_IMAGE_MAX_BYTES = 5L * 1024 * 1024;
    public static final long ATTACHMENT_MAX_BYTES = 10L * 1024 * 1024;
    private static final Set<String> IMAGES = set("jpg","jpeg","jfif","png","gif","webp","bmp");
    private static final Set<String> ATTACHMENTS = set(
        "pdf","txt","csv","jpg","jpeg","jfif","png","gif","webp","bmp");
    private static final Pattern ENCODED = Pattern.compile("%[0-9a-f]{2}",Pattern.CASE_INSENSITIVE);
    private static final Pattern EXECUTABLE = Pattern.compile(
        "(?:jsp|jspx|jspf|java|class|jar|war|ear|php[0-9]*|phtml|pht|phar|asp|aspx|asa|asax|ascx|ashx|asmx|cer|cdx|cgi|pl|py|rb|sh|bash|bat|cmd|ps1|vbs|js|mjs|cjs|exe|dll|com|scr|msi|html?|xhtml|shtml|svg)");
    private static final Pattern DEVICE = Pattern.compile("(?:con|prn|aux|nul|com[1-9]|lpt[1-9])");
    private static final String FORBIDDEN = "<>:\"/\\|?*;";
    private AdminUploadPolicy() { }

    private static Set<String> set(String... values) {return new HashSet<String>(Arrays.asList(values));}

    public static String imageName(MultipartFile file,long maxBytes) throws IOException {
        checkSize(file,maxBytes,"\uc774\ubbf8\uc9c0");
        String name = filename(file.getOriginalFilename(),IMAGES);
        checkImage(file,extension(name));
        return name;
    }

    public static String attachmentName(MultipartFile file) {
        checkSize(file,ATTACHMENT_MAX_BYTES,"\ucca8\ubd80\ud30c\uc77c");
        String name = filename(file.getOriginalFilename(),ATTACHMENTS);
        String extension = extension(name);
        try {
            if (IMAGES.contains(extension)) checkImage(file,extension);
            else checkDocument(file,extension);
        } catch (IOException error) {
            throw new IllegalArgumentException("\ucca8\ubd80\ud30c\uc77c \ub0b4\uc6a9\uc744 \ud655\uc778\ud558\uc9c0 \ubabb\ud588\uc2b5\ub2c8\ub2e4. \ud30c\uc77c\uc744 \ub2e4\uc2dc \uc120\ud0dd\ud574 \uc8fc\uc138\uc694.");
        }
        return name;
    }

    private static void checkSize(MultipartFile file,long maxBytes,String label) {
        if (file==null || file.isEmpty() || file.getSize()<=0 || file.getSize()>maxBytes)
            throw new IllegalArgumentException(label+" \ud30c\uc77c\uc744 \uc120\ud0dd\ud558\uace0 \ud5c8\uc6a9 \uc6a9\ub7c9\uc744 \ud655\uc778\ud574 \uc8fc\uc138\uc694.");
    }

    private static String filename(String original,Set<String> allowed) {
        if (original==null) throw invalidName();
        String name=Normalizer.normalize(original,Normalizer.Form.NFC);
        String canonical=Normalizer.normalize(name,Normalizer.Form.NFKC);
        if (name.isEmpty() || name.codePointCount(0,name.length())>255
                || !canonical.equals(canonical.trim()) || canonical.startsWith(".")
                || canonical.endsWith(".") || ENCODED.matcher(canonical).find()) throw invalidName();
        for(int i=0;i<canonical.length();i++) {
            char c=canonical.charAt(i);
            if (FORBIDDEN.indexOf(c)>=0 || Character.isISOControl(c)
                    || Character.getType(c)==Character.FORMAT) throw invalidName();
        }
        String[] parts=canonical.toLowerCase(Locale.ROOT).split("\\.",-1);
        if(parts.length<2 || DEVICE.matcher(parts[0]).matches()) throw invalidName();
        for(String part:parts) if(part.isEmpty() || !part.equals(part.trim())) throw invalidName();
        for(int i=1;i<parts.length-1;i++)
            if(EXECUTABLE.matcher(parts[i]).matches()) throw invalidName();
        if (!allowed.contains(extension(name)) || !allowed.contains(parts[parts.length-1]))
            throw new IllegalArgumentException("\ud5c8\uc6a9\ub418\uc9c0 \uc54a\uc740 \ud655\uc7a5\uc790\uc785\ub2c8\ub2e4. \uc2e4\ud589 \ud30c\uc77c\uacfc \uc2a4\ud06c\ub9bd\ud2b8 \ud30c\uc77c\uc740 \uc5c5\ub85c\ub4dc\ud560 \uc218 \uc5c6\uc2b5\ub2c8\ub2e4.");
        return name;
    }

    private static IllegalArgumentException invalidName() {
        return new IllegalArgumentException("\ud30c\uc77c\uba85\uc5d0 \uacbd\ub85c, \uc81c\uc5b4\ubb38\uc790, \uc778\ucf54\ub529 \ubb38\uc790 \ub610\ub294 \uc2e4\ud589 \ud30c\uc77c \ud655\uc7a5\uc790\ub97c \uc0ac\uc6a9\ud560 \uc218 \uc5c6\uc2b5\ub2c8\ub2e4.");
    }
    private static String extension(String name) {
        int dot=name.lastIndexOf('.');
        return dot<0?"":name.substring(dot+1).toLowerCase(Locale.ROOT);
    }

    private static void checkImage(MultipartFile file,String extension) throws IOException {
        String expected;
        if("jpg".equals(extension)||"jpeg".equals(extension)||"jfif".equals(extension)) expected="image/jpeg";
        else expected="image/"+extension;
        try(BufferedInputStream input=new BufferedInputStream(file.getInputStream())) {
            if(!expected.equals(ProductImageFormat.detect(input)))
                throw new IllegalArgumentException("\uc774\ubbf8\uc9c0 \ud655\uc7a5\uc790\uc640 \ud30c\uc77c\uc758 \uc2e4\uc81c \ud615\uc2dd\uc774 \uc77c\uce58\ud558\uc9c0 \uc54a\uc2b5\ub2c8\ub2e4.");
        }
    }

    private static void checkDocument(MultipartFile file,String extension) throws IOException {
        if("txt".equals(extension)||"csv".equals(extension)) return;
        byte[] header=new byte[8];int count=0;
        try(InputStream input=file.getInputStream()) {
            int n;while(count<header.length && (n=input.read(header,count,header.length-count))!=-1) count+=n;
        }
        boolean matches;
        if("pdf".equals(extension)) {
            matches=count>=5 && header[0]=='%' && header[1]=='P' && header[2]=='D' && header[3]=='F' && header[4]=='-';
        } else if(set("zip","docx","xlsx","pptx","hwpx").contains(extension)) {
            matches=count>=4 && header[0]=='P' && header[1]=='K'
                && ((header[2]==3 && header[3]==4)||(header[2]==5 && header[3]==6)||(header[2]==7 && header[3]==8));
        } else {
            byte[] ole={(byte)0xd0,(byte)0xcf,0x11,(byte)0xe0,(byte)0xa1,(byte)0xb1,0x1a,(byte)0xe1};
            matches=count==8 && Arrays.equals(header,ole);
        }
        if(!matches) throw new IllegalArgumentException("\ucca8\ubd80\ud30c\uc77c \ud655\uc7a5\uc790\uc640 \ud30c\uc77c\uc758 \uc2e4\uc81c \ud615\uc2dd\uc774 \uc77c\uce58\ud558\uc9c0 \uc54a\uc2b5\ub2c8\ub2e4.");
    }
}
