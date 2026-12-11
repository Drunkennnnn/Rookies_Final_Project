package stu.admin.server;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.lang.management.RuntimeMXBean;
import java.util.Locale;

/** Reports only the JVM handling this request; never starts an external process. */
class AdminServerStatus {
    String read() {
        RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();
        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long seconds = runtime.getUptime() / 1000;
        return "관리자 애플리케이션: 응답 중\n"
                + "확인 대상: 현재 요청을 처리하는 관리자 Tomcat JVM\n"
                + String.format(Locale.ROOT, "JVM 가동 시간: %d일 %02d시간 %02d분 %02d초\n",
                        seconds / 86400, seconds / 3600 % 24, seconds / 60 % 60, seconds % 60)
                + "JVM 힙 메모리 사용량: " + memory(heap.getUsed()) + "\n"
                + "JVM 힙 메모리 할당량: " + memory(heap.getCommitted()) + "\n"
                + "JVM 힙 메모리 최대값: " + (heap.getMax() < 0 ? "미지정" : memory(heap.getMax()));
    }

    private String memory(long bytes) {
        return String.format(Locale.ROOT, "%.1f MiB", bytes / (1024.0 * 1024.0));
    }
}