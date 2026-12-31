package hudson.plugins.testng.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import hudson.plugins.testng.CommonUtil;
import hudson.plugins.testng.Constants;
import hudson.plugins.testng.results.MethodResult;
import hudson.plugins.testng.results.TestNGResult;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

@Isolated("Changes the JVM default locale")
class ResultsParserLocaleTest {

    @Test
    void recognizesSuiteExceptionAndLineInTurkish() {
        Locale original = Locale.getDefault();
        Locale display = Locale.getDefault(Locale.Category.DISPLAY);
        Locale format = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TestNGResult results =
                    CommonUtil.getResults(CommonUtil.getResource(Constants.TESTNG_XML_REPORTER_LOG_OUTPUT)
                            .getFile());
            MethodResult failed = results.getFailedTests().getFirst();

            assertEquals("Sample Test Suite", failed.getParentSuiteName());
            assertNotNull(failed.getException());
            assertEquals("java.lang.AssertionError", failed.getException().getExceptionName());
            assertEquals(
                    "Some Reporter.log() statement<br/>Another Reporter.log() statement<br/>",
                    failed.getReporterOutput());
        } finally {
            Locale.setDefault(original);
            Locale.setDefault(Locale.Category.DISPLAY, display);
            Locale.setDefault(Locale.Category.FORMAT, format);
        }
    }
}
