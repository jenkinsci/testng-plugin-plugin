package hudson.plugins.testng;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.AbortException;
import hudson.EnvVars;
import hudson.Extension;
import hudson.FilePath;
import hudson.Launcher;
import hudson.model.AbstractBuild;
import hudson.model.AbstractProject;
import hudson.model.Result;
import hudson.model.Run;
import hudson.model.TaskListener;
import hudson.plugins.testng.results.TestNGResult;
import hudson.tasks.BuildStepDescriptor;
import hudson.tasks.BuildStepMonitor;
import hudson.tasks.Recorder;
import hudson.util.FormValidation;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import jenkins.tasks.SimpleBuildStep;
import net.sf.json.JSONObject;
import org.jenkinsci.Symbol;
import org.kohsuke.stapler.*;
import org.kohsuke.stapler.verb.POST;

/** This class defines a @Publisher and @Extension */
public class Publisher extends Recorder implements SimpleBuildStep {
    private static final Logger LOGGER = Logger.getLogger(Publisher.class.getName());

    // ant style regex pattern to find report files
    private String reportFilenamePattern = "**/testng-results.xml";
    private boolean failOnMissingResults;
    // should test description be HTML escaped or not
    private boolean escapeTestDescp = true;
    // should exception messages be HTML escaped or not
    private boolean escapeExceptionMsg = true;
    // failed config mark build as failure
    private boolean failureOnFailedTestConfig = false;
    // should failed builds be included in graphs or not
    private boolean showFailedBuilds = false;
    // v1.11 - marked transient and here just for backward compatibility
    @Deprecated
    public transient boolean unstableOnSkippedTests;
    // number of skips that will trigger "Unstable"
    private Integer unstableSkips = 100;
    // number of fails that will trigger "Unstable"
    private Integer unstableFails = 0;
    // number of skips that will trigger "Failed"
    private Integer failedSkips = 100;
    // number of fails that will trigger "Failed"
    private Integer failedFails = 100;
    private Integer thresholdMode = 2;

    /** SECURITY-2788 - do not allow unescaped HTML in description or exception message */
    /* Log a warning if the value is set to true */
    private static final boolean ALLOW_UNESCAPED_HTML =
            Boolean.valueOf(System.getProperty("hudson.plugins.testng.Publisher.allowUnescapedHTML", "false"));

    private static boolean allowUnescapedHTML = ALLOW_UNESCAPED_HTML;

    /* Package protected for testability */
    static void setAllowUnescapedHTML(boolean value) {
        allowUnescapedHTML = value;
    }

    /* Package protected for testability */
    static boolean getAllowUnescapedHTML() {
        return allowUnescapedHTML;
    }

    static {
        if (ALLOW_UNESCAPED_HTML) {
            LOGGER.log(
                    Level.WARNING,
                    "You are vulnerable to a cross-site scripting attack through the TestNG plugin. Remove the system property hudson.plugins.testng.Publisher.allowUnescapedHTML from your Jenkins controller startup.");
        }
    }

    @Extension
    public static final DescriptorImpl DESCRIPTOR = new DescriptorImpl();

    @DataBoundConstructor
    public Publisher() {}

    public String getReportFilenamePattern() {
        return reportFilenamePattern;
    }

    @DataBoundSetter
    public void setReportFilenamePattern(String reportFilenamePattern) {
        this.reportFilenamePattern = reportFilenamePattern;
    }

    public boolean getFailOnMissingResults() {
        return failOnMissingResults;
    }

    @DataBoundSetter
    public void setFailOnMissingResults(boolean failOnMissingResults) {
        this.failOnMissingResults = failOnMissingResults;
    }

    public boolean getEscapeTestDescp() {
        if (allowUnescapedHTML) {
            return escapeTestDescp;
        } else {
            return true;
        }
    }

    @DataBoundSetter
    public void setEscapeTestDescp(boolean escapeTestDescp) {
        if (allowUnescapedHTML) {
            this.escapeTestDescp = escapeTestDescp;
        } else {
            this.escapeTestDescp = true;
        }
    }

    public boolean getEscapeExceptionMsg() {
        if (allowUnescapedHTML) {
            return escapeExceptionMsg;
        } else {
            return true;
        }
    }

