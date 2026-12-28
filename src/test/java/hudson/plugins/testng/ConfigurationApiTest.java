package hudson.plugins.testng;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import hudson.model.FreeStyleProject;
import java.io.IOException;
import net.sf.json.JSONArray;
import net.sf.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.CreateFileBuilder;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class ConfigurationApiTest {
    @Test
    @Issue("JENKINS-26795")
    void exposesConfigurationMethodsOnlyInDetailedReports(JenkinsRule jenkins) throws Exception {
        FreeStyleProject project = jenkins.createFreeStyleProject();
        String report = CommonUtil.getContents(Constants.TESTNG_XML_REPORTER_LOG_OUTPUT);
        project.getBuildersList().add(new CreateFileBuilder("testng.xml", report));
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("testng.xml");
        project.getPublishersList().add(publisher);

        var build = project.scheduleBuild2(0).get();
        String url = build.getUrl() + PluginImpl.URL + "/api/json?depth=";
        try (var client = jenkins.createWebClient()) {
            JSONObject summary = firstClass(client, url + 3);
            assertFalse(summary.containsKey("configuration-method"));
            assertEquals(2, summary.getJSONArray("test-method").size());

            JSONObject detailed = firstClass(client, url + 4);
            assertTrue(detailed.containsKey("configuration-method"));
            JSONArray configs = detailed.getJSONArray("configuration-method");
            assertEquals(2, configs.size());
            assertEquals("beforeClass", configs.getJSONObject(0).getString("name"));
            assertEquals("beforeMethod", configs.getJSONObject(1).getString("name"));
            assertEquals("PASS", configs.getJSONObject(0).getString("status"));
            assertEquals(2, detailed.getJSONArray("test-method").size());
        }
    }

    private static JSONObject firstClass(JenkinsRule.WebClient client, String url) throws IOException {
        return client.getJSON(url)
                .getJSONObject()
                .getJSONArray("package")
                .getJSONObject(0)
                .getJSONArray("classs")
                .getJSONObject(0);
    }
}
