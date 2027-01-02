package hudson.plugins.testng.results;

import hudson.Util;
import hudson.model.Run;
import hudson.plugins.testng.PluginImpl;
import hudson.plugins.testng.TestNGTestResultBuildAction;
import hudson.plugins.testng.util.GraphHelper;
import hudson.plugins.testng.util.GraphHelper.MethodExecution;
import hudson.tasks.test.TestResult;
import hudson.util.ChartUtil;
import hudson.util.DataSetBuilder;
import hudson.util.Graph;
import java.io.IOException;
import java.util.*;
import java.util.stream.Stream;
import org.jfree.chart.JFreeChart;
import org.kohsuke.stapler.StaplerRequest2;
import org.kohsuke.stapler.StaplerResponse2;
import org.kohsuke.stapler.export.Exported;

/** Handles result pertaining to a single test method */
@SuppressWarnings("serial")
public class MethodResult extends BaseResult {

    // pass, fail or skip status
    private String status;
    // test description if any from @Test annotation
    private String description;
    // is configuration method or not
    private boolean isConfig;
    // duration in seconds
    private float duration;
    // Exception thrown on running this test method (if any)
    private MethodResultException exception;
    // start time
    private long startedAt;
    // end time
    private long endedAt;
    // a test instance name if one is provided using ITest interface
    private String testInstanceName;
    // name of the <test> containing this method
    private String parentTestName;
    // name of the <suite> containing this method
    private String parentSuiteName;
    // groups this test method is part of
    private List<String> groups;
    // parameters passed into this test (if any)
    private List<String> parameters;
    private List<String> arguments;
    private String signature;
    // already stored with lines separated using <br/>
    private String reporterOutput;

    /**
     * unique id for this test's run (helps associate the test method with related configuration
     * methods)
     */
    private String testRunId;

    /** unique id for this test method */
    private String testUuid;

    public MethodResult(
            String name,
            String status,
            String description,
            String duration,
            long startedAt,
            String isConfig,
            String testRunId,
            String parentTestName,
            String parentSuiteName,
            String testInstanceName) {
        super(name);
        this.status = status;
        this.description = description;
        // this uuid is used later to group the tests and config-methods together
        this.testRunId = testRunId;
        this.testInstanceName = testInstanceName;
        this.parentTestName = parentTestName;
        this.parentSuiteName = parentSuiteName;
        this.startedAt = startedAt;

        try {
            long durationMs = Long.parseLong(duration);
            // more accurate end time when test took less than a second to run
            this.endedAt = startedAt + durationMs;
            this.duration = (float) durationMs / 1000f;
        } catch (NumberFormatException e) {
            System.err.println("Unable to parse duration value: " + duration);
        }

        if (isConfig != null) {
            /*
             * If is-config attribute is present on test-method,
             * it's always set to true
             */
            this.isConfig = true;
        }
    }

    public void setTestUuid(String testUuid) {
        this.testUuid = testUuid;
    }

    /**
     * @return name of the {@code <test>} tag that this method is part of
     */
    public String getParentTestName() {
        return parentTestName;
    }

    /**
     * @return name of the suite this method is part of
     */
    public String getParentSuiteName() {
        return parentSuiteName;
    }

    public String getTestRunId() {
        return testRunId;
    }

    @Exported
    public Date getStartedAt() {
        return new Date(startedAt);
    }

    public long getStartTime() {
        return startedAt;
    }

    public long getEndTime() {
        return endedAt;
    }

    public MethodResultException getException() {
        return exception;
    }

    public void setException(MethodResultException exception) {
        this.exception = exception;
    }

    /*
       Overriding to add testUuid to name if a testUuid is present.
       This is applicable only in cases of DataProvider tests
    */
    @Override
    public String getSafeName() {
        String name = getName();
        if (this.testUuid != null) {
            name += "_" + this.testUuid;
        }
        return safe(name);
    }

    // special case for methods so overriding this method here
    @Override
    public TestResult findCorrespondingResult(String id) {
        return getSafeName().equals(id) ? this : null;
    }