    @DataBoundSetter
    public void setEscapeExceptionMsg(boolean escapeExceptionMsg) {
        if (allowUnescapedHTML) {
            this.escapeExceptionMsg = escapeExceptionMsg;
        } else {
            this.escapeExceptionMsg = true;
        }
    }

    public boolean getFailureOnFailedTestConfig() {
        return failureOnFailedTestConfig;
    }

    @DataBoundSetter
    public void setFailureOnFailedTestConfig(boolean failureOnFailedTestConfig) {
        this.failureOnFailedTestConfig = failureOnFailedTestConfig;
    }

    public boolean getShowFailedBuilds() {
        return showFailedBuilds;
    }

    @DataBoundSetter
    public void setShowFailedBuilds(boolean showFailedBuilds) {
        this.showFailedBuilds = showFailedBuilds;
    }

    public Integer getUnstableSkips() {
        return unstableSkips;
    }

    @DataBoundSetter
    public void setUnstableSkips(Integer unstableSkips) {
        this.unstableSkips = unstableSkips;
    }

    public Integer getUnstableFails() {
        return unstableFails;
    }

    @DataBoundSetter
    public void setUnstableFails(Integer unstableFails) {
        this.unstableFails = unstableFails;
    }

    public Integer getFailedSkips() {
        return failedSkips;
    }

    @DataBoundSetter
    public void setFailedSkips(Integer failedSkips) {
        this.failedSkips = failedSkips;
    }

    public Integer getFailedFails() {
        return failedFails;
    }

    @DataBoundSetter
    public void setFailedFails(Integer failedFails) {
        this.failedFails = failedFails;
    }

    public Integer getThresholdMode() {
        return thresholdMode;
    }

    @DataBoundSetter
    public void setThresholdMode(Integer thresholdMode) {
        this.thresholdMode = thresholdMode;
    }

    public BuildStepMonitor getRequiredMonitorService() {
        return BuildStepMonitor.NONE;
    }

    /** {@inheritDoc} */
    @Override
    public BuildStepDescriptor<hudson.tasks.Publisher> getDescriptor() {
        return DESCRIPTOR;
    }

