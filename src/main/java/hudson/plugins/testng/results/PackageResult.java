package hudson.plugins.testng.results;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import hudson.Util;
import hudson.model.Run;
import hudson.plugins.testng.util.FormatUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.kohsuke.stapler.StaplerRequest2;
import org.kohsuke.stapler.StaplerResponse2;
import org.kohsuke.stapler.bind.JavaScriptMethod;
import org.kohsuke.stapler.export.Exported;

/** Handles package level results */
@SuppressFBWarnings(value = "SE_NO_SERIALVERSIONID", justification = "XStream does not care")
@SuppressWarnings("serial")
public class PackageResult extends BaseResult {

    public static final String NO_PKG_NAME = "No Package";
    // TODO: switch to using a Map instead of List
    // list of all classes run from this package
    private List<ClassResult> classList = new ArrayList<ClassResult>();

    // cached
    private List<MethodResult> sortedTestMethodsByStartTime = null;

    // cached vars updated using tally method
    private transient long startTime;
    private transient long duration;
    private transient int fail;
    private transient int skip;
    private transient int pass;

    // Maximum size of methods in the method execution list
    public static final int MAX_EXEC_MTHD_LIST_SIZE = 25;

    public PackageResult(String name) {
        super(name);
    }

    @Override
    public void setRun(Run<?, ?> run) {
        super.setRun(run);
        for (ClassResult _class : classList) {
            _class.setRun(run);
        }
    }

    /**
     * Can't change this to return seconds as expected by {@link hudson.tasks.test.TestObject}
     * because it has already been exported
     *
     * @return duration in milliseconds
     */
    @Exported
    @Override
    public float getDuration() {
        return duration / 1000f;
    }

    public long getStartTime() {
        return startTime;
    }

    public long getEndTime() {
        return startTime + duration;
    }

    @Override
    @Exported(visibility = 9, name = "fail")
    public int getFailCount() {
        return fail;
    }

    @Override
    @Exported(visibility = 9, name = "skip")
    public int getSkipCount() {
        return skip;
    }

    @Override
    @Exported(visibility = 9)
    public int getTotalCount() {
        return super.getTotalCount();
    }

    @Override
    public int getPassCount() {
        return pass;
    }

    /**
     * Gets all the method results related to this package sorted by the time the methods were
     * executed
     *
     * @return results sorted by start time
     */
    public List<MethodResult> getSortedTestMethodsByStartTime() {
        if (sortedTestMethodsByStartTime == null) {
            sortTestMethods();
        }
        return sortedTestMethodsByStartTime;
    }

    /**
     * Gets table row representation for all the method results associated with this package (sorted
     * based on start time)
     *
     * @return test methods sorted by start time
     */
    @JavaScriptMethod
    public String getAllSortedTestMethodsByStartTime() {
        return getMethodExecutionTableContent(getSortedTestMethodsByStartTime());
    }

    /**
     * Gets table row representation for the first {@link #MAX_EXEC_MTHD_LIST_SIZE} method results
     * associated with this package (sorted based on start time)
     *
     * @return first page of test results sorted by start time
     */
    @JavaScriptMethod
    public String getFirstXSortedTestMethodsByStartTime() {
        // returning the first MAX results only
        List<MethodResult> list = getSortedTestMethodsByStartTime();
        list = list.subList(0, list.size() > MAX_EXEC_MTHD_LIST_SIZE ? MAX_EXEC_MTHD_LIST_SIZE : list.size());
        return getMethodExecutionTableContent(list);
    }

