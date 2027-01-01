package hudson.plugins.testng.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import hudson.plugins.testng.results.MethodResult;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link FormatUtil}
 *
 * @author nullin
 */
class FormatUtilTest {

    @Test
    void methodLabelsLeaveNamesAndParametersIntact() {
        var method = new MethodResult("run", "PASS", null, "1", 0, null, "id", "test", "suite", null);
        assertEquals("run", FormatUtil.formatMethodName(method));
        method.setParameters(List.of());
        assertEquals("run", FormatUtil.formatMethodName(method));
        String prefix = "a".repeat(119) + "🌐";
        method.setParameters(List.of(prefix + "more"));
        assertEquals("run(" + prefix + "…)", FormatUtil.formatMethodName(method));
        assertEquals(List.of(prefix + "more"), method.getParameters());
        assertEquals("run", method.getName());

        var config = new MethodResult("setup", "FAIL", null, "1", 0, "true", "id", "test", "suite", null);
        config.setParameters(List.of("context"));
        assertEquals("setup", FormatUtil.formatMethodName(config));
    }

    @Test
    void testformatTime() {
        assertEquals("01:59:23.234", FormatUtil.formatTime(7163.234f));
        assertEquals("00:52:43.234", FormatUtil.formatTime(3163.234f));
        assertEquals("00:00:23.234", FormatUtil.formatTime(23.234f));
        assertEquals("00:00:00.234", FormatUtil.formatTime(0.234f));
        assertEquals("00:00:00.000", FormatUtil.formatTime(0f));
        assertEquals("00:01:00.000", FormatUtil.formatTime(60.000f));
        assertEquals("01:00:00.000", FormatUtil.formatTime(3600.000f));
        assertEquals("00:00:10.111", FormatUtil.formatTime(10.111f));
        assertEquals(FormatUtil.MORE_THAN_24HRS, FormatUtil.formatTime(1000000.000f));
    }
}
