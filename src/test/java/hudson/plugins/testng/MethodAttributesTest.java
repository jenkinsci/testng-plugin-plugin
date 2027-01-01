package hudson.plugins.testng;

import static org.junit.jupiter.api.Assertions.*;

import hudson.FilePath;
import hudson.plugins.testng.parser.ResultsParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.jvnet.hudson.test.CreateFileBuilder;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

class MethodAttributesTest {
    @Test
    void keepsAttributesLocalToTheMethodAfterAnIncompleteReport(@TempDir Path directory) throws IOException {
        Path first = directory.resolve("first.xml");
        Path second = directory.resolve("second.xml");
        String start = """
                <testng-results><suite name="suite"><test name="tests"><class name="example.Cases">
                  <test-method name="run" status="PASS" duration-ms="1" started-at="2025-01-01T00:00:00Z">
                    <attributes>
                """;
        Files.writeString(first, start + "<attribute name='old'>unfinished");
        Files.writeString(second, start + """
                      <attribute>no name</attribute>
                      <attribute name="note"><![CDATA[ padded ]]><![CDATA[value ]]></attribute>
                    </attributes>
                  </test-method>
                </class></test></suite></testng-results>
                """);

        var results =
                new ResultsParser().parse(new FilePath[] {new FilePath(first.toFile()), new FilePath(second.toFile())});
        assertEquals(1, results.getPassCount());
        assertEquals(
                Map.of("note", " padded value "),
                results.getPassedTests().get(0).getResultAttributes());
    }

    @WithJenkins
    @Issue("JENKINS-13654")
    @Test
    void displaysResultAttributesOnlyOnTheirOwnMethod(JenkinsRule r) throws Exception {
        var project = r.createFreeStyleProject();
        project.getBuildersList().add(new CreateFileBuilder("testng-results.xml", """
                <testng-results><suite name="suite"><test name="tests"><class name="example.Cases">
                  <test-method name="first" status="PASS" duration-ms="1" started-at="2025-01-01T00:00:00Z">
                    <params><param index="0"><value><![CDATA[input]]></value></param></params>
                    <attributes>
                      <attribute name="&lt;label&gt;">
                        <![CDATA[<b>one</b> & two]]>
                      </attribute>
                      <attribute name="region">east &amp; <![CDATA[west]]></attribute>
                      <attribute name="empty"/>
                      <attribute name="missing" is-null="true"/>
                    </attributes>
                  </test-method>
                  <test-method name="second" status="PASS" duration-ms="1" started-at="2025-01-01T00:00:01Z"/>
                </class></test></suite></testng-results>
                """));
        project.getPublishersList().add(new Publisher());
        var build = r.buildAndAssertSuccess(project);
        String report = build.getUrl() + PluginImpl.URL + "/example/Cases/";
        try (var client = r.createWebClient().withJavaScriptEnabled(false)) {
            HtmlPage first = client.goTo(report + "first/");
            assertTrue(first.getHtmlElementById("params").getTextContent().contains("input"));
            var cells = first.querySelectorAll("#attributes tbody td");
            assertEquals(
                    List.of("<label>", "<b>one</b> & two", "region", "east & west", "empty", "", "missing", "(null)"),
                    cells.stream().map(cell -> cell.getTextContent()).toList());
            HtmlPage second = client.goTo(report + "second/");
            assertNull(second.getElementById("attributes"));
        }
    }
}