    /**
     * Can't change this to return seconds as expected by {@link hudson.tasks.test.TestObject}
     * because it has already been exported
     *
     * @return duration in milliseconds
     */
    @Override
    @Exported
    public float getDuration() {
        return duration;
    }

    @Exported(visibility = 9)
    public String getStatus() {
        return status;
    }

    @Override
    @Exported
    public String getDescription() {
        return description;
    }

    @Exported
    public List<String> getGroups() {
        return groups;
    }

    @Exported
    public List<String> getParameters() {
        return parameters;
    }

    /**
     * Added only to expose possible exception via .../api/xxx
     *
     * @return String representation of the exception
     */
    @Override
    @Exported(name = "exception")
    public String getErrorStackTrace() {
        if (exception != null) {
            return exception.toString();
        }
        return null;
    }

    /** If there was an error or a failure, this is the text from the message. */
    @Override
    public String getErrorDetails() {
        if (exception != null) {
            return exception.getMessage();
        }
        return null;
    }

    /**
     * Added only to expose class name as part of method result via .../api/xxx
     *
     * @return String representation of the exception
     */
    @Exported(name = "className")
    public String getClassName() {
        return getParent().getName();
    }

    public void setGroups(List<String> groups) {
        this.groups = groups;
    }

    public void setParameters(List<String> parameters) {
        setParameters(parameters, parameters);
    }

    public void setParameters(List<String> parameters, List<String> arguments) {
        // Keep the exported CDATA list unchanged, including when it differs from the argument list.
        this.parameters = parameters;
        this.arguments = Objects.equals(parameters, arguments) ? parameters : arguments;
    }

    public void setSignature(String signature) {
        // TestNG appends priority and a per-run instance ID after the declaration.
        int end = signature == null ? -1 : signature.indexOf(')');
        this.signature = end < 0 ? null : signature.substring(0, end + 1).replace(" ", "");
    }

    public boolean isConfig() {
        return isConfig;
    }

    /** Whether to display the method execution trend and load its build history. */
    public boolean isTrendChartEnabled() {
        return !Boolean.getBoolean(MethodResult.class.getName() + ".disableTrendChart");
    }

    /**
     * Creates test method execution history graph.
     *
     * @param req request
     * @param rsp response
     * @throws IOException on IO error
     */
    // @POST
    // @POST blocks rendering in groovy defined web page
    public void doGraph(final StaplerRequest2 req, StaplerResponse2 rsp) throws IOException {
        // Test result graphs should be visible to any user
        // with READ permission. Declaring a checkPermission
        // would be redundant.
        // Jenkins.get().checkPermission(Jenkins.READ);
        Graph g = getGraph(req, rsp);
        if (g != null) {
            g.doPng(req, rsp);
        }
    }

    /**
     * Creates map to make the graph click-able
     *
     * @param req request
     * @param rsp response
     * @throws IOException on IO error
     */
    // @POST
    // @POST blocks rendering in groovy defined web page
    public void doGraphMap(final StaplerRequest2 req, StaplerResponse2 rsp) throws IOException {
        Graph g = getGraph(req, rsp);
        if (g != null) {
            g.doMap(req, rsp);
        }
    }

    /**
     * Returns graph instance if needed
     *
     * @param req request
     * @param rsp response
     * @return a graph
     */
    private hudson.util.Graph getGraph(final StaplerRequest2 req, StaplerResponse2 rsp) {
        if (!isTrendChartEnabled()) {
            rsp.setStatus(StaplerResponse2.SC_NOT_FOUND);
            return null;
        }
        Calendar t = getRun().getParent().getLastCompletedBuild().getTimestamp();
        if (req.checkIfModified(t, rsp)) {
            return null;
        }

        var dataSetBuilder = new DataSetBuilder<String, ChartUtil.NumberOnlyBuildLabel>();
        var executions = new HashMap<ChartUtil.NumberOnlyBuildLabel, MethodExecution>();
        populateDataSetBuilder(dataSetBuilder, executions);
        return new Graph(-1, 800, 150) {
            protected JFreeChart createGraph() {
                return GraphHelper.createMethodChart(dataSetBuilder.build(), executions::get);
            }
        };
    }

