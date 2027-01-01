package hudson.plugins.testng.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;

import hudson.plugins.testng.CommonUtil;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReporterOutputTest {
    @Test
    void preservesLineBoundariesAndEscapesDecodedTextOnce(@TempDir Path directory) throws IOException {
        Path report = directory.resolve("testng.xml");
        Files.writeString(report, """
                <testng-results>
                  <suite name="suite">
                    <test name="test">
                      <class name="example.Output">
                        <test-method name="write" status="PASS" started-at="2026-03-15T10:00:00Z" duration-ms="1">
                          <reporter-output>
                            <line><![CDATA[first]]></line>
                            <line/>
                            <line><![CDATA[one]]> <![CDATA[two]]></line>
                            <line>plain &amp; &lt;tag&gt;</line>
                            <line><![CDATA[one ]]><![CDATA[& two]]></line>
                            <line>prefix <![CDATA[<value>]]> suffix</line>
                          </reporter-output>
                        </test-method>
                      </class>
                    </test>
                  </suite>
                </testng-results>
                """);
        var method = CommonUtil.getResults(report.toString()).getPassedTests().getFirst();

        assertEquals(
                "first<br/>"
                        + "<br/>"
                        + "one two<br/>"
                        + "plain &amp; &lt;tag&gt;<br/>"
                        + "one &amp; two<br/>"
                        + "prefix &lt;value&gt; suffix<br/>",
                method.getReporterOutput());
    }
}
