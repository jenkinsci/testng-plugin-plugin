package hudson.plugins.testng.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;

import hudson.plugins.testng.CommonUtil;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TimestampParsingTest {
    @TempDir
    Path directory;

    @Test
    void equivalentOffsetsIdentifyTheSameInstant() throws IOException {
        long expected = Instant.parse("2026-03-15T10:15:30Z").toEpochMilli();
        assertEquals(expected, parseStart("2026-03-15T10:15:30Z"));
        assertEquals(expected, parseStart("2026-03-15T15:45:30+05:30"));
        assertEquals(expected, parseStart("2026-03-15T06:15:30-04:00"));
        assertEquals(expected, parseStart("2026-03-15T15:45:30+0530"));
    }

    @Test
    void preservesMilliseconds() throws IOException {
        Instant start = Instant.parse("2026-03-15T10:15:30.125Z");
        assertEquals(start.toEpochMilli(), parseStart(start.toString()));
    }

    @Test
    void localTimestampsStillUseTheControllerTimeZone() throws IOException {
        LocalDateTime start = LocalDateTime.parse("2026-03-15T10:15:30");
        assertEquals(start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), parseStart(start.toString()));
    }

    @Test
    void keepsMethodsWithMissingOrInvalidTimestamps() throws IOException {
        assertEquals(-1L, parseStart(null));
        assertEquals(-1L, parseStart("not-a-date"));
        assertEquals(-1L, parseStart("2026-02-30T12:00:00Z"));
    }

    private long parseStart(String start) throws IOException {
        String attribute = start == null ? "" : "started-at='%s'".formatted(start);
        Path report = directory.resolve("testng.xml");
        Files.writeString(report, """
                <testng-results>
                  <suite name="suite">
                    <test name="test">
                      <class name="example.Clock">
                        <test-method name="tick" status="PASS" duration-ms="50" %s/>
                      </class>
                    </test>
                  </suite>
                </testng-results>
                """.formatted(attribute));
        return CommonUtil.getResults(report.toString())
                .getPassedTests()
                .getFirst()
                .getStartTime();
    }
}
