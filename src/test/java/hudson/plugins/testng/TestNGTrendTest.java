package hudson.plugins.testng;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;

import edu.hm.hafner.echarts.ChartModelConfiguration;
import hudson.ExtensionList;
import hudson.Launcher;
import hudson.model.AbstractBuild;
import hudson.model.BuildListener;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.User;
import hudson.tasks.junit.TestResult;
import hudson.tasks.junit.TestResultAction;
import io.jenkins.plugins.metrics.model.TrendChartDefinition;
import io.jenkins.plugins.metrics.model.TrendChartProvider;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestBuilder;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

/**
 * The trend of the TestNG results. The job page shows the trend unless both the new job page and the new build page
 * are on: then the Trends tab of the build (metrics-aggregation plugin) shows it, with the test results trend of the
 * test result actions.
 */
@WithJenkins
class TestNGTrendTest {

    private static final String GRAPH = PluginImpl.URL + "/graph";

    private JenkinsRule r;

    private FreeStyleProject project;

    @BeforeEach
    void setUp(JenkinsRule r) throws Exception {
        this.r = r;
        r.jenkins.setSecurityRealm(r.createDummySecurityRealm());
        User.getById("alice", true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of("new-job-page.flag", "true", "new-build-page.flag", "true")));
        User.getById("bob", true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of("new-job-page.flag", "false", "new-build-page.flag", "false")));
        User.getById("carol", true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of("new-job-page.flag", "true", "new-build-page.flag", "false")));
        User.getById("dave", true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of("new-job-page.flag", "false", "new-build-page.flag", "true")));
        project = r.createFreeStyleProject("p");
        Publisher publisher = new Publisher();
        publisher.setReportFilenamePattern("some.xml");
        project.getPublishersList().add(publisher);
        project.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                String contents = CommonUtil.getContents(Constants.TESTNG_XML_PRECHECKINS);
                build.getWorkspace().child("some.xml").write(contents, "UTF-8");
                return true;
            }
        });
    }

    @Test
    void newJobAndBuildPagesHaveNoTrendOnJobPage() throws Exception {
        buildTwice();
        assertThat(jobPage("alice"), not(containsString(GRAPH)));
    }

    @Test
    void classicJobAndBuildPagesShowTrendOnJobPage() throws Exception {
        buildTwice();
        assertThat(jobPage("bob"), containsString(GRAPH));
    }

    @Test
    void newJobPageOnlyShowsTrendOnJobPage() throws Exception {
        buildTwice();
        assertThat(jobPage("carol"), containsString(GRAPH));
    }

    @Test
    void newBuildPageOnlyShowsTrendOnJobPage() throws Exception {
        buildTwice();
        assertThat(jobPage("dave"), containsString(GRAPH));
    }

    @Test
    void trendsTabWithJUnitResultsFirstLeavesTrendOnJobPage() throws Exception {
        project.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener) {
                build.addAction(new TestResultAction(build, new TestResult(), listener));
                return true;
            }
        });
        buildTwice();
        assertThat(jobPage("alice"), containsString(GRAPH));
    }

    @Test
    void trendsTabShowsTestResultsTrend() throws Exception {
        buildTwice();
        FreeStyleBuild build = project.getLastBuild();
        TestNGTestResultBuildAction action = build.getAction(TestNGTestResultBuildAction.class);

        List<TrendChartDefinition> charts = ExtensionList.lookup(TrendChartProvider.class).stream()
                .flatMap(provider -> provider.createCharts(build).stream())
                .filter(chart -> chart.getUrl().equals(Optional.of(PluginImpl.URL)))
                .filter(TrendChartDefinition::isVisibleByDefault)
                .toList();
        assertThat(charts, hasSize(1));
        String model = charts.get(0).createModel(new ChartModelConfiguration());
        assertThat(model, containsString("\"buildNumbers\":[1,2]"));
        int passed = action.getTotalCount() - action.getFailCount() - action.getSkipCount();
        assertThat(model, containsString("\"data\":[" + passed + "," + passed + "]"));
        assertThat(model, containsString("\"name\":\"Skipped\""));
        assertThat(model, containsString("\"name\":\"Failed\""));
    }

    @Test
    void buildWithoutResultsHasNoTrend() throws Exception {
        FreeStyleBuild build = r.buildAndAssertSuccess(r.createFreeStyleProject());
        assertThat(
                ExtensionList.lookup(TrendChartProvider.class).stream()
                        .mapToLong(provider -> provider.createCharts(build).size())
                        .sum(),
                is(0L));
    }

    private void buildTwice() throws Exception {
        project.scheduleBuild2(0).get();
        project.scheduleBuild2(0).get();
    }

    private String jobPage(String user) throws Exception {
        try (JenkinsRule.WebClient wc =
                r.createWebClient().withJavaScriptEnabled(false).login(user)) {
            return wc.getPage(project).asXml();
        }
    }
}
