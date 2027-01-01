package hudson.plugins.testng;

import static org.junit.jupiter.api.Assertions.*;

import hudson.model.FreeStyleProject;
import hudson.model.Result;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.CreateFileBuilder;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class MissingResultsTest {

    @Issue("JENKINS-47620")
    @Test
    void pipelineCanHandleMissingReports(JenkinsRule r) throws Exception {
        WorkflowJob job = r.jenkins.createProject(WorkflowJob.class, "pipeline");
        job.setDefinition(new CpsFlowDefinition("""
                node {
                    testNG()
                    echo 'default completed'
                    try {
                        testNG(failOnMissingResults: true)
                    } catch (e) {
                        echo "Publisher failed: ${e.message}"
                    }
                }
                """, true));
        var run = r.buildAndAssertSuccess(job);
        r.assertLogContains("default completed", run);
        r.assertLogContains("Publisher failed: Did not find any matching files.", run);
    }

    @Issue("JENKINS-32933")
    @Test
    void freestyleRequiresTestMethodsOnlyWhenEnabled(JenkinsRule r) throws Exception {
        FreeStyleProject job = r.createFreeStyleProject();
        Publisher publisher = new Publisher();
        job.getPublishersList().add(publisher);
        r.buildAndAssertSuccess(job);
        publisher.setFailOnMissingResults(true);
        r.assertBuildStatus(Result.FAILURE, job.scheduleBuild2(0));

        String report = "<testng-results><suite name='s'><test name='t'><class name='example.Tests'>"
                + "%s</class></test></suite></testng-results>";
        job.getBuildersList().replace(new CreateFileBuilder("testng-results.xml", report.formatted("")));
        var empty = r.assertBuildStatus(Result.FAILURE, job.scheduleBuild2(0));
        r.assertLogContains("TestNG reports contained no test methods.", empty);

        job.getBuildersList().replace(new CreateFileBuilder("testng-results.xml", "<broken>"));
        var malformed = r.assertBuildStatus(Result.FAILURE, job.scheduleBuild2(0));
        r.assertLogContains("Found matching files but did not find any TestNG results.", malformed);

        String skipped = "<test-method name='sample' status='SKIP' duration-ms='0' started-at='2026-01-01T00:00:00Z'/>";
        // The malformed file should not hide results from a second report.
        job.getBuildersList().add(new CreateFileBuilder("other/testng-results.xml", report.formatted(skipped)));
        var run = r.buildAndAssertSuccess(job);
        assertEquals(1, run.getAction(TestNGTestResultBuildAction.class).getSkipCount());
        publisher.setFailedSkips(0);
        r.assertBuildStatus(Result.FAILURE, job.scheduleBuild2(0));
    }
}