    /** {@inheritDoc} */
    @Override
    public void perform(Run<?, ?> build, FilePath workspace, Launcher launcher, final TaskListener listener)
            throws InterruptedException, IOException {

        PrintStream logger = listener.getLogger();

        if (Result.ABORTED.equals(build.getResult())) {
            logger.println("Build Aborted. Not looking for any TestNG results.");
            return;
        }

        String pathsPattern;
        if (build instanceof AbstractBuild<?, ?> abstractBuild) {
            // replace any variables in the user specified pattern
            EnvVars env = build.getEnvironment(listener);
            env.overrideAll(abstractBuild.getBuildVariables());
            pathsPattern = env.expand(reportFilenamePattern);
        } else {
            pathsPattern = reportFilenamePattern;
        }

        logger.println("TestNG Reports Processing: START");
        logger.println("Looking for TestNG results report in workspace using pattern: " + pathsPattern);
        FilePath[] paths = locateReports(workspace, pathsPattern);

        if (paths.length == 0) {
            missingResults(logger, "Did not find any matching files.");
            return;
        }

        /*
         * filter out the reports based on timestamps. See JENKINS-12187
         */
        paths = checkReports(build, paths, logger);
        if (failOnMissingResults && paths.length == 0) {
            throw new AbortException("No matching TestNG reports were produced by this build.");
        }

        boolean filesSaved = saveReports(getTestNGReport(build), paths, logger);
        if (!filesSaved) {
            missingResults(logger, "Failed to save TestNG XML reports");
            return;
        }

        TestNGResult results = new TestNGResult();
        try {
            results = TestNGTestResultBuildAction.loadResults(build, logger);
        } catch (Throwable t) {
            // Keep parser diagnostics in the log even if missing results fail the step.
            t.printStackTrace(logger);
        }

        if (results.getTestList().size() > 0) {
            // create an individual report for all of the results and add it to the build
            build.addAction(
                    new TestNGTestResultBuildAction(results, escapeTestDescp, escapeExceptionMsg, showFailedBuilds));
            if (failOnMissingResults && results.getTotalCount() == 0) {
                throw new AbortException("TestNG reports contained no test methods.");
            }
            if (failureOnFailedTestConfig && results.getFailedConfigCount() > 0) {
                logger.println("Failed configuration methods found. Marking build as FAILURE.");
                build.setResult(Result.FAILURE);
            } else {
                if (thresholdMode == 1) { // number of tests
                    if (results.getFailCount() > failedFails) {
                        logger.println("%d tests failed, which exceeded threshold of %d. Marking build as FAILURE"
                                .formatted(results.getFailCount(), failedFails));
                        build.setResult(Result.FAILURE);
                    } else if (results.getSkipCount() > failedSkips) {
                        logger.println("%d tests were skipped, which exceeded threshold of %d. Marking build as FAILURE"
                                .formatted(results.getSkipCount(), failedSkips));
                        build.setResult(Result.FAILURE);
                    } else if (results.getFailCount() > unstableFails) {
                        logger.println("%d tests failed, which exceeded threshold of %d. Marking build as UNSTABLE"
                                .formatted(results.getFailCount(), unstableFails));
                        build.setResult(Result.UNSTABLE);
                    } else if (results.getSkipCount() > unstableSkips) {
                        logger.println(
                                "%d tests were skipped, which exceeded threshold of %d. Marking build as UNSTABLE"
                                        .formatted(results.getSkipCount(), unstableSkips));
                        build.setResult(Result.UNSTABLE);
                    }
                } else if (thresholdMode == 2) { // percentage of tests
                    float failedPercent = 100 * results.getFailCount() / (float) results.getTotalCount();
                    float skipPercent = 100 * results.getSkipCount() / (float) results.getTotalCount();
                    if (failedPercent > failedFails) {
                        logger.println(
                                "%f%% of tests failed, which exceeded threshold of %d%%. Marking build as FAILURE"
                                        .formatted(failedPercent, failedFails));
                        build.setResult(Result.FAILURE);
                    } else if (skipPercent > failedSkips) {
                        logger.println(
                                "%f%% of tests were skipped, which exceeded threshold of %d%%. Marking build as FAILURE"
                                        .formatted(skipPercent, failedSkips));
                        build.setResult(Result.FAILURE);
                    } else if (failedPercent > unstableFails) {
                        logger.println(
                                "%f%% of tests failed, which exceeded threshold of %d%%. Marking build as UNSTABLE"
                                        .formatted(failedPercent, unstableFails));
                        build.setResult(Result.UNSTABLE);
                    } else if (skipPercent > unstableSkips) {
                        logger.println(
                                "%f%% of tests were skipped, which exceeded threshold of %d%%. Marking build as UNSTABLE"
                                        .formatted(skipPercent, unstableSkips));
                        build.setResult(Result.UNSTABLE);
                    }
                } else {
                    Exception e = new RuntimeException("Invalid threshold type: " + thresholdMode);
                    e.printStackTrace(logger);
                }
            }
        } else {
            missingResults(logger, "Found matching files but did not find any TestNG results.");
            return;
        }
        logger.println("TestNG Reports Processing: FINISH");
        return;
    }

    private void missingResults(PrintStream logger, String message) throws AbortException {
        if (failOnMissingResults) {
            throw new AbortException(message);
        }
        logger.println(message);
    }

    /**
     * Helps resolve XML configs for versions before 1.11 when these new config options were
     * introduced. See <a
     * href="https://www.jenkins.io/doc/developer/persistence/backward-compatibility/">backwards
     * compatibility with XStream</a>
     *
     * @return resolved object
     */
    protected Object readResolve() {
        if (unstableSkips == null) {
            unstableSkips = unstableOnSkippedTests ? 0 : 100;
        }
        if (unstableFails == null) {
            unstableFails = 0;
        }
        if (failedFails == null) {
            failedFails = 100;
        }
        if (failedSkips == null) {
            failedSkips = 100;
        }
        if (thresholdMode == null) {
            thresholdMode = 2;
        }
        return this;
    }

