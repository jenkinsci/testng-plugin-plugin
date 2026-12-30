package hudson.plugins.testng.results;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class PackageDurationTest {

    @Test
    void countsTheLastClassEvenWhenItsStartIsAheadOfTheControllerClock() {
        PackageResult pkg = new PackageResult("example");
        long start = 32_503_680_000_000L; // 3000-01-01 UTC
        addClass(pkg, "Future", start, 1250);

        pkg.tally();

        assertEquals(start, pkg.getStartTime());
        assertEquals(1.25f, pkg.getDuration());
        assertEquals(start + 1250, pkg.getEndTime());
    }

    @Test
    void countsOverlappingIntervalsOnceAndExcludesGaps() {
        PackageResult pkg = new PackageResult("example");
        addClass(pkg, "Last", 9000, 500);
        addClass(pkg, "Partial", 3000, 3000);
        addClass(pkg, "First", 1000, 3000);
        addClass(pkg, "Nested", 1500, 500);
        addClass(pkg, "Adjacent", 6000, 1000);

        pkg.tally();
        assertEquals(1000, pkg.getStartTime());
        assertEquals(6.5f, pkg.getDuration());
        assertEquals(5, pkg.getPassCount());

        pkg.tally();
        assertEquals(6.5f, pkg.getDuration());
    }

    @Test
    void emptyPackageHasZeroDuration() {
        PackageResult pkg = new PackageResult("example");
        pkg.tally();
        assertEquals(0f, pkg.getDuration());
    }

    @Test
    void countsUntimedMethodsWithoutInventingAnInterval() {
        PackageResult pkg = new PackageResult("example");
        addClass(pkg, "Untimed", -1, 50);

        pkg.tally();

        assertEquals(1, pkg.getPassCount());
        assertEquals(0f, pkg.getChildren().getFirst().getDuration());
        assertEquals(0f, pkg.getDuration());
    }

    @Test
    void ignoresUnknownTimesButKeepsAValidStartAtTheEpoch() {
        PackageResult pkg = new PackageResult("example");
        addClass(pkg, "Mixed", 0, 250);
        pkg.getChildren().getFirst().addTestMethods(List.of(method(-1, 2000)));
        addClass(pkg, "Untimed", -1, 1000);

        pkg.tally();

        assertEquals(3, pkg.getPassCount());
        assertEquals(0L, pkg.getStartTime());
        assertEquals(0.25f, pkg.getDuration());
    }

    @Test
    void anUntimedPackageDoesNotExtendTheReport() {
        TestNGTestResult test = new TestNGTestResult("test");
        test.addClassList(List.of(testClass("a", "Untimed", -1, 150), testClass("b", "Timed", 1000, 250)));
        TestNGResult report = new TestNGResult();
        report.addUniqueTests(List.of(test));

        report.tally();

        assertEquals(2, report.getPackageList().size());
        assertEquals(0.25f, report.getDuration());
        report.tally();
        assertEquals(0.25f, report.getDuration());
    }

    private static void addClass(PackageResult pkg, String name, long start, long duration) {
        pkg.getChildren().add(testClass(pkg.getName(), name, start, duration));
    }

    private static ClassResult testClass(String pkg, String name, long start, long duration) {
        ClassResult result = new ClassResult(pkg, name);
        result.addTestMethods(List.of(method(start, duration)));
        return result;
    }

    private static MethodResult method(long start, long duration) {
        return new MethodResult(
                "test", "PASS", null, Long.toString(duration), start, null, "run", "test", "suite", null);
    }
}
