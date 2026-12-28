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

    private static void addClass(PackageResult pkg, String name, long start, long duration) {
        ClassResult result = new ClassResult("example", name);
        result.addTestMethods(List.of(new MethodResult(
                "test", "PASS", null, Long.toString(duration), start, null, "run", "test", "suite", null)));
        pkg.getChildren().add(result);
    }
}