    /**
     * look for testng reports based in the configured parameter includes. 'filenamePattern' is - an
     * Ant-style pattern - a list of files and folders separated by the characters ;:,
     *
     * <p>NOTE: based on how things work for emma plugin for jenkins
     */
    static FilePath[] locateReports(FilePath workspace, String filenamePattern)
            throws IOException, InterruptedException {

        // First use ant-style pattern
        try {
            FilePath[] ret = workspace.list(filenamePattern);
            if (ret.length > 0) {
                return ret;
            }
        } catch (Exception e) {
        }

        // If it fails, do a legacy search
        List<FilePath> files = new ArrayList<FilePath>();
        String[] parts = filenamePattern.split("\\s*[;:,]+\\s*");
        for (String path : parts) {
            FilePath src = workspace.child(path);
            if (src.exists()) {
                if (src.isDirectory()) {
                    files.addAll(Arrays.asList(src.list("**/testng*.xml")));
                } else {
                    files.add(src);
                }
            }
        }
        return files.toArray(new FilePath[files.size()]);
    }

    /** Gets the directory to store report files */
    static FilePath getTestNGReport(Run<?, ?> build) {
        return new FilePath(new File(build.getRootDir(), "testng"));
    }

    static FilePath[] checkReports(Run<?, ?> build, FilePath[] paths, PrintStream logger) {
        List<FilePath> filePathList = new ArrayList<FilePath>(paths.length);

        for (FilePath report : paths) {
            /*
             * Check that the file was created as part of this build and is not
             * something left over from before.
             *
             * Checks that the last modified time of file is greater than the
             * start time of the build
             *
             */
            try {
                /*
                 * dividing by 1000 and comparing because we want to compare secs
                 * and not milliseconds
                 */
                if (build.getTimestamp().getTimeInMillis() / 1000 <= report.lastModified() / 1000) {
                    filePathList.add(report);
                } else {
                    logger.println(
                            report.getName() + " was last modified before " + "this build started. Ignoring it.");
                }
            } catch (IOException e) {
                // just log the exception
                e.printStackTrace(logger);
            } catch (InterruptedException e) {
                // just log the exception
                e.printStackTrace(logger);
            }
        }
        return filePathList.toArray(new FilePath[] {});
    }

    static boolean saveReports(FilePath testngDir, FilePath[] paths, PrintStream logger) {
        logger.println("Saving reports...");
        try {
            testngDir.mkdirs();
            int i = 0;
            for (FilePath report : paths) {
                String name = "testng-results" + (i > 0 ? "-" + i : "") + ".xml";
                i++;
                FilePath dst = testngDir.child(name);
                report.copyTo(dst);
            }
        } catch (Exception e) {
            e.printStackTrace(logger);
            return false;
        }
        return true;
    }

    @Symbol("testNG")
    public static final class DescriptorImpl extends BuildStepDescriptor<hudson.tasks.Publisher> {

        /**
         * Public for Jenkins/Guice injection; callers should use {@link Publisher#DESCRIPTOR}
         * instead of instantiating directly.
         */
        public DescriptorImpl() {
            super(Publisher.class);
        }

        /** {@inheritDoc} */
        public String getDisplayName() {
            return "Publish " + PluginImpl.DISPLAY_NAME;
        }

        @Override
        public hudson.tasks.Publisher newInstance(@NonNull StaplerRequest2 req, JSONObject formData)
                throws FormException {
            return req.bindJSON(Publisher.class, formData);
        }

        public boolean isApplicable(Class<? extends AbstractProject> aClass) {
            return true;
        }

        private FormValidation validate(String value) {
            try {
                int val = Integer.parseInt(value);
                if (val < 0) {
                    return FormValidation.error("Value should be greater than 0");
                }
                if (val > 100) {
                    return FormValidation.ok("NOTE: value greater than 100 only make sense when Threshold Mode "
                            + "is set to 'Number of Tests'");
                }
                return FormValidation.ok();
            } catch (NumberFormatException ex) {
                return FormValidation.error("value should be an integer");
            }
        }

        @POST
        public FormValidation doCheckUnstableSkips(@QueryParameter String value) {
            return validate(value);
        }

        @POST
        public FormValidation doCheckUnstableFails(@QueryParameter String value) {
            return validate(value);
        }

        @POST
        public FormValidation doCheckFailedSkips(@QueryParameter String value) {
            return validate(value);
        }

        @POST
        public FormValidation doCheckFailedFails(@QueryParameter String value) {
            return validate(value);
        }
    }
}
