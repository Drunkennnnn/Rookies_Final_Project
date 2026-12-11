package stu.common.auth;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * [AU·BF·PR 조치] 반복 요청 횟수 제한 (주통기 AU 조치 방법 1 p.778, BF 조치 방법 4 p.728, PR 조치 방법 4 p.736)
 *  - 키(아이디, IP, 회원번호 등)별로 최근 window 동안의 시도 시각을 기록하고, max 회를 넘으면 lockMs 동안 막음
 *  - 서버 메모리에 보관(web-01 한 대 구성). Tomcat 재시작 시 초기화됨
 */
public class AttemptLimiter {

    private final int max;
    private final long windowMs;
    private final long lockMs;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<String, Deque<Long>>();
    private final Map<String, Long> lockedUntil = new ConcurrentHashMap<String, Long>();

    public AttemptLimiter(int max, long windowMs, long lockMs) {
        this.max = max;
        this.windowMs = windowMs;
        this.lockMs = lockMs;
    }

    /** 잠겨 있으면 남은 시간(ms), 아니면 0 */
    public long lockedFor(String key) {
        if (key == null) return 0;
        Long until = lockedUntil.get(key);
        if (until == null) return 0;
        long left = until - System.currentTimeMillis();
        if (left <= 0) { lockedUntil.remove(key); return 0; }
        return left;
    }

    /** 시도 1회 기록. 이번 기록으로 한도를 넘으면 잠그고 true */
    public boolean record(String key) {
        if (key == null) return false;
        long now = System.currentTimeMillis();
        Deque<Long> q = hits.get(key);
        if (q == null) {
            Deque<Long> created = new ArrayDeque<Long>();
            Deque<Long> prev = ((ConcurrentHashMap<String, Deque<Long>>) hits).putIfAbsent(key, created);
            q = prev == null ? created : prev;
        }
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > windowMs) q.pollFirst();
            q.addLast(now);
            if (q.size() >= max) {
                q.clear();
                lockedUntil.put(key, now + lockMs);
                return true;
            }
        }
        cleanup(now);
        return false;
    }

    /** 성공 시 기록 초기화 (로그인 성공 등) */
    public void reset(String key) {
        if (key == null) return;
        hits.remove(key);
        lockedUntil.remove(key);
    }

    private long lastCleanup = 0;
    private void cleanup(long now) {
        if (now - lastCleanup < 60000L) return;
        lastCleanup = now;
        for (Iterator<Map.Entry<String, Deque<Long>>> it = hits.entrySet().iterator(); it.hasNext();) {
            Map.Entry<String, Deque<Long>> e = it.next();
            synchronized (e.getValue()) {
                Long last = e.getValue().peekLast();
                if (last == null || now - last > windowMs) it.remove();
            }
        }
        for (Iterator<Map.Entry<String, Long>> it = lockedUntil.entrySet().iterator(); it.hasNext();) {
            if (it.next().getValue() <= now) it.remove();
        }
    }

    public static String minutes(long ms) {
        return String.valueOf(Math.max(1, (ms + 59999) / 60000));
    }
}