    /**
     * Gets the table row representation for the specified method results
     *
     * @param mrList list of method result objects
     * @return table row representation
     */
    private String getMethodExecutionTableContent(List<MethodResult> mrList) {
        StringBuilder sb = new StringBuilder(mrList.size() * 100);

        for (MethodResult mr : mrList) {
            sb.append("<tr><td align=\"left\">");
            sb.append("<a href=\"").append(Util.escape(mr.getUpUrl())).append("\">");
            sb.append(Util.escape(mr.getParent().getName())).append(".").append(Util.escape(mr.getName()));
            sb.append("</a>");
            sb.append("</td><td align=\"left\">");
            sb.append(Util.escape(mr.getDescription()));
            sb.append("</td><td align=\"center\">");
            sb.append(FormatUtil.formatTime(mr.getDuration()));
            sb.append("</td><td align=\"center\">");
            sb.append(mr.getStartedAt());
            sb.append("</td><td align=\"center\"><span class=\"")
                    .append(mr.getCssClass())
                    .append("\">");
            sb.append(Util.escape(mr.getStatus()));
            sb.append("</span></td></tr>");
        }
        return sb.toString();
    }

    @Override
    public void tally() {
        fail = 0;
        skip = 0;
        pass = 0;
        List<ClassResult> byStart = new ArrayList<>(classList.size());
        for (ClassResult _c : classList) {
            _c.setParent(this);
            _c.tally();
            fail += _c.getFailCount();
            skip += _c.getSkipCount();
            pass += _c.getPassCount();
            if (_c.getStartTime() != UNKNOWN_START) {
                byStart.add(_c);
            }
        }

        // Use the report's timestamps only. An agent's clock can be ahead of the controller's.
        byStart.sort(Comparator.comparingLong(ClassResult::getStartTime));
        startTime = byStart.isEmpty() ? UNKNOWN_START : byStart.get(0).getStartTime();
        duration = 0;
        long coveredUntil = startTime;
        for (ClassResult result : byStart) {
            // Count only the part of this interval not covered by an earlier class.
            long from = Math.max(coveredUntil, result.getStartTime());
            if (result.getEndTime() > from) {
                duration += result.getEndTime() - from;
                coveredUntil = result.getEndTime();
            }
        }
    }

    /**
     * Sorts the test method results associated with this package based on the start time for method
     * execution
     */
    public void sortTestMethods() {
        this.sortedTestMethodsByStartTime = new ArrayList<MethodResult>();
        // for each class
        Map<Date, List<MethodResult>> map = new HashMap<Date, List<MethodResult>>();
        for (ClassResult aClass : classList) {
            if (aClass.getTestMethods() != null) {
                for (MethodResult aMethod : aClass.getTestMethods()) {
                    Date startDate = aMethod.getStartedAt();
                    if (!aMethod.getStatus().equalsIgnoreCase("skip") && startDate != null) {
                        if (map.containsKey(startDate)) {
                            map.get(startDate).add(aMethod);
                        } else {
                            List<MethodResult> list = new ArrayList<MethodResult>();
                            list.add(aMethod);
                            map.put(startDate, list);
                        }
                    }
                }
            }
        }
        List<Date> keys = new ArrayList<Date>(map.keySet());
        Collections.sort(keys);
        // now create the list with the order
        for (Date key : keys) {
            if (map.containsKey(key)) {
                this.sortedTestMethodsByStartTime.addAll(map.get(key));
            }
        }
    }

    @Override
    @Exported(name = "classs") // because stapler notices suffix 's' and remove it
    public List<ClassResult> getChildren() {
        return classList;
    }

    @Override
    public boolean hasChildren() {
        return classList != null && !classList.isEmpty();
    }

    /**
     * {@inheritDoc}
     *
     * <p>Overriding so that we can be backward compatible with shared links. We changed name for
     * classes to be simple name instead of canonical.
     *
     * <p>TODO: Added this in release 1.7. Delete this method in one of the next few release.
     *
     * @param token fully qualified class name used to search for test results
     * @param req stapler request to search for test results
     * @param rsp stapler response to search for test results
     * @return test result
     */
    @Override
    public Object getDynamic(String token, StaplerRequest2 req, StaplerResponse2 rsp) {
        if (token.indexOf('.') == -1) {
            return super.getDynamic(token, req, rsp);
        }
        if (this.classList != null) {
            for (ClassResult classResult : this.classList) {
                if (token.equals(classResult.getPkgName() + "." + classResult.getName())) {
                    return classResult;
                }
            }
        }
        return null;
    }
}
