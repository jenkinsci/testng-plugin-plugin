package hudson.plugins.testng.results;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class PackageEndTimeTest {

    @Test
    void packageExcludesIdleTimeButEndsWhenTheLastClassFinishes() {
        PackageResult pkg = new PackageResult("example");
        ClassResult late = testClass("Late", 9000, 500);
        pkg.getChildren().add(late);
        pkg.getChildren().add(testClass("Early", 1000, 500));
        pkg.getChildren().add(testClass("Nested", 9100, 100));

        pkg.tally();

        assertEquals(1f, pkg.getDuration());
        assertEquals(1000L, pkg.getStartTime());
        assertEquals(9500L, pkg.getEndTime());

        pkg.getChildren().remove(late);
        pkg.tally();
        assertEquals(9200L, pkg.getEndTime());
    }

    @Test
    void reportDurationIncludesGapsBetweenClassesInTheSamePackage() {
        TestNGTestResult test = new TestNGTestResult("test");
        test.addClassList(List.of(testClass("Early", 1000, 500), testClass("Late", 9000, 500)));
        TestNGResult report = new TestNGResult();
        report.addUniqueTests(List.of(test));

        report.tally();

        assertEquals(8.5f, report.getDuration());
    }

    private static ClassResult testClass(String name, long start, long duration) {
        ClassResult result = new ClassResult("example", name);
        MethodResult method = new MethodResult(
                "test", "PASS", null, Long.toString(duration), start, null, "run", "test", "suite", null);
        result.addTestMethods(List.of(method));
        return result;
    }
}
