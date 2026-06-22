package java.lang.management;

public class ManagementFactory {
    public static MemoryMXBean getMemoryMXBean() {
        return new MemoryMXBean() {
            public MemoryUsage getHeapMemoryUsage() {
                return new MemoryUsage(0, 64 * 1024 * 1024, 128 * 1024 * 1024, 256 * 1024 * 1024);
            }
        };
    }
    public static RuntimeMXBean getRuntimeMXBean() {
        return null;
    }
    public static com.sun.management.OperatingSystemMXBean getOperatingSystemMXBean() {
        return null;
    }
}
