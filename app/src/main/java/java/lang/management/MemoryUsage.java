package java.lang.management;
public class MemoryUsage {
    private final long init;
    private final long used;
    private final long committed;
    private final long max;
    public MemoryUsage(long init, long used, long committed, long max) {
        this.init = init; this.used = used; this.committed = committed; this.max = max;
    }
    public long getUsed() { return used; }
    public long getMax() { return max; }
    public long getCommitted() { return committed; }
    public long getInit() { return init; }
    public static MemoryUsage newInstance(long used) { return new MemoryUsage(0, used, used, Long.MAX_VALUE); }
}
