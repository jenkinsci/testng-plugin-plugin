package hudson.plugins.testng.parser;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import hudson.FilePath;
import hudson.plugins.testng.CommonUtil;
import hudson.plugins.testng.results.MethodResultException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ExceptionTextTest {

    @TempDir
    Path directory;

    @Test
    void readsExceptionTextAfterXmlReserialization() throws IOException {
        MethodResultException exception = parse("""
                <message>expected A &amp; B</message>
                <full-stacktrace>at example.Test.run(Test.java:42)</full-stacktrace>
                """);
        assertEquals("expected A & B", exception.getMessage());
        assertEquals("at example.Test.run(Test.java:42)", exception.getStackTrace());
    }

    @Test
    void joinsTextAndCdataAndPrefersTheShortTrace() throws IOException {
        MethodResultException exception = parse("""
                <message>expected <![CDATA[<one>]]> but got &lt;two&gt;</message>
                <short-stacktrace><![CDATA[at example.Test]]>.run</short-stacktrace>
                <full-stacktrace>longer trace</full-stacktrace>
                """);
        assertEquals("expected <one> but got <two>", exception.getMessage());
        assertEquals("at example.Test.run", exception.getStackTrace());
    }

    @Test
    void usesTheFullTraceWhenTheShortTraceIsBlank() throws IOException {
        MethodResultException exception = parse("""
                <short-stacktrace>  </short-stacktrace>
                <full-stacktrace><![CDATA[at example.Test.run(Test.java:42)]]></full-stacktrace>
                """);
        assertEquals("at example.Test.run(Test.java:42)", exception.getStackTrace());
    }

    @Test
    void emptyMessageStillLetsTheSummaryShowTheStackTrace() throws IOException {
        MethodResultException exception = parse("""
                <message/>
                <full-stacktrace><![CDATA[java.lang.AssertionError
                at example.Test.run(Test.java:42)]]></full-stacktrace>
                """);
        assertNull(exception.getMessage());
        assertEquals("at example.Test.run(Test.java:42)", exception.getStackTrace());
    }

    @Test
    void emptyMessageWithColonHeaderDoesNotRepeatTheExceptionName() throws IOException {
        MethodResultException exception = parse("""
                <message/>
                <full-stacktrace><![CDATA[java.lang.AssertionError:
                at example.Test.run(Test.java:42)]]></full-stacktrace>
                """);
        assertEquals("java.lang.AssertionError", exception.getExceptionName());
        assertEquals("at example.Test.run(Test.java:42)", exception.getStackTrace());
    }

    @Test
    void preservesTheFirstFrameWhenThereIsNoExceptionHeader() throws IOException {
        MethodResultException exception = parse("""
                <message/>
                <full-stacktrace>at example.Test.run(Test.java:42)
                at example.Suite.start(Suite.java:10)</full-stacktrace>
                """);
        assertEquals(
                "at example.Test.run(Test.java:42)\nat example.Suite.start(Suite.java:10)", exception.getStackTrace());
    }

    @Test
    void removesTheMessageOnlyFromTheExceptionHeader() throws IOException {
        MethodResultException exception = parse("""
                <message>run</message>
                <full-stacktrace>java.lang.AssertionError: run
                at example.Test.run(Test.java:42)</full-stacktrace>
                """);
        assertEquals(
                "at example.Test.run(Test.java:42)", exception.getStackTrace().trim());
    }

    @Test
    void keepsExceptionDetailsWithoutAStackTrace() throws IOException {
        MethodResultException exception = parse("<message><![CDATA[failed]]></message>");
        assertEquals("java.lang.AssertionError", exception.getExceptionName());
        assertEquals("failed", exception.getMessage());
        assertTrue(exception.getStackTrace().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"%s", "<![CDATA[%s]]>"})
    void ignoresExceptionDetailsFromATruncatedReport(String text) throws IOException {
        Path first = directory.resolve("first.xml");
        Files.writeString(
                first, """
                <testng-results><suite name="suite"><test name="test"><class name="example.First">
                  <test-method name="first" status="FAIL" duration-ms="1" started-at="2025-01-01T00:00:00Z">
                    <exception class="java.lang.AssertionError">
                      <message>%s</message>
                      <short-stacktrace>%s</short-stacktrace>
                """.formatted(text.formatted("stale"), text.formatted("at example.First.run(First.java:1)")));
        Path second = directory.resolve("second.xml");
        Files.writeString(second, """
                <testng-results><suite name="suite"><test name="test"><class name="example.Second">
                  <test-method name="second" status="FAIL" duration-ms="1" started-at="2025-01-01T00:00:01Z">
                    <exception class="java.lang.AssertionError">
                      <full-stacktrace><![CDATA[at example.Second.run(Second.java:2)]]></full-stacktrace>
                    </exception>
                  </test-method>
                </class></test></suite></testng-results>
                """);

        var results =
                new ResultsParser().parse(new FilePath[] {new FilePath(first.toFile()), new FilePath(second.toFile())});
        assertEquals(1, results.getFailedTests().size());
        var failure = results.getFailedTests().getFirst();
        assertEquals("second", failure.getName());
        assertAll(
                () -> assertNull(failure.getErrorDetails()),
                () -> assertEquals(
                        "at example.Second.run(Second.java:2)",
                        failure.getException().getStackTrace()));
    }

    private MethodResultException parse(String details) throws IOException {
        Path file = directory.resolve("testng-results.xml");
        Files.writeString(file, """
                <testng-results>
                  <suite name="suite"><test name="test"><class name="example.Test">
                    <test-method name="run" status="FAIL" duration-ms="1" started-at="2025-01-01T00:00:00Z">
                      <exception class="java.lang.AssertionError">%s</exception>
                    </test-method>
                  </class></test></suite>
                </testng-results>
                """.formatted(details));
        return CommonUtil.getResults(file.toString())
                .getFailedTests()
                .getFirst()
                .getException();
    }
}