    private void populateDataSetBuilder(
            DataSetBuilder<String, ChartUtil.NumberOnlyBuildLabel> dataSetBuilder,
            Map<ChartUtil.NumberOnlyBuildLabel, MethodExecution> executions) {
        long invocationIndex = matchingInvocations((ClassResult) getParent())
                .takeWhile(method -> method != this)
                .count();
        for (Run<?, ?> build = getRun(); build != null; build = build.getNextBuild()) {
            addData(dataSetBuilder, executions, build, invocationIndex);
        }
        Run<?, ?> previous = getRun().getPreviousBuild();
        for (int i = 0; previous != null && i < 9; i++) {
            addData(dataSetBuilder, executions, previous, invocationIndex);
            previous = previous.getPreviousBuild();
        }
    }

    private void addData(
            DataSetBuilder<String, ChartUtil.NumberOnlyBuildLabel> dataSetBuilder,
            Map<ChartUtil.NumberOnlyBuildLabel, MethodExecution> executions,
            Run<?, ?> build,
            long invocationIndex) {
        ChartUtil.NumberOnlyBuildLabel label = new ChartUtil.NumberOnlyBuildLabel(build);
        MethodResult methodResult = getMethodResult(build, invocationIndex);
        if (methodResult == null) {
            dataSetBuilder.add(0, "resultRow", label);
            executions.put(label, new MethodExecution(build.isBuilding() ? "BUILD IN PROGRESS" : "UNKNOWN", null));
        } else {
            dataSetBuilder.add(methodResult.getDuration(), "resultRow", label);
            executions.put(label, new MethodExecution(methodResult.getStatus(), methodResult.chartPath()));
        }
    }

    private String chartPath() {
        ClassResult owner = (ClassResult) getParent();
        return "/" + PluginImpl.URL + "/" + Util.rawEncode(owner.getPkgName()) + "/" + Util.rawEncode(owner.getName())
                + "/" + Util.rawEncode(getSafeName()) + "/";
    }

    private MethodResult getMethodResult(Run<?, ?> build, long invocationIndex) {
        if (build == getRun()) {
            return this;
        }
        TestNGTestResultBuildAction action = build.getAction(TestNGTestResultBuildAction.class);
        if (action == null) {
            return null;
        }
        ClassResult owner = (ClassResult) getParent();
        PackageResult pkg = action.getResult().getPackageMap().get(owner.getPkgName());
        if (pkg == null) {
            return null;
        }
        for (ClassResult candidate : pkg.getChildren()) {
            if (candidate.getName().equals(owner.getName())) {
                return matchingInvocations(candidate)
                        .skip(invocationIndex)
                        .findFirst()
                        .orElse(null);
            }
        }
        return null;
    }

    private Stream<MethodResult> matchingInvocations(ClassResult clazz) {
        return clazz.getChildren().stream()
                .filter(method -> name.equals(method.name)
                        && isConfig == method.isConfig
                        && (signature == null || method.signature == null || signature.equals(method.signature))
                        && Objects.equals(arguments, method.arguments)
                        && Objects.equals(testInstanceName, method.testInstanceName)
                        && Objects.equals(parentTestName, method.parentTestName)
                        && Objects.equals(parentSuiteName, method.parentSuiteName));
    }

    /**
     * Used to give different color based on test status
     *
     * @return css class based on result status
     */
    public Object getCssClass() {
        if (this.status != null) {
            if (this.status.equalsIgnoreCase("pass")) {
                return "result-passed";
            } else {
                if (this.status.equalsIgnoreCase("skip")) {
                    return "result-skipped";
                } else {
                    if (this.status.equalsIgnoreCase("fail")) {
                        return "result-failed";
                    }
                }
            }
        }
        return "result-passed";
    }

    /** */
    public void setReporterOutput(String reporterOutput) {
        this.reporterOutput = reporterOutput;
    }

    /**
     * @return reporter output
     */
    public String getReporterOutput() {
        return reporterOutput;
    }

    @Override
    public Collection<? extends TestResult> getChildren() {
        return Collections.emptyList();
    }

    @Override
    public boolean hasChildren() {
        return false;
    }
}
