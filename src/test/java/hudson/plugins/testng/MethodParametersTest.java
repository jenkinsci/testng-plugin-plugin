package hudson.plugins.testng;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.htmlunit.html.HtmlElement;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.CreateFileBuilder;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class MethodParametersTest {
    @Issue("JENKINS-10462")
    @Test
    void distinguishInvocationsInBuildAndReportLinks(JenkinsRule r) throws Exception {
        var project = r.createFreeStyleProject();
        project.getBuildersList().add(new CreateFileBuilder("testng-results.xml", """
                <testng-results><suite name="suite"><test name="tests"><class name="example.Cases">
                  <test-method name="run" status="FAIL" duration-ms="1" started-at="2025-01-01T00:00:00Z">
                    <params>
                      <param index="0"><value><![CDATA[<one> & two]]></value></param>
                      <param index="1"><value><![CDATA[3]]></value></param>
                    </params>
                  </test-method>
                  <test-method name="run" status="FAIL" duration-ms="1" started-at="2025-01-01T00:00:01Z">
                    <params><param index="0"><value><![CDATA[4]]></value></param></params>
                  </test-method>
                  <test-method name="run" status="SKIP" duration-ms="0" started-at="2025-01-01T00:00:02Z">
                    <params><param index="0"><value><![CDATA[5]]></value></param></params>
                  </test-method>
                </class></test></suite></testng-results>
                """));
        project.getPublishersList().add(new Publisher());
        var build = project.scheduleBuild2(0).get();
        String report = build.getUrl() + PluginImpl.URL + "/";
        var resultsByPackage =
                build.getAction(TestNGTestResultBuildAction.class).getResult().getPackageMap();
        String rows = resultsByPackage.get("example").getAllSortedTestMethodsByStartTime();
        assertTrue(rows.contains("Cases.run(&lt;one&gt; &amp; two, 3)"));
        assertTrue(rows.contains("Cases.run(4)"));
        try (var client = r.createWebClient().withJavaScriptEnabled(false)) {
            HtmlPage summary = client.goTo(build.getUrl());
            HtmlPage results = client.goTo(report);
            HtmlPage testClass = client.goTo(report + "example/Cases/");
            assertAll(
                    () -> assertLinks(summary, "example.Cases."),
                    () -> assertLinks(results, "example.Cases."),
                    () -> assertLinks(testClass, ""));
        }
    }

    private static void assertLinks(HtmlPage page, String prefix) {
        var labels = List.of("run(<one> & two, 3)", "run(4)", "run(5)");
        for (int i = 0; i < labels.size(); i++) {
            String path = "/example/Cases/run" + (i == 0 ? "" : "_" + i);
            HtmlElement link = page.querySelector("a[href$='" + path + "']");
            assertNotNull(link, path);
            assertEquals(prefix + labels.get(i), link.getTextContent());
        }
    }
}
