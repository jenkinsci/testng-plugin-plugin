package hudson.plugins.testng.results;

import static org.htmlunit.WebAssert.*;
import static org.junit.jupiter.api.Assertions.*;

import hudson.Launcher;
import hudson.model.AbstractBuild;
import hudson.model.BuildListener;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.Result;
import hudson.plugins.testng.CommonUtil;
import hudson.plugins.testng.Constants;
import hudson.plugins.testng.PluginImpl;
import hudson.plugins.testng.Publisher;
import hudson.plugins.testng.PublisherTest;
import hudson.plugins.testng.TestNGProjectAction;
import hudson.tasks.test.AbstractTestResultAction;
import hudson.tasks.test.TestResult;
import java.io.IOException;
import java.util.Collection;
import org.htmlunit.html.HtmlElement;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.CreateFileBuilder;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestBuilder;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

/**
 * Tests for {@link MethodResult}'s view page
 *
 * @author nullin
 */
@WithJenkins
class MethodResultTest {

    @BeforeEach
    void allowUnescapedHTML() {
        /* Close the SECURITY-2788 escape hatch before starting a test */
        PublisherTest.setAllowUnescapedHTML(false);
    }

    @AfterEach
    void disallowUnescapedHTML() {
        /* Close the SECURITY-2788 escape hatch after ending a test */
        PublisherTest.setAllowUnescapedHTML(false);
    }

    @Test
    void testEscapeExceptionMessageTrue(JenkinsRule r) throws Exception {
        FreeStyleProject p = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        publisher.setEscapeTestDescp(false);
        publisher.setEscapeExceptionMsg(true);
        publisher.setFailedFails(100); // this prevents default fail thresholds from determining result
        p.getPublishersList().add(publisher);
        p.onCreatedFromScratch(); // to setup project action

        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_XML_EXP_MSG_XML);
                build.getWorkspace().child("testng.xml").write(contents, "UTF-8");
                return true;
            }
        });

        // run build
        FreeStyleBuild build = p.scheduleBuild2(0).get();
        assertEquals(Result.UNSTABLE, build.getResult());

        // Compare output
        String methodUrl = build.getUrl() + PluginImpl.URL + "/gov.nasa.jpl/FoobarTests/b";
        HtmlPage page = r.createWebClient().goTo(methodUrl);
        HtmlElement expMsg = page.getHtmlElementById("exp-msg");
        String contents = expMsg.getTextContent();
        r.assertStringContains(contents, "</a>"); // escaped HTML so it shows up as string
    }

    @Test
    void testEscapeExceptionMessageFalse(JenkinsRule r) throws Exception {
        PublisherTest.setAllowUnescapedHTML(true); // Open the SECURITY-2788 escape hatch for this test
        FreeStyleProject p = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        publisher.setEscapeTestDescp(false);
        publisher.setEscapeExceptionMsg(false);
        p.getPublishersList().add(publisher);
        p.onCreatedFromScratch(); // to setup project action

        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_XML_EXP_MSG_XML);
                build.getWorkspace().child("testng.xml").write(contents, "UTF-8");
                return true;
            }
        });

        // run build
        FreeStyleBuild build = p.scheduleBuild2(0).get();

        // Compare output
        String methodUrl = build.getUrl() + PluginImpl.URL + "/gov.nasa.jpl/FoobarTests/b";
        HtmlPage page = r.createWebClient().goTo(methodUrl);
        HtmlElement expMsg = page.getHtmlElementById("exp-msg");
        String contents = expMsg.getTextContent();
        assertFalse(contents.contains("</a>")); // non-escaped HTML so it shouldn't show up as text
    }

    @Test
    void testEscapeDescriptionFalse(JenkinsRule r) throws Exception {
        PublisherTest.setAllowUnescapedHTML(true); // Open the SECURITY-2788 escape hatch for this test
        FreeStyleProject p = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        publisher.setEscapeTestDescp(false);
        publisher.setEscapeExceptionMsg(false);
        p.getPublishersList().add(publisher);
        p.onCreatedFromScratch(); // to setup project action

        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_DESCRIPTION_HTML);
                build.getWorkspace().child("testng.xml").write(contents, "UTF-8");
                return true;
            }
        });

        // run build
        FreeStyleBuild build = p.scheduleBuild2(0).get();

        // Compare output
        String methodUrl = build.getUrl() + PluginImpl.URL + "/com.test/UploadTest/uploadFile";
        HtmlPage page = r.createWebClient().goTo(methodUrl);
        HtmlElement description = page.getHtmlElementById("description");
        String contents = description.getTextContent();
        assertFalse(contents.contains("</a>")); // non-escaped HTML so it doesn't show up as text
        assertFalse(contents.contains("<a href=\"")); // non-escaped HTML
    }

    @Test
    void testEscapeDescriptionTrue(JenkinsRule r) throws Exception {
        FreeStyleProject p = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        publisher.setEscapeTestDescp(true);
        publisher.setEscapeExceptionMsg(false);
        p.getPublishersList().add(publisher);
        p.onCreatedFromScratch(); // to setup project action

        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_DESCRIPTION_HTML);
                build.getWorkspace().child("testng.xml").write(contents, "UTF-8");
                return true;
            }
        });

        // run build
        FreeStyleBuild build = p.scheduleBuild2(0).get();

        // Compare output
        String methodUrl = build.getUrl() + PluginImpl.URL + "/com.test/UploadTest/uploadFile";
        HtmlPage page = r.createWebClient().goTo(methodUrl);
        HtmlElement description = page.getHtmlElementById("description");
        String contents = description.getTextContent();
        r.assertStringContains(contents, "</a>"); // escaped HTML so it shows up as text
    }

    /**
     * Tests to make sure that newline characters are escaped correctly in description and exception
     * message even when escape settings are set to false.
     *
     * <p>Note that newline in description has to be denoted by &#10; as it's an attribute in testng
     * result XML, where as exception message doesn't as it's wrapped in a CDATA
     *
     * @throws Exception
     */
    @Test
    void testMultilineDescriptionAndExceptionMessage(JenkinsRule r) throws Exception {
        PublisherTest.setAllowUnescapedHTML(true); // Open the SECURITY-2788 escape hatch for this test
        FreeStyleProject p = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        publisher.setEscapeTestDescp(false);
        publisher.setEscapeExceptionMsg(false);
        p.getPublishersList().add(publisher);
        p.onCreatedFromScratch(); // to setup project action

        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_MULTILINE_EXCEPTION_AND_DESCRIPTION);
                build.getWorkspace().child("testng.xml").write(contents, "UTF-8");
                return true;
            }
        });

        // run build
        FreeStyleBuild build = p.scheduleBuild2(0).get();

        // Compare output
        String methodUrl = build.getUrl() + PluginImpl.URL + "/com.fakepkg.test/FoobarTests/test";
        HtmlPage page = r.createWebClient().goTo(methodUrl);
        HtmlElement description = page.getHtmlElementById("description");
        assertEquals(2, description.getElementsByTagName("br").size());

        HtmlElement exp = page.getHtmlElementById("exp-msg");
        assertEquals(4, exp.getElementsByTagName("br").size());
    }

    @Issue("JENKINS-76069")
    @Test
    void disableMethodTrendChart(JenkinsRule r) throws Exception {
        FreeStyleProject project = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        project.getPublishersList().add(publisher);
        project.getBuildersList()
                .add(new CreateFileBuilder(
                        "testng.xml", CommonUtil.getContents(Constants.TESTNG_XML_REPORTER_LOG_OUTPUT)));
        project.scheduleBuild2(0).get();
        FreeStyleBuild build = project.scheduleBuild2(0).get();
        String method = build.getUrl() + PluginImpl.URL + "/org.example.test/ExampleIntegrationTest/FirstTest/";

        String property = "hudson.plugins.testng.results.MethodResult.disableTrendChart";
        String previous = System.setProperty(property, "true");
        try (var client = r.createWebClient()) {
            HtmlPage page = client.goTo(method);
            assertNotNull(page.getElementById("reporter-output"));
            assertTrue(project.getAction(TestNGProjectAction.class).isGraphActive());
            String projectGraph = project.getUrl() + PluginImpl.URL + "/graph";
            assertEquals(
                    200, client.goTo(projectGraph, "image/png").getWebResponse().getStatusCode());
            assertAll(
                    () -> assertElementNotPresent(page, "trend"),
                    () -> client.assertFails(method + "graph", 404),
                    () -> client.assertFails(method + "graphMap", 404));
        } finally {
            if (previous == null) {
                System.clearProperty(property);
            } else {
                System.setProperty(property, previous);
            }
        }
    }

    @Test
    void testReporterLogOutput(JenkinsRule r) throws Exception {
        FreeStyleProject p = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        p.getPublishersList().add(publisher);
        p.onCreatedFromScratch(); // to setup project action

        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_XML_REPORTER_LOG_OUTPUT);
                build.getWorkspace().child("testng.xml").write(contents, "UTF-8");
                return true;
            }
        });

        // run build
        FreeStyleBuild build = p.scheduleBuild2(0).get();

        // Compare output
        String methodUrl = build.getUrl() + PluginImpl.URL + "/org.example.test/ExampleIntegrationTest/FirstTest";
        HtmlPage page = r.createWebClient().goTo(methodUrl);
        HtmlElement reporterOutput = page.getHtmlElementById("reporter-output");
        String contents = reporterOutput.getTextContent();
        r.assertStringContains(contents, "Some Reporter.log() statement");
        r.assertStringContains(contents, "Another Reporter.log() statement");
    }

    /**
     * Test some conditions in method result view using testng result xml
     *
     * @throws Exception
     */
    @Test
    void testMethodResults1(JenkinsRule r) throws Exception {
        FreeStyleProject p = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        p.getPublishersList().add(publisher);
        p.onCreatedFromScratch(); // to setup project action

        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_XML_TESTNG);
                build.getWorkspace().child("testng.xml").write(contents, "UTF-8");
                return true;
            }
        });

        // run build
        FreeStyleBuild build = p.scheduleBuild2(0).get();
        TestNGResult testngResult =
                (TestNGResult) build.getAction(AbstractTestResultAction.class).getResult();
        TestResult methodResult = testngResult.findCorrespondingResult(PluginImpl.URL + "/test/Test1/includedGroups_1");

        // Compare output for a method
        String urlPrefix = build.getUrl() + PluginImpl.URL;
        HtmlPage page = r.createWebClient().goTo(urlPrefix + "/test/Test1/includedGroups_1/");
        HtmlElement element = page.getHtmlElementById("parent");
        String contents = element.getTextContent();
        // information about class and time taken
        r.assertStringContains(contents, "test.Test1");
        assertTrue(element.getAttribute("href").endsWith(urlPrefix + "/test/Test1"));

        // duration string
        r.assertStringContains(page.getHtmlElementById("report").getTextContent(), methodResult.getDurationString());

        // header containing method name
        element = (HtmlElement) page.getElementsByTagName("h1").get(0);
        assertEquals("includedGroups", element.getTextContent());

        // method status information
        element = page.getHtmlElementById("status");
        assertEquals("result-passed", element.getAttribute("class"));
        assertEquals("PASS", element.getTextContent());

        // this method has single group
        element = page.getHtmlElementById("groups");
        assertEquals("Group(s): current", element.getTextContent());

        // should have an img
        element = page.getHtmlElementById("report").getElementsByTagName("img").get(0);
        assertNotNull(element);
        assertEquals("trend", element.getAttribute("id"));
        assertEquals("graph", element.getAttribute("src"));
        assertEquals("graphMap", element.getAttribute("lazymap"));
        assertEquals("[Method Execution Trend Chart]", element.getAttribute("alt"));

        // following shouldn't be present on page
        assertElementNotPresent(page, "inst-name");
        assertElementNotPresent(page, "params");
        assertElementNotPresent(page, "reporter-output");
        assertElementNotPresent(page, "exp-msg");

        // method run using two parameters
        page = r.createWebClient().goTo(urlPrefix + "/test.dataprovider/Sample1Test/verifyNames_1/");
        element = page.getHtmlElementById("params");
        contents = element.getTextContent();
        // information about class and time taken
        r.assertStringContains(contents, "Parameter #1");
        r.assertStringContains(contents, "Parameter #2");
        r.assertStringContains(contents, "Anne Marie");
        r.assertStringContains(contents, "37");
    }

    @Issue("JENKINS-65146")
    @Test
    void methodHistoryFollowsDataProviderParametersAcrossBuilds(JenkinsRule r) throws Exception {
        FreeStyleProject project = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        project.getPublishersList().add(publisher);

        String report = """
                <testng-results><suite name="suite"><test name="test"><class name="Colors">
                  %s
                </class></test></suite></testng-results>
                """;
        String row = """
                <test-method name="check" status="PASS" started-at="2024-01-01T00:00:00Z" duration-ms="%d">
                  <params><param index="0">%s</param><param index="1">%s</param></params>
                </test-method>
                """;
        String red = "<value>red</value>";
        String indentedRed = "<value>\n  <![CDATA[red]]>\n</value>";
        String nil = "<value is-null=\"true\"/>";
        String nullFirst = row.formatted(500, nil, red);
        String firstInvocation = row.formatted(750, red, nil);

        // The second check(red, null) moves from check_2 to check_1, then blue takes its place.
        FreeStyleBuild first = buildWithReport(
                r, project, report.formatted(nullFirst + firstInvocation + row.formatted(1250, indentedRed, nil)));
        FreeStyleBuild second = buildWithReport(
                r, project, report.formatted(firstInvocation + row.formatted(2500, red, nil) + nullFirst));
        String replacement = row.formatted(3000, "<value>blue</value>", nil);
        buildWithReport(r, project, report.formatted(firstInvocation + replacement + nullFirst));

        String method = PluginImpl.URL + "/No%20Package/Colors/check";
        try (var client = r.createWebClient()) {
            String map = client.goTo(second.getUrl() + method + "_1/graphMap", "text/plain")
                    .getWebResponse()
                    .getContentAsString();
            HtmlElement chart = client.loadHtmlCodeIntoCurrentWindow(map).getBody();
            String root = r.getURL().getPath();
            assertEquals(3, chart.getElementsByTagName("area").size());
            assertChartBar(chart, root + first.getUrl() + method + "_2/", 1.25);
            assertChartBar(chart, root + second.getUrl() + method + "_1/", 2.5);
            assertFalse(chart.getOneHtmlElementByAttribute("area", "title", "unknown")
                    .hasAttribute("href"));
        }
    }

    private static FreeStyleBuild buildWithReport(JenkinsRule r, FreeStyleProject project, String report)
            throws Exception {
        project.getBuildersList().replace(new CreateFileBuilder("testng.xml", report));
        return r.buildAndAssertSuccess(project);
    }

    private static void assertChartBar(HtmlElement chart, String url, double seconds) {
        HtmlElement bar = chart.getOneHtmlElementByAttribute("area", "href", url);
        assertEquals("%.3f secs".formatted(seconds), bar.getAttribute("title"), url);
    }

    /**
     * Testing method result view with data provider tests that pass/fail
     *
     * @throws Exception
     */
    @Test
    void testMethodResults_dataProviderTests(JenkinsRule r) throws Exception {
        FreeStyleProject p = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        p.getPublishersList().add(publisher);
        p.onCreatedFromScratch(); // to setup project action

        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_XML_DATAPROVIDER);
                build.getWorkspace().child("testng.xml").write(contents, "UTF-8");
                return true;
            }
        });

        // run build
        FreeStyleBuild build = p.scheduleBuild2(0).get();

        // Compare output for a dp method that failed
        String urlPrefix = build.getUrl() + PluginImpl.URL;
        JenkinsRule.WebClient wc = r.createWebClient();
        HtmlPage page = wc.goTo(urlPrefix + "/org.jenkins/TestDataProvider/test/");

        // method status information
        HtmlElement element = page.getHtmlElementById("status");
        assertEquals("result-failed", element.getAttribute("class"));
        assertEquals("FAIL", element.getTextContent());

        // this method has single parameter
        element = page.getHtmlElementById("params");
        String contents = element.getTextContent();
        r.assertStringContains(contents, "Parameter #1");
        r.assertStringContains(contents, "Value");
        assertFalse(contents.contains("Parameter #2"));

        // this method has no groups or reporter output
        assertElementNotPresent(page, "groups");
        assertElementNotPresent(page, "reporter-output");

        // this method has exception with no message
        element = (HtmlElement) page.getElementsByTagName("h3").get(0);
        assertEquals("Exception java.lang.AssertionError", element.getTextContent());
        element = page.getHtmlElementById("exp-msg");
        r.assertStringContains(element.getTextContent(), "(none)");
        element = page.getHtmlElementById("exp-st");
        r.assertStringContains(element.getTextContent(), "org.jenkins.TestDataProvider.test(TestDataProvider.java:15)");

        // compare output for a dp method that passed
        page = wc.goTo(urlPrefix + "/org.jenkins/TestDataProvider/test_2/");

        // method status information
        element = page.getHtmlElementById("status");
        assertEquals("result-passed", element.getAttribute("class"));
        assertEquals("PASS", element.getTextContent());

        // this method has single parameter
        element = page.getHtmlElementById("params");
        contents = element.getTextContent();
        r.assertStringContains(contents, "Parameter #1");
        r.assertStringContains(contents, "2");
        assertFalse(contents.contains("Parameter #2"));

        assertElementNotPresent(page, "inst-name");
        assertElementNotPresent(page, "groups");
        assertElementNotPresent(page, "reporter-output");
        assertElementNotPresent(page, "exp-msg");
        assertElementNotPresent(page, "exp-st");
    }

    /**
     * Testing method result view with tests that have instance names
     *
     * @throws Exception
     */
    @Test
    void testMethodResults_testInstanceNames(JenkinsRule r) throws Exception {
        FreeStyleProject p = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        p.getPublishersList().add(publisher);
        p.onCreatedFromScratch(); // to setup project action

        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_XML_INSTANCE_NAME);
                build.getWorkspace().child("testng.xml").write(contents, "UTF-8");
                return true;
            }
        });

        // run build
        FreeStyleBuild build = p.scheduleBuild2(0).get();

        // Compare output for a dp method that failed
        String urlPrefix = build.getUrl() + PluginImpl.URL;
        JenkinsRule.WebClient wc = r.createWebClient();
        HtmlPage page = wc.goTo(urlPrefix + "/testng.instancename/MyITestFactoryTest/factoryTest1/");

        // method instance name information
        HtmlElement element = page.getHtmlElementById("inst-name");
        r.assertStringContains(element.getTextContent(), "FACTORY_VMFS");
    }

    @Issue("JENKINS-72205")
    @Test
    void testMissingSubpathOnMethodResultDoesNotThrowNpe(JenkinsRule r) throws Exception {
        FreeStyleProject p = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        p.getPublishersList().add(publisher);
        p.onCreatedFromScratch();

        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_XML_TESTNG);
                build.getWorkspace().child("testng.xml").write(contents, "UTF-8");
                return true;
            }
        });

        FreeStyleBuild build = p.scheduleBuild2(0).get();
        String methodUrl = build.getUrl() + PluginImpl.URL + "/test/Test1/includedGroups_1/";

        JenkinsRule.WebClient wc = r.createWebClient();
        wc.assertFails(methodUrl + "nonexistent", 404);
        assertEquals(
                200, wc.goTo(methodUrl + "graph", "image/png").getWebResponse().getStatusCode());
        assertEquals(200, wc.goTo(methodUrl + "graphMap", null).getWebResponse().getStatusCode());

        BaseResult resultWithNullChildren = new BaseResult("leaf") {
            @Override
            public Collection<? extends TestResult> getChildren() {
                return null;
            }

            @Override
            public boolean hasChildren() {
                return false;
            }
        };
        assertNull(resultWithNullChildren.getDynamic("token", null, null));
        assertNull(resultWithNullChildren.findCorrespondingResult("leaf/child"));
    }
}
